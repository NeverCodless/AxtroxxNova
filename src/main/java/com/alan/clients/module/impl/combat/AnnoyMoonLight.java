package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.RayCastUtil;
import com.alan.clients.util.rotation.RotationUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.util.vector.Vector3d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;

/**
 * Annoy，移植自 MoonLight：
 * KillAura 锁定的玩家离你超过 3 格时，每隔 Delay 朝他脚下射线放置一个方块恶心人。
 * 放置用真实切槽 + onPlayerRightClick + 切回，源的 cancel 标志（抑制 KillAura 攻击）
 * 本项目 KillAura 没有对应接口，未复刻。
 */
@ModuleInfo(aliases = {"Annoy - MoonLight"}, description = "朝目标脚下放方块（移植自 MoonLight）", category = Category.COMBAT)
public final class AnnoyMoonLight extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 1000.0, 500.0, 5000.0, 250.0);
    private final BooleanValue moveFix = new BooleanValue("Move Fix", this, true);
    private final ModeValue moveFixMode = new ModeValue("Movement", this)
            .add(new SubMode("Silent")).add(new SubMode("Strict")).setDefault("Silent");

    private long lastPlace;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        KillAura aura = this.e(KillAura.class);
        if (aura == null || !aura.isEnabled() || !(aura.jE instanceof EntityPlayer)) {
            return;
        }
        if (this.distanceToBox(((EntityPlayer) (aura.jE))) <= 3.0) {
            return;
        }
        int blockSlot = this.findBlockSlot();
        if (blockSlot == -1) {
            return;
        }
        if (System.currentTimeMillis() - this.lastPlace < this.delay.wo().longValue()) {
            return;
        }
        Vector3d eyes = new Vector3d(aEg.thePlayer.posX,
                aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ);
        // 源瞄的是目标脚下 1.6 格，射线打到的方块面用来垫脚
        Vector2f rotations = RotationUtil.c(eyes, new Vector3d(((EntityPlayer) (aura.jE)).posX, ((EntityPlayer) (aura.jE)).posY - 1.6, ((EntityPlayer) (aura.jE)).posZ));
        MovementFix fix = this.moveFix.wo()
                ? ("Strict".equals(this.moveFixMode.wo().getName()) ? MovementFix.TRADITIONAL : MovementFix.NORMAL)
                : MovementFix.OFF;
        RotationComponent.setRotations(rotations, 360.0F, fix);
        MovingObjectPosition rayTrace = RayCastUtil.c(rotations, aEg.playerController.getBlockReachDistance());
        if (rayTrace == null || rayTrace.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        int prevSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = blockSlot;
        aEg.playerController.syncCurrentPlayItem();
        ItemStack held = aEg.thePlayer.getHeldItem();
        BlockPos pos = rayTrace.getBlockPos();
        if (held != null && aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld,
                held, pos, rayTrace.sideHit, rayTrace.hitVec)) {
            aEg.thePlayer.swingItem();
        }
        aEg.thePlayer.inventory.currentItem = prevSlot;
        aEg.playerController.syncCurrentPlayItem();
        this.lastPlace = System.currentTimeMillis();
    };

    private double distanceToBox(EntityPlayer target) {
        AxisAlignedBB box = target.getEntityBoundingBox();
        double dx = Math.max(Math.max(box.minX - aEg.thePlayer.posX, aEg.thePlayer.posX - box.maxX), 0.0);
        double dy = Math.max(Math.max(box.minY - aEg.thePlayer.posY, aEg.thePlayer.posY - box.maxY), 0.0);
        double dz = Math.max(Math.max(box.minZ - aEg.thePlayer.posZ, aEg.thePlayer.posZ - box.maxZ), 0.0);
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private int findBlockSlot() {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() instanceof ItemBlock) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public void onEnable() {
        this.lastPlace = 0L;
    }
}