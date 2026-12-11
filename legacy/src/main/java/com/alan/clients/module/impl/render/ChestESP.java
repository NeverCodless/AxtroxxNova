package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import com.alan.clients.util.shader.ShaderQueueType;
import com.alan.clients.value.impl.NumberValue;
import java.util.ConcurrentModificationException;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityEnderChest;
import net.minecraft.world.World;
import org.lwjgl.opengl.GL11;

/**
 * ChestESP：箱子/末影箱 BLOOM 发光透视（Rise 原生实现，保留）。
 * 用 Bloom 队列给范围内的箱子叠一层主题色发光，与合并版方框透视（Chest ESP Box）功能互补。
 */
@ModuleInfo(aliases = "module.render.chestesp.name", description = "module.render.chestesp.description", category = Category.RENDER)
public final class ChestESP extends Module {
    private final NumberValue range = new NumberValue("Range", this, 48.0, 16.0, 128.0, 1.0);

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.theWorld == null || aEg.thePlayer == null) {
            return;
        }
        final World world = aEg.theWorld;
        this.b(ShaderQueueType.BLOOM).c(() -> {
            if (aEg.theWorld != world || aEg.thePlayer == null) {
                return;
            }
            double range = this.range.wo().doubleValue();
            double rangeSq = range * range;
            int drawn = 0;
            try {
                for (TileEntity tile : world.loadedTileEntityList) {
                    if (!(tile instanceof TileEntityChest) && !(tile instanceof TileEntityEnderChest)) {
                        continue;
                    }
                    if (aEg.thePlayer.getDistanceSq(tile.getPos()) > rangeSq) {
                        continue;
                    }
                    if (drawn++ >= 128) {
                        break;
                    }
                    boolean alpha = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
                    boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
                    try {
                        RendererLivingEntity.setShaderBrightness(this.rz().rA());
                        TileEntityRendererDispatcher.instance.b(tile, event.getPartialTicks());
                        RendererLivingEntity.No();
                    } finally {
                        // TileEntityRendererDispatcher 会关闭 alpha/blend，后续实体绘制不会自行恢复。
                        if (alpha) GlStateManager.enableAlpha(); else GlStateManager.disableAlpha();
                        if (blend) GlStateManager.enableBlend(); else GlStateManager.disableBlend();
                    }
                }
            } catch (ConcurrentModificationException ignored) {
                // 渲染线程遍历 tile 列表时区块加载会并发修改，跳过本帧即可
            }
        });
    };
}
