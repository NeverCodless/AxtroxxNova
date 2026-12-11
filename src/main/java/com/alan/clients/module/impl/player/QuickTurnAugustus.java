package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BoundsNumberValue;

/**
 * QuickTurn，移植自 Augustus：
 * 一键转身——按下后立即在真实视角上叠加配置的偏航/俯仰（默认 180°，即向后转），然后本模块自关（一次性动作）。
 * 参考实现挂在鼠标移动事件上、用“计算鼠标增量”的方式实现平滑转身；Nova 无鼠标增量事件，
 * 这里在 onEnable 直接改实角（player.pl / rotationPitch / rotationYawHead），键位触发即生效、无需等鼠标移动。
 * 因只改一次实角，自关后不会回退；不影响后续手动转视角。
 */
@ModuleInfo(aliases = {"QuickTurn - Augustus"}, description = "一键转身（移植自 Augustus）", category = Category.PLAYER)
public final class QuickTurnAugustus extends Module {

    private final BoundsNumberValue yawOffset = new BoundsNumberValue("Yaw Offset", this, 180.0, 180.0, -190.0, 190.0, 1.0);
    private final BoundsNumberValue pitchOffset = new BoundsNumberValue("Pitch Offset", this, 0.0, 0.0, -90.0, 90.0, 1.0);

    @Override
    public void onEnable() {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.setEnabled(false);
            return;
        }
        float yaw = aEg.thePlayer.pl + this.yawOffset.wv().floatValue();
        float pitch = aEg.thePlayer.rotationPitch + this.pitchOffset.wv().floatValue();
        if (pitch > 90.0F) {
            pitch = 90.0F;
        } else if (pitch < -90.0F) {
            pitch = -90.0F;
        }
        yaw %= 360.0F;
        // 一次性动作：把视角转到目标角度后不再复位（复位会让“转身”被立刻撤销），属设计语义
        // 同时改头部朝向，避免身体转过去但模型头还朝旧的
        aEg.thePlayer.pl = yaw;
        aEg.thePlayer.rotationPitch = pitch;
        aEg.thePlayer.rotationYawHead = yaw;
        // 一次性动作，做完即关，避免常驻
        this.setEnabled(false);
    }
}
