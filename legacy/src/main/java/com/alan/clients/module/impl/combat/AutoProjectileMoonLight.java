package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.movement.FreezeMoonLight;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * AutoProjectile，移植自 MoonLight：
 * 范围内有可见敌人时自动切雪球/鸡蛋投掷，投完按 Switch Back Delay 切回原槽。
 * Silent 只在出手前转视角，Always 持续瞄准。
 * 源的 SpoofSlot 静默切槽本项目没有对应组件，用真实 currentItem + syncCurrentPlayItem（与 AutoRod - MoonLight 一致）。
 */
@ModuleInfo(aliases = {"AutoProjectile - MoonLight"}, description = "自动投掷雪球/鸡蛋（移植自 MoonLight）", category = Category.COMBAT)
public final class AutoProjectileMoonLight extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Always")).setDefault("Silent");
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 180.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 8.0, 1.0, 20.0, 0.5);
    private final NumberValue delay = new NumberValue("Delay", this, 100.0, 0.0, 2000.0, 25.0);
    private final NumberValue switchBackDelay = new NumberValue("Switch Back Delay", this, 500.0, 50.0, 2000.0, 25.0);
    private final NumberValue predict = new NumberValue("Predict", this, 2.0, 0.1, 5.0, 0.1);

    private int switchBack = -1;
    private boolean projectileInUse;
    private long lastThrow;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.projectileInUse
                && System.currentTimeMillis() - this.lastThrow >= this.switchBackDelay.wo().longValue()) {
            this.restoreSlot();
        }
        // 源在拉弓/吃东西等使用物品状态下直接不工作
        if (aEg.thePlayer.isUsingItem()) {
            return;
        }
        Scaffold scaffold = this.e(Scaffold.class);
        KillAura aura = this.e(KillAura.class);
        FreezeMoonLight freeze = this.e(FreezeMoonLight.class);
        if (scaffold != null && scaffold.isEnabled()
                || aura != null && aura.jE != null
                || freeze != null && freeze.isEnabled()) {
            return;
        }
        EntityPlayer target = this.findTarget();
        if (target == null) {
            if (this.switchBack != -1 && !this.projectileInUse) {
                this.restoreSlot();
            }
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !this.isProjectile(held)) {
            int slot = this.findProjectileSlot();
            if (slot == -1) {
                return;
            }
            if (this.switchBack == -1) {
                this.switchBack = aEg.thePlayer.inventory.currentItem;
            }
            aEg.thePlayer.inventory.currentItem = slot;
            aEg.playerController.syncCurrentPlayItem();
            held = aEg.thePlayer.getHeldItem();
            if (held == null || !this.isProjectile(held)) {
                return;
            }
        }
        boolean armed = System.currentTimeMillis() - this.lastThrow >= this.delay.wo().longValue();
        if ("Always".equals(this.mode.wo().getName()) || armed) {
            this.aimAt(target);
        }
        if (armed) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            this.projectileInUse = true;
            this.lastThrow = System.currentTimeMillis();
        }
    };

    private boolean isProjectile(ItemStack stack) {
        return stack.getItem() == Items.snowball || stack.getItem() == Items.egg;
    }

    private void aimAt(EntityPlayer target) {
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        double ticks = this.predict.wo().doubleValue();
        Vector3d aim = new Vector3d(
                target.posX + (target.posX - target.lastTickPosX) * ticks,
                target.posY + target.height / 2.0 + (target.posY - target.lastTickPosY) * ticks,
                target.posZ + (target.posZ - target.lastTickPosZ) * ticks);
        RotationComponent.setRotations(RotationUtil.c(eyes, aim), 360.0F, MovementFix.NORMAL);
    }

    private EntityPlayer findTarget() {
        double max = this.range.wo().doubleValue();
        double bestSq = max * max;
        double halfFov = this.fov.wo().doubleValue() / 2.0;
        EntityPlayer best = null;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || player.deathTime != 0
                    || !aEg.thePlayer.canEntityBeSeen(player)
                    || Client.a.getBotManager().a(player)
                    || TeamsExhibition.isSameTeam(player)) {
                continue;
            }
            double dx = player.posX - aEg.thePlayer.posX;
            double dz = player.posZ - aEg.thePlayer.posZ;
            double distSq = dx * dx + dz * dz;
            if (distSq > bestSq) {
                continue;
            }
            if (halfFov < 90.0) {
                float yawTo = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
                if (Math.abs(MathHelper.wrapAngleTo180_float(yawTo - aEg.thePlayer.pl)) > halfFov) {
                    continue;
                }
            }
            best = player;
            bestSq = distSq;
        }
        return best;
    }

    private int findProjectileSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && this.isProjectile(stack)) {
                return i;
            }
        }
        return -1;
    }

    private void restoreSlot() {
        this.projectileInUse = false;
        if (aEg.thePlayer != null) {
            if (this.switchBack != -1 && aEg.thePlayer.inventory.currentItem != this.switchBack) {
                aEg.thePlayer.inventory.currentItem = this.switchBack;
                aEg.playerController.syncCurrentPlayItem();
            }
            aEg.thePlayer.stopUsingItem();
        }
        this.switchBack = -1;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        if (this.switchBack != -1 && aEg.thePlayer != null) {
            this.restoreSlot();
        }
        this.switchBack = -1;
        this.projectileInUse = false;
        this.lastThrow = 0L;
    };

    @Override
    public void onEnable() {
        this.lastThrow = 0L;
    }

    @Override
    public void onDisable() {
        if (this.switchBack != -1 && aEg.thePlayer != null) {
            this.restoreSlot();
        }
        this.switchBack = -1;
        this.projectileInUse = false;
    }
}