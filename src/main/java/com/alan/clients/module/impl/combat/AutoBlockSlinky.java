package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.newevent.impl.render.RenderItemEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemSword;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.item.EnumAction;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * AutoBlock，移植自 Slinky（src/logic/combat/auto_block.cpp）。
 * 持剑且目标在范围内时按住右键格挡，最多 max_hold_time tick 后松开好让你出手：
 *  - 松开后按 lag_chance 卡包 lag_duration tick，让服务端看不到「放下盾」；
 *  - fake_block_animation 只在渲染层把动作改成 BLOCK，不碰 itemInUse；
 *  - 被打到（hurtTime == 10）立刻解除冷却，允许马上再格挡。
 * 按键用 setKeyBindState 改物理状态：原版右键靠 isKeyDown 触发，setPressed 不会真正格挡。
 */
@ModuleInfo(aliases = {"AutoBlock - Slinky"}, description = "自动格挡 + 松手卡包 + 假动画（移植自 Slinky）", category = Category.COMBAT)
public final class AutoBlockSlinky extends Module {

    private final NumberValue maxHoldTime = new NumberValue("max_hold_time", this, 5.0, 0.0, 20.0, 1.0);
    private final NumberValue lagChance = new NumberValue("lag_chance", this, 25.0, 0.0, 100.0, 1.0);
    private final NumberValue lagDuration = new NumberValue("lag_duration", this, 2.0, 0.0, 10.0, 1.0);
    private final NumberValue maxHurtTime = new NumberValue("max_hurt_time", this, 6.0, 0.0, 10.0, 1.0);
    private final NumberValue range = new NumberValue("range", this, 4.5, 1.0, 8.0, 0.1);
    private final BooleanValue requireLeftMouse = new BooleanValue("require_left_mouse_pressed", this, true);
    private final BooleanValue requireRightMouse = new BooleanValue("require_right_mouse_pressed", this, false);
    private final BooleanValue requireDamage = new BooleanValue("require_damage", this, false);
    private final BooleanValue fakeAnimation = new BooleanValue("fake_block_animation", this, true);
    private final BooleanValue fakeAnimationRequireTarget = new BooleanValue("fake_block_animation_require_target", this, true);
    private final BooleanValue lagFlushAttack = new BooleanValue("lag_flush_attack", this, true);
    private final BooleanValue lagReblock = new BooleanValue("lag_reblock", this, true);

    private boolean blocking;
    private boolean useKeyForced;
    private boolean rightMouseRequired;
    private boolean fakeActive;
    private int reBlockCooldown;
    private int ticksHeld;
    private int lagTicksLeft;
    private boolean hitTargetThisTick;
    // lag 期间扣住的松手包：服务端在放行前一直认为你还在举盾。
    // PacketSend 在 Netty/调用线程触发，与主线程的 PreUpdate 并发，必须用并发队列
    private final Queue<Packet<?>> heldReleases = new ConcurrentLinkedQueue<>();

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        this.hitTargetThisTick = true;
        // Slinky 同款：要求右键时，格挡没成立就不出手。
        // 只在「本模块真正接管了使用键」那一 tick 拦截，避免持别的东西时误伤普通点击。
        if (this.rightMouseRequired && this.useKeyForced && !this.blocking) {
            event.setCancelled(true);
        }
    };

    // lag 只扣「我们主动松手后」自己产生的松手包，玩家真正放下右键时该发什么照发
    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.lagTicksLeft <= 0 || !this.useKeyForced || event.isCancelled()) {
            return;
        }
        if (event.dq() instanceof C07PacketPlayerDigging
                && ((C07PacketPlayerDigging) (event.dq())).getStatus() == C07PacketPlayerDigging.Action.RELEASE_USE_ITEM) {
            event.setCancelled(true);
            this.heldReleases.add(((C07PacketPlayerDigging) (event.dq())));
        }
    };

    // 假动画走渲染层：只把绘制的动作改成 BLOCK，不碰 itemInUse。
    // 改 itemInUse 会与原版每帧的 onStoppedUsingItem 打架（反复发 C07 并清掉状态）。
    @EventLink
    public final Listener<RenderItemEvent> onRenderItem = event -> {
        if (this.fakeActive && aEg.thePlayer != null && this.holdingSword()) {
            event.setEnumAction(EnumAction.BLOCK);
            event.setUseItem(true);
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            this.giveKeyBack();
            this.blocking = false;
            this.lagTicksLeft = 0;
            this.endFakeAnimation();
            return;
        }
        KeyBinding useKey = aEg.gameSettings.cgI;
        int hurtTime = aEg.thePlayer.hurtTime;
        boolean holdingSword = this.holdingSword();

        if (this.reBlockCooldown > 0) {
            this.reBlockCooldown--;
        }

        boolean conditionsOk = false;
        boolean keyForced = false;
        boolean needRightMouse = this.requireRightMouse.wo();
        this.rightMouseRequired = needRightMouse;

        boolean giveKeyBack;
        if (!holdingSword) {
            giveKeyBack = this.useKeyForced;
        } else if (this.requireLeftMouse.wo() && !Mouse.isButtonDown(0)) {
            giveKeyBack = true;
        } else if (needRightMouse != Mouse.isButtonDown(1)) {
            giveKeyBack = true;
        } else {
            conditionsOk = true;
            giveKeyBack = (hurtTime == 0 && this.requireDamage.wo())
                    || hurtTime > this.randomRound(this.maxHurtTime.wo().floatValue());
        }

        if (giveKeyBack) {
            this.giveKeyBack();
        } else {
            // 由我们接管：格挡中按下，其余时候抬起。
            // 注意不能在这里每 tick 递增 pressTime——原版每帧的 isPressed() 会把 pressTime
            // 递减并触发一次右键，持续递增等于每 tick 点一次。持续使用只需保持 isKeyDown=true。
            KeyBinding.setKeyBindState(useKey.getKeyCode(), this.blocking);
            this.useKeyForced = true;
            keyForced = true;
        }

        if (conditionsOk && this.fakeAnimation.wo()
                && (!this.fakeAnimationRequireTarget.wo() || this.targetInRange())) {
            this.applyFakeAnimation();
        } else {
            this.endFakeAnimation();
        }

        if (hurtTime == 10) {
            this.reBlockCooldown = 0;
            this.hitTargetThisTick = true;
        }
        boolean hitTarget = this.hitTargetThisTick;
        this.hitTargetThisTick = false;
        if (this.lagTicksLeft > 0) {
            if (this.lagFlushAttack.wo() && hitTarget) {
                this.lagTicksLeft = 0;
                this.flushReleases();
            } else {
                this.lagTicksLeft--;
            }
            if (this.lagTicksLeft == 0) {
                this.flushReleases();
                if (this.lagReblock.wo()) {
                    this.reBlockCooldown = 0;
                }
            }
        }

        if (this.blocking) {
            this.ticksHeld++;
            int limit = this.randomRound(this.maxHoldTime.wo().floatValue());
            if (this.ticksHeld < limit && keyForced) {
                return;
            }
            KeyBinding.setKeyBindState(useKey.getKeyCode(), false);
            this.useKeyForced = true;
            if (ThreadLocalRandom.current().nextDouble(100.0) < this.lagChance.wo().doubleValue()) {
                this.lagTicksLeft = this.randomRound(this.lagDuration.wo().floatValue());
            }
            this.blocking = false;
            return;
        }

        if (!keyForced || this.reBlockCooldown != 0) {
            return;
        }
        if (!this.targetInRange()) {
            return;
        }
        KeyBinding.setKeyBindState(useKey.getKeyCode(), true);
        useKey.pressTime++;
        this.useKeyForced = true;
        this.blocking = true;
        this.reBlockCooldown = 10;
        this.ticksHeld = 0;
        this.lagTicksLeft = 0;
    };

    // 切服/换世界：归还按键、清掉缓冲包，避免把上一个世界的松手包发到新服务器
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.flushReleases();
        this.giveKeyBack();
        this.blocking = false;
        this.lagTicksLeft = 0;
        this.reBlockCooldown = 0;
        this.ticksHeld = 0;
        this.endFakeAnimation();
    };

    @Override
    public void onDisable() {
        this.giveKeyBack();
        this.blocking = false;
        this.rightMouseRequired = false;
        this.lagTicksLeft = 0;
        this.reBlockCooldown = 0;
        this.ticksHeld = 0;
        this.endFakeAnimation();
        this.flushReleases();
    }

    private void flushReleases() {
        Packet<?> packet;
        while ((packet = this.heldReleases.poll()) != null) {
            PacketUtil.sendNoEvent(packet);
        }
    }

    private void giveKeyBack() {
        if (this.useKeyForced && aEg.gameSettings != null) {
            KeyBinding key = aEg.gameSettings.cgI;
            KeyBinding.setKeyBindState(key.getKeyCode(), isPhysicallyDown(key.getKeyCode()));
        }
        this.useKeyForced = false;
    }

    // 键码 < 0 是鼠标键（LWJGL 约定 -100 为左键），Keyboard 对负数恒返回 false
    private static boolean isPhysicallyDown(int keyCode) {
        if (keyCode < 0) {
            return Mouse.isButtonDown(keyCode + 100);
        }
        return Keyboard.isKeyDown(keyCode);
    }

    private void applyFakeAnimation() {
        this.fakeActive = true;
    }

    private void endFakeAnimation() {
        this.fakeActive = false;
    }

    private boolean targetInRange() {
        if (aEg.theWorld == null) {
            return false;
        }
        double maxRange = this.range.wo().doubleValue();
        for (net.minecraft.entity.Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityPlayer) || ((EntityPlayer) (entity)) == aEg.thePlayer
                    || ((EntityPlayer) (entity)).isDead || ((EntityPlayer) (entity)).getHealth() <= 0.0F) {
                continue;
            }
            if (FriendManager.isFriend(((EntityPlayer) (entity)).getName())) {
                continue;
            }
            if (aEg.thePlayer.getDistanceToEntity(((EntityPlayer) (entity))) <= maxRange) {
                return true;
            }
        }
        return false;
    }

    private boolean holdingSword() {
        return aEg.thePlayer.getHeldItem() != null && aEg.thePlayer.getHeldItem().getItem() instanceof ItemSword;
    }

    private int randomRound(float value) {
        int whole = (int) value;
        return whole + (ThreadLocalRandom.current().nextFloat() < (value - whole) ? 1 : 0);
    }
}