package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.gui.GuiChat;
import org.lwjgl.input.Keyboard;

/**
 * ContainerWalk，移植自 Spicy：
 * 开背包/箱子等界面（聊天除外）时用方向键转视角，配合 InvMove 实现开界面走位。
 * Spicy 挂 Render2D 按帧转（60fps × 3°/帧），这里改挂 PreUpdate 按 tick 转，
 * 默认速度按 20tps 换算成 6°/tick、4°/tick，手感接近原版。
 */
@ModuleInfo(aliases = {"ContainerWalk - Spicy"}, description = "开界面时方向键转视角（移植自 Spicy）", category = Category.MOVEMENT)
public final class ContainerWalkSpicy extends Module {

    private final NumberValue yawSpeed = new NumberValue("Yaw Speed", this, 6.0, 1.0, 20.0, 1.0);
    private final NumberValue pitchSpeed = new NumberValue("Pitch Speed", this, 4.0, 1.0, 20.0, 1.0);

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 聊天界面必须让方向键留给光标和输入法
        if (aEg.currentScreen == null || aEg.currentScreen instanceof GuiChat) {
            return;
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_LEFT)) {
            aEg.thePlayer.pl -= this.yawSpeed.wo().floatValue();
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_RIGHT)) {
            aEg.thePlayer.pl += this.yawSpeed.wo().floatValue();
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_UP)) {
            aEg.thePlayer.rotationPitch -= this.pitchSpeed.wo().floatValue();
        }
        if (Keyboard.isKeyDown(Keyboard.KEY_DOWN)) {
            aEg.thePlayer.rotationPitch += this.pitchSpeed.wo().floatValue();
        }
        // 直写视角不受原版相机钳制，手动限制在上下 90° 内，避免翻面
        aEg.thePlayer.rotationPitch = Math.max(-90.0F, Math.min(90.0F, aEg.thePlayer.rotationPitch));
    };
}