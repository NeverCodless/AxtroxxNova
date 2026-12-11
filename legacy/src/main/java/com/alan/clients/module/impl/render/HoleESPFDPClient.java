package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * HoleESP，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 扫描附近「四壁封闭、上方两格空、向下够深」的安全坑并画框，
 * 基岩坑单独配色。FDP 每 tick 全量扫，这里改为每 10 tick 扫一次并限制数量，
 * 低配机上不会成为负担；换世界/关闭模块清空结果。
 */
@ModuleInfo(aliases = {"HoleESP - FDPClient"}, description = "安全坑高亮（移植自 FDPClient）", category = Category.RENDER)
public final class HoleESPFDPClient extends Module {

    private static final BlockPos[] SIDES = {
            new BlockPos(1, 0, 0), new BlockPos(-1, 0, 0),
            new BlockPos(0, 0, 1), new BlockPos(0, 0, -1)
    };

    private final NumberValue horizontal = new NumberValue("Horizontal Range", this, 12.0, 1.0, 48.0, 1.0);
    private final NumberValue vertical = new NumberValue("Vertical Range", this, 3.0, 1.0, 16.0, 1.0);
    private final NumberValue minDepth = new NumberValue("Min Depth", this, 2.0, 1.0, 3.0, 1.0);
    private final BooleanValue detectDouble = new BooleanValue("Detect 1x2", this, true);
    private final BooleanValue onlyBedrock = new BooleanValue("Only Bedrock", this, false);
    private final NumberValue maxHoles = new NumberValue("Max Holes", this, 96.0, 1.0, 512.0, 1.0);
    private final ColorValue color1x1 = new ColorValue("Color 1x1", this, new Color(247, 56, 27, 120));
    private final ColorValue colorBedrock = new ColorValue("Color Bedrock", this, new Color(25, 193, 92, 120));
    private final ColorValue color1x2 = new ColorValue("Color 1x2", this, new Color(53, 186, 204, 120));

    private final List<Hole> holes = new ArrayList<>();
    private int scanTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 全量扫描较重，2 秒一次足够；坑位不会瞬间变化
        if (this.scanTicks++ % 10 != 0) {
            return;
        }
        this.scan();
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        for (Hole hole : this.holes) {
            RenderUtil.color(hole.color);
            for (BlockPos pos : hole.positions) {
                RenderUtil.drawBoundingBox(new AxisAlignedBB(pos, pos.add(1, 1, 1)));
            }
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.holes.clear();
        this.scanTicks = 0;
    };

    private void scan() {
        this.holes.clear();
        BlockPos feet = new BlockPos(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        int h = this.horizontal.wo().intValue();
        int v = this.vertical.wo().intValue();
        int max = this.maxHoles.wo().intValue();
        Set<BlockPos> claimed = new HashSet<>();

        outer:
        for (int x = -h; x <= h; x++) {
            for (int z = -h; z <= h; z++) {
                for (int y = -v; y <= v; y++) {
                    if (this.holes.size() >= max) {
                        break outer;
                    }
                    BlockPos pos = feet.add(x, y, z);
                    if (claimed.contains(pos)) {
                        continue;
                    }
                    Hole hole = this.detect(pos);
                    if (hole == null) {
                        continue;
                    }
                    this.holes.add(hole);
                    for (BlockPos claimedPos : hole.positions) {
                        claimed.add(claimedPos);
                    }
                }
            }
        }
    }

    private Hole detect(BlockPos pos) {
        if (!this.isOpenColumn(pos)) {
            return null;
        }
        BlockPos[] sides = new BlockPos[SIDES.length];
        boolean allSolid = true;
        for (int i = 0; i < SIDES.length; i++) {
            sides[i] = pos.add(SIDES[i]);
            if (this.isReplaceable(sides[i])) {
                allSolid = false;
            }
        }
        if (allSolid) {
            boolean bedrockOnly = true;
            for (BlockPos side : sides) {
                if (this.block(side) != Blocks.bedrock) {
                    bedrockOnly = false;
                    break;
                }
            }
            if (bedrockOnly && this.block(pos.down()) != Blocks.bedrock) {
                bedrockOnly = false;
            }
            if (this.onlyBedrock.wo() && !bedrockOnly) {
                return null;
            }
            return new Hole(new BlockPos[]{pos}, bedrockOnly ? this.colorBedrock.wo() : this.color1x1.wo());
        }
        if (!this.detectDouble.wo() || this.onlyBedrock.wo()) {
            return null;
        }
        // 1x2：只有一个相邻方向是空的，且该方向自身也是合格的深坑
        BlockPos other = null;
        int openCount = 0;
        for (BlockPos side : sides) {
            if (this.isReplaceable(side)) {
                openCount++;
                other = side;
            }
        }
        if (openCount != 1 || !this.isOpenColumn(other)) {
            return null;
        }
        if (!this.sidesSolidExcept(pos, other) || !this.sidesSolidExcept(other, pos)) {
            return null;
        }
        return new Hole(new BlockPos[]{pos, other}, this.color1x2.wo());
    }

    /** 除 allowed 方向外，其余三面都实心。 */
    private boolean sidesSolidExcept(BlockPos center, BlockPos allowed) {
        for (BlockPos side : SIDES) {
            BlockPos neighbor = center.add(side);
            if (neighbor.equals(allowed)) {
                continue;
            }
            if (this.isReplaceable(neighbor)) {
                return false;
            }
        }
        return true;
    }

    /** 本体与上方两格都可站立、向下至少 minDepth 格都是空的。 */
    private boolean isOpenColumn(BlockPos pos) {
        if (!this.isReplaceable(pos) || !this.isReplaceable(pos.up())) {
            return false;
        }
        int depth = this.minDepth.wo().intValue();
        for (int i = 1; i < depth; i++) {
            if (!this.isReplaceable(pos.down(i))) {
                return false;
            }
        }
        // 底部必须实心才算「能站的安全坑」，否则悬空深坑/悬崖边会被误标
        return !this.isReplaceable(pos.down(depth));
    }

    private boolean isReplaceable(BlockPos pos) {
        // 未加载区块按「不可站立」处理，避免扫描时同步加载区块
        if (!aEg.theWorld.isBlockLoaded(pos)) {
            return false;
        }
        return this.block(pos).isReplaceable(aEg.theWorld, pos);
    }

    private Block block(BlockPos pos) {
        return aEg.theWorld.getBlockState(pos).getBlock();
    }

    @Override
    public void onDisable() {
        this.holes.clear();
        this.scanTicks = 0;
    }

    private static final class Hole {
        private final BlockPos[] positions;
        private final Color color;

        private Hole(BlockPos[] positions, Color color) {
            this.positions = positions;
            this.color = color;
        }
    }
}