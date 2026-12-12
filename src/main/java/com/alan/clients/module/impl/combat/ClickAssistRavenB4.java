package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MouseButtonEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.AWTException;
import java.awt.HeadlessException;
import java.awt.Robot;
import java.awt.event.InputEvent;
import java.util.ArrayDeque;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemAxe;
import org.lwjgl.input.Mouse;

/**
 * ClickAssist，移植自 RavenB4：
 * 用 AWT Robot 在按下鼠标时补一次 release+press，把一次物理点击变成双击；
 * 左右键独立概率，支持武器/目标/方块/右键 CPS>5/创造模式过滤。
 * 本项目 MouseButtonEvent 只报按下，Robot 补的那一次在下一 tick 释放。
 * macOS 未授予辅助功能权限时 Robot 会失败，模块自动关闭。
 */
@ModuleInfo(aliases = {"ClickAssist - RavenB4"}, description = "鼠标双击辅助（移植自 RavenB4）", category = Category.COMBAT)
public final class ClickAssistRavenB4 extends Module {

    private final BooleanValue disableInCreative = new BooleanValue("Disable in creative", this, true);
    private final BooleanValue leftClick = new BooleanValue("Left click", this, true);
    private final NumberValue chanceLeft = new NumberValue("Chance left", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue weaponOnly = new BooleanValue("Weapon only", this, true);
    private final BooleanValue onlyWhileTargeting = new BooleanValue("Only while targeting", this, true);
    private final BooleanValue rightClick = new BooleanValue("Right click", this, true);
    private final NumberValue chanceRight = new NumberValue("Chance right", this, 100.0, 0.0, 100.0, 1.0);
    private final BooleanValue blocksOnly = new BooleanValue("Blocks only", this, false);
    private final BooleanValue above5Cps = new BooleanValue("Above 5 cps", this, false);

    private final ArrayDeque<Long> rightClicks = new ArrayDeque<>();
    private Robot robot;
    private int activeButton = -1;

    @Override
    public void onEnable() {
        try {
            this.robot = new Robot();
        } catch (AWTException | HeadlessException error) {
            this.robot = null;
            this.setEnabled(false);
        }
    }

    @EventLink
    public final Listener<MouseButtonEvent> onMouseButton = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.robot == null || aEg.currentScreen != null) {
            return;
        }
        // MouseButtonEvent 传原始键号 0/1；之前按 LWJGL 的 100+ 编码减 100，导致永远判成非法键
        int button = event.cW();
        if ((button != 0 && button != 1) || !Mouse.isButtonDown(button) || this.activeButton != -1) {
            return;
        }
        if (this.disableInCreative.wo() && aEg.thePlayer.capabilities.isCreativeMode) {
            return;
        }
        if (button == 0) {
            if (!this.leftClick.wo() || this.weaponOnly.wo() && !this.holdingWeapon()
                    || this.onlyWhileTargeting.wo() && (aEg.objectMouseOver == null
                    || !(aEg.objectMouseOver.entityHit instanceof EntityLivingBase))) {
                return;
            }
            if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chanceLeft.wo().doubleValue()) {
                return;
            }
        } else {
            if (!this.rightClick.wo()) {
                return;
            }
            net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
            if (this.blocksOnly.wo() && (held == null || !(held.getItem() instanceof ItemBlock))) {
                return;
            }
            long now = System.currentTimeMillis();
            while (!this.rightClicks.isEmpty() && now - this.rightClicks.peekFirst() > 1000L) {
                this.rightClicks.removeFirst();
            }
            if (this.above5Cps.wo() && this.rightClicks.size() <= 5) {
                return;
            }
            this.rightClicks.addLast(now);
            if (ThreadLocalRandom.current().nextDouble(100.0) >= this.chanceRight.wo().doubleValue()) {
                return;
            }
        }
        int mask = button == 0 ? InputEvent.BUTTON1_MASK : InputEvent.BUTTON3_MASK;
        this.robot.mouseRelease(mask);
        this.robot.mousePress(mask);
        this.activeButton = button;
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.activeButton == -1 || this.robot == null) {
            return;
        }
        int mask = this.activeButton == 0 ? InputEvent.BUTTON1_MASK : InputEvent.BUTTON3_MASK;
        this.robot.mouseRelease(mask);
        this.activeButton = -1;
    };

    private boolean holdingWeapon() {
        net.minecraft.item.ItemStack held = aEg.thePlayer.getHeldItem();
        return held != null && (held.getItem() instanceof ItemSword || held.getItem() instanceof ItemAxe);
    }

    @Override
    public void onDisable() {
        if (this.robot != null && this.activeButton != -1) {
            this.robot.mouseRelease(this.activeButton == 0 ? InputEvent.BUTTON1_MASK : InputEvent.BUTTON3_MASK);
        }
        this.activeButton = -1;
        this.robot = null;
        this.rightClicks.clear();
    }
}