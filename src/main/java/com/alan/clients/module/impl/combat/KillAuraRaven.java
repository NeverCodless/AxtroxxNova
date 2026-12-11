package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Mouse;

/**
 * 移植自 Raven B4 的 KillAura。
 * 保留 APS / 双距离 / Switch-delay / Sort / Rotation / AutoBlock 组合。
 * Raven 的 Interact_A~D、Swap、Dual 等依赖它自己的背包交换状态机，这里收敛为 None/Vanilla/Damage/Fake，
 * 其余模式在 GUI 里不再出现，避免"选了没效果"。
 */
@ModuleInfo(aliases = {"KillAura - Raven"}, description = "Raven 风格 KillAura（APS + AutoBlock 状态机）", category = Category.COMBAT)
public final class KillAuraRaven extends KillAuraBase {

    private final NumberValue aps = new NumberValue("APS", this, 10.0, 1.0, 20.0, 0.1);
    private final NumberValue attackRange = new NumberValue("Range (attack)", this, 3.0, 0.0, 6.0, 0.05);
    private final NumberValue swingRange = new NumberValue("Range (swing)", this, 3.5, 0.0, 6.0, 0.05);
    private final NumberValue fov = new NumberValue("FOV", this, 360.0, 30.0, 360.0, 1.0);
    private final NumberValue switchDelay = new NumberValue("Switch delay", this, 150.0, 0.0, 1000.0, 1.0);

    private final ModeValue sort = new ModeValue("Sort mode", this)
            .add(new SubMode("Distance")).add(new SubMode("Health"))
            .add(new SubMode("Hurt Time")).add(new SubMode("Yaw")).setDefault("Distance");
    private final ModeValue rotation = new ModeValue("Rotation mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Lock View")).add(new SubMode("None")).setDefault("Silent");
    private final ModeValue autoBlock = new ModeValue("AutoBlock", this)
            .add(new SubMode("None")).add(new SubMode("Vanilla"))
            .add(new SubMode("Damage")).add(new SubMode("Fake")).setDefault("None");

    private final BooleanValue attackPlayers = new BooleanValue("Attack players", this, true);
    private final BooleanValue attackMobs = new BooleanValue("Attack mobs", this, false);
    private final BooleanValue aimInvis = new BooleanValue("Aim invis", this, false);
    private final BooleanValue teammates = new BooleanValue("Ignore teammates", this, false);
    private final BooleanValue hitThroughBlocks = new BooleanValue("Hit through blocks", this, false);
    private final BooleanValue requireMouseDown = new BooleanValue("Require mouse down", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, false);
    private final BooleanValue disableInInventory = new BooleanValue("Disable in inventory", this, true);
    private final BooleanValue prioritizeEnemies = new BooleanValue("Prioritize enemies", this, false);

    private int switchIndex;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.disableInInventory.wo() && aEg.currentScreen != null) {
            return;
        }
        if (this.requireMouseDown.wo() && !Mouse.isButtonDown(0)) {
            return;
        }
        if (this.weaponOnly.wo() && !this.holdingSword()) {
            return;
        }

        this.refreshTargets(this.swingRange.wo().doubleValue(), this.attackPlayers.wo(), this.aimInvis.wo(),
                false, this.attackMobs.wo(), this.teammates.wo(),
                this.fov.wo().doubleValue(), this.hitThroughBlocks.wo());
        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, this.sort.wo().getName());
        if (this.prioritizeEnemies.wo()) {
            // 玩家优先：Raven 里 Enemies 指敌对玩家，这里把玩家排到最前
            this.candidates.sort((a, b) -> Boolean.compare(
                    b instanceof net.minecraft.entity.player.EntityPlayer, a instanceof net.minecraft.entity.player.EntityPlayer));
        }

        long now = System.currentTimeMillis();
        long delay = Math.max(0L, this.switchDelay.wo().longValue());
        boolean expired = delay > 0L && now - this.lastSwitchAt >= delay;
        if (this.target == null || !this.candidates.contains(this.target) || expired) {
            this.switchIndex = (this.switchIndex + 1) % this.candidates.size();
            this.target = this.candidates.get(this.switchIndex);
            this.lastSwitchAt = now;
        }

        if (!"None".equals(this.rotation.wo().getName())) {
            this.rotateTo(this.target, 10.0, MovementFix.NORMAL);
        }

        double range = this.attackRange.wo().doubleValue();
        if (PlayerUtil.v(this.target) > range) {
            if (PlayerUtil.v(this.target) <= this.swingRange.wo().doubleValue()) {
                this.swingThrottled();
            }
            return;
        }
        if (!this.reachableNow(this.target, range, this.hitThroughBlocks.wo())) {
            return;
        }
        if (!this.canAttackNow(this.aps.wo().doubleValue(), this.aps.wo().doubleValue())) {
            return;
        }

        String block = this.autoBlock.wo().getName();
        boolean sword = this.holdingSword();
        if (sword && !"None".equals(block)) {
            // 先解除格挡再攻击，否则服务端会取消这次伤害
            this.stopBlock();
        }

        this.doAttack(this.target, true, false);

        if (sword && ("Vanilla".equals(block) || "Damage".equals(block) || "Fake".equals(block))) {
            this.startBlock();
        }
    };

    @Override
    public void onDisable() {
        super.onDisable();
        this.switchIndex = 0;
        if (this.holdingSword()) {
            this.stopBlock();
        }
    }
}
