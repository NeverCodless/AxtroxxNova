package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura，移植自 RavenB4：
 * APS/攻击距离/挥动距离/FOV/排序/玩家与怪物开关；Rotation Silent/Lock view/None。
 * 源的多模式 AutoBlock、切剑延迟、HitSelect、TargetHUD 等未复刻，保留核心战斗循环。
 */
@ModuleInfo(aliases = {"KillAura - RavenB4"}, description = "RavenB4 战斗循环（移植自 RavenB4）", category = Category.COMBAT)
public final class KillAuraRavenB4 extends Module {

    private final NumberValue aps = new NumberValue("APS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue attackRange = new NumberValue("Attack Range", this, 3.5, 1.0, 6.0, 0.1);
    private final NumberValue swingRange = new NumberValue("Swing Range", this, 4.0, 1.0, 8.0, 0.1);
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 360.0, 1.0);
    private final NumberValue smoothing = new NumberValue("Rotation Smoothing", this, 1.0, 0.1, 5.0, 0.1);
    private final ModeValue rotationMode = new ModeValue("Rotation Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Lock view")).add(new SubMode("None")).setDefault("Silent");
    private final ModeValue sort = new ModeValue("Sort Mode", this)
            .add(new SubMode("Distance")).add(new SubMode("Health")).add(new SubMode("Hurt Time")).add(new SubMode("Yaw"))
            .setDefault("Distance");
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, true);
    private final BooleanValue invisibles = new BooleanValue("Invisibles", this, false);
    private final BooleanValue requireMouse = new BooleanValue("Require mouse down", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);
    private final BooleanValue hitThroughBlocks = new BooleanValue("Hit through blocks", this, false);
    private final BooleanValue ignoreTeammates = new BooleanValue("Ignore teammates", this, true);

    private EntityLivingBase target;
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.weaponOnly.wo() && !this.holdingWeapon()) {
            this.target = null;
            return;
        }
        this.target = this.selectTarget();
        if (this.target == null) {
            return;
        }
        this.rotate();
        double distance = aEg.thePlayer.getDistanceToEntity(this.target);
        if (distance <= this.attackRange.wo().doubleValue()
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / this.aps.wo().doubleValue()) {
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
        }
    };

    private EntityLivingBase selectTarget() {
        double maxSq = this.swingRange.wo().doubleValue() * this.swingRange.wo().doubleValue();
        double bestScore = Double.MAX_VALUE;
        EntityLivingBase best = null;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > maxSq
                    || !this.invisibles.wo() && ((EntityLivingBase) (entity)).isInvisible()
                    || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName())
                        || this.ignoreTeammates.wo() && TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (!this.mobs.wo() || !(((EntityLivingBase) (entity)) instanceof EntityMob)) {
                continue;
            }
            if (!this.hitThroughBlocks.wo() && !aEg.thePlayer.canEntityBeSeen(((EntityLivingBase) (entity)))) {
                continue;
            }
            float yaw = this.yawTo(((EntityLivingBase) (entity)));
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) > this.fov.wo().floatValue()) {
                continue;
            }
                        double axtroxx$switch0;
            switch ((this.sort.wo().getName())) {
                case "Health":
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).getHealth();
                    break;
                case "Hurt Time":
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).hurtTime;
                    break;
                case "Yaw":
                    axtroxx$switch0 = Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl));
                    break;
                default:
                    axtroxx$switch0 = ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer);
                    break;
            }
double score = axtroxx$switch0;
            if (score < bestScore) {
                bestScore = score;
                best = ((EntityLivingBase) (entity));
            }
        }
        return best;
    }

    private void rotate() {
        AxisAlignedBB box = this.target.getEntityBoundingBox();
        double x = MathHelper.clamp_double(aEg.thePlayer.posX, box.minX, box.maxX);
        double y = MathHelper.clamp_double(aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), box.minY, box.maxY);
        double z = MathHelper.clamp_double(aEg.thePlayer.posZ, box.minZ, box.maxZ);
        if (x == aEg.thePlayer.posX && z == aEg.thePlayer.posZ) {
            x = (box.minX + box.maxX) * 0.5;
            z = (box.minZ + box.maxZ) * 0.5;
        }
        double dx = x - aEg.thePlayer.posX;
        double dy = y - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = z - aEg.thePlayer.posZ;
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        String mode = this.rotationMode.wo().getName();
        if ("Silent".equals(mode)) {
            RotationComponent.setRotations(new Vector2f(yaw, pitch), 180.0 * this.smoothing.wo().doubleValue(), MovementFix.NORMAL);
        } else if ("Lock view".equals(mode)) {
            float factor = (float)Math.min(1.0, this.smoothing.wo().doubleValue());
            aEg.thePlayer.pl += MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl) * factor;
            aEg.thePlayer.rotationPitch += (pitch - aEg.thePlayer.rotationPitch) * factor;
        }
    }

    private float yawTo(EntityLivingBase entity) {
        return (float)Math.toDegrees(Math.atan2(entity.posZ - aEg.thePlayer.posZ, entity.posX - aEg.thePlayer.posX)) - 90.0F;
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @Override
    public void onDisable() {
        this.target = null;
    }
}