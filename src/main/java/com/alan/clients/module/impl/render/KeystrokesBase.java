package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

/**
 * Keystrokes 公用底座。
 * Keycap：带圆角和描边的键帽；Flat：纯色块；Outline：只有边框。
 */
public abstract class KeystrokesBase extends Module {

    protected final DragValue position = new DragValue("Position", this, new Vector2d(10.0, 300.0));

    private ModeValue style;
    private ColorValue color;

    protected KeystrokesBase(int rgb) {
        this.style = new ModeValue("Style", this)
                .add(new SubMode("Keycap"))
                .add(new SubMode("Outline"))
                .add(new SubMode("Flat"))
                .setDefault("Keycap");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI) {
            return;
        }
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        double size = 22.0;
        double gap = 3.0;

        this.drawKey("W", x + size + gap, y, size, Keyboard.isKeyDown(Keyboard.KEY_W));
        this.drawKey("A", x, y + size + gap, size, Keyboard.isKeyDown(Keyboard.KEY_A));
        this.drawKey("S", x + size + gap, y + size + gap, size, Keyboard.isKeyDown(Keyboard.KEY_S));
        this.drawKey("D", x + (size + gap) * 2, y + size + gap, size, Keyboard.isKeyDown(Keyboard.KEY_D));
        this.drawKey("LMB", x, y + (size + gap) * 2, size * 1.5 + gap / 2, Mouse.isButtonDown(0));
        this.drawKey("RMB", x + (size + gap) * 1.5 + gap / 2, y + (size + gap) * 2, size * 1.5 + gap / 2, Mouse.isButtonDown(1));
    };

    private void drawKey(String label, double x, double y, double width, boolean pressed) {
        Color accent = this.color.wo();
        Color base = pressed ? accent : new Color(18, 18, 22, 180);
        Color border = pressed ? accent.brighter() : new Color(255, 255, 255, 35);
        switch (this.style.wo().getName()) {
            case "Flat": {
                RenderUtil.d(x, y, width, 22.0, base);
                break;
            }
            case "Outline": {
                RenderUtil.d(x, y, width, 22.0, new Color(0, 0, 0, 60));
                RenderUtil.d(x, y, width, 1.0, border);
                RenderUtil.d(x, y + 21.0, width, 1.0, border);
                RenderUtil.d(x, y, 1.0, 22.0, border);
                RenderUtil.d(x + width - 1.0, y, 1.0, 22.0, border);
                break;
            }
            default: {
                RenderUtil.roundedRectangle(x, y, width, 22.0, 3.0, base);
                RenderUtil.roundedRectangle(x + 1.0, y + 1.0, width - 2.0, 1.0, 1.0, border);
                break;
            }
        }
        int color = pressed ? -1 : new Color(210, 210, 220).getRGB();
        double textX = x + width / 2.0 - FontManager.MAIN.a(12, FontWeight.BOLD).getStringWidth(label) / 2.0;
        FontManager.MAIN.a(12, FontWeight.BOLD).a(label, textX, y + 6.0, color);
    }
}
