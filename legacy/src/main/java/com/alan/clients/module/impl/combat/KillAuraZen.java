package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

/**
 * 移植自 Zen 的 KillAura。
 * 保留了 Zen 的设置项：APS 区间、Switch Size/Delay、优先级、FoV、HurtTime、Fake AutoBlock。
 * 渲染类设置（Target ESP 的 Spiral/Box/Tab）未移植，只保留战斗逻辑。
 */
@ModuleInfo(aliases = {"KillAura - Zen"}, description = "Zen 风格 KillAura（APS 区间 + 多目标轮换）", category = Category.COMBAT)
public final class KillAuraZen extends KillAuraBase {

    private final BooleanValue attackPlayer = new BooleanValue("Attack Player", this, true);
    private final BooleanValue attackInvisible = new BooleanValue("Attack Invisible", this, false);
    private final BooleanValue attackAnimals = new BooleanValue("Attack Animals", this, false);
    private final BooleanValue attackMobs = new BooleanValue("Attack Mobs", this, true);
    private final BooleanValue multiAttack = new BooleanValue("Multi Attack", this, true);
    private final BooleanValue infinitySwitch = new BooleanValue("Infinity Switch", this, false);
    private final BooleanValue keepSprint = new BooleanValue("Keep Sprint", this, true);
    private final BooleanValue fakeAutoBlock = new BooleanValue("Fake AutoBlock", this, true);

    private final NumberValue aimRange = new NumberValue("Aim Range", this, 4.0, 1.0, 6.0, 0.1);
    private final NumberValue maxAps = new NumberValue("Max APS", this, 12.0, 1.0, 20.0, 1.0);
    private final NumberValue minAps = new NumberValue("Min APS", this, 9.0, 1.0, 20.0, 1.0);
    private final NumberValue switchSize = new NumberValue("Switch Size", this, 1.0, 1.0, 5.0, 1.0);
    private final NumberValue switchDelay = new NumberValue("Switch Delay (Attack Times)", this, 1.0, 1.0, 10.0, 1.0);
    private final NumberValue fov = new NumberValue("FoV", this, 360.0, 10.0, 360.0, 1.0);
    private final NumberValue hurtTime = new NumberValue("Hurt Time", this, 10.0, 0.0, 10.0, 1.0);

    private final ModeValue delayMode = new ModeValue("Delay Mode", this)
            .add(new SubMode("1.8")).add(new SubMode("1.9")).setDefault("1.8");
    private final ModeValue priorityMode = new ModeValue("Priority", this)
            .add(new SubMode("Distance")).add(new SubMode("FoV"))
            .add(new SubMode("Health")).add(new SubMode("None")).setDefault("FoV");

    private int switchIndex;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }

        double range = this.aimRange.wo().doubleValue();
        this.refreshTargets(range, this.attackPlayer.wo(), this.attackInvisible.wo(),
                this.attackAnimals.wo(), this.attackMobs.wo(), false, this.fov.wo().doubleValue(), false);
        if (this.candidates.isEmpty()) {
            this.target = null;
            this.attackCount = 0;
            return;
        }
        this.sortTargets(this.candidates, this.priorityMode.wo().getName());

        // 多目标轮换：每 switchDelay 次攻击换下一个，候选数受 Switch Size 限制
        if (!this.multiAttack.wo() || this.candidates.size() == 1) {
            this.target = this.candidates.get(0);
        } else {
            boolean needSwitch = this.target == null
                    || !this.candidates.contains(this.target)
                    || this.attackCount >= Math.max(1, this.switchDelay.wo().intValue())
                    || this.infinitySwitch.wo() && this.attackCount > 0 && this.attackCount % 2 == 0;
            if (needSwitch) {
                int limit = Math.min(Math.max(1, this.switchSize.wo().intValue()), this.candidates.size());
                this.switchIndex = (this.switchIndex + 1) % limit;
                this.target = this.candidates.get(this.switchIndex);
                this.attackCount = 0;
            }
        }
        if (this.target == null) {
            return;
        }

        this.rotateTo(this.target, 10.0, MovementFix.NORMAL);

        if (!this.canHit(this.target, range, this.hurtTime.wo().intValue())) {
            return;
        }

        // 1.9 模式没有真实的攻击冷却刻度，这里用固定 500ms 近似，避免和 1.8 一样暴力连点
        double min = this.minAps.wo().doubleValue();
        double max = this.maxAps.wo().doubleValue();
        if ("1.9".equals(this.delayMode.wo().getName())) {
            if (System.currentTimeMillis() - this.lastAttackAt < 500L) {
                return;
            }
        }
        // 射线校验：Zen 原版不做穿墙攻击
        if (!this.reachableNow(this.target, range, false)) {
            return;
        }
        if (!this.canAttackNow(min, max)) {
            return;
        }

        ItemStack held = aEg.thePlayer.getHeldItem();
        boolean sword = held != null && held.getItem() instanceof ItemSword;
        if (this.fakeAutoBlock.wo() && sword && aEg.thePlayer.isUsingItem()) {
            // 先解除格挡再发包，避免服务端判定"格挡中攻击"直接取消伤害
            PacketUtil.send(new C07PacketPlayerDigging(C07PacketPlayerDigging.Action.RELEASE_USE_ITEM,
                    BlockPos.ORIGIN, EnumFacing.DOWN));
            aEg.thePlayer.stopUsingItem();
        }

        this.doAttack(this.target, true, this.keepSprint.wo());

        if (this.fakeAutoBlock.wo() && sword) {
            PacketUtil.send(new C08PacketPlayerBlockPlacement(held));
            aEg.thePlayer.setItemInUse(held, held.getMaxItemUseDuration());
        }
    };

    @Override
    public void onDisable() {
        super.onDisable();
        this.switchIndex = 0;
    }
}
