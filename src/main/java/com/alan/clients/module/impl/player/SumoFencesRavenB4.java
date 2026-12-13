package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MouseButtonEvent;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.player.ServerUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import rip.vantage.commons.util.time.StopWatch;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;

/**
 * SumoFences，移植自 RavenB4：
 * Hypixel Sumo 决斗里，场地边缘的围栏会被服务器隐藏（客户端看到空气），掉下去就输。
 * 本模块在本地把围栏方块补回客户端世界，并按设定的层数向下/上补满，防止视觉上判断失误。
 *
 * 相对原实现的修正：
 * - 原 Timer 是非守护线程且从不随世界切换重建，退出/切服会残留；改为单例守护调度器。
 * - 原 onDisable 不判 theWorld，在主菜单关闭会 NPE；这里统一判空。
 * - 原 onDisable 会把该位置所有等于目标状态的方块都删掉（包括服务器本来就在的围栏），
 *   这里只删除本模块自己放上去的坐标，避免误删真实方块。
 */
@ModuleInfo(aliases = {"Sumo Fences - RavenB4"}, description = "Sumo 决斗本地补回场地围栏（移植自 RavenB4）", category = Category.PLAYER)
public final class SumoFencesRavenB4 extends Module {

    /** Sumo 场地围栏在 y=65 这一层的坐标（RavenB4 采集自实际地图）。 */
    private static final List<BlockPos> FENCE = Arrays.asList(
            new BlockPos(9, 65, -2), new BlockPos(9, 65, -1), new BlockPos(9, 65, 0),
            new BlockPos(9, 65, 1), new BlockPos(9, 65, 2), new BlockPos(9, 65, 3),
            new BlockPos(8, 65, 3), new BlockPos(8, 65, 4), new BlockPos(8, 65, 5),
            new BlockPos(7, 65, 5), new BlockPos(7, 65, 6), new BlockPos(7, 65, 7),
            new BlockPos(6, 65, 7), new BlockPos(5, 65, 7), new BlockPos(5, 65, 8),
            new BlockPos(4, 65, 8), new BlockPos(3, 65, 8), new BlockPos(3, 65, 9),
            new BlockPos(2, 65, 9), new BlockPos(1, 65, 9), new BlockPos(0, 65, 9),
            new BlockPos(-1, 65, 9), new BlockPos(-2, 65, 9), new BlockPos(-3, 65, 9),
            new BlockPos(-3, 65, 8), new BlockPos(-4, 65, 8), new BlockPos(-5, 65, 8),
            new BlockPos(-5, 65, 7), new BlockPos(-6, 65, 7), new BlockPos(-7, 65, 7),
            new BlockPos(-7, 65, 6), new BlockPos(-7, 65, 5), new BlockPos(-8, 65, 5),
            new BlockPos(-8, 65, 4), new BlockPos(-8, 65, 3), new BlockPos(-9, 65, 3),
            new BlockPos(-9, 65, 2), new BlockPos(-9, 65, 1), new BlockPos(-9, 65, 0),
            new BlockPos(-9, 65, -1), new BlockPos(-9, 65, -2), new BlockPos(-9, 65, -3),
            new BlockPos(-8, 65, -3), new BlockPos(-8, 65, -4), new BlockPos(-8, 65, -5),
            new BlockPos(-7, 65, -5), new BlockPos(-7, 65, -6), new BlockPos(-7, 65, -7),
            new BlockPos(-6, 65, -7), new BlockPos(-5, 65, -7), new BlockPos(-5, 65, -8),
            new BlockPos(-4, 65, -8), new BlockPos(-3, 65, -8), new BlockPos(-3, 65, -9),
            new BlockPos(-2, 65, -9), new BlockPos(-1, 65, -9), new BlockPos(0, 65, -9),
            new BlockPos(1, 65, -9), new BlockPos(2, 65, -9), new BlockPos(3, 65, -9),
            new BlockPos(3, 65, -8), new BlockPos(4, 65, -8), new BlockPos(5, 65, -8),
            new BlockPos(5, 65, -7), new BlockPos(6, 65, -7), new BlockPos(7, 65, -7),
            new BlockPos(7, 65, -6), new BlockPos(7, 65, -5), new BlockPos(8, 65, -5),
            new BlockPos(8, 65, -4), new BlockPos(8, 65, -3), new BlockPos(9, 65, -3));

    private static final Set<String> SUMO_MAPS = new HashSet<>(Arrays.asList("Sumo", "Space Mine", "White Crystal"));
    private static final String SUMO_MODE = "Mode: Sumo Duel";

    private final ModeValue blockType = new ModeValue("Block", this)
            .add(new SubMode("Oak fence"))
            .add(new SubMode("Leaves"))
            .add(new SubMode("Glass"))
            .add(new SubMode("Barrier"))
            .setDefault("Oak fence");
    private final NumberValue fenceHeight = new NumberValue("Fence height", this, 3, 1, 8, 1);

    /** 本模块实际写入过的方块坐标，关闭时只清理这些，不动服务器原本就有的方块。 */
    private final Set<BlockPos> placed = new HashSet<>();
    /** 只在主线程 tick 里访问世界，500ms 节流，避免起后台线程直接改世界。 */
    private final StopWatch refreshTimer = new StopWatch();

    private boolean inSumo() {
        if (!ServerUtil.vm()) {
            return false;
        }
        String sidebar = ServerUtil.vu();
        if (sidebar == null || sidebar.isEmpty()) {
            return false;
        }
        if (sidebar.contains(SUMO_MODE)) {
            return true;
        }
        int mapIdx = sidebar.indexOf("Map:");
        if (mapIdx >= 0) {
            String tail = sidebar.substring(mapIdx + 4).trim();
            for (String map : SUMO_MAPS) {
                if (tail.startsWith(map)) {
                    return true;
                }
            }
        }
        return false;
    }

    private IBlockState blockState() {
        String mode = this.blockType.wo().getName();
        switch (mode) {
            case "Leaves":
                return Blocks.leaves.getDefaultState();
            case "Glass":
                return Blocks.glass.getDefaultState();
            case "Barrier":
                return Blocks.barrier.getDefaultState();
            case "Oak fence":
            default:
                return Blocks.oak_fence.getDefaultState();
        }
    }

    @Override
    public void onEnable() {
        this.placed.clear();
        this.refreshTimer.aX();
    }

    @Override
    public void onDisable() {
        // 世界写入与 placed 的增删都只在主线程（本方法与 tick 都在主线程），无需加锁
        if (aEg.theWorld != null) {
            IBlockState state = this.blockState();
            for (BlockPos pos : this.placed) {
                if (aEg.theWorld.getBlockState(pos).getBlock() == state.getBlock()) {
                    aEg.theWorld.setBlockState(pos, Blocks.air.getDefaultState());
                }
            }
        }
        this.placed.clear();
    }

    private void tick() {
        if (aEg.theWorld == null || !this.inSumo()) {
            return;
        }
        int height = this.fenceHeight.wo().intValue();
        IBlockState state = this.blockState();
        for (BlockPos base : FENCE) {
            for (int n = 0; n < height; n++) {
                BlockPos pos = new BlockPos(base.getX(), base.getY() + n, base.getZ());
                if (aEg.theWorld.getBlockState(pos).getBlock() == Blocks.air) {
                    aEg.theWorld.setBlockState(pos, state);
                    this.placed.add(pos);
                }
            }
        }
    }

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (this.refreshTimer.T(500L)) {
            this.tick();
            this.refreshTimer.aX();
        }
    };

    @EventLink
    public final Listener<MouseButtonEvent> onMouseButton = event -> {
        // 站在围栏上误点会把方块打掉：拦掉对围栏位置的左右键
        if (!this.inSumo() || aEg.theWorld == null || aEg.objectMouseOver == null) {
            return;
        }
        int button = event.cW();
        if (button != 0 && button != 1) {
            return;
        }
        if (aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        BlockPos hit = aEg.objectMouseOver.getBlockPos();
        for (BlockPos base : FENCE) {
            if (base.getX() == hit.getX() && base.getZ() == hit.getZ()) {
                Mouse.poll();
                break;
            }
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.placed.clear();
}
