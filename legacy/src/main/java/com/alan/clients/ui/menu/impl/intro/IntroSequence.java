package com.alan.clients.ui.menu.impl.intro;

import com.alan.clients.ui.menu.impl.main.LoginMenu;
import com.alan.clients.util.animation.Animation;
import com.alan.clients.util.animation.Easing;
import com.alan.clients.util.render.RenderUtil;
import java.awt.Color;
import java.util.ArrayList;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.ResourceLocation;
import rip.vantage.commons.util.time.StopWatch;

public class IntroSequence extends GuiScreen {
    private final String aCj = "";
    private final String aCk = "";
    private final ArrayList<IntroLine> aCl = new IntroSequenceLines(this);
    private final StopWatch aCm = new StopWatch();
    private final int aCn = 0;
    private boolean yr = false;
    private final Animation aCo = new Animation(Easing.EASE_IN_OUT_CUBIC, 3000L);

    public IntroSequence() {
    }

    @Override
    public void initGui() {
    }

    @Override
    public void drawScreen(int var1, int var2, float var3) {
        if (!this.yr) {
            this.yr = true;
            this.aCm.aX();
            this.aCo.setValue(255.0);
            this.aCo.reset();
        }

        this.aCo.Q(0.0);
        ScaledResolution scaledresolution = new ScaledResolution(aEg);
        RenderUtil.color(Color.WHITE);
        RenderUtil.d(0.0, 0.0, scaledresolution.getScaledWidth(), scaledresolution.getScaledHeight(), Color.BLACK);
        // 原版这里画的是带 "Starting Rise" 的位图，直接改成实时文字，避免再出现旧品牌
        // 注意：该字体实现的 drawCenteredString 减的是整个文本宽度（不是一半），会偏左，这里手动算中心
        com.alan.clients.util.font.Font font = com.alan.clients.util.font.FontManager.MAIN
                .a(40, com.alan.clients.util.font.FontWeight.REGULAR);
        String introText = "Starting Axtroxx";
        font.a(introText,
                scaledresolution.getScaledWidth() / 2.0 - font.getStringWidth(introText) / 2.0,
                scaledresolution.getScaledHeight() / 2.0 - font.height() / 2.0,
                new Color(255, 255, 255, (int)this.aCo.getValue()).getRGB());
        if (this.aCm.T(4000L)) {
            aEg.displayGuiScreen(new LoginMenu());
        }
    }
}
