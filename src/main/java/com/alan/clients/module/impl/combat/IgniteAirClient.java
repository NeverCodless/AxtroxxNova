package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.other.TeamsExhibition;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemBucket;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3;
import net.minecraft.util.Vec3i;

/**
 * Ignite，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 自动用打火石/岩浆桶点燃附近未着火的敌人。静默切槽 + 先发 C05 视角包再使用/放置，
 * 完成还原槽位与视角（try/finally 保证异常也还原）。500ms 节流。
 * 排除好友/同队/盔甲架。原版 C0APacketAnimation（被裁）改用 swingItem()。
 */
@ModuleInfo(aliases = {"Ignite - AirClient"}, description = "自动点燃敌人（移植自 AirClient）", category = Category.COMBAT)
public final class IgniteAirClient extends Module {

    private final BooleanValue lighter = new BooleanValue("Lighter", this, true);
    private final BooleanValue lava = new BooleanValue("Lava", this, true);

    private long lastUse;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastUse < 500L) {
            return;
        }
        int slot = -1;
        boolean bucket = false;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && this.lighter.wo() && stack.getItem() == Items.flint_and_steel) {
                slot = i;
                break;
            }
        }
        if (slot == -1) {
            for (int i = 0; i < 9; i++) {
                ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
                if (stack != null && this.lava.wo() && stack.getItem() == Items.lava_bucket) {
                    slot = i;
                    bucket = true;
                    break;
                }
            }
        }
        if (slot == -1) {
            return;
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || ((EntityLivingBase) (entity)) == aEg.thePlayer
                    || ((EntityLivingBase) (entity)).isDead || ((EntityLivingBase) (entity)).isBurning() || ((EntityLivingBase) (entity)) instanceof EntityArmorStand) {
                continue;
            }
            if (((EntityLivingBase) (entity)) instanceof EntityPlayer
                    && (FriendManager.isFriend(((EntityPlayer) (((EntityLivingBase) (entity)))).getName()) || TeamsExhibition.isSameTeam(((EntityPlayer) (((EntityLivingBase) (entity))))))) {
                continue;
            }
            if (aEg.thePlayer.getDistanceSqToEntity(((EntityLivingBase) (entity))) >= 22.3) {
                continue;
            }
            BlockPos pos = new BlockPos(((EntityLivingBase) (entity)).posX, ((EntityLivingBase) (entity)).posY, ((EntityLivingBase) (entity)).posZ);
            if (aEg.theWorld.getBlockState(pos).getBlock() != Blocks.air) {
                continue;
            }
            int original = aEg.thePlayer.inventory.currentItem;
            float savedYaw = aEg.thePlayer.pl;
            float savedPitch = aEg.thePlayer.rotationPitch;
            SlotComponent.setSlot(slot);
            try {
                ItemStack stack = SlotComponent.getItemStack();
                if (stack == null) {
                    continue;
                }
                if (bucket || stack.getItem() instanceof ItemBucket) {
                    float[] rot = this.rotationTo(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
                    // 岩浆桶 raytrace 读客户端真实视角，必须临时写入再使用，否则倒向准星处
                    aEg.thePlayer.pl = rot[0];
                    aEg.thePlayer.rotationPitch = rot[1];
                    PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(rot[0], rot[1], aEg.thePlayer.onGround));
                    aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, stack);
                } else {
                    for (EnumFacing side : EnumFacing.values()) {
                        BlockPos neighbor = pos.offset(side);
                        if (aEg.theWorld.getBlockState(neighbor).getBlock().isReplaceable(aEg.theWorld, neighbor)) {
                            continue;
                        }
                        float[] rot = this.rotationTo(neighbor.getX() + 0.5, neighbor.getY() + 0.5, neighbor.getZ() + 0.5);
                        PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(rot[0], rot[1], aEg.thePlayer.onGround));
                        // hitVec 必须是点击面的绝对坐标（面中心），不是方向单位向量
                        Vec3i dir = side.getOpposite().getDirectionVec();
                        Vec3 hit = new Vec3(neighbor.getX() + 0.5 + dir.getX() * 0.5,
                                neighbor.getY() + 0.5 + dir.getY() * 0.5,
                                neighbor.getZ() + 0.5 + dir.getZ() * 0.5);
                        if (aEg.playerController.onPlayerRightClick(aEg.thePlayer, aEg.theWorld, stack,
                                neighbor, side.getOpposite(), hit)) {
                            aEg.thePlayer.swingItem();
                            break;
                        }
                    }
                }
            } finally {
                SlotComponent.setSlot(original);
                aEg.thePlayer.pl = savedYaw;
                aEg.thePlayer.rotationPitch = savedPitch;
                PacketUtil.sendNoEvent(new C03PacketPlayer.C05PacketPlayerLook(savedYaw, savedPitch, aEg.thePlayer.onGround));
            }
            this.lastUse = now;
            break;
        }
    };

    private float[] rotationTo(double x, double y, double z) {
        double diffX = x - aEg.thePlayer.posX;
        double diffY = y - (aEg.thePlayer.getEntityBoundingBox().minY + aEg.thePlayer.getEyeHeight());
        double diffZ = z - aEg.thePlayer.posZ;
        double sqrt = Math.sqrt(diffX * diffX + diffZ * diffZ);
        float yaw = (float) Math.toDegrees(Math.atan2(diffZ, diffX)) - 90.0F;
        float pitch = (float) -Math.toDegrees(Math.atan2(diffY, sqrt));
        return new float[]{yaw, pitch};
    }
}