package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.init.Items;
import org.lwjgl.input.Mouse;

/**
 * FastMine，移植自 RavenB4：
 * 压低 blockHitDelay，并按 BreakSpeed 直接改 curBlockDamageMP；PRE/POST/INCREMENT 三种视觉推进。
 * INCREMENT 没有源 BlockUtils.breakSpeed，改为按固定增量近似。
 */
@ModuleInfo(aliases = {"FastMine - RavenB4"}, description = "快速挖掘（移植自 RavenB4）", category = Category.COMBAT)
public final class FastMineRavenB4 extends Module {

    private final NumberValue breakDelay = new NumberValue("Break Delay", this, 0.0, 0.0, 5.0, 1.0);
    private final NumberValue breakSpeed = new NumberValue("Break Speed", this, 1.5, 1.0, 5.0, 0.1);
    private final ModeValue visual = new ModeValue("Visual Mode", this)
            .add(new SubMode("PRE")).add(new SubMode("POST")).add(new SubMode("INCREMENT")).setDefault("PRE");
    private final BooleanValue disableInCreative = new BooleanValue("Disable in creative", this, true);
    private final BooleanValue ignoreShears = new BooleanValue("Ignore shears", this, true);

    private float lastDamage;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || this.disableInCreative.wo() && aEg.thePlayer.capabilities.isCreativeMode
                || this.ignoreShears.wo() && aEg.thePlayer.getHeldItem() != null
                && aEg.thePlayer.getHeldItem().getItem() == Items.shears) {
            return;
        }
        double delayValue = this.breakDelay.wo().doubleValue();
        if (delayValue < 5.0) {
            if (delayValue == 0.0) {
                aEg.playerController.blockHitDelay = 0;
            } else if (aEg.playerController.blockHitDelay > delayValue) {
                aEg.playerController.blockHitDelay = (int)delayValue;
            }
        }
        double speed = this.breakSpeed.wo().doubleValue();
        if (speed <= 1.0) {
            return;
        }
        if (!Mouse.isButtonDown(0) || aEg.thePlayer.capabilities.isCreativeMode) {
            if ("INCREMENT".equals(this.visual.wo().getName())) {
                this.lastDamage = 0.0F;
            }
            return;
        }
        float damage = aEg.playerController.curBlockDamageMP;
        switch (this.visual.wo().getName()) {
            case "POST": {
                double threshold = 1.0 / speed;
                if (damage < 1.0F && damage >= threshold) {
                    aEg.playerController.curBlockDamageMP = 1.0F;
                }
            
                break;
            }
            case "INCREMENT": {
                if (damage < 1.0F && damage > this.lastDamage) {
                    float next = (float)Math.min(1.0, damage + (speed - 1.0) * 0.15);
                    if (next > damage) {
                        aEg.playerController.curBlockDamageMP = next;
                    }
                }
                this.lastDamage = damage;
            
                break;
            }
            default: {
                double target = 1.0 - 1.0 / speed;
                if (damage > 0.0F && damage < target) {
                    aEg.playerController.curBlockDamageMP = (float)target;
                }
            
                break;
            }
        }
    };

    @Override
    public void onEnable() {
        this.lastDamage = 0.0F;
    }
}