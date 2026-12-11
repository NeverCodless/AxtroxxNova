package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.SubMode;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import java.awt.Color;
import net.minecraft.item.ItemStack;

/**
 * ArmorHUD 公用底座：按头盔→靴子的顺序显示四件护甲与剩余耐久。
 * Vertical 竖排，Horizontal 横排。
 */
public abstract class ArmorHUDBase extends Module {

    protected final DragValue position = new DragValue("Position", this, new Vector2d(10.0, 200.0));
    protected final BooleanValue showName = new BooleanValue("Item Name", this, true);

    private ModeValue style;
    private ColorValue color;

    protected ArmorHUDBase(int rgb) {
        this.style = new ModeValue("Style", this)
                .add(new SubMode("Vertical"))
                .add(new SubMode("Horizontal"))
                .setDefault("Vertical");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        boolean horizontal = "Horizontal".equals(this.style.wo().getName());

        int slotIndex = 0;
        for (int i = 3; i >= 0; i--) {
            ItemStack stack = aEg.thePlayer.inventory.armorInventory[i];
            if (stack == null) {
                continue;
            }
            double offsetX = horizontal ? slotIndex * 62.0 : 0.0;
            double offsetY = horizontal ? 0.0 : slotIndex * 14.0;
            this.drawStack(stack, x + offsetX, y + offsetY);
            slotIndex++;
        }
    };

    private void drawStack(ItemStack stack, double x, double y) {
        int max = stack.getMaxDamage();
        int left = max - stack.getItemDamage();
        String text = (this.showName.wo() ? stack.getDisplayName() + " " : "") + (max > 0 ? left + "/" + max : "");
        FontManager.MAIN.a(13, FontWeight.REGULAR).a(text, x, y, this.durabilityColor(left, max));
    }

    private int durabilityColor(int left, int max) {
        if (max <= 0) {
            return this.color.wo().getRGB();
        }
        float fraction = left / (float) max;
        if (fraction > 0.66f) {
            return new Color(80, 220, 120).getRGB();
        }
        if (fraction > 0.33f) {
            return new Color(240, 200, 60).getRGB();
        }
        return new Color(230, 70, 70).getRGB();
    }
}
