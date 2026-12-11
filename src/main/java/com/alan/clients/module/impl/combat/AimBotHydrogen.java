package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityMob;

/** AimBot - Hydrogen：按距离/血量选择目标，Render3D 直接写视角，可加正弦偏移。 */
@ModuleInfo(aliases = {"AimBot - Hydrogen"}, description = "自动瞄准（移植自 Hydrogen）", category = Category.COMBAT)
public final class AimBotHydrogen extends Module {
    private final ModeValue select = new ModeValue("Select", this)
            .add(new SubMode("Distance")).add(new SubMode("Health")).setDefault("Health");
    private final BooleanValue selectSmaller = new BooleanValue("Select Smaller", this, true);
    private final BooleanValue onClickOnly = new BooleanValue("On Click Only", this, false);
    private final NumberValue maxDistance = new NumberValue("Max Distance", this, 4.2, 1.0, 8.0, 0.1);
    private final BooleanValue visibleOnly = new BooleanValue("Visible Only", this, true);
    private final BooleanValue aliveOnly = new BooleanValue("Alive Only", this, true);
    private final BooleanValue offset = new BooleanValue("Offset", this, true);
    private final BooleanValue targetOnly = new BooleanValue("Target Only", this, false);
    private final BooleanValue targetPlayers = new BooleanValue("Target Players", this, true);
    private final BooleanValue targetMobs = new BooleanValue("Target Mobs", this, false);
    private EntityLivingBase target;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        this.target = null;
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        double best = this.selectSmaller.wo() ? Double.MAX_VALUE : -Double.MAX_VALUE;
        boolean byHealth = "Health".equals(this.select.wo().getName());
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase)) {
                continue;
            }
            boolean player = ((EntityLivingBase) (entity)) instanceof EntityOtherPlayerMP;
            boolean mob = ((EntityLivingBase) (entity)) instanceof EntityMob;
            if ((!player || !this.targetPlayers.wo()) && (!mob || !this.targetMobs.wo())) {
                continue;
            }
            if (player && FriendManager.isFriend(((EntityLivingBase) (entity)).getName())) {
                continue;
            }
            if (aEg.thePlayer.getDistanceToEntity(((EntityLivingBase) (entity))) > this.maxDistance.wo().doubleValue()
                    || this.visibleOnly.wo() && ((EntityLivingBase) (entity)).isInvisible()
                    || this.aliveOnly.wo() && (((EntityLivingBase) (entity)).isDead || !((EntityLivingBase) (entity)).isEntityAlive())) {
                continue;
            }
            double value = byHealth ? ((EntityLivingBase) (entity)).getHealth() : aEg.thePlayer.getPositionEyes(1.0F).distanceTo(((EntityLivingBase) (entity)).getPositionEyes(1.0F));
            boolean better = this.selectSmaller.wo() ? value < best : value > best;
            if (better || this.targetOnly.wo() && ((EntityLivingBase) (entity)) == TargetSelectHydrogen.selected) {
                best = value;
                this.target = ((EntityLivingBase) (entity));
                if (this.targetOnly.wo() && ((EntityLivingBase) (entity)) == TargetSelectHydrogen.selected) {
                    return;
                }
            }
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (this.target == null || aEg.thePlayer == null || this.targetOnly.wo() && this.target != TargetSelectHydrogen.selected
                || this.onClickOnly.wo() && !aEg.gameSettings.cgK.isKeyDown()) {
            return;
        }
        double dx = this.target.posX - aEg.thePlayer.posX;
        double dy = this.target.posY + this.target.getEyeHeight() - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        double dz = this.target.posZ - aEg.thePlayer.posZ;
        double horizontal = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
        float pitch = (float)-Math.toDegrees(Math.atan2(dy, horizontal));
        if (this.offset.wo()) {
            double phase = System.currentTimeMillis() / 200.0;
            yaw += (float)Math.sin(phase) * 2.0F;
            pitch += (float)Math.cos(phase) * 2.0F;
        }
        aEg.thePlayer.pl = yaw;
        aEg.thePlayer.rotationPitch = pitch;
    };
}