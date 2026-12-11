package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.KeyboardInputEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.opengl.GL11;

/**
 * BlockMarker，移植自 Augustus：
 * 按 `Key (code)` 把准星指向的方块标记为路点，3D 画框并常驻；`Clear On World Change` 换世界清空，
 * `Max Markers` 超出时淘汰最早的标记。与 Breadcrumbs（移动轨迹）不同，这是玩家手动放置的静态路点。
 */
@ModuleInfo(aliases = {"BlockMarker - Augustus"}, description = "按键标记方块路点（移植自 Augustus）", category = Category.RENDER)
public final class BlockMarkerAugustus extends Module {

    private final NumberValue key = new NumberValue("Key (code)", this, 0.0, 0.0, 255.0, 1.0);
    private final NumberValue maxMarkers = new NumberValue("Max Markers", this, 16.0, 1.0, 64.0, 1.0);
    private final BooleanValue clearOnWorld = new BooleanValue("Clear On World Change", this, true);
    // 渲染距离：超过该距离的标记不绘制（0 = 不限制），对齐参考 Render distance
    private final NumberValue renderDistance = new NumberValue("Render Distance", this, 30.0, 0.0, 200.0, 1.0);
    private final ColorValue color = new ColorValue("Color", this, new Color(0xFFB020));

    private final List<BlockPos> markers = new ArrayList<>();
    private int lastKey = -1;
    private long lastAt;

    @EventLink
    public final Listener<KeyboardInputEvent> onKey = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || event.getGuiScreen() != null) {
            return;
        }
        int code = this.key.wo().intValue();
        if (code == 0 || event.getKeyCode() != code) {
            return;
        }
        long now = System.currentTimeMillis();
        if (code == this.lastKey && now - this.lastAt < 300L) {
            return;
        }
        MovingObjectPosition hit = aEg.objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        if (pos == null || this.markers.contains(pos)) {
            return;
        }
        this.lastKey = code;
        this.lastAt = now;
        this.markers.add(pos);
        int cap = this.maxMarkers.wo().intValue();
        while (this.markers.size() > cap) {
            this.markers.remove(0);
        }
    };

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.markers.isEmpty()) {
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        GlStateManager.enableBlend();
        GlStateManager.disableTexture2D();
        GlStateManager.disableLighting();
        GL11.glDepthMask(false);
        RenderUtil.color(ColorUtil.withAlpha(this.color.wo(), 150));
        double maxDistance = this.renderDistance.wo().doubleValue();
        double maxDistanceSq = maxDistance * maxDistance;
        for (BlockPos pos : this.markers) {
            if (maxDistance > 0.0) {
                double dx = pos.getX() + 0.5 - aEg.thePlayer.posX;
                double dy = pos.getY() + 0.5 - aEg.thePlayer.posY;
                double dz = pos.getZ() + 0.5 - aEg.thePlayer.posZ;
                if (dx * dx + dy * dy + dz * dz > maxDistanceSq) {
                    continue;
                }
            }
            RenderUtil.drawBoundingBox(new AxisAlignedBB(
                    pos.getX(), pos.getY(), pos.getZ(),
                    pos.getX() + 1.0, pos.getY() + 1.0, pos.getZ() + 1.0));
        }
        GlStateManager.enableTexture2D();
        GlStateManager.enableLighting();
        GlStateManager.disableBlend();
        GL11.glDepthMask(true);
        GlStateManager.popAttrib();
        GlStateManager.popMatrix();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        if (this.clearOnWorld.wo()) {
            this.markers.clear();
        }
    };

    @Override
    public void onDisable() {
        this.markers.clear();
    }
}
