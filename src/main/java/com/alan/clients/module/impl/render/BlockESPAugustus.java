package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import org.lwjgl.opengl.GL11;

/**
 * BlockESP，移植自 Augustus（通用按方块画框，BedESP/ChestESP 的通用版）：
 * 按 `Blocks` 指定的方块（逗号分隔，支持数字 id 或注册名如 bed/chest/mob_spawner）扫描范围内已加载方块，
 * 用世界坐标画包围盒。扫描每 ScanDelay tick 一次并缓存，渲染只画缓存（限 512 个），不在渲染线程做方块扫描。
 */
@ModuleInfo(aliases = {"BlockESP - Augustus"}, description = "按方块ID扫描并画框（移植自 Augustus）", category = Category.RENDER)
public final class BlockESPAugustus extends Module {

    private final StringValue blocks = new StringValue("Blocks", this, "26,54,52");
    private final NumberValue range = new NumberValue("Range", this, 16.0, 4.0, 48.0, 1.0);
    private final NumberValue scanDelay = new NumberValue("Scan Delay", this, 40.0, 10.0, 200.0, 5.0);
    private final ColorValue color = new ColorValue("Color", this, new Color(124, 156, 255));
    private final BooleanValue throughWalls = new BooleanValue("Through Walls", this, true);

    private final List<BlockPos> found = new ArrayList<>();
    private Set<Integer> ids = new HashSet<>();
    private String lastSpec;
    private int tick;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.tick++ % Math.max(1, this.scanDelay.wo().intValue()) != 0) {
            return;
        }
        this.rescan();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.found.clear();

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.found.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);
        if (this.throughWalls.wo()) {
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 90));
        int drawn = 0;
        for (BlockPos pos : this.found) {
            if (drawn++ >= 512) {
                break;
            }
            // drawBoundingBox 内部已减相机坐标，这里必须传世界坐标
            RenderUtil.drawBoundingBox(new AxisAlignedBB(
                    pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0));
        }
        if (this.throughWalls.wo()) {
            GL11.glEnable(GL11.GL_DEPTH_TEST);
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GL11.glDepthMask(true);
        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
    };

    private void rescan() {
        String spec = this.blocks.wo();
        if (spec == null) {
            spec = "";
        }
        if (!spec.equals(this.lastSpec)) {
            this.ids = parseIds(spec);
            this.lastSpec = spec;
        }
        if (this.ids.isEmpty()) {
            this.found.clear();
            return;
        }
        int r = this.range.wo().intValue();
        int px = (int) Math.floor(aEg.thePlayer.posX);
        int py = (int) Math.floor(aEg.thePlayer.posY);
        int pz = (int) Math.floor(aEg.thePlayer.posZ);
        int yLo = Math.max(0, py - 16);
        int yHi = Math.min(255, py + 16);
        List<BlockPos> result = new ArrayList<>();
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = px - r; x <= px + r; x++) {
            for (int z = pz - r; z <= pz + r; z++) {
                for (int y = yLo; y <= yHi; y++) {
                    cursor.set(x, y, z);
                    Block block = aEg.theWorld.getBlockState(cursor).getBlock();
                    if (this.ids.contains(Block.getIdFromBlock(block))) {
                        result.add(new BlockPos(x, y, z));
                        if (result.size() >= 4096) {
                            this.found.clear();
                            this.found.addAll(result);
                            return;
                        }
                    }
                }
            }
        }
        this.found.clear();
        this.found.addAll(result);
    }

    private static Set<Integer> parseIds(String spec) {
        Set<Integer> set = new HashSet<>();
        for (String part : spec.split(",")) {
            String token = part.trim();
            if (token.isEmpty()) {
                continue;
            }
            try {
                set.add(Integer.parseInt(token));
            } catch (NumberFormatException ignored) {
                Block block = Block.getBlockFromName(token.contains(":") ? token : "minecraft:" + token);
                if (block != null) {
                    set.add(Block.getIdFromBlock(block));
                }
            }
        }
        return set;
    }

    @Override
    public void onDisable() {
        this.found.clear();
        this.tick = 0;
    }
}
