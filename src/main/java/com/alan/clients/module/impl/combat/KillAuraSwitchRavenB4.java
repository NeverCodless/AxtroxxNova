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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemSword;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

/**
 * KillAura Switch，移植自 RavenB4 的 Switch 模式：
 * 目标列表按 Distance/Health/HurtTime 排序，每 SwitchDelay 切到下一个目标；
 * 旋转支持 Silent/Lock view/None。与 KillAura - RavenB4（单目标）独立。
 */
@ModuleInfo(aliases = {"KillAura Switch - RavenB4"}, description = "多目标轮换 KillAura（RavenB4 变体）", category = Category.COMBAT)
public final class KillAuraSwitchRavenB4 extends Module {

    private final NumberValue attackRange = new NumberValue("Attack Range", this, 3.2, 1.0, 6.0, 0.1);
    private final NumberValue swingRange = new NumberValue("Swing Range", this, 4.5, 1.0, 8.0, 0.1);
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 30.0, 360.0, 1.0);
    private final NumberValue aps = new NumberValue("APS", this, 12.0, 1.0, 20.0, 0.5);
    private final NumberValue switchDelay = new NumberValue("Switch Delay", this, 150.0, 0.0, 1000.0, 10.0);
    private final NumberValue smoothing = new NumberValue("Smoothing", this, 50.0, 0.0, 100.0, 1.0);
    private final ModeValue sort = new ModeValue("Sort", this)
            .add(new SubMode("Distance")).add(new SubMode("Health")).add(new SubMode("Hurt Time")).setDefault("Distance");
    private final ModeValue rotationMode = new ModeValue("Rotation Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Lock view")).add(new SubMode("None")).setDefault("Silent");
    private final BooleanValue requireMouse = new BooleanValue("Require mouse down", this, false);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);
    private final BooleanValue players = new BooleanValue("Players", this, true);
    private final BooleanValue mobs = new BooleanValue("Mobs", this, true);

    private final List<EntityLivingBase> buffer = new ArrayList<>();
    private EntityLivingBase target;
    private int index;
    private long switchAt;
    private long lastAttack;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null
                || this.requireMouse.wo() && !aEg.gameSettings.cgK.isKeyDown()
                || this.weaponOnly.wo() && !this.holdingWeapon()) {
            this.target = null;
            return;
        }
        List<EntityLivingBase> targets = this.collect();
        if (targets.isEmpty()) {
            this.target = null;
            return;
        }
        if (System.currentTimeMillis() - this.switchAt >= this.switchDelay.wo().longValue()) {
            this.switchAt = System.currentTimeMillis();
            this.index = (this.index + 1) % targets.size();
        }
        this.index %= targets.size();
        this.target = targets.get(this.index);
        this.rotate(this.target);
        if (aEg.thePlayer.getDistanceToEntity(this.target) <= this.attackRange.wo().doubleValue()
                && System.currentTimeMillis() - this.lastAttack >= 1000.0 / this.aps.wo().doubleValue()) {
            this.lastAttack = System.currentTimeMillis();
            aEg.playerController.attackEntity(aEg.thePlayer, this.target);
            aEg.thePlayer.swingItem();
        }
    };

    private List<EntityLivingBase> collect() {
        this.buffer.clear();
        double maxSq = this.swingRange.wo().doubleValue() * this.swingRange.wo().doubleValue();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer || ((EntityLivingBase) (entity)).isDead
                    || ((EntityLivingBase) (entity)).getDistanceSqToEntity(aEg.thePlayer) > maxSq || Client.a.getBotManager().a(((EntityLivingBase) (entity)))) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer) {
                if (!this.players.wo() || FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity)))))) {
                    continue;
                }
            } else if (!this.mobs.wo() || !(((EntityLivingBase) (entity)) instanceof EntityMob)) {
                continue;
            }
            float yaw = (float)Math.toDegrees(Math.atan2(((EntityLivingBase) (entity)).posZ - aEg.thePlayer.posZ, ((EntityLivingBase) (entity)).posX - aEg.thePlayer.posX)) - 90.0F;
            if (Math.abs(MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl)) <= this.fov.wo().floatValue()) {
                this.buffer.add(((EntityLivingBase) (entity)));
            }
        }
        if (this.buffer.size() > 1) {
            this.buffer.sort(Comparator.comparingDouble(living -> {
                double score;
                switch (this.sort.wo().getName()) {
                    case "Health":
                        score = living.getHealth();
                        break;
                    case "Hurt Time":
                        score = living.hurtTime;
                        break;
                    default:
                        score = living.getDistanceSqToEntity(aEg.thePlayer);
                        break;
                }
                return score;
            }));
        }
        return this.buffer;
    }

    private void rotate(EntityLivingBase entity) {
        AxisAlignedBB box = entity.getEntityBoundingBox();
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
        if ("Silent".equals(this.rotationMode.wo().getName())) {
            RotationComponent.setRotations(new Vector2f(yaw, pitch), 180.0, MovementFix.NORMAL);
        } else if ("Lock view".equals(this.rotationMode.wo().getName())) {
            float factor = (float)Math.max(0.05, this.smoothing.wo().doubleValue() / 100.0);
            aEg.thePlayer.pl += MathHelper.wrapAngleTo180_float(yaw - aEg.thePlayer.pl) * factor;
            aEg.thePlayer.rotationPitch += (pitch - aEg.thePlayer.rotationPitch) * factor;
        }
    }

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @Override
    public void onDisable() {
        this.target = null;
        this.index = 0;
    }
}