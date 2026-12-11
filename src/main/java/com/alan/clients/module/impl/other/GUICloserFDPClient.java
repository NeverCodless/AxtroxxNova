package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.world.IWorldNameable;

import java.lang.reflect.Field;

/**
 * GUICloser，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 容器界面打开一段时间后自动关闭，用来对付反挂机菜单和服务端强弹的 GUI。
 * 支持按标题正则过滤（Matches = 完全匹配，Contains = 包含）。
 * 本 jar 里 GuiChest.lowerChestInventory 是 private，标题读取用一次性反射 + 类名兜底。
 */
@ModuleInfo(aliases = {"GUICloser - FDPClient"}, description = "自动关闭容器界面（移植自 FDPClient）", category = Category.PLAYER)
public final class GUICloserFDPClient extends Module {

    private final NumberValue delay = new NumberValue("Delay", this, 200.0, 0.0, 5000.0, 25.0);
    private final BooleanValue includeInventory = new BooleanValue("Include Inventory", this, false);
    private final BooleanValue printTitle = new BooleanValue("Print Title", this, false);
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("All")).add(new SubMode("Matches")).add(new SubMode("Contains"))
            .setDefault("All");
    private final StringValue filter = new StringValue("Filter", this, "");

    private static Field chestInventoryField;
    private static boolean chestFieldChecked;

    private long openAt = -1L;
    private String cachedFilter;
    private java.util.regex.Pattern[] cachedPatterns;
    private String[] cachedRaw;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        GuiScreen screen = aEg.currentScreen;
        boolean target = screen instanceof GuiContainer
                && (this.includeInventory.wo() || !(screen instanceof GuiInventory));
        if (!target) {
            this.openAt = -1L;
            return;
        }
        long now = System.currentTimeMillis();
        if (this.openAt < 0L) {
            this.openAt = now;
            return;
        }
        if (now - this.openAt < this.delay.wo().longValue()) {
            return;
        }
        String title = title(screen);
        if (!"All".equals(this.mode.wo().getName()) && !this.titleMatches(title)) {
            return;
        }
        if (this.printTitle.wo()) {
            ChatUtil.b("§3Closed screen: §7" + title);
        }
        aEg.displayGuiScreen(null);
        this.openAt = -1L;
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.openAt = -1L;

    private boolean titleMatches(String title) {
        String filter = this.filter.wo();
        // 按 filter 字符串缓存编译好的正则，避免延迟到期后每 tick 重编译
        if (!filter.equals(this.cachedFilter)) {
            this.cachedFilter = filter;
            java.util.List<java.util.regex.Pattern> pats = new java.util.ArrayList<>();
            java.util.List<String> raws = new java.util.ArrayList<>();
            for (String raw : filter.split("[,\\n]")) {
                String pattern = raw.trim();
                if (pattern.isEmpty()) {
                    continue;
                }
                raws.add(pattern);
                try {
                    pats.add(java.util.regex.Pattern.compile(pattern, java.util.regex.Pattern.CASE_INSENSITIVE));
                } catch (Exception exception) {
                    pats.add(null);
                }
            }
            this.cachedPatterns = pats.toArray(new java.util.regex.Pattern[0]);
            this.cachedRaw = raws.toArray(new String[0]);
        }
        if (this.cachedPatterns.length == 0) {
            return true;
        }
        boolean matchesMode = "Matches".equals(this.mode.wo().getName());
        for (int i = 0; i < this.cachedPatterns.length; i++) {
            java.util.regex.Pattern pattern = this.cachedPatterns[i];
            boolean matches = pattern != null
                    ? (matchesMode ? pattern.matcher(title).matches() : pattern.matcher(title).find())
                    : title.toLowerCase().contains(this.cachedRaw[i].toLowerCase());
            if (matches) {
                return true;
            }
        }
        return false;
    }

    private static String title(GuiScreen screen) {
        if (screen instanceof GuiChest) {
            Field field = chestField();
            if (field != null) {
                try {
                    Object inventory = field.get(((GuiChest) (screen)));
                    if (inventory instanceof IWorldNameable && ((IWorldNameable) (inventory)).getDisplayName() != null) {
                        String text = ((IWorldNameable) (inventory)).getDisplayName().getUnformattedText();
                        if (text != null && !text.isEmpty()) {
                            return text;
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return screen.getClass().getSimpleName();
    }

    private static Field chestField() {
        if (!chestFieldChecked) {
            chestFieldChecked = true;
            try {
                Field field = GuiChest.class.getDeclaredField("lowerChestInventory");
                field.setAccessible(true);
                chestInventoryField = field;
            } catch (Throwable ignored) {
                chestInventoryField = null;
            }
        }
        return chestInventoryField;
    }

    @Override
    public void onEnable() {
        this.openAt = -1L;
    }

    @Override
    public void onDisable() {
        this.openAt = -1L;
    }
}