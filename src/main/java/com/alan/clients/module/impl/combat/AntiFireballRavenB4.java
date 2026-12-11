package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.entity.projectile.EntityLargeFireball;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * AntiFireball，移植自 RavenB4：
 * 记录远处新生成的大型火球，范围内/FOV 内每 2 tick 标记目标，下一 tick 攻击；
 * 可在飞行/Scaffold 时禁用，按手持方块/投射物决定是否旋转，支持静默挥手。
 */
@ModuleInfo(aliases = {"AntiFireball - RavenB4"}, description = "大型火球拦截（移植自 RavenB4）", category = Category.COMBAT)
public final class AntiFireballRavenB4 extends Module {

    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 360.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 6.0, 1.0, 15.0, 0.5);
    private final BooleanValue disableWhileFlying = new BooleanValue("Disable while flying", this, true);
    private final BooleanValue disableWhileScaffold = new BooleanValue("Disable while scaffold", this, true);
    private final BooleanValue rotateWithBlocks = new BooleanValue("Rotate with blocks", this, true);
    private final BooleanValue rotateWithProjectiles = new BooleanValue("Rotate with projectiles", this, true);
    private final BooleanValue silentSwing = new BooleanValue("Silent swing", this, false);

    private final Set<EntityFireball> fireballs = new HashSet<>();
    private EntityFireball target;
    private boolean pending;
    private int cleanupTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.pending = false;
            this.target = null;
            return;
        }
        if (++this.cleanupTicks >= 1200) {
            this.cleanupTicks = 0;
            this.fireballs.removeIf(entity -> aEg.theWorld.getEntityByID(entity.getEntityId()) == null);
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityLargeFireball && entity.getDistanceSqToEntity(aEg.thePlayer) > 20.0) {
                this.fireballs.add(((EntityLargeFireball) (entity)));
            }
        }
        if (this.pending) {
            this.pending = false;
            EntityFireball attack = this.target;
            this.target = null;
            if (attack != null && aEg.theWorld.getEntityByID(attack.getEntityId()) != null && !aEg.thePlayer.isBlocking()) {
                aEg.playerController.attackEntity(aEg.thePlayer, attack);
                if (!this.silentSwing.wo()) {
                    aEg.thePlayer.swingItem();
                }
            }
            return;
        }
        Scaffold scaffold = this.e(Scaffold.class);
        if (this.disableWhileFlying.wo() && aEg.thePlayer.capabilities.isFlying
                || this.disableWhileScaffold.wo() && scaffold != null && scaffold.isEnabled()) {
            this.target = null;
            return;
        }
        this.target = this.findTarget();
        if (this.target != null && aEg.thePlayer.ticksExisted % 2 == 0) {
            this.pending = true;
            this.rotate();
        }
    };

    private EntityFireball findTarget() {
        double rangeSq = this.range.wo().doubleValue() * this.range.wo().doubleValue();
        for (EntityFireball fireball : this.fireballs) {
            if (aEg.theWorld.getEntityByID(fireball.getEntityId()) == null
                    || fireball.getDistanceSqToEntity(aEg.thePlayer) > rangeSq) {
                continue;
            }
            float yaw = (float)Math.toDegrees(Math.atan2(fireball.posZ - aEg.thePlayer.posZ, fireball.posX - aEg.thePlayer.posX)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.fov.wo().floatValue()) {
                return fireball;
            }
        }
        return null;
    }

    private void rotate() {
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held != null) {
            if (!this.rotateWithBlocks.wo() && held.getItem() instanceof ItemBlock) {
                return;
            }
            if (!this.rotateWithProjectiles.wo() && (held.getItem() == Items.snowball || held.getItem() == Items.egg
                    || held.getItem() == Items.ender_pearl || held.getItem() == Items.fire_charge || held.getItem() instanceof ItemBow)) {
                return;
            }
        }
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        Vector2f rotations = RotationUtil.c(eyes, new Vector3d(this.target.posX, this.target.posY, this.target.posZ));
        RotationComponent.setRotations(rotations, 360.0F, MovementFix.NORMAL);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.fireballs.clear();

    @Override
    public void onDisable() {
        this.fireballs.clear();
        this.target = null;
        this.pending = false;
    }
}