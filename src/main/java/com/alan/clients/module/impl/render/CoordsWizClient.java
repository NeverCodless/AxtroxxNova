package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.DragValue;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockPos;
import net.minecraft.world.chunk.Chunk;

/**
 * Coords，移植自 WizClient 的 ModCoords（按逻辑独立重写）：
 * 可拖动 HUD 显示当前 X/Y/Z 坐标与生物群系。生物群系每秒缓存一次，避免每帧查 chunk。
 */
@ModuleInfo(aliases = {"Coords - WizClient"}, description = "坐标与生物群系 HUD（移植自 WizClient）", category = Category.RENDER)
public final class CoordsWizClient extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(4.0, 100.0));

    private String biome = "";
    private long biomeCacheTime;
    private int lastX = Integer.MIN_VALUE;
    private int lastZ = Integer.MIN_VALUE;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        Entity view = aEg.getRenderViewEntity();
        if (view == null) {
            view = aEg.thePlayer;
        }
        int x = net.minecraft.util.MathHelper.floor_double(view.posX);
        int y = net.minecraft.util.MathHelper.floor_double(view.getEntityBoundingBox().minY);
        int z = net.minecraft.util.MathHelper.floor_double(view.posZ);
        long now = System.currentTimeMillis();
        if (now - this.biomeCacheTime > 1000L || x != this.lastX || z != this.lastZ) {
            this.biomeCacheTime = now;
            this.lastX = x;
            this.lastZ = z;
            BlockPos pos = new BlockPos(x, y, z);
            Chunk chunk = aEg.theWorld.getChunkFromBlockCoords(pos);
            this.biome = chunk.getBiome(pos, aEg.theWorld.getWorldChunkManager()).biomeName;
        }
        float px = (float) this.position.apP.x;
        float py = (float) this.position.apP.y;
        float line = aEg.fontRendererObj.height() + 1.0F;
        aEg.fontRendererObj.b("X: " + x, px, py, 0xFFFFFFFF);
        aEg.fontRendererObj.b("Y: " + y, px, py + line, 0xFFFFFFFF);
        aEg.fontRendererObj.b("Z: " + z, px, py + line * 2, 0xFFFFFFFF);
        aEg.fontRendererObj.b("Biome: " + this.biome, px, py + line * 3, 0xFFFFFFFF);
    };
}