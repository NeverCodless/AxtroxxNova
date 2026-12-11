package com.alan.clients.ui.vision;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.ColorUtil;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.Value;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

/**
 * Nova Vision 的独立 ClickGUI。
 * 不复用旧 StyledClickGUI：自绘玻璃窗口、左侧图标栏、渐变开关、右侧滑动条设置抽屉。
 */
public final class VisionClickGui extends GuiScreen {

    private static final Category[] CATEGORIES = {
            Category.COMBAT, Category.MOVEMENT, Category.PLAYER,
            Category.RENDER, Category.EXPLOIT, Category.GHOST
    };

    private final Runnable onClose;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<Category, Double> scrolls = new EnumMap<>(Category.class);

    private Category active = Category.COMBAT;
    private Module selected;
    private String search = "";
    private boolean searchFocused;
    private NumberValue draggingSlider;
    private Hit draggingHit;
    private final long openedAt = System.currentTimeMillis();

    public VisionClickGui(Runnable onClose) {
        this.onClose = onClose;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.hits.clear();
        double progress = Math.min(1.0, (System.currentTimeMillis() - this.openedAt) / 180.0);

        // 背景：深色遮罩 + 两团低透明度渐变光，做出氛围但不启用模糊着色器
        drawRect(0, 0, this.width, this.height, VisionTheme.BACKDROP.getRGB());
        RenderUtil.horizontalGradient(0, 0, this.width, this.height / 3.0,
                new Color(94, 234, 212, (int) (14 * progress)), new Color(94, 234, 212, 0));
        RenderUtil.horizontalGradient(0, this.height / 2.0, this.width, this.height / 2.0,
                new Color(167, 139, 250, 0), new Color(167, 139, 250, (int) (16 * progress)));

        double windowWidth = Math.min(620.0, this.width - 40.0);
        double windowHeight = Math.min(380.0, this.height - 40.0);
        double x = (this.width - windowWidth) / 2.0;
        double y = (this.height - windowHeight) / 2.0;

        // 窗口本体 + 顶部渐变条 + 细边框
        RenderUtil.roundedRectangle(x - 1.0, y - 1.0, windowWidth + 2.0, windowHeight + 2.0, 18.0, VisionTheme.BORDER);
        RenderUtil.roundedRectangle(x, y, windowWidth, windowHeight, 18.0, VisionTheme.WINDOW);
        RenderUtil.horizontalGradient(x + 18.0, y, windowWidth - 36.0, 2.0, VisionTheme.ACCENT, VisionTheme.ACCENT_ALT);

        // 标题
        Font bold = FontManager.MAIN.a(18, FontWeight.BOLD);
        Font small = FontManager.MAIN.a(10, FontWeight.BOLD);
        bold.a("NOVA", x + 22.0, y + 20.0, VisionTheme.TEXT.getRGB());
        small.a("V I S I O N", x + 78.0, y + 25.0, VisionTheme.ACCENT.getRGB());

        // 搜索框
        double searchX = x + windowWidth - 246.0;
        double searchY = y + 17.0;
        RenderUtil.roundedRectangle(searchX, searchY, 190.0, 22.0, 11.0, VisionTheme.SURFACE);
        String searchText = this.search.isEmpty() ? "Search modules..." : this.search;
        FontManager.MAIN.a(11, FontWeight.REGULAR).a(
                searchText + (this.searchFocused && System.currentTimeMillis() / 500L % 2 == 0 ? "|" : ""),
                searchX + 10.0, searchY + 7.0,
                this.search.isEmpty() ? VisionTheme.MUTED.getRGB() : VisionTheme.TEXT.getRGB());
        this.add("search", null, searchX, searchY, 190.0, 22.0);

        // 关闭按钮
        double closeX = x + windowWidth - 34.0;
        boolean closeHover = inside(mouseX, mouseY, closeX, y + 17.0, 18.0, 18.0);
        FontManager.MAIN.a(13, FontWeight.BOLD).a("x", closeX + 7.0, y + 20.0,
                closeHover ? VisionTheme.DANGER.getRGB() : VisionTheme.MUTED.getRGB());
        this.add("close", null, closeX, y + 17.0, 18.0, 18.0);

        // 左侧分类栏
        double railX = x + 12.0;
        double railY = y + 64.0;
        RenderUtil.roundedRectangle(railX, railY, 48.0, windowHeight - 80.0, 14.0, VisionTheme.RAIL);
        Font catFont = FontManager.MAIN.a(13, FontWeight.BOLD);
        for (int i = 0; i < CATEGORIES.length; i++) {
            Category category = CATEGORIES[i];
            double by = railY + 8.0 + i * 40.0;
            boolean isActive = category == this.active;
            boolean hover = inside(mouseX, mouseY, railX + 6.0, by, 36.0, 32.0);
            if (isActive || hover) {
                RenderUtil.roundedRectangle(railX + 6.0, by, 36.0, 32.0, 10.0,
                        isActive ? VisionTheme.ACCENT_GLOW : VisionTheme.SURFACE_HOVER);
            }
            if (isActive) {
                RenderUtil.horizontalGradient(railX + 6.0, by + 9.0, 2.0, 14.0, VisionTheme.ACCENT, VisionTheme.ACCENT_ALT);
            }
            catFont.a(category.name().substring(0, 1), railX + 22.0, by + 10.0,
                    isActive ? VisionTheme.ACCENT.getRGB() : VisionTheme.SUBTEXT.getRGB());
            this.add("category", category, railX + 6.0, by, 36.0, 32.0);
        }

        // 内容区
        double contentX = x + 74.0;
        double contentY = y + 64.0;
        double contentWidth = windowWidth - 92.0 - (this.selected != null ? 188.0 : 0.0);
        double contentHeight = windowHeight - 80.0;
        List<Module> modules = this.modules(this.active);
        double cardWidth = (contentWidth - 8.0) / 2.0;
        double cardHeight = 40.0;
        int rows = (int) Math.max(1.0, (contentHeight + 8.0) / (cardHeight + 8.0));
        int perPage = rows * 2;
        double maxScroll = Math.max(0.0, modules.size() - perPage);
        double scroll = Math.min(this.scrolls.getOrDefault(this.active, 0.0), maxScroll);
        this.scrolls.put(this.active, scroll);
        int start = (int) scroll * 2;

        this.scissor(contentX, contentY, contentWidth, contentHeight);
        for (int index = start; index < modules.size(); index++) {
            int slot = index - start;
            if (slot >= perPage) {
                break;
            }
            double cardX = contentX + (slot % 2) * (cardWidth + 8.0);
            double cardY = contentY + (slot / 2) * (cardHeight + 8.0);
            this.drawCard(modules.get(index), cardX, cardY, cardWidth, cardHeight, mouseX, mouseY);
        }
        this.endScissor();
        this.add("scroll", this.active, contentX, contentY, contentWidth, contentHeight);

        // 设置抽屉
        if (this.selected != null) {
            this.drawSettings(x + windowWidth - 182.0, contentY, 170.0, contentHeight, mouseX, mouseY);
        }

        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private void drawCard(Module module, double x, double y, double width, double height, int mouseX, int mouseY) {
        boolean hover = inside(mouseX, mouseY, x, y, width, height);
        Color fill = module.isEnabled() ? VisionTheme.SURFACE_ENABLED
                : hover ? VisionTheme.SURFACE_HOVER : VisionTheme.SURFACE;
        RenderUtil.roundedRectangle(x, y, width, height, 11.0, fill);
        if (module.isEnabled()) {
            RenderUtil.roundedRectangle(x, y, 2.5, height, 1.2, VisionTheme.ACCENT);
        }

        FontManager.MAIN.a(12, FontWeight.BOLD).a(module.getName(), x + 12.0, y + 10.0, VisionTheme.TEXT.getRGB());
        FontManager.MAIN.a(9, FontWeight.REGULAR).a(
                module.getModuleInfo().category().name().toLowerCase(), x + 12.0, y + 24.0, VisionTheme.MUTED.getRGB());

        double toggleX = x + width - 38.0;
        double toggleY = y + height / 2.0 - 6.0;
        RenderUtil.roundedRectangle(toggleX, toggleY, 26.0, 12.0, 6.0,
                module.isEnabled() ? VisionTheme.ACCENT : VisionTheme.TRACK);
        RenderUtil.roundedRectangle(toggleX + (module.isEnabled() ? 14.0 : 2.0), toggleY + 2.0, 8.0, 8.0, 4.0,
                module.isEnabled() ? VisionTheme.WINDOW : VisionTheme.MUTED);

        this.add("module", module, x, y, width, height);
    }

    private void drawSettings(double x, double y, double width, double height, int mouseX, int mouseY) {
        RenderUtil.roundedRectangle(x, y, width, height, 14.0, VisionTheme.WINDOW_TOP);
        RenderUtil.roundedRectangle(x, y, width, 1.5, 1.0, VisionTheme.ACCENT_GLOW);
        FontManager.MAIN.a(12, FontWeight.BOLD).a("SETTINGS", x + 12.0, y + 12.0, VisionTheme.ACCENT.getRGB());
        FontManager.MAIN.a(13, FontWeight.BOLD).a(this.selected.getName(), x + 12.0, y + 26.0, VisionTheme.TEXT.getRGB());
        RenderUtil.d(x + 12.0, y + 44.0, width - 24.0, 1.0, VisionTheme.BORDER);

        double rowY = y + 52.0;
        for (Value<?> value : this.selected.getValues()) {
            if (!value.isVisible()) {
                continue;
            }
            if (value instanceof NumberValue) {
                if (rowY + 28.0 > y + height - 8.0) {
                    break;
                }
                FontManager.MAIN.a(10, FontWeight.BOLD).a(value.getName(), x + 12.0, rowY, VisionTheme.SUBTEXT.getRGB());
                FontManager.MAIN.a(10, FontWeight.BOLD).a(trim(((NumberValue) (value)).wo().doubleValue()),
                        x + width - 34.0, rowY, VisionTheme.ACCENT.getRGB());
                double trackX = x + 12.0;
                double trackY = rowY + 14.0;
                double trackWidth = width - 24.0;
                double min = ((NumberValue) (value)).getMin().doubleValue();
                double max = ((NumberValue) (value)).getMax().doubleValue();
                double ratio = max <= min ? 0.0
                        : (((NumberValue) (value)).wo().doubleValue() - min) / (max - min);
                ratio = Math.max(0.0, Math.min(1.0, ratio));
                RenderUtil.roundedRectangle(trackX, trackY, trackWidth, 3.0, 1.5, VisionTheme.TRACK);
                RenderUtil.horizontalGradient(trackX, trackY, Math.max(2.0, trackWidth * ratio), 3.0,
                        VisionTheme.ACCENT, VisionTheme.ACCENT_ALT);
                RenderUtil.roundedRectangle(trackX + trackWidth * ratio - 2.0, trackY - 3.0, 4.0, 9.0, 2.0, VisionTheme.TEXT);
                this.add("slider", ((NumberValue) (value)), trackX, trackY - 5.0, trackWidth, 13.0);
                rowY += 28.0;
            } else if (value instanceof BooleanValue) {
                if (rowY + 18.0 > y + height - 8.0) {
                    break;
                }
                FontManager.MAIN.a(10, FontWeight.BOLD).a(value.getName(), x + 12.0, rowY + 4.0, VisionTheme.SUBTEXT.getRGB());
                boolean on = ((BooleanValue) (value)).wo();
                RenderUtil.roundedRectangle(x + width - 40.0, rowY + 2.0, 26.0, 12.0, 6.0,
                        on ? VisionTheme.ACCENT : VisionTheme.TRACK);
                RenderUtil.roundedRectangle(x + width - 40.0 + (on ? 14.0 : 2.0), rowY + 4.0, 8.0, 8.0, 4.0,
                        on ? VisionTheme.WINDOW : VisionTheme.MUTED);
                this.add("bool", ((BooleanValue) (value)), x + 8.0, rowY, width - 16.0, 18.0);
                rowY += 19.0;
            } else if (value instanceof ModeValue) {
                if (rowY + 18.0 > y + height - 8.0) {
                    break;
                }
                FontManager.MAIN.a(10, FontWeight.BOLD).a(value.getName(), x + 12.0, rowY + 4.0,
                        VisionTheme.SUBTEXT.getRGB());
                FontManager.MAIN.a(10, FontWeight.BOLD).a(((ModeValue) (value)).wo().getName(),
                        x + width - 14.0 - FontManager.MAIN.a(10, FontWeight.BOLD).getStringWidth(((ModeValue) (value)).wo().getName()),
                        rowY + 4.0, VisionTheme.ACCENT.getRGB());
                this.add("mode", ((ModeValue) (value)), x + 8.0, rowY, width - 16.0, 18.0);
                rowY += 19.0;
            }
        }
    }

    private static String trim(double value) {
        return value == Math.floor(value) ? String.valueOf((long) value) : String.format("%.2f", value);
    }

    private List<Module> modules(Category category) {
        List<Module> list = new ArrayList<>();
        String query = this.search.toLowerCase();
        for (Module module : Client.a.g().getAll()) {
            if (module.getModuleInfo() == null || module.getModuleInfo().category() != category) {
                continue;
            }
            if (!query.isEmpty() && !module.getName().toLowerCase().contains(query)) {
                continue;
            }
            list.add(module);
        }
        return list;
    }

    private void add(String type, Object payload, double x, double y, double width, double height) {
        this.hits.add(new Hit(type, payload, x, y, width, height));
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit hit = this.hits.get(i);
            if (!inside(mouseX, mouseY, hit.x, hit.y, hit.width, hit.height)) {
                continue;
            }
            switch (hit.type) {
                case "module": {
                    Module module = (Module) hit.payload;
                    if (mouseButton == 1) {
                        this.selected = module == this.selected ? null : module;
                    } else {
                        module.toggle();
                        this.selected = module;
                    }
                    return;
                }
                case "category": {
                    this.active = (Category) hit.payload;
                    this.selected = null;
                    return;
                }
                case "search": {
                    this.searchFocused = true;
                    return;
                }
                case "close": {
                    this.close();
                    return;
                }
                case "bool": {
                    BooleanValue value = (BooleanValue) hit.payload;
                    value.setValueAsObject(!value.wo());
                    return;
                }
                case "mode": {
                    ModeValue value = (ModeValue) hit.payload;
                    List<Mode<?>> modes = value.getModes();
                    if (modes.size() > 1) {
                        int index = modes.indexOf(value.wo());
                        value.update(modes.get((index + 1) % modes.size()));
                    }
                    return;
                }
                case "slider": {
                    this.draggingSlider = (NumberValue) hit.payload;
                    this.draggingHit = hit;
                    this.updateSlider(mouseX);
                    return;
                }
                default: {
                
                    break;
                }
            }
        }
        this.searchFocused = false;
        super.mouseClicked(mouseX, mouseY, mouseButton);
    }

    private void updateSlider(int mouseX) {
        if (this.draggingSlider == null || this.draggingHit == null) {
            return;
        }
        double ratio = Math.max(0.0, Math.min(1.0, (mouseX - this.draggingHit.x) / this.draggingHit.width));
        double min = this.draggingSlider.getMin().doubleValue();
        double max = this.draggingSlider.getMax().doubleValue();
        double step = Math.max(0.01, this.draggingSlider.getDecimalPlaces().doubleValue());
        double value = min + (max - min) * ratio;
        value = Math.round(value / step) * step;
        this.draggingSlider.setValueAsObject(value);
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (clickedMouseButton == 0 && this.draggingSlider != null) {
            this.updateSlider(mouseX);
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        this.draggingSlider = null;
        this.draggingHit = null;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int mouseX = Mouse.getEventX() * this.width / aEg.displayWidth;
        int mouseY = this.height - Mouse.getEventY() * this.height / aEg.displayHeight - 1;
        for (Hit hit : this.hits) {
            if ("scroll".equals(hit.type) && inside(mouseX, mouseY, hit.x, hit.y, hit.width, hit.height)) {
                this.scrolls.put((Category) hit.payload,
                        Math.max(0.0, this.scrolls.getOrDefault((Category) hit.payload, 0.0) - Math.signum(wheel) * 2.0));
                return;
            }
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) {
        if (keyCode == Keyboard.KEY_ESCAPE) {
            this.close();
            return;
        }
        if (this.searchFocused) {
            if (keyCode == Keyboard.KEY_BACK && !this.search.isEmpty()) {
                this.search = this.search.substring(0, this.search.length() - 1);
                return;
            }
            if (Character.isLetterOrDigit(typedChar) || typedChar == ' ') {
                this.search += typedChar;
                return;
            }
        }
        super.keyTyped(typedChar, keyCode);
    }

    private void close() {
        aEg.displayGuiScreen(null);
        if (this.onClose != null) {
            this.onClose.run();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        // 按键关闭等路径不经过 close()，这里补一次幂等回调
        if (this.onClose != null) {
            this.onClose.run();
        }
    }

    private static boolean inside(int mouseX, int mouseY, double x, double y, double width, double height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    private void scissor(double x, double y, double width, double height) {
        ScaledResolution resolution = new ScaledResolution(aEg);
        int scale = resolution.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor((int) (x * scale), (int) ((resolution.getScaledHeight() - (y + height)) * scale),
                (int) (width * scale), (int) (height * scale));
    }

    private void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    private static final class Hit {
        private final String type;
        private final Object payload;
        private final double x;
        private final double y;
        private final double width;
        private final double height;

        private Hit(String type, Object payload, double x, double y, double width, double height) {
            this.type = type;
            this.payload = payload;
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
        }
    }
}
