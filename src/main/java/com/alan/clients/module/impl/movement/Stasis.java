package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MoveInputEvent;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.network.play.client.C03PacketPlayer;

/**
 * Stasis，移植自 Myau：
 * 开启后在原地悬停，扣住所有位置包（只放行纯视角包），到时间后恢复动量自由落体。
 * 用于空中卡时间/规避击退，落地自动关闭。
 */
@ModuleInfo(aliases = {"Stasis"}, description = "空中悬停（移植自 Myau）", category = Category.MOVEMENT)
public final class Stasis extends Module {

    private final NumberValue holdTicks = new NumberValue("Hold Ticks", this, 45.0, 10.0, 100.0, 1.0);

    private double savedMotionX;
    private double savedMotionY;
    private double savedMotionZ;
    private double savedPosX;
    private double savedPosY;
    private double savedPosZ;
    private boolean positionCaptured;
    private int ticks;
    private boolean released;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.released) {
            // 释放后等落地再关闭，避免在空中关掉留下错位
            if (aEg.thePlayer.onGround && this.ticks > 2) {
                this.setEnabled(false);
            } else {
                this.ticks++;
            }
            return;
        }

        // 只清零动量不够：重力每 tick 仍会把本地位置往下拉，几十 tick 后玩家会陷进方块
        this.holdPosition();

        // 地面上没有悬停意义，直接关掉（前两 tick 留出开启时的余量）
        if (aEg.thePlayer.onGround && this.ticks > 2) {
            this.setEnabled(false);
            return;
        }

        if (++this.ticks >= this.holdTicks.wo().intValue()) {
            this.released = true;
            this.ticks = 0;
            aEg.thePlayer.motionX = this.savedMotionX;
            aEg.thePlayer.motionY = this.savedMotionY;
            aEg.thePlayer.motionZ = this.savedMotionZ;
        }
    };

    @EventLink
    public final Listener<MoveInputEvent> onMoveInput = event -> {
        if (this.released || aEg.thePlayer == null) {
            return;
        }
        event.setForward(0.0F);
        event.setStrafe(0.0F);
        event.setJump(false);
        event.setSneak(false);
    };

    /**
     * 移动解算已经跑完之后再把位置拉回来：只清动量的话每 tick 仍会下沉一截。
     */
    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (!this.released && aEg.thePlayer != null) {
            this.holdPosition();
        }
    };

    private void holdPosition() {
        if (!this.positionCaptured) {
            this.positionCaptured = true;
            this.savedPosX = aEg.thePlayer.posX;
            this.savedPosY = aEg.thePlayer.posY;
            this.savedPosZ = aEg.thePlayer.posZ;
        }
        aEg.thePlayer.setPosition(this.savedPosX, this.savedPosY, this.savedPosZ);
        aEg.thePlayer.motionX = 0.0;
        aEg.thePlayer.motionY = 0.0;
        aEg.thePlayer.motionZ = 0.0;
        // 位置被按住，本地不应该累计摔落距离
        aEg.thePlayer.fallDistance = 0.0F;
    }

    @EventLink
    public final Listener<PacketSendEvent> onPacketSend = event -> {
        if (this.released || aEg.thePlayer == null) {
            return;
        }
        // 只放行纯视角包，位置/位置+视角全部扣住，让服务端认为玩家没动
        if (event.dq() instanceof C03PacketPlayer && !(event.dq() instanceof C03PacketPlayer.C05PacketPlayerLook)) {
            event.setCancelled(true);
        }
    };

    @Override
    public void onEnable() {
        if (aEg.thePlayer != null) {
            this.savedMotionX = aEg.thePlayer.motionX;
            this.savedMotionY = aEg.thePlayer.motionY;
            this.savedMotionZ = aEg.thePlayer.motionZ;
        } else {
            this.savedMotionX = 0.0;
            this.savedMotionY = 0.0;
            this.savedMotionZ = 0.0;
        }
        this.ticks = 0;
        this.released = false;
        this.positionCaptured = false;
    }

    @Override
    public void onDisable() {
        if (aEg.thePlayer != null && !this.released) {
            // 中途关闭时把动量还回去，避免玩家卡在半空完全没有速度
            aEg.thePlayer.motionX = this.savedMotionX;
            aEg.thePlayer.motionY = this.savedMotionY;
            aEg.thePlayer.motionZ = this.savedMotionZ;
        }
        this.ticks = 0;
        this.released = false;
        this.positionCaptured = false;
    }
}
