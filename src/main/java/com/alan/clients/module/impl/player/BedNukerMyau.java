package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockBed;
import net.minecraft.block.material.Material;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Items;
import net.minecraft.item.ItemTool;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.potion.Potion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

/**
 * BedNuker，移植自 Myau（LEGIT 核心子集）：
 * 扫描周围 6 格范围内的床，切到最快工具，按挖掘速度状态机（START→推进→STOP+setBlockToAir）拆床，
 * 并用 RotationComponent 转向目标。SWAP 模式/白名单/击退延迟等依赖 Myau 私有管理器的部分未复刻。
 */
@ModuleInfo(aliases = {"BedNuker - Myau"}, description = "自动拆床（移植自 Myau）", category = Category.PLAYER)
public final class BedNukerMyau extends Module {

    private final NumberValue range = new NumberValue("Range", this, 4.5, 3.0, 6.0, 0.1);
    private final BooleanValue surroundings = new BooleanValue("Surroundings", this, true);
    private final BooleanValue toolCheck = new BooleanValue("Tool Check", this, true);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);

    private BlockPos targetBed;
    private int breakStage;
    private int tickCounter;
    private float breakProgress;
    /** 当前外壳方块连续挖掘时长；超过阈值说明挖不动（如只有剑没镐），放弃外壳直接挖床。 */
    private long surroundingStart;
    private BlockPos surroundingTarget;
    private int savedSlot = -1;
    private long lastSearch;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.targetBed != null) {
            if (aEg.theWorld.isAirBlock(this.targetBed)
                    || aEg.thePlayer.getDistanceSq(this.targetBed) > this.range.wo().doubleValue() * this.range.wo().doubleValue()) {
                this.restoreSlot();
                this.resetBreaking();
            }
        }
        if (this.targetBed != null) {
            int slot = this.findBestToolSlot(aEg.theWorld.getBlockState(this.targetBed).getBlock());
            if (this.savedSlot == -1 && slot != aEg.thePlayer.inventory.currentItem) {
                this.savedSlot = aEg.thePlayer.inventory.currentItem;
                aEg.thePlayer.inventory.currentItem = slot;
                aEg.playerController.syncCurrentPlayItem();
            }
            switch (this.breakStage) {
                case 0:
                    if (!aEg.thePlayer.isUsingItem()) {
                        this.doSwing();
                        PacketUtil.sendNoEvent(new C07PacketPlayerDigging(
                                C07PacketPlayerDigging.Action.START_DESTROY_BLOCK, this.targetBed, this.hitFacing(this.targetBed)));
                        this.doSwing();
                        this.breakStage = 1;
                    }
                    break;
                case 1:
                    this.tickCounter++;
                    this.breakProgress += this.breakDelta(
                            aEg.theWorld.getBlockState(this.targetBed), this.targetBed,
                            aEg.thePlayer.inventory.currentItem, aEg.thePlayer.onGround);
                    if (this.breakProgress >= 1.0F) {
                        PacketUtil.sendNoEvent(new C07PacketPlayerDigging(
                                C07PacketPlayerDigging.Action.STOP_DESTROY_BLOCK, this.targetBed, this.hitFacing(this.targetBed)));
                        this.doSwing();
                        Block block = aEg.theWorld.getBlockState(this.targetBed).getBlock();
                        // 只清“仍是床”的方块；期间被替换成别的方块时交给服务端同步
                        if (block instanceof BlockBed) {
                            aEg.theWorld.setBlockToAir(this.targetBed);
                        }
                        this.breakStage = 2;
                    }
                    break;
                default:
                    this.restoreSlot();
                    this.resetBreaking();
            }
            if (this.targetBed != null) {
                double dx = this.targetBed.getX() + 0.5 - aEg.thePlayer.posX;
                double dy = this.targetBed.getY() + 0.5 - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
                double dz = this.targetBed.getZ() + 0.5 - aEg.thePlayer.posZ;
                float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                float pitch = (float) (-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
                RotationComponent.setRotations(new Vector2f(yaw, pitch), 5.0, MovementFix.NORMAL);
                return;
            }
        }
        long now = System.currentTimeMillis();
        if (now - this.lastSearch >= 500L) {
            this.lastSearch = now;
            this.resetBreaking();
            this.restoreSlot();
            this.targetBed = this.findNearestBed();
            if (this.targetBed != null) {
                this.breakStage = 0;
                this.tickCounter = 0;
                this.breakProgress = 0.0F;
            }
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.restoreSlot();
        this.resetBreaking();
    };

    @Override
    public void onDisable() {
        this.restoreSlot();
        this.resetBreaking();
    }

    private void resetBreaking() {
        this.targetBed = null;
        this.breakStage = 0;
        this.tickCounter = 0;
        this.breakProgress = 0.0F;
        this.surroundingStart = 0L;
        this.surroundingTarget = null;
    }

    private void restoreSlot() {
        if (this.savedSlot != -1 && aEg.thePlayer != null) {
            aEg.thePlayer.inventory.currentItem = this.savedSlot;
            aEg.playerController.syncCurrentPlayItem();
            this.savedSlot = -1;
        }
    }

    private void doSwing() {
        if (this.swing.wo()) {
            aEg.thePlayer.swingItem();
        }
    }

    private EnumFacing hitFacing(BlockPos pos) {
        MovingObjectPosition hit = aEg.theWorld.rayTraceBlocks(
                new Vec3(aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ),
                new Vec3(pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5));
        return hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK ? hit.sideHit : EnumFacing.UP;
    }

    private BlockPos findNearestBed() {
        double x = aEg.thePlayer.posX;
        double y = aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight();
        double z = aEg.thePlayer.posZ;
        int sX = MathHelper.floor_double(x);
        int sY = MathHelper.floor_double(y);
        int sZ = MathHelper.floor_double(z);
        List<BlockPos> targets = new ArrayList<>();
        for (int i = sX - 6; i <= sX + 6; i++) {
            for (int j = sY - 6; j <= sY + 6; j++) {
                for (int k = sZ - 6; k <= sZ + 6; k++) {
                    BlockPos pos = new BlockPos(i, j, k);
                    if (aEg.theWorld.getBlockState(pos).getBlock() instanceof BlockBed) {
                        targets.add(pos);
                    }
                }
            }
        }
        if (targets.isEmpty()) {
            return null;
        }
        targets.sort(Comparator.comparingDouble(p ->
                p.distanceSqToCenter(x, y, z)));
        BlockPos bed = targets.get(0);
        if (this.surroundings.wo()) {
            BlockPos side = this.weakestSurrounding(bed);
            if (side != null) {
                // 同一个外壳方块连续挖超过 3 秒还挖不动（多半是没对应工具/硬度太高），放弃外壳直接挖床
                boolean stuck = side.equals(this.surroundingTarget)
                        && System.currentTimeMillis() - this.surroundingStart > 3000L;
                if (!stuck && (!this.toolCheck.wo() || this.hasProperTool(aEg.theWorld.getBlockState(side).getBlock()))) {
                    if (!side.equals(this.surroundingTarget)) {
                        this.surroundingTarget = side;
                        this.surroundingStart = System.currentTimeMillis();
                    }
                    return side;
                }
                this.surroundingTarget = null;
                this.surroundingStart = 0L;
            }
        }
        return bed;
    }

    /** 找床上方/四周第一个非床实心方块（优先最好挖的），床被围住时先挖外壳。 */
    private BlockPos weakestSurrounding(BlockPos bed) {
        List<BlockPos> candidates = new ArrayList<>();
        for (EnumFacing facing : new EnumFacing[]{EnumFacing.UP, EnumFacing.NORTH, EnumFacing.EAST, EnumFacing.SOUTH, EnumFacing.WEST}) {
            BlockPos p = bed.offset(facing);
            Block block = aEg.theWorld.getBlockState(p).getBlock();
            if (!(block instanceof BlockBed) && block.getMaterial() != Material.air) {
                candidates.add(p);
            }
        }
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(p -> p.distanceSqToCenter(
                aEg.thePlayer.posX, aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight(), aEg.thePlayer.posZ)));
        return candidates.get(0);
    }

    private boolean hasProperTool(Block block) {
        Material material = block.getMaterial();
        if (material != Material.iron && material != Material.anvil && material != Material.rock) {
            return true;
        }
        // 必须是“能采下该方块”的工具，而不是任意 ItemTool：
        // 只有铲子时挖石头外壳永远挖不动，原判定会一直返回 true 导致卡死。
        for (int i = 0; i < 9; i++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() instanceof ItemTool && stack.canHarvestBlock(block)) {
                return true;
            }
        }
        return false;
    }

    private int findBestToolSlot(Block block) {
        int best = aEg.thePlayer.inventory.currentItem;
        float bestSpeed = this.digSpeed(aEg.thePlayer.inventory.getStackInSlot(best), block, aEg.thePlayer.onGround);
        for (int i = 0; i < 9; i++) {
            float speed = this.digSpeed(aEg.thePlayer.inventory.getStackInSlot(i), block, aEg.thePlayer.onGround);
            if (speed > bestSpeed) {
                bestSpeed = speed;
                best = i;
            }
        }
        return best;
    }

    private float digSpeed(ItemStack stack, Block block, boolean onGround) {
        float speed = 1.0F;
        if (stack != null && stack.getItem() instanceof ItemTool) {
            speed = ((ItemTool) stack.getItem()).getStrVsBlock(stack, block);
        }
        if (speed > 1.0F && stack != null) {
            int level = EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack);
            if (level > 0) {
                speed += level * level + 1;
            }
        }
        if (aEg.thePlayer.isPotionActive(Potion.digSpeed)) {
            speed *= 1.0F + (aEg.thePlayer.getActivePotionEffect(Potion.digSpeed).getAmplifier() + 1) * 0.2F;
        }
        if (aEg.thePlayer.isPotionActive(Potion.digSlowdown)) {
            switch (aEg.thePlayer.getActivePotionEffect(Potion.digSlowdown).getAmplifier()) {
                case 0:
                    speed *= 0.3F;
                    break;
                case 1:
                    speed *= 0.09F;
                    break;
                case 2:
                    speed *= 0.0027F;
                    break;
                default:
                    speed *= 8.1E-4F;
            }
        }
        if (!onGround) {
            speed /= 5.0F;
        }
        return speed;
    }

    private float breakDelta(net.minecraft.block.state.IBlockState state, BlockPos pos, int slot, boolean onGround) {
        Block block = state.getBlock();
        float hardness = block.getBlockHardness(aEg.theWorld, pos);
        if (hardness < 0.0F) {
            return 0.0F;
        }
        boolean canHarvest = block.getMaterial().isToolNotRequired()
                || (aEg.thePlayer.inventory.getStackInSlot(slot) != null
                && aEg.thePlayer.inventory.getStackInSlot(slot).canHarvestBlock(block));
        float divisor = canHarvest ? 30.0F : 100.0F;
        return this.digSpeed(aEg.thePlayer.inventory.getStackInSlot(slot), block, onGround) / hardness / divisor;
    }
}