package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.BlockAABBEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

/**
 * AvoidHazards，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 把火/蜘蛛网/仙人掌/岩浆/水/雪层/压力板的碰撞箱改成整块（压力板改 0.25 高），
 * 让玩家不会走进去。复用本项目已有的 BlockAABBEvent，无需新 Hook。
 * 水保留「下落距离 >= 3.34627 或已在水中」时不拦截，以免破坏落水免摔。
 */
@ModuleInfo(aliases = {"AvoidHazards - FDPClient"}, description = "避开危险方块（移植自 FDPClient）", category = Category.PLAYER)
public final class AvoidHazardsFDPClient extends Module {

    private final BooleanValue fire = new BooleanValue("Fire", this, true);
    private final BooleanValue cobweb = new BooleanValue("Cobweb", this, true);
    private final BooleanValue cactus = new BooleanValue("Cactus", this, true);
    private final BooleanValue lava = new BooleanValue("Lava", this, true);
    private final BooleanValue water = new BooleanValue("Water", this, true);
    private final BooleanValue plate = new BooleanValue("Pressure Plate", this, true);
    private final BooleanValue snow = new BooleanValue("Snow", this, true);

    @EventLink
    public final Listener<BlockAABBEvent> onBlockAABB = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        Block block = event.getBlock();
        BlockPos pos = event.getBlockPos();
        if (block == Blocks.fire) {
            if (!this.fire.wo()) {
                return;
            }
        } else if (block == Blocks.web) {
            if (!this.cobweb.wo()) {
                return;
            }
        } else if (block == Blocks.snow_layer) {
            if (!this.snow.wo()) {
                return;
            }
        } else if (block == Blocks.cactus) {
            if (!this.cactus.wo()) {
                return;
            }
        } else if (block == Blocks.water || block == Blocks.flowing_water) {
            if (!this.water.wo() || aEg.thePlayer.fallDistance >= 3.34627F || aEg.thePlayer.isInWater()) {
                return;
            }
        } else if (block == Blocks.lava || block == Blocks.flowing_lava) {
            if (!this.lava.wo()) {
                return;
            }
        } else if (block == Blocks.wooden_pressure_plate || block == Blocks.stone_pressure_plate
                || block == Blocks.light_weighted_pressure_plate || block == Blocks.heavy_weighted_pressure_plate) {
            if (this.plate.wo()) {
                event.setBoundingBox(new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
                        pos.getX() + 1.0, pos.getY() + 0.25, pos.getZ() + 1.0));
            }
            return;
        } else {
            return;
        }
        event.setBoundingBox(new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0));
    };
}