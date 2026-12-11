package com.alan.clients.ui.click.styled;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.ui.click.styled.theme.ClickGuiThemes;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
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

/**
 * 各客户端风格 ClickGUI 的公共基类：负责命中区域、值控件、滚动、关闭。
 * 子类只决定布局（纵向分类面板 / 窗口卡片），不再各自写一套点击逻辑。
 */
public abstract class StyledClickGui extends GuiScreen {

    protected static final Category[] CATEGORIES = {
            Category.COMBAT, Category.MOVEMENT, Category.PLAYER,
            Category.RENDER, Category.EXPLOIT, Category.GHOST
    };

    protected final ClickGuiTheme theme;
    private final Runnable onClose;

    protected final List<Hit> hits = new ArrayList<>();
    protected final Map<Category, Double> scrolls = new EnumMap<>(Category.class);
    protected Module selected;
    protected Category activeCategory = Category.COMBAT;
    protected String search = "";
    protected boolean searchFocused;

    protected double dragX;
    protected double dragY;
    private double dragStartX;
    private double dragStartY;
    private boolean draggingWindow;
    private Category draggingPanel;
    private double lastPanelMouseX;
    private double lastPanelMouseY;
    protected final Map<Category, double[]> panelOffsets = new EnumMap<>(Category.class);

    private final long openedAt = System.currentTimeMillis();

    protected StyledClickGui(ClickGuiTheme theme, Runnable onClose) {
        this.theme = theme;
        this.onClose = onClose;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        this.hits.clear();
        this.drawBackdrop();
        int designX = (int) (mouseX / this.theme.scale);
        int designY = (int) (mouseY / this.theme.scale);
        // LB NightX 的 0.8235 缩放必须在绘制和命中坐标上同步应用
        org.lwjgl.opengl.GL11.glPushMatrix();
        org.lwjgl.opengl.GL11.glScaled(this.theme.scale, this.theme.scale, 1.0);
        this.layout(designX, designY, this.openProgress());
        org.lwjgl.opengl.GL11.glPopMatrix();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    private double openProgress() {
        double t = Math.min(1.0, (System.currentTimeMillis() - this.openedAt) / 220.0);
        // easeOutCubic
        return 1.0 - Math.pow(1.0 - t, 3.0);
    }

    protected abstract void layout(int mouseX, int mouseY, double progress);

    private void drawBackdrop() {
        int alpha = this.theme.columns ? 110 : 150;
        drawRect(0, 0, this.width, this.height, new Color(0, 0, 0, alpha).getRGB());
    }

    // ---------- 绘制工具 ----------

    protected Font bold(int size) {
        return FontManager.MAIN.a(size, FontWeight.BOLD);
    }

    protected Font regular(int size) {
        return FontManager.MAIN.a(size, FontWeight.REGULAR);
    }

    protected String label(String text) {
        return this.theme.lowercase ? text.toLowerCase() : text;
    }

    protected String categoryName(Category category) {
        String name = category.name().charAt(0) + category.name().substring(1).toLowerCase();
        return this.label(name);
    }

    protected List<Module> modules(Category category) {
        List<Module> list = new ArrayList<>();
        for (Module module : Client.a.g().getAll()) {
            if (module.getModuleInfo() == null || module.getModuleInfo().category() != category) {
                continue;
            }
            if (!this.search.isEmpty()) {
                String query = this.search.toLowerCase();
                if (!module.getName().toLowerCase().contains(query)) {
                    continue;
                }
            }
            list.add(module);
        }
        return list;
    }

    protected double scroll(Category category) {
        return this.scrolls.getOrDefault(category, 0.0);
    }

    protected void setScroll(Category category, double value) {
        this.scrolls.put(category, Math.max(0.0, value));
    }

    protected void addHit(String type, Object payload, double x, double y, double width, double height) {
        this.hits.add(new Hit(type, payload, x, y, width, height));
    }

    protected void drawModuleRow(Module module, double x, double y, double width, double height,
                                 int mouseX, int mouseY, boolean selectedRow) {
        boolean hovered = inside(mouseX, mouseY, x, y, width, height);
        if (module.isEnabled()) {
            drawRect((int) x, (int) y, (int) (x + width), (int) (y + height), this.theme.enabledRow.getRGB());
        } else if (hovered) {
            drawRect((int) x, (int) y, (int) (x + width), (int) (y + height), this.theme.rowHover.getRGB());
        }
        if (selectedRow) {
            drawRect((int) x, (int) y, (int) (x + 1.5), (int) (y + height), this.theme.accent.getRGB());
        }
        int color = module.isEnabled() ? this.theme.accent.getRGB() : this.theme.text.getRGB();
        this.regular(12).a(this.label(module.getName()), x + 4.0, y + height / 2.0 - 3.0, color);
        this.addHit("module", module, x, y, width, height);
    }

    protected void drawValueRows(Module module, double x, double y, double width, int mouseX, int mouseY) {
        double rowY = y;
        for (Value<?> value : module.getValues()) {
            if (!value.isVisible()) {
                continue;
            }
            boolean hovered = inside(mouseX, mouseY, x, rowY, width, 13.0);
            if (hovered) {
                drawRect((int) x, (int) rowY, (int) (x + width), (int) (rowY + 13.0), this.theme.rowHover.getRGB());
            }
            String text;
            if (value instanceof BooleanValue) {
                text = value.getName() + ": " + (((BooleanValue) (value)).wo() ? "ON" : "OFF");
            } else if (value instanceof NumberValue) {
                text = value.getName() + ": " + trim(((NumberValue) (value)).wo().doubleValue());
            } else if (value instanceof ModeValue) {
                text = value.getName() + ": " + ((ModeValue) (value)).wo().getName();
            } else {
                rowY += 13.0;
                continue;
            }
            this.regular(12).a(text, x + 3.0, rowY + 3.0, this.theme.subText.getRGB());
            this.addHit("value", value, x, rowY, width, 13.0);
            rowY += 13.0;
        }
    }

    protected void drawSearchField(double x, double y, double width, int mouseX, int mouseY) {
        drawRect((int) x, (int) y, (int) (x + width), (int) (y + 16.0), this.theme.row.darker().getRGB());
        String text = this.search.isEmpty() ? "Search..." : this.search;
        int color = this.search.isEmpty() ? this.theme.subText.getRGB() : this.theme.text.getRGB();
        this.regular(12).a(text + (this.searchFocused && System.currentTimeMillis() / 500L % 2 == 0 ? "_" : ""),
                x + 4.0, y + 4.0, color);
        this.addHit("search", null, x, y, width, 16.0);
    }

    protected void scissor(double x, double y, double width, double height) {
        ScaledResolution resolution = new ScaledResolution(aEg);
        int guiScale = resolution.getScaleFactor();
        // 设计坐标 → 屏幕像素：GUI 缩放 × 主题缩放；GL 矩阵已按主题缩放，scissor 不会自动跟随
        double factor = guiScale * this.theme.scale;
        int bottom = (int) ((y + height) * factor);
        org.lwjgl.opengl.GL11.glEnable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
        org.lwjgl.opengl.GL11.glScissor((int) (x * factor), aEg.displayHeight - bottom,
                (int) (width * factor), (int) (height * factor));
    }

    protected void endScissor() {
        org.lwjgl.opengl.GL11.glDisable(org.lwjgl.opengl.GL11.GL_SCISSOR_TEST);
    }

    private static String trim(double value) {
        if (value == Math.floor(value)) {
            return String.valueOf((long) value);
        }
        return String.format("%.2f", value);
    }

    protected static boolean inside(int mouseX, int mouseY, double x, double y, double width, double height) {
        return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + height;
    }

    // ---------- 输入 ----------

    @Override
    public void mouseClicked(int mouseX, int mouseY, int mouseButton) {
        int designX = (int) (mouseX / this.theme.scale);
        int designY = (int) (mouseY / this.theme.scale);
        for (int i = this.hits.size() - 1; i >= 0; i--) {
            Hit hit = this.hits.get(i);
            if (!inside(designX, designY, hit.x, hit.y, hit.width, hit.height)) {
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
                case "value": {
                    this.clickValue((Value<?>) hit.payload, designX, hit);
                    return;
                }
                case "category": {
                    this.activeCategory = (Category) hit.payload;
                    return;
                }
                case "search": {
                    this.searchFocused = true;
                    return;
                }
                case "block": {
                    return;
                }
                case "drag": {
                    this.dragStartX = designX - this.dragX;
                    this.dragStartY = designY - this.dragY;
                    this.draggingWindow = true;
                    return;
                }
                case "panelDrag": {
                    this.draggingPanel = (Category) hit.payload;
                    this.lastPanelMouseX = designX;
                    this.lastPanelMouseY = designY;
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

    private void clickValue(Value<?> value, int mouseX, Hit hit) {
        if (value instanceof BooleanValue) {
            ((BooleanValue) (value)).setValueAsObject(!((BooleanValue) (value)).wo());
        } else if (value instanceof ModeValue) {
            List<Mode<?>> modes = ((ModeValue) (value)).getModes();
            if (modes.size() > 1) {
                int index = modes.indexOf(((ModeValue) (value)).wo());
                ((ModeValue) (value)).update(modes.get((index + 1) % modes.size()));
            }
        } else if (value instanceof NumberValue) {
            double min = ((NumberValue) (value)).getMin().doubleValue();
            double max = ((NumberValue) (value)).getMax().doubleValue();
            double step = Math.max(0.01, ((NumberValue) (value)).getDecimalPlaces().doubleValue());
            boolean decrease = mouseX < hit.x + hit.width / 2.0;
            double next = ((NumberValue) (value)).wo().doubleValue() + (decrease ? -step : step);
            if (next > max) {
                next = max;
            }
            if (next < min) {
                next = min;
            }
            ((NumberValue) (value)).setValueAsObject(next);
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        int designX = (int) (mouseX / this.theme.scale);
        int designY = (int) (mouseY / this.theme.scale);
        if (clickedMouseButton == 0) {
            if (this.draggingWindow) {
                this.dragX = designX - this.dragStartX;
                this.dragY = designY - this.dragStartY;
            } else if (this.draggingPanel != null) {
                double[] offset = this.panelOffsets.computeIfAbsent(this.draggingPanel, key -> new double[2]);
                offset[0] += designX - this.lastPanelMouseX;
                offset[1] += designY - this.lastPanelMouseY;
                this.lastPanelMouseX = designX;
                this.lastPanelMouseY = designY;
            }
        }
        super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int state) {
        this.draggingWindow = false;
        this.draggingPanel = null;
        super.mouseReleased(mouseX, mouseY, state);
    }

    @Override
    public void handleMouseInput() {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int mouseX = (int) (Mouse.getEventX() * this.width / aEg.displayWidth / this.theme.scale);
        int mouseY = (int) ((this.height - Mouse.getEventY() * this.height / aEg.displayHeight - 1) / this.theme.scale);
        for (Hit hit : this.hits) {
            if ("scroll".equals(hit.type) && inside(mouseX, mouseY, hit.x, hit.y, hit.width, hit.height)) {
                Category category = (Category) hit.payload;
                this.setScroll(category, this.scroll(category) - Math.signum(wheel) * 2.0);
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

    protected void close() {
        aEg.displayGuiScreen(null);
        if (this.onClose != null) {
            this.onClose.run();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        // 按键关闭、外部 displayGuiScreen(null) 等路径不会经过 close()，
        // 统一在这里回调 onClose（disableSelf 幂等），避免模块卡在开启状态
        if (this.onClose != null) {
            this.onClose.run();
        }
    }

    protected static final class Hit {
        protected final String type;
        protected final Object payload;
        protected final double x;
        protected final double y;
        protected final double width;
        protected final double height;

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
