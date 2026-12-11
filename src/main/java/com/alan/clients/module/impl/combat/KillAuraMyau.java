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
 * 移植自 Myau 的 KillAura。
 * 保留 Mode(Single/Switch)、Sort、双距离、Min/Max APS、Switch Delay、
 * Rotations/Move Fix/Smoothing/Angle Step 以及 AutoBlock 的基础三种模式。
 * Hypixel Test / Hypixel Custom 依赖 Myau 的 blink + 换槽状态机，未移植。
 */
@ModuleInfo(aliases = {"KillAura - Myau"}, description = "Myau 风格 KillAura（Rotations + Smoothing）", category = Category.COMBAT)
public final class KillAuraMyau extends KillAuraBase {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Single")).add(new SubMode("Switch")).setDefault("Single");
    private final ModeValue sort = new ModeValue("Sort", this)
            .add(new SubMode("Distance")).add(new SubMode("Health"))
            .add(new SubMode("Hurt Time")).add(new SubMode("FOV")).setDefault("Distance");
    private final ModeValue autoBlock = new ModeValue("AutoBlock", this)
            .add(new SubMode("None")).add(new SubMode("Vanilla")).add(new SubMode("Legit")).add(new SubMode("Fake"))
            .setDefault("None");
    private final ModeValue rotations = new ModeValue("Rotations", this)
            .add(new SubMode("None")).add(new SubMode("Legit"))
            .add(new SubMode("Silent")).add(new SubMode("Lock View")).setDefault("Silent");
    private final ModeValue moveFix = new ModeValue("Move Fix", this)
            .add(new SubMode("None")).add(new SubMode("Silent")).add(new SubMode("Strict")).setDefault("Silent");

    private final NumberValue swingRange = new NumberValue("Swing Range", this, 3.5, 3.0, 6.0, 0.05);
    private final NumberValue attackRange = new NumberValue("Attack Range", this, 3.0, 3.0, 6.0, 0.05);
    private final NumberValue fov = new NumberValue("Fov", this, 360.0, 30.0, 360.0, 1.0);
    private final NumberValue minAps = new NumberValue("Min Aps", this, 14.0, 1.0, 20.0, 1.0);
    private final NumberValue maxAps = new NumberValue("Max Aps", this, 14.0, 1.0, 20.0, 1.0);
    private final NumberValue switchDelay = new NumberValue("Switch Delay", this, 150.0, 0.0, 1000.0, 1.0);
    private final NumberValue smoothing = new NumberValue("Smoothing", this, 0.0, 0.0, 100.0, 1.0);
    private final NumberValue angleStep = new NumberValue("Angle Step", this, 90.0, 30.0, 180.0, 1.0);

    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, false);
    private final BooleanValue animals = new BooleanValue("Animals", this, false);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, true);
    private final BooleanValue requirePress = new BooleanValue("Require Press", this, false);
    private final BooleanValue inventoryCheck = new BooleanValue("Inventory Check", this, true);

    private int switchIndex;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.worldReady()) {
            return;
        }
        if (this.inventoryCheck.wo() && aEg.currentScreen != null) {
            return;
        }
        if (this.requirePress.wo() && !Mouse.isButtonDown(0)) {
            return;
        }

        this.refreshTargets(this.swingRange.wo().doubleValue(), this.players.wo(), false,
                this.animals.wo(), this.mobs.wo(), this.teams.wo(),
                this.fov.wo().doubleValue(), this.throughWalls.wo());
        if (this.candidates.isEmpty()) {
            this.target = null;
            return;
        }
        this.sortTargets(this.candidates, this.sort.wo().getName());

        boolean switchMode = "Switch".equals(this.mode.wo().getName());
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

        if (!"None".equals(this.rotations.wo().getName())) {
            this.rotateTo(this.target, this.rotationSpeed(), this.movementFix());
        }

        if (PlayerUtil.v(this.target) > this.attackRange.wo().doubleValue()) {
            if (PlayerUtil.v(this.target) <= this.swingRange.wo().doubleValue()) {
                this.swingThrottled();
            }
            return;
        }
        if (!this.reachableNow(this.target, this.attackRange.wo().doubleValue(), this.throughWalls.wo())) {
            return;
        }
        if (!this.canAttackNow(this.minAps.wo().doubleValue(), this.maxAps.wo().doubleValue())) {
            return;
        }

        String block = this.autoBlock.wo().getName();
        boolean sword = this.holdingSword();
        if (sword && !"None".equals(block)) {
            this.stopBlock();
        }
        this.doAttack(this.target, true, false);
        if (sword && ("Vanilla".equals(block) || "Legit".equals(block) || "Fake".equals(block))) {
            this.startBlock();
        }
    };

    /** RotationComponent 的转速单位是 ×36；Smoothing 越大越慢 */
    private double rotationSpeed() {
        double base = Math.max(1.0, this.angleStep.wo().doubleValue() / 9.0);
        double factor = 1.0 - this.smoothing.wo().doubleValue() / 200.0;
        return Math.max(1.0, base * factor);
    }

    private MovementFix movementFix() {
        switch (this.moveFix.wo().getName()) {
            case "Strict":
                return MovementFix.TRADITIONAL;
            case "None":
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
