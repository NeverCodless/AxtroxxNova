package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.Arrays;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.item.ItemStack;

/** Augustus 风格背包 9–35 格预览；物品引用每 2 tick 缓存，渲染帧不扫描背包。 */
@ModuleInfo(aliases = {"Hotbar Preview"}, description = "热键栏上方背包预览（Augustus 参考）", category = Category.RENDER)
public final class HotbarPreview extends Module {
    private static final Color BACKGROUND = new Color(12, 14, 18, 175);
    private static final Color SLOT = new Color(255, 255, 255, 18);
    private static final int COLUMNS = 9;
    private static final int ROWS = 3;
    private static final int CELL = 18;
    private final DragValue position = new DragValue("Position", this, new Vector2d(100.0, 100.0));
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final BooleanValue autoPosition = new BooleanValue("Auto Position", this, true);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    private final ItemStack[] cached = new ItemStack[27];

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted % 2 != 0) {
            return;
        }
        for (int i = 0; i < this.cached.length; ++i) {
            this.cached[i] = aEg.thePlayer.inventory.mainInventory[i + 9];
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        ScaledResolution resolution = event.getScaledResolution();
        float renderScale = this.scale.wo().floatValue();
        double width = COLUMNS * CELL * renderScale;
        double height = ROWS * CELL * renderScale;
        if (this.autoPosition.wo()) {
            this.position.atg.x = resolution.getScaledWidth() / 2.0F - width / 2.0F;
            this.position.atg.y = resolution.getScaledHeight() - 82.0F * renderScale;
            this.position.apP = this.position.atg;
        }
        if (this.position.aHe.x != width || this.position.aHe.y != height) {
            if (this.autoPosition.wo()) {
                this.position.aQX = new Vector2d(width, height);
                this.position.aHe = this.position.aQX;
            } else {
                this.position.n(new Vector2d(width, height));
            }
        }

        GlStateManager.pushMatrix();
        GlStateManager.pushAttrib();
        try {
            GlStateManager.translate(this.position.apP.x, this.position.apP.y, 0.0);
            GlStateManager.scale(renderScale, renderScale, 1.0);
            GlStateManager.enableBlend();
            GlStateManager.enableRescaleNormal();
            RenderHelper.enableGUIStandardItemLighting();
            if (this.background.wo()) {
                RenderUtil.roundedRectangle(-2.0, -2.0, COLUMNS * CELL + 4.0, ROWS * CELL + 4.0, 5.0, BACKGROUND);
            }
            for (int i = 0; i < this.cached.length; ++i) {
                int column = i % COLUMNS;
                int row = i / COLUMNS;
                int x = column * CELL;
                int y = row * CELL;
                RenderUtil.d(x, y, CELL - 1.0, CELL - 1.0, SLOT);
                ItemStack stack = this.cached[i];
                if (stack != null) {
                    aEg.getRenderItem().b(stack, x + 1, y + 1);
                    aEg.getRenderItem().renderItemOverlays(aEg.fontRendererObj, stack, x + 1, y + 1);
                }
            }
        } finally {
            RenderHelper.disableStandardItemLighting();
            GlStateManager.disableRescaleNormal();
            GlStateManager.disableBlend();
            GlStateManager.popAttrib();
            GlStateManager.popMatrix();
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> Arrays.fill(this.cached, null);

    @Override
    public void onDisable() {
        Arrays.fill(this.cached, null);
    }
}
