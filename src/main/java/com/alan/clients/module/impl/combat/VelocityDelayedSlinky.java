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
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.util.MathHelper;

/**
 * Velocity Delayed，移植从 Slinky velocity mode 3：
 * 受击后恢复上一 tick 的 motion；KeepVertical 可选 Never/In Air/Always。
 * 与 Velocity Combat - Slinky、Velocity Reduce - Slinky 独立。
 */
@ModuleInfo(aliases = {"Velocity Delayed - Slinky"}, description = "恢复受击前 motion（Slinky Delayed 变体）", category = Category.COMBAT)
public final class VelocityDelayedSlinky extends Module {

    private final NumberValue chance = new NumberValue("Chance", this, 100.0, 0.0, 100.0, 1.0);
    private final ModeValue keepVertical = new ModeValue("Keep Vertical", this)
            .add(new SubMode("Never")).add(new SubMode("In Air")).add(new SubMode("Always")).setDefault("In Air");
    private final BooleanValue requireMoving = new BooleanValue("Require moving", this, false);
    private final BooleanValue requireWeapon = new BooleanValue("Require weapon", this, true);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse", this, false);
    private final BooleanValue requireTarget = new BooleanValue("Require target", this, false);

    private volatile boolean knockback;
    private volatile boolean teleported;
    private double previousX;
    private double previousY;
    private double previousZ;
    private boolean hasPrevious;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (event.getPacket() instanceof S12PacketEntityVelocity
                && ((S12PacketEntityVelocity) (event.getPacket())).getEntityID() == aEg.thePlayer.getEntityId()
                || event.getPacket() instanceof S27PacketExplosion) {
            this.knockback = true;
        } else if (event.getPacket() instanceof S08PacketPlayerPosLook) {
            this.teleported = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.teleported) {
            this.teleported = false;
            this.hasPrevious = false;
        }
        if (this.knockback && this.hasPrevious && this.conditions()
                && ThreadLocalRandom.current().nextDouble(100.0) < this.chance.wo().doubleValue()) {
            aEg.thePlayer.motionX = this.previousX;
            aEg.thePlayer.motionZ = this.previousZ;
            String vertical = this.keepVertical.wo().getName();
            if ("Always".equals(vertical) || "In Air".equals(vertical) && !aEg.thePlayer.onGround) {
                aEg.thePlayer.motionY = this.previousY;
            }
            this.hasPrevious = false;
        }
        this.knockback = false;
        this.previousX = aEg.thePlayer.motionX;
        this.previousY = aEg.thePlayer.motionY;
        this.previousZ = aEg.thePlayer.motionZ;
        this.hasPrevious = true;
    };

    private boolean conditions() {
        if (this.requireMoving.wo() && aEg.thePlayer.moveForward <= 0.0F
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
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
        this.teleported = false;
        this.hasPrevious = false;
    };

    @Override
    public void onDisable() {
        this.knockback = false;
        this.hasPrevious = false;
    }
}