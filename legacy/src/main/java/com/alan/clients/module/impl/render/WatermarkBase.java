package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;

/** 各客户端 Watermark 的公共底座：显示 "Axtroxx | 客户端 | B2" */
public abstract class WatermarkBase extends Module {

    protected final DragValue position = new DragValue("Position", this, new Vector2d(6.0, 6.0));
    protected final BooleanValue showVersion = new BooleanValue("Version", this, true);
    protected final BooleanValue shadow = new BooleanValue("Shadow", this, true);

    private ModeValue label;
    private ColorValue color;

    protected WatermarkBase(int rgb) {
        this.label = new ModeValue("Label", this)
                .add(new SubMode("Zen"))
                .add(new SubMode("Vape"))
                .add(new SubMode("Expo"))
                .add(new SubMode("Raven"))
                .add(new SubMode("Myau"))
                .add(new SubMode("Onyx"))
                .add(new SubMode("LiquidBounce"))
                .add(new SubMode("Loftily"))
                .setDefault("Zen");
        this.color = new ColorValue("Color", this, new Color(rgb));
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        String text = "Axtroxx | " + this.label.wo().getName() + (this.showVersion.wo() ? " | " + Client.VERSION : "");
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        if (this.shadow.wo()) {
            // 该字体 drawString 是"以 x 为中心"，必须用 a() 才是左对齐
            FontManager.MAIN.a(20, FontWeight.BOLD).a(text, x + 1.0, y + 1.0, 0x78000000);
        }
        FontManager.MAIN.a(20, FontWeight.BOLD).a(text, x, y, this.color.wo().getRGB());
    };
}
