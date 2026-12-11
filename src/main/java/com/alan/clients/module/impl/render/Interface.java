package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.ModuleToggleEvent;
import com.alan.clients.newevent.impl.other.ServerJoinEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.Value;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.ui.theme.Themes;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.math.MathUtil;
import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.module.impl.render.InterfaceModeValue;
import com.alan.clients.module.impl.render.ModulesToShowModeValue;
import com.alan.clients.module.impl.render.InformationTypeModeValue;
import com.alan.clients.module.impl.render.interfaces.ArrayListEntry;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.Generated;
import rip.vantage.commons.util.time.StopWatch;

@ModuleInfo(aliases = "module.render.interface.name", description = "module.render.interface.description", category = Category.RENDER, autoEnabled = true)
public final class Interface extends Module {
    private static final Comparator<ArrayListEntry> WIDTH_ORDER =
            Comparator.comparingDouble(var0 -> -var0.getNameWidth() - var0.getTagWidth());
    private String lastShowMode = "";
    private int cachedBackgroundAlpha = Integer.MIN_VALUE;
    private Color backgroundColor;
    private final ModeValue mode = new InterfaceModeValue(this, "Mode", this);
    private final ModeValue modulesToShow = new ModulesToShowModeValue(this, "Modules to Show", this);
    public BooleanValue suffix = new BooleanValue("Suffix", this, true);
    public BooleanValue lowercase = new BooleanValue("Lowercase", this, false);
    public BooleanValue removeSpaces = new BooleanValue("Remove Spaces", this, false);
    public BooleanValue aoc = new BooleanValue("Shaders", this, false);
    public BooleanValue toggleNotifications = new BooleanValue("Toggle Notifications", this, false);
    private final NumberValue blurRadius = new NumberValue("Blur Radius", this, 12, 1, 30, 1);
    private final NumberValue blurCompression = new NumberValue("Blur Compression", this, 3.0, 1.0, 10.0, 0.1);
    private final NumberValue bloomRadius = new NumberValue("Bloom Radius", this, 14, 1, 30, 1);
    private final NumberValue bloomCompression = new NumberValue("Bloom Compression", this, 2.0, 1.0, 10.0, 0.1);
    private final NumberValue backgroundAlpha = new NumberValue("Background Alpha", this, 110, 0, 255, 1);
    private final NumberValue roundingRadius = new NumberValue("Rounding Radius", this, 5, 0, 20, 0.5);
    private List<ArrayListEntry> allEntries = new ArrayList<>();
    private List<ArrayListEntry> activeEntries = new ArrayList<>();
    private ModeValue informationType = new InformationTypeModeValue(this, "Information Type", this);
    private final StopWatch animationStopWatch = new StopWatch();
    private final StopWatch preUpdateStopWatch = new StopWatch();
    public Font widthComparator = FontManager.MAIN.a(20, FontWeight.MEDIUM);
    public float moduleSpacing = 12.0F;
    public float edgeOffset;
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.rebuildEntries();
    @EventLink
    public final Listener<ServerJoinEvent> onServerJoin = var1 -> this.rebuildEntries();
    @EventLink
    public final Listener<ModuleToggleEvent> onModuleToggle = var1 -> {
        if (this.toggleNotifications.wo()) {
            NotificationComponent.recordModuleToggle(var1.getModule(), var1.getModule().isEnabled());
        }
    };
    StopWatch nameUpdateStopWatch = new StopWatch();
    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = var1 -> {
        // 列表维护放主线程同步做：activeEntries/allEntries 会被渲染线程读取，
        // 原来丢进共享线程池等于两个线程并发写同一条 HUD 状态（animationTime/position），
        // 还会被池里的写盘任务卡住导致 HUD 滞后。898 个模块过滤+排序每 tick 一次，耗时可忽略。
        int backgroundAlpha = this.aoc.wo() ? this.getBackgroundAlpha() : 150;
        if (backgroundAlpha != this.cachedBackgroundAlpha) {
            this.cachedBackgroundAlpha = backgroundAlpha;
            this.backgroundColor = new Color(0, 0, 0, backgroundAlpha);
        }
        Themes.c(this.backgroundColor);
        boolean layoutDirty = false;
        if (this.nameUpdateStopWatch.T(15000L)) {
            this.updateEntryNames();
            this.nameUpdateStopWatch.aX();
            layoutDirty = true;
        }

        this.preUpdateStopWatch.aX();

        for (ArrayListEntry zc : this.activeEntries) {
            if (zc.animationTime != 0.0F) {
                for (Value value : zc.getModule().getValues()) {
                    if (value instanceof ModeValue) {
                        String s = ((ModeValue)value).wo().getName();
                        if ("Bloxd".equalsIgnoreCase(s)) {
                            zc.an("Blocks");
                        } else {
                            zc.an(s);
                        }
                        break;
                    }

                    zc.an("");
                }
            }
        }

        String showMode = this.modulesToShow.wo().getName();
        if (!showMode.equals(this.lastShowMode)) {
            this.lastShowMode = showMode;
            layoutDirty = true;
        }
        if ("Only bound".equals(showMode)) {
            // 绑定变更没有独立事件，维持该模式下每 tick 重建，避免解绑后条目滞留。
            layoutDirty = true;
        }
        for (ArrayListEntry entry : this.allEntries) {
            layoutDirty |= entry.consumeLayoutDirty();
        }
        if (layoutDirty) {
            this.createArrayList();
        }
    };
    @EventLink
    public final Listener<Render2DEvent> onRender2D = var1 -> {
        // 模式名比较提到循环外：原实现每个条目每帧都做一次字符串 equals
        float speedDivisor = this.mode.wo().getName().equals("Classic") ? 10.0F : 100.0F;
        for (ArrayListEntry zcx : this.allEntries) {
            if (zcx.getModule().isEnabled()) {
                zcx.animationTime = Math.min(zcx.animationTime + (float)this.animationStopWatch.getElapsedTime() / speedDivisor, 10.0F);
            } else {
                zcx.animationTime = Math.max(zcx.animationTime - (float)this.animationStopWatch.getElapsedTime() / speedDivisor, 0.0F);
            }
        }

        float f1 = var1.getScaledResolution().getScaledWidth();
        float cursorY = 0.0F;
        // 整帧只读一次计时；原来每个条目要调 2~3 次 getElapsedTime
        float lerpFactor = 0.015F * (float)this.animationStopWatch.getElapsedTime();

        for (ArrayListEntry zc : this.activeEntries) {
            if (zc.animationTime != 0.0F) {
                // 原地改 targetPosition：常驻 HUD 每帧 new Vector2d 是持续垃圾；
                // 吸附分支改成复制数值，避免 position/targetPosition 变成同一个对象
                double targetX = f1 - zc.getNameWidth() - zc.getTagWidth();
                double targetY = cursorY;
                if (!zc.getModule().isEnabled() && zc.animationTime < 10.0F) {
                    targetX = f1 + zc.getNameWidth() + zc.getTagWidth();
                } else {
                    cursorY += this.moduleSpacing;
                }

                targetX -= this.edgeOffset;
                targetY += this.edgeOffset;
                zc.targetPosition.x = targetX;
                zc.targetPosition.y = targetY;
                if (!(Math.abs(zc.getPosition().getX() - targetX) > 0.5) && !(Math.abs(zc.getPosition().getY() - targetY) > 0.5) && (zc.animationTime == 0.0F || zc.animationTime == 10.0F)) {
                    zc.position.x = targetX;
                    zc.position.y = targetY;
                } else {
                    zc.position.x = MathUtil.m(zc.position.x, targetX, lerpFactor);
                    zc.position.y = MathUtil.m(zc.position.y, targetY, lerpFactor);
                }
            }
        }

        this.animationStopWatch.aX();
    };

    public Interface() {
        this.rebuildEntries();
    }

    public void rebuildEntries() {
        this.allEntries.clear();
        Client.a
            .g()
            .getAll()
            .stream()
            .sorted(Comparator.comparingDouble(var1 -> -this.widthComparator.getStringWidth(var1.getName())))
            .forEach(var1 -> this.allEntries.add(new ArrayListEntry(var1)));
        this.updateEntryNames();
        this.createArrayList();
    }

    public void createArrayList() {
        this.activeEntries.clear();
        for (ArrayListEntry entry : this.allEntries) {
            if (entry.shouldShow(this)) {
                this.activeEntries.add(entry);
            }
        }
        this.activeEntries.sort(WIDTH_ORDER);
    }

    public void updateEntryNames() {
        for (ArrayListEntry zc : this.allEntries) {
            zc.setTranslatedName(zc.getModule().getName());
        }
    }

    public int getBlurRadius() {
        return this.blurRadius.wo().intValue();
    }

    public float getBlurCompression() {
        return this.blurCompression.wo().floatValue();
    }

    public int getBloomRadius() {
        return this.bloomRadius.wo().intValue();
    }

    public float getBloomCompression() {
        return this.bloomCompression.wo().floatValue();
    }

    public int getBackgroundAlpha() {
        return this.backgroundAlpha.wo().intValue();
    }

    public double getRoundingRadius() {
        return this.roundingRadius.wo().doubleValue();
    }

    @Generated
    public ModeValue getMode() {
        return this.mode;
    }

    @Generated
    public ModeValue getModulesToShow() {
        return this.modulesToShow;
    }

    @Generated
    public BooleanValue getSuffix() {
        return this.suffix;
    }

    @Generated
    public BooleanValue getLowercase() {
        return this.lowercase;
    }

    @Generated
    public BooleanValue getRemoveSpaces() {
        return this.removeSpaces;
    }

    @Generated
    public BooleanValue getShaders() {
        return this.aoc;
    }

    @Generated
    public BooleanValue getToggleNotifications() {
        return this.toggleNotifications;
    }

    @Generated
    public List<ArrayListEntry> getAllEntries() {
        return this.allEntries;
    }

    @Generated
    public List<ArrayListEntry> getActiveEntries() {
        return this.activeEntries;
    }

    @Generated
    public ModeValue getInformationType() {
        return this.informationType;
    }

    @Generated
    public StopWatch getAnimationStopWatch() {
        return this.animationStopWatch;
    }

    @Generated
    public StopWatch getPreUpdateStopWatch() {
        return this.preUpdateStopWatch;
    }

    @Generated
    public Font getWidthComparator() {
        return this.widthComparator;
    }

    @Generated
    public float getModuleSpacing() {
        return this.moduleSpacing;
    }

    @Generated
    public float getEdgeOffset() {
        return this.edgeOffset;
    }

    @Generated
    public Listener<WorldChangeEvent> getOnWorldChange() {
        return this.onWorldChange;
    }

    @Generated
    public Listener<ServerJoinEvent> getOnServerJoin() {
        return this.onServerJoin;
    }

    @Generated
    public Listener<ModuleToggleEvent> getOnModuleToggle() {
        return this.onModuleToggle;
    }

    @Generated
    public StopWatch getNameUpdateStopWatch() {
        return this.nameUpdateStopWatch;
    }

    @Generated
    public Listener<PreUpdateEvent> getOnPreUpdate() {
        return this.onPreUpdate;
    }

    @Generated
    public Listener<Render2DEvent> getOnRender2D() {
        return this.onRender2D;
    }

    @Generated
    public void setSuffix(BooleanValue suffix) {
        this.suffix = suffix;
    }

    @Generated
    public void setLowercase(BooleanValue lowercase) {
        this.lowercase = lowercase;
    }

    @Generated
    public void setRemoveSpaces(BooleanValue removeSpaces) {
        this.removeSpaces = removeSpaces;
    }

    @Generated
    public void setShaders(BooleanValue booleanValue) {
        this.aoc = booleanValue;
    }

    @Generated
    public void setToggleNotifications(BooleanValue toggleNotifications) {
        this.toggleNotifications = toggleNotifications;
    }

    @Generated
    public void setAllEntries(List<ArrayListEntry> var1) {
        this.allEntries = var1;
    }

    @Generated
    public void setActiveEntries(List<ArrayListEntry> var1) {
        this.activeEntries = var1;
    }

    @Generated
    public void setInformationType(ModeValue modeValue) {
        this.informationType = modeValue;
    }

    @Generated
    public void setWidthComparator(Font var1) {
        this.widthComparator = var1;
    }

    @Generated
    public void setNameUpdateStopWatch(StopWatch var1) {
        this.nameUpdateStopWatch = var1;
    }

    @Generated
    public void n(float var1) {
        this.moduleSpacing = var1;
    }

    @Generated
    public void setEdgeOffset(float var1) {
        this.edgeOffset = var1;
    }

    private static void snapToTarget(ArrayListEntry var0) {
        var0.position = var0.targetPosition;
    }
}
