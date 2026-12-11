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
 * 移植自 Expo 的 KillAura。
 * 保留 SINGLE / SWITCH 目标池、Min/Max APS、Switch-delay、Sort、Rotation/Move-fix 组合。
 * bosses / silverfishes / golems 这几类细粒度过滤合并进 Mobs 开关。
 */
@ModuleInfo(aliases = {"KillAura - Expo"}, description = "Expo 风格 KillAura（SINGLE/SWITCH 目标池）", category = Category.COMBAT)
public final class KillAuraExpo extends KillAuraBase {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("SINGLE")).add(new SubMode("SWITCH")).setDefault("SINGLE");
    private final ModeValue sort = new ModeValue("Sort", this)
            .add(new SubMode("VIEW")).add(new SubMode("DISTANCE")).add(new SubMode("HEALTH"))
            .add(new SubMode("HURT_TIME")).add(new SubMode("ARMOR")).setDefault("DISTANCE");
    private final ModeValue rotation = new ModeValue("Rotation", this)
            .add(new SubMode("SILENT")).add(new SubMode("NO_RENDER")).add(new SubMode("LOCK"))
            .add(new SubMode("NONE")).setDefault("SILENT");
    private final ModeValue moveFix = new ModeValue("Move-fix", this)
            .add(new SubMode("SILENT")).add(new SubMode("STRICT")).add(new SubMode("NONE")).setDefault("SILENT");

    private final NumberValue minAps = new NumberValue("Min-APS", this, 20.0, 1.0, 20.0, 0.1);
    private final NumberValue maxAps = new NumberValue("Max-APS", this, 20.0, 1.0, 20.0, 0.1);
    private final NumberValue attackRange = new NumberValue("Attack-range", this, 3.0, 0.0, 8.0, 0.01);
    private final NumberValue swingRange = new NumberValue("Swing-range", this, 6.0, 0.0, 8.0, 0.01);
    private final NumberValue switchDelay = new NumberValue("Switch-delay", this, 100.0, 0.0, 1000.0, 1.0);
    private final NumberValue fov = new NumberValue("FOV", this, 360.0, 1.0, 360.0, 1.0);
    private final NumberValue angleStep = new NumberValue("Angle-step", this, 90.0, 0.0, 180.0, 1.0);

    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue animals = new BooleanValue("Animals", this, false);
    private final BooleanValue friends = new BooleanValue("Friends", this, false);
    private final BooleanValue teammates = new BooleanValue("Teammates", this, false);
    private final BooleanValue throughWall = new BooleanValue("Through-wall", this, false);
    private final BooleanValue requireClick = new BooleanValue("Require-click", this, false);
    private final BooleanValue screenCheck = new BooleanValue("Screen-check", this, true);

    private int switchIndex;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.screenCheck.wo() && aEg.currentScreen != null) {
            return;
        }
        if (this.requireClick.wo() && !Mouse.isButtonDown(0)) {
            return;
        }

        this.refreshTargets(this.swingRange.wo().doubleValue(), this.players.wo(), false,
                this.animals.wo(), this.mobs.wo(), this.teammates.wo(),
                this.fov.wo().doubleValue(), this.throughWall.wo());
        this.candidates.removeIf(this::isFriendIfDisabled);

        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, this.sort.wo().getName());

        boolean switchMode = "SWITCH".equals(this.mode.wo().getName());
        if (!switchMode) {
            this.target = this.candidates.get(0);
        } else {
            long now = System.currentTimeMillis();
            long delay = Math.max(0L, this.switchDelay.wo().longValue());
            boolean expired = delay > 0L && now - this.lastSwitchAt >= delay;
            if (this.target == null || !this.candidates.contains(this.target) || expired) {
                this.switchIndex = (this.switchIndex + 1) % this.candidates.size();
                this.target = this.candidates.get(this.switchIndex);
                this.lastSwitchAt = now;
            }
        }
        if (this.target == null) {
            return;
        }

        if (!"NONE".equals(this.rotation.wo().getName())) {
            this.rotateTo(this.target, this.rotationSpeed(), this.movementFix());
        }

        if (PlayerUtil.v(this.target) > this.attackRange.wo().doubleValue()) {
            // 挥空距离内只摆手臂，不发攻击包
            if (PlayerUtil.v(this.target) <= this.swingRange.wo().doubleValue()) {
                this.swingThrottled();
            }
            return;
        }

        if (!this.reachableNow(this.target, this.attackRange.wo().doubleValue(), this.throughWall.wo())) {
            return;
        }
        if (!this.canAttackNow(this.minAps.wo().doubleValue(), this.maxAps.wo().doubleValue())) {
            return;
        }
        this.doAttack(this.target, true, false);
    };

    private boolean isFriendIfDisabled(EntityLivingBase entity) {
        return !this.friends.wo() && this.isFriend(entity);
    }

    /** RotationComponent 的转速单位是 ×36，这里把 Angle-step 换算成同量级 */
    private double rotationSpeed() {
        return Math.max(1.0, this.angleStep.wo().doubleValue() / 9.0);
    }

    private MovementFix movementFix() {
        switch (this.moveFix.wo().getName()) {
            case "STRICT":
                return MovementFix.TRADITIONAL;
            case "NONE":
                return MovementFix.OFF;
            default:
                return MovementFix.NORMAL;
        }
    }

    @Override
    public void onDisable() {
        super.onDisable();
        this.switchIndex = 0;
    }
}
