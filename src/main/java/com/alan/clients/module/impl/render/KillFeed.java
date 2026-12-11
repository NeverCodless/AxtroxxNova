package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.KillEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** 击杀信息 HUD，参考 Slinky/Opai 的 kill feed 卡片。 */
@ModuleInfo(aliases = {"KillFeed"}, description = "击杀信息列表（Slinky 参考）", category = Category.RENDER)
public final class KillFeed extends Module {
    private static final int MAX_ENTRIES = 5;
    private static final int LIFETIME = 10000;
    private static final double WIDTH = 172.0;
    private static final double HEIGHT = 22.0;
    private static final Font NAME_FONT = FontManager.MAIN.a(14, FontWeight.MEDIUM);
    private static final Font LABEL_FONT = FontManager.MAIN.a(11, FontWeight.REGULAR);
    private static final Color BACKGROUND = new Color(12, 14, 18, 185);
    private static final Color LABEL = new Color(160, 168, 180);
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 30.0));
    private final BooleanValue autoPosition = new BooleanValue("Auto Position", this, true);
    private final List<Entry> entries = new ArrayList<>();

    @EventLink
    public final Listener<KillEvent> onKill = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || event.getEntity() == null || event.getEntity().getName() == null) {
            return;
        }
        if (this.entries.size() >= MAX_ENTRIES) {
            this.entries.remove(0);
        }
        this.entries.add(new Entry(event.getEntity().getName()));
    };

    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.entries.clear();
            return;
        }
        long now = System.currentTimeMillis();
        this.entries.removeIf(entry -> now - entry.createdAt >= LIFETIME);
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI || this.entries.isEmpty()) {
            return;
        }
        double height = this.entries.size() * (HEIGHT + 4.0) - 4.0;
        if (this.autoPosition.wo()) {
            this.position.atg.x = event.getScaledResolution().getScaledWidth() - WIDTH - 5.0;
            this.position.atg.y = 24.0;
            this.position.apP = this.position.atg;
        }
        if (this.position.aHe.x != WIDTH || this.position.aHe.y != height) {
            if (this.autoPosition.wo()) {
                this.position.aQX = new Vector2d(WIDTH, height);
                this.position.aHe = this.position.aQX;
            } else {
                this.position.n(new Vector2d(WIDTH, height));
            }
        }
        long now = System.currentTimeMillis();
        for (int i = 0; i < this.entries.size(); ++i) {
            Entry entry = this.entries.get(i);
            long age = now - entry.createdAt;
            float fade = Math.min(1.0F, Math.min(age / 120.0F, (LIFETIME - age) / 500.0F));
            double y = this.position.apP.y + i * (HEIGHT + 4.0);
            RenderUtil.roundedRectangle(this.position.apP.x, y, WIDTH, HEIGHT, 5.0,
                    new Color(12, 14, 18, (int)(185 * fade)));
            RenderUtil.roundedRectangle(this.position.apP.x + 3.0, y + 4.0, 3.0, HEIGHT - 8.0, 1.5,
                    new Color(this.rz().rA().getRed(), this.rz().rA().getGreen(), this.rz().rA().getBlue(), (int)(255 * fade)));
            LABEL_FONT.a("KILLED", this.position.apP.x + 11.0, y + 4.0, withAlpha(LABEL, fade));
            NAME_FONT.a(entry.victim, this.position.apP.x + 11.0, y + 11.0, withAlpha(Color.WHITE, fade));
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.entries.clear();

    private static int withAlpha(Color color, float alpha) {
        return (Math.max(0, Math.min(255, (int)(255 * alpha))) << 24) | (color.getRGB() & 0xFFFFFF);
    }

    @Override
    public void onDisable() {
        this.entries.clear();
    }

    private static final class Entry {
        private final String victim;
        private final long createdAt = System.currentTimeMillis();

        private Entry(String victim) {
            this.victim = victim;
        }
    }
}