package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.potion.Potion;
import net.minecraft.util.MathHelper;

/**
 * Velocity Jump，移植自 Slinky velocity mode 1：
 * 收到击退包后下一 tick 地面疾跑时跳一下（jump reset），并还原我们按下的跳跃键。
 * 与 Velocity Combat - Slinky（四模式）独立。
 */
@ModuleInfo(aliases = {"Velocity Jump - Slinky"}, description = "受击跳跃消击退（Slinky Jump 变体）", category = Category.COMBAT)
public final class VelocityJumpSlinky extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue requireMoving = new BooleanValue("Require moving", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse", this, false);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, false);
    private final BooleanValue requireSprint = new BooleanValue("Require sprint", this, true);

    private volatile boolean knockback;
    private boolean jumpPressed;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getPacket() instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId()
                || event.getPacket() instanceof S27PacketExplosion) {
            this.knockback = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.jumpPressed) {
            aEg.thePlayer.movementInput.jump = false;
            this.jumpPressed = false;
            this.knockback = false;
            return;
        }
        if (!this.knockback) {
            return;
        }
        this.knockback = false;
        if (!this.conditions()
                || ThreadLocalRandom.current().nextDouble(100.0) >= this.chance.wo().doubleValue()
                || !aEg.thePlayer.onGround || !aEg.thePlayer.isSprinting()
                || aEg.thePlayer.motionY > 0.0 || aEg.thePlayer.isPotionActive(Potion.jump)) {
            return;
        }
        aEg.thePlayer.movementInput.jump = true;
        this.jumpPressed = true;
    };

    private boolean conditions() {
        if (this.requireMoving.wo() && aEg.thePlayer.moveForward <= 0.0F
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.requireSprint.wo() && !aEg.thePlayer.isSprinting()) {
            return false;
        }
        if (this.requireWeapon.wo()) {
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe)) {
                return false;
            }
        }
        if (this.requireTarget.wo()) {
            for (EntityPlayer player : aEg.theWorld.playerEntities) {
                if (player == aEg.thePlayer || player.getDistanceSqToEntity(aEg.thePlayer) > 36.0) {
                    continue;
                }
                float yaw = (float)Math.toDegrees(Math.atan2(player.posZ - aEg.thePlayer.posZ, player.posX - aEg.thePlayer.posX)) - 90.0F;
                if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= 90.0F) {
                    return true;
                }
            }
            return false;
        }
        return true;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.knockback = false;
        this.jumpPressed = false;
    };

    @Override
    public void onDisable() {
        if (this.jumpPressed && aEg.thePlayer != null) {
            aEg.thePlayer.movementInput.jump = false;
        }
        this.jumpPressed = false;
        this.knockback = false;
    }
}