package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.Block;
import net.minecraft.block.BlockAnvil;
import net.minecraft.block.BlockBeacon;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCake;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockChest;
import net.minecraft.block.BlockCommandBlock;
import net.minecraft.block.BlockDaylightDetector;
import net.minecraft.block.BlockDispenser;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockEnderChest;
import net.minecraft.block.BlockFenceGate;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockFurnace;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.BlockJukebox;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockNote;
import net.minecraft.block.BlockRedstoneDiode;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockWorkbench;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.util.BlockPos;

/**
 * NoBlockInteract，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 取消对可交互方块的右键交互包（箱子/门/按钮拉杆/红石/杂项），
 * 避免战斗或走位时误开容器、误触开关。只拦 pointing 到方块面（direction 0..5）的 C08。
 * 与 NoEntityInteract（实体交互）互补。
 */
@ModuleInfo(aliases = {"NoBlockInteract - FDPClient"}, description = "屏蔽方块右键交互（移植自 FDPClient）", category = Category.PLAYER)
public final class NoBlockInteractFDPClient extends Module {

    private final BooleanValue containers = new BooleanValue("Containers", this, true);
    private final BooleanValue doors = new BooleanValue("Doors", this, true);
    private final BooleanValue buttonsAndLevers = new BooleanValue("Buttons And Levers", this, true);
    private final BooleanValue redstone = new BooleanValue("Redstone", this, true);
    private final BooleanValue miscellaneous = new BooleanValue("Miscellaneous", this, true);
    private final BooleanValue onlySneaking = new BooleanValue("Only When Sneaking", this, false);

    @EventLink
    public final Listener<PacketSendEvent> onSend = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(event.dq() instanceof C08PacketPlayerBlockPlacement)) {
            return;
        }
        // direction 0..5 表示对着方块某面交互；255 = 对着空气使用物品
        int direction = ((C08PacketPlayerBlockPlacement) (event.dq())).getPlacedBlockDirection();
        if (direction < 0 || direction > 5) {
            return;
        }
        if (this.onlySneaking.wo() && !aEg.thePlayer.isSneaking()) {
            return;
        }
        BlockPos pos = ((C08PacketPlayerBlockPlacement) (event.dq())).getPosition();
        if (pos == null || !aEg.theWorld.isBlockLoaded(pos)) {
            return;
        }
        Block block = aEg.theWorld.getBlockState(pos).getBlock();
        if (this.shouldCancel(block)) {
            event.setCancelled(true);
        }
    };

    private boolean shouldCancel(Block block) {
        if (block instanceof BlockChest || block instanceof BlockEnderChest || block instanceof BlockFurnace
                || block instanceof BlockBrewingStand || block instanceof BlockDispenser || block instanceof BlockHopper
                || block instanceof BlockBeacon || block instanceof BlockJukebox || block instanceof BlockWorkbench
                || block instanceof BlockAnvil || block instanceof BlockBed) {
            return this.containers.wo();
        }
        if (block instanceof BlockDoor || block instanceof BlockFenceGate || block instanceof BlockTrapDoor) {
            return this.doors.wo();
        }
        if (block instanceof BlockButton || block instanceof BlockLever) {
            return this.buttonsAndLevers.wo();
        }
        if (block instanceof BlockRedstoneDiode || block instanceof BlockDaylightDetector || block instanceof BlockNote) {
            return this.redstone.wo();
        }
        if (block instanceof BlockCake || block instanceof BlockCauldron || block instanceof BlockFlowerPot
                || block instanceof BlockSign || block instanceof BlockCommandBlock) {
            return this.miscellaneous.wo();
        }
        return false;
    }
}