package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;

/**
 * AutoRod，移植自 MoonLight：
 * 范围内有敌人时自动切鱼竿、转向目标、甩竿击退，钩子射出后切回原槽。
 * MoonLight 的贝塞尔平滑旋转与 SpoofSlot 在本项目没有对应组件：
 * 旋转改走 RotationComponent（与 RodAimbot 一致，先转下一 tick 再甩），
 * 切槽用真实 currentItem + C09 同步，不用会被重置的静默切槽。
 */
@ModuleInfo(aliases = {"AutoRod - MoonLight"}, description = "自动甩竿击退（移植自 MoonLight）", category = Category.COMBAT)
public final class AutoRodMoonLight extends Module {

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Silent")).add(new SubMode("Always"))
            .setDefault("Silent");
    private final NumberValue fov = new NumberValue("FOV", this, 180.0, 1.0, 180.0, 1.0);
    private final NumberValue range = new NumberValue("Range", this, 8.0, 1.0, 20.0, 0.5);
    private final NumberValue delay = new NumberValue("Delay", this, 100.0, 0.0, 2000.0, 25.0);
    private final NumberValue predict = new NumberValue("Predict", this, 2.0, 0.0, 5.0, 0.1);
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, false);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);

    private Scaffold scaffold;
    private int switchBack = -1;
    private boolean projectileInUse;
    private boolean rotatedLastTick;
    private long lastThrow;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        // 本 tick 能甩竿的前提是上一 tick 已经发过旋转，服务端才会按新朝向处理
        boolean canThrow = this.rotatedLastTick;
        this.rotatedLastTick = false;

        // 钩子在空中/落点：切回原槽并结束使用状态，等钩子消失再考虑下一竿
        if (aEg.thePlayer.fishEntity != null) {
            if (this.projectileInUse) {
                this.restoreSlot();
            }
            return;
        }
        // 甩竿 250ms 后仍没有钩子，视为投掷失败（服务端拒绝/包丢失），还原槽位防卡竿
        if (this.projectileInUse && System.currentTimeMillis() - this.lastThrow > 250L) {
            this.restoreSlot();
        }
        if (aEg.thePlayer.isUsingItem()) {
            return;
        }
        EntityPlayer target = this.findTarget();
        if (target == null) {
            // 目标消失时把预切的鱼竿还回去，不把玩家卡在鱼竿上
            if (this.switchBack != -1 && !this.projectileInUse) {
                this.restoreSlot();
            }
            return;
        }
        if (this.scaffold == null) {
            this.scaffold = Client.a.g().c(Scaffold.class);
        }
        if (this.scaffold != null && this.scaffold.isEnabled()) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || held.getItem() != Items.fishing_rod) {
            int slot = this.findRodSlot();
            if (slot == -1) {
                return;
            }
            if (this.switchBack == -1) {
                this.switchBack = aEg.thePlayer.inventory.currentItem;
            }
            aEg.thePlayer.inventory.currentItem = slot;
            aEg.playerController.syncCurrentPlayItem();
            held = aEg.thePlayer.getHeldItem();
            if (held == null || held.getItem() != Items.fishing_rod) {
                // 切槽后未拿到鱼竿：必须立即切回，否则玩家手持被留在鱼竿槽（正常路径即可发生）
                this.restoreSlot();
                return;
            }
        }
        boolean armed = System.currentTimeMillis() - this.lastThrow >= this.delay.wo().longValue();
        // Always 模式只要目标在范围内就持续瞄准；Silent 只在冷却结束、准备出手时转
        if ("Always".equals(this.mode.wo().getName()) || armed) {
            this.aimAt(target);
            this.rotatedLastTick = true;
        }
        if (canThrow && armed) {
            aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
            this.projectileInUse = true;
            this.lastThrow = System.currentTimeMillis();
        }
    };

    private void aimAt(EntityPlayer target) {
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        double ticks = this.predict.wo().doubleValue();
        Vector3d aim = new Vector3d(
                target.posX + (target.posX - target.lastTickPosX) * ticks,
                target.posY + target.height / 2.0 + (target.posY - target.lastTickPosY) * ticks,
                target.posZ + (target.posZ - target.lastTickPosZ) * ticks);
        Vector2f rotations = RotationUtil.c(eyes, aim);
        RotationComponent.setRotations(rotations, 360.0F, MovementFix.NORMAL);
    }

    private EntityPlayer findTarget() {
        double max = this.range.wo().doubleValue();
        double bestSq = max * max;
        double halfFov = this.fov.wo().doubleValue() / 2.0;
        EntityPlayer best = null;
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || player.deathTime != 0
                    || (!this.throughWalls.wo() && !aEg.thePlayer.canEntityBeSeen(player))
                    || Client.a.getBotManager().a(player)
                    || (this.teams.wo() && TeamsExhibition.isSameTeam(player))) {
                continue;
            }
            double dx = player.posX - aEg.thePlayer.posX;
            double dz = player.posZ - aEg.thePlayer.posZ;
            double distSq = dx * dx + dz * dz;
            if (distSq > bestSq) {
                continue;
            }
            if (halfFov < 90.0) {
                float yawTo = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
                float diff = MathHelper.wrapAngleTo180_float(yawTo - aEg.thePlayer.pl);
                if (Math.abs(diff) > halfFov) {
                    continue;
                }
            }
            best = player;
            bestSq = distSq;
        }
        return best;
    }

    private int findRodSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == Items.fishing_rod) {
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
            // 手持就是鱼竿（没切过槽）时也必须结束使用状态，
            // 否则鱼竿一直处于 using，拖慢移动/无法正常攻击
            aEg.thePlayer.stopUsingItem();
        }
        this.switchBack = -1;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 切服/换维度时把切槽与甩竿状态清干净，避免把旧世界的槽位还原带到新世界
        if (this.switchBack != -1 && aEg.thePlayer != null) {
            this.restoreSlot();
        }
        this.switchBack = -1;
        this.projectileInUse = false;
        this.rotatedLastTick = false;
        this.lastThrow = 0L;
    };

    @Override
    public void onEnable() {
        this.rotatedLastTick = false;
        this.lastThrow = 0L;
    }

    @Override
    public void onDisable() {
        if (this.switchBack != -1 && aEg.thePlayer != null) {
            this.restoreSlot();
        }
        this.switchBack = -1;
        this.projectileInUse = false;
        this.rotatedLastTick = false;
    }
}