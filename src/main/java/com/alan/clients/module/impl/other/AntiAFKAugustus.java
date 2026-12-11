package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.settings.GameSettings;

/**
 * AntiAFK，移植自 Augustus：
 * 玩家一段时间没有输入后，按 前进/后退/左移/右移 轮流走一小段，偶尔跳一下，避免被踢出 AFK。
 * 活动判定用按键与视角变化，任一变化就重置空闲计时。
 */
@ModuleInfo(aliases = {"AntiAFK - Augustus"}, description = "空闲时自动走动防踢（移植自 Augustus）", category = Category.MOVEMENT)
public final class AntiAFKAugustus extends Module {

    private final NumberValue afkDelay = new NumberValue("AFK Delay (ticks)", this, 500.0, 50.0, 2000.0, 10.0);
    private final NumberValue moveDelay = new NumberValue("Move Delay (ticks)", this, 250.0, 20.0, 1000.0, 10.0);
    private final NumberValue moveDuration = new NumberValue("Move Duration (ticks)", this, 15.0, 2.0, 50.0, 1.0);
    private final BooleanValue move = new BooleanValue("Move", this, true);
    private final BooleanValue jump = new BooleanValue("Jump", this, true);
    private final BooleanValue inInventory = new BooleanValue("In Inventory", this, false);
    // 参考的 OnlyIfAfk：仅在“已经空闲满指定时长”后才开始走动防踢，避免刚进服就乱动
    private final BooleanValue onlyIfAfk = new BooleanValue("Only If AFK", this, false);
    private final NumberValue delayToStartAfterAfk = new NumberValue("Delay To Start After AFK (ms)", this, 10000.0, 0.0, 20000.0, 500.0);

    private int idleTicks;
    private int moveTimer;
    private int moveDirectionIndex;
    private boolean moving;
    private long afkSince;
    private float lastYaw;
    private float lastPitch;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        boolean active = GameSettings.isKeyDown(aEg.gameSettings.keyBindForward)
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindBack)
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindLeft)
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindRight)
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindJump)
                || GameSettings.isKeyDown(aEg.gameSettings.keyBindSneak)
                || aEg.thePlayer.pl != this.lastYaw
                || aEg.thePlayer.rotationPitch != this.lastPitch;
        this.lastYaw = aEg.thePlayer.pl;
        this.lastPitch = aEg.thePlayer.rotationPitch;
        if (active) {
            this.idleTicks = 0;
            this.moveTimer = 0;
            this.moving = false;
            this.afkSince = 0L;
            return;
        }
        long now = System.currentTimeMillis();
        ++this.idleTicks;
        if (this.idleTicks < this.afkDelay.wo().intValue()) {
            return;
        }
        if (this.afkSince == 0L) {
            this.afkSince = now;
        }
        // OnlyIfAfk：达到 AFK 判定后还要再等 Delay To Start After AFK 毫秒，期间不动
        if (this.onlyIfAfk.wo()
                && now - this.afkSince < this.delayToStartAfterAfk.wo().longValue()) {
            return;
        }
        if (!this.inInventory.wo() && aEg.currentScreen != null) {
            return;
        }

        ++this.moveTimer;
        int delay = this.moveDelay.wo().intValue();
        int cycle = delay + this.moveDuration.wo().intValue();
        if (this.moveTimer >= cycle) {
            ++this.moveDirectionIndex;
            this.moveTimer = 0;
            this.moving = false;
        } else if (this.moveTimer == delay) {
            this.moving = true;
        }

        if (this.jump.wo() && aEg.thePlayer.onGround && this.idleTicks % this.afkDelay.wo().intValue() == 0) {
            aEg.thePlayer.movementInput.jump = true;
        }
        if (this.moving && this.move.wo()) {
            int dir = this.moveDirectionIndex % 4;
            if (dir == 0) {
                aEg.thePlayer.movementInput.moveForward = 1.0F;
                aEg.thePlayer.movementInput.moveStrafe = 0.0F;
            } else if (dir == 1) {
                aEg.thePlayer.movementInput.moveForward = -1.0F;
                aEg.thePlayer.movementInput.moveStrafe = 0.0F;
            } else if (dir == 2) {
                aEg.thePlayer.movementInput.moveForward = 0.0F;
                aEg.thePlayer.movementInput.moveStrafe = 1.0F;
            } else {
                aEg.thePlayer.movementInput.moveForward = 0.0F;
                aEg.thePlayer.movementInput.moveStrafe = -1.0F;
            }
        }
    };

    @Override
    public void onEnable() {
        this.idleTicks = 0;
        this.moveTimer = 0;
        this.moveDirectionIndex = 0;
        this.moving = false;
        this.afkSince = 0L;
    }
}
