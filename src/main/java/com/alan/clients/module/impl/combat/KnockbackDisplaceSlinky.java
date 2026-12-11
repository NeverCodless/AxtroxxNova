package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;

/**
 * KnockbackDisplace，移植自 Slinky（src/logic/combat/knockback_displace.cpp）。
 *
 * 击退方向取自服务端记录的攻击者 yaw。流程：
 *  - 命中当 tick：取消原攻击，只把发包 yaw 静默侧转 angle 度（本地视角不动）；
 *  - 下一 tick：PreMotion 带着偏移 yaw 发出 C03，PostMotion 里补发 C02 并回正。
 * 服务端处理 C02 时用的是刚收到的偏移 yaw，击退就被打向侧面。
 * 时序关键：原版先跑 tick 循环（发 C03）再处理鼠标点击，因此回正必须放 PostMotion，
 * 放 PreUpdate 的话偏移 yaw 永远来不及随包发出。
 */
@ModuleInfo(aliases = {"Knockback Displace - Slinky"}, description = "命中时把目标打向侧面（移植自 Slinky）", category = Category.COMBAT)
public final class KnockbackDisplaceSlinky extends Module {

    private final ModeValue direction = new ModeValue("direction", this)
            .add(new SubMode("Left")).add(new SubMode("Right")).add(new SubMode("Random"))
            .add(new SubMode("Strafe")).add(new SubMode("Against Strafe"))
            .setDefault("Random");
    private final NumberValue cooldown = new NumberValue("cooldown", this, 20.0, 0.0, 100.0, 1.0);
    private final NumberValue angle = new NumberValue("angle", this, 60.0, 1.0, 180.0, 1.0);
    private final BooleanValue useLastStrafe = new BooleanValue("use_last_strafe", this, true);
    private final BooleanValue requireWeapon = new BooleanValue("require_weapon", this, true);
    private final BooleanValue requireKbEnchant = new BooleanValue("require_kb_enchant", this, false);

    private boolean displacing;
    private int tickCounter;
    private int displaceTick;
    private EntityLivingBase target;
    private float beforeYaw;
    private float beforePitch;
    private int ticksSinceReset = 100;
    private int ticksSinceDisplacement = 100;
    private int lastStrafeSign = 1;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.isCancelled() || event.getLiving() == null || aEg.thePlayer == null) {
            return;
        }
        // 本 tick 已经侧转过：这次攻击作废，下一 tick 统一补发
        if (this.displacing) {
            event.setCancelled(true);
            return;
        }
        // 只服务手动对刀：光环自己按 tick 出刀，接管会打乱它的节奏，也让补发的 C02 重复
        KillAura killAura = this.e(KillAura.class);
        if (killAura != null && killAura.isEnabled()) {
            return;
        }
        EntityLivingBase living = event.getLiving();
        if (!(living instanceof EntityPlayer) || living == aEg.thePlayer) {
            return;
        }
        if (FriendManager.isFriend(living.getName()) || TeamsExhibition.isSameTeam(living)) {
            return;
        }
        if (this.ticksSinceReset < 9 || this.ticksSinceDisplacement < this.cooldown.wo().intValue()) {
            return;
        }
        if (this.requireWeapon.wo() && !this.holdingWeapon()) {
            return;
        }
        // 必须真的能多打一截击退：带击退附魔，或者正在冲刺
        boolean kbEnchant = EnchantmentHelper.getKnockbackModifier(aEg.thePlayer) > 0;
        if (!kbEnchant && (this.requireKbEnchant.wo() || !aEg.thePlayer.isSprinting())) {
            return;
        }
        int sign = this.directionSign();
        if (sign == 0) {
            return;
        }

        this.beforeYaw = aEg.thePlayer.pl;
        this.beforePitch = aEg.thePlayer.rotationPitch;
        this.target = living;
        this.displacing = true;
        this.displaceTick = this.tickCounter;
        this.ticksSinceDisplacement = 0;

        // 偏移量：yaw 为 angle 减 0~10 的随机值，pitch 上下随机 10~20 度
        float yawOffset = (this.angle.wo().floatValue() - ThreadLocalRandom.current().nextFloat() * 10.0F) * sign;
        float pitchOffset = 10.0F + ThreadLocalRandom.current().nextFloat() * 10.0F;
        if (ThreadLocalRandom.current().nextBoolean()) {
            pitchOffset = -pitchOffset;
        }
        RotationComponent.a(new Vector2f(this.beforeYaw + yawOffset, this.beforePitch + pitchOffset),
                10.0, MovementFix.OFF, null, true, false);
        event.setCancelled(true);
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        this.tickCounter++;
        this.ticksSinceReset++;
        this.ticksSinceDisplacement++;
        float strafe = aEg.thePlayer.moveStrafing;
        int sign = strafe > 0.0F ? 1 : (strafe < 0.0F ? -1 : 0);
        if (!this.useLastStrafe.wo() || sign != 0) {
            this.lastStrafeSign = sign;
        }
    };

    // C03 已带着偏移 yaw 发出，此时才回正并补刀，服务端处理 C02 时仍用偏移 yaw
    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (!this.displacing || aEg.thePlayer == null || this.tickCounter <= this.displaceTick) {
            return;
        }
        RotationComponent.a(new Vector2f(this.beforeYaw, this.beforePitch),
                10.0, MovementFix.OFF, null, true, false);
        this.displacing = false;
        EntityLivingBase living = this.target;
        this.target = null;
        if (living != null && !living.isDead && aEg.playerController != null
                && aEg.thePlayer.getDistanceToEntity(living) <= 4.0) {
            aEg.leftClickCounter = 0;
            aEg.playerController.attackEntity(aEg.thePlayer, living);
            aEg.thePlayer.swingItem();
            // 这次补发即视为命中，重置「命中后 9 tick 内不再位移」的间隔
            this.ticksSinceReset = 0;
        }
    };

    // 切服/换世界：丢弃未完成的位移，避免把上一世界的侧向 yaw 带进新世界
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.displacing = false;
        this.target = null;
        this.ticksSinceReset = 100;
        this.ticksSinceDisplacement = 100;
    };

    @Override
    public void onDisable() {
        if (this.displacing && aEg.thePlayer != null) {
            RotationComponent.a(new Vector2f(this.beforeYaw, this.beforePitch),
                    10.0, MovementFix.OFF, null, true, false);
        }
        this.displacing = false;
        this.target = null;
        this.ticksSinceReset = 100;
        this.ticksSinceDisplacement = 100;
    }

    private int directionSign() {
        switch (this.direction.wo().getName()) {
            case "Left":
                return -1;
            case "Right":
                return 1;
            case "Strafe":
                return this.lastStrafeSign;
            case "Against Strafe":
                return -this.lastStrafeSign;
            default:
                return ThreadLocalRandom.current().nextBoolean() ? 1 : -1;
        }
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof net.minecraft.item.ItemSword
                || held.getItem() instanceof net.minecraft.item.ItemAxe);
    }
}