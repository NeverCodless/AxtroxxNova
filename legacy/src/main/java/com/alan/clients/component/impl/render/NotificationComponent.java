package com.alan.clients.component.impl.render;

import com.alan.clients.component.Component;
import com.alan.clients.module.Module;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

/** Slinky 风格堆叠 Toast，保留原有 NotificationComponent.a/e 调用 API。 */
public class NotificationComponent extends Component {
    private static final int MAX_NOTES = 10;
    private static final int MAX_VISIBLE = 5;
    private static final double X = 5.0;
    private static final double Y = 5.0;
    private static final double HEIGHT = 34.0;
    private static final double SPACING = 6.0;
    private static final Font TITLE_FONT = FontManager.MAIN.a(15, FontWeight.BOLD);
    private static final Font BODY_FONT = FontManager.MAIN.a(14, FontWeight.LIGHT);
    private static final Color MUTED_TEXT = new Color(180, 188, 198);
    private static final List<Note> notes = new ArrayList<>();
    private static String lastEnabledName = "";
    private static String lastDisabledName = "";
    private static int enabledCount;
    private static int disabledCount;

    @EventLink(value = 4)
    public final Listener<PreMotionEvent> onPreMotion = var0 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        long now = System.currentTimeMillis();
        notes.removeIf(note -> now - note.createdAt >= note.duration);
        if (enabledCount > 0) {
            addNote("Toggled", enabledCount == 1 ? lastEnabledName + " on" : "Enabled " + enabledCount + " mods", 2000);
            enabledCount = 0;
        }
        if (disabledCount > 0) {
            addNote("Toggled", disabledCount == 1 ? lastDisabledName + " off" : "Disabled " + disabledCount + " mods", 2000);
            disabledCount = 0;
        }
    };

    public static void recordModuleToggle(Module module, boolean enabled) {
        if (aEg == null) {
            return;
        }
        if (!aEg.isCallingFromMinecraftThread()) {
            aEg.addScheduledTask(() -> recordModuleToggle(module, enabled));
            return;
        }
        if (enabled) {
            lastEnabledName = module.getName();
            ++enabledCount;
        } else {
            lastDisabledName = module.getName();
            ++disabledCount;
        }
    }

    @EventLink(value = 4)
    public final Listener<Render2DEvent> onRender2D = var1 -> {
        if (notes.isEmpty() || aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        int visible = Math.min(MAX_VISIBLE, notes.size());
        for (int i = 0; i < visible; ++i) {
            Note note = notes.get(i);
            long elapsed = now - note.createdAt;
            if (elapsed >= note.duration) {
                continue;
            }
            float fadeIn = Math.min(1.0F, elapsed / 150.0F);
            float fadeOut = Math.min(1.0F, (note.duration - elapsed) / 400.0F);
            float alpha = Math.max(0.0F, Math.min(fadeIn, fadeOut));
            float ease = 1.0F - (float)Math.pow(1.0F - Math.min(1.0F, elapsed / 250.0), 3.0);
            double x = X - (1.0F - ease) * (note.width + 12.0);
            double y = Y + i * (HEIGHT + SPACING);
            Color background = new Color(12, 14, 18, (int)(190.0F * alpha));
            Color accent = withAlpha(this.rz().rA(), (int)(255.0F * alpha));
            RenderUtil.roundedRectangle(x, y, note.width, HEIGHT, 7.0, background);
            RenderUtil.roundedRectangle(x + 4.0, y + 5.0, 4.0, HEIGHT - 10.0, 2.0, accent);
            TITLE_FONT.b(note.title, x + 14.0, y + 4.0, withAlpha(Color.WHITE, (int)(255.0F * alpha)).getRGB());
            BODY_FONT.b(note.message, x + 14.0, y + 18.0, withAlpha(MUTED_TEXT, (int)(255.0F * alpha)).getRGB());
            float remaining = Math.max(0.0F, Math.min(1.0F, (note.duration - elapsed) / (float)note.duration));
            RenderUtil.d(x + 14.0, y + HEIGHT - 3.0, (note.width - 20.0) * remaining, 1.5,
                    new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), (int)(160.0F * alpha)));
        }
    };

    @EventLink(value = 4)
    public final Listener<WorldChangeEvent> onWorldChange = var0 -> notes.clear();

    public NotificationComponent() {
    }

    public static void e(String var0, String var1) {
        a(var0, var1, 3000);
    }

    public static void a(String var0, String var1, Integer duration) {
        if (aEg == null) {
            return;
        }
        if (aEg.isCallingFromMinecraftThread()) {
            addNote(var0, var1, duration);
        } else {
            aEg.addScheduledTask(() -> addNote(var0, var1, duration));
        }
    }

    private static void addNote(String title, String message, int duration) {
        if (notes.size() >= MAX_NOTES) {
            notes.remove(0);
        }
        double maxWidth = Math.max(140.0, Math.min(320.0, aEg.jY.getScaledWidth() - 10.0));
        double width = Math.min(maxWidth, Math.max(180.0,
                Math.max(TITLE_FONT.getStringWidth(title), BODY_FONT.getStringWidth(message)) + 28.0));
        String fittedTitle = fitText(title, TITLE_FONT, width - 28.0);
        String fittedMessage = fitText(message, BODY_FONT, width - 28.0);
        notes.add(new Note(fittedTitle, fittedMessage, Math.max(500, duration), width));
    }

    private static String fitText(String text, Font font, double maxWidth) {
        if (font.getStringWidth(text) <= maxWidth) {
            return text;
        }
        StringBuilder fitted = new StringBuilder();
        for (int i = 0; i < text.length(); ++i) {
            char character = text.charAt(i);
            if (font.getStringWidth(fitted.toString() + character + "…") > maxWidth) {
                break;
            }
            fitted.append(character);
        }
        return fitted.append("…").toString();
    }

    private static Color withAlpha(Color color, int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, alpha)));
    }

    private static final class Note {
        private final String title;
        private final String message;
        private final long createdAt = System.currentTimeMillis();
        private final int duration;
        private final double width;

        private Note(String title, String message, int duration, double width) {
            this.title = title;
            this.message = message;
            this.duration = duration;
            this.width = width;
        }
    }
}
