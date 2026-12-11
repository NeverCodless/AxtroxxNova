package com.alan.clients.module.impl.player;

import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import java.util.ArrayList;
import java.util.List;

/**
 * RotationRecorder，移植自 Augustus（内存简化版）：
 * Record 记录每 tick 的视角（yaw=`pl`、pitch）到内存帧表；Replay 按序通过 RotationComponent
 * 以 `Speed` 重新施加这些旋转（带 movementFix，模拟真实转身曲线）。
 * 与 MovementRecorder（回灌 movementInput+原始视角）不同，本模块只走旋转系统，用来复现/测试转身行为。
 * 原版落盘为 json 数据集 + Bezier 旋转引擎 + 目标/命中筛选，未复刻。
 */
@ModuleInfo(aliases = {"RotationRecorder - Augustus"}, description = "记录/回放视角旋转（移植自 Augustus，内存版）", category = Category.PLAYER)
public final class RotationRecorderAugustus extends Module {

    private static final int MAX_FRAMES = 60000;

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Record"))
            .add(new SubMode("Replay"))
            .setDefault("Record");
    private final NumberValue speed = new NumberValue("Speed", this, 180.0, 5.0, 180.0, 5.0);
    private final BooleanValue loop = new BooleanValue("Loop", this, false);
    private final BooleanValue onlyOnClick = new BooleanValue("Only On Click", this, false);

    private final List<Angle> frames = new ArrayList<>();
    private int index;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        if (this.mode.wo().getName().equals("Record")) {
            // Only On Click：仅记录按住攻击键时的视角，贴合参考的 onlyonclick
            if (this.frames.size() < MAX_FRAMES
                    && (!this.onlyOnClick.wo() || aEg.gameSettings.cgK.isKeyDown())) {
                this.frames.add(new Angle(aEg.thePlayer.pl, aEg.thePlayer.rotationPitch));
            }
        } else {
            this.replay();
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.index = 0;

    private void replay() {
        if (this.frames.isEmpty()) {
            return;
        }
        if (this.index >= this.frames.size()) {
            if (this.loop.wo()) {
                this.index = 0;
            } else {
                return;
            }
        }
        Angle angle = this.frames.get(this.index++);
        RotationComponent.setRotations(new Vector2f(angle.yaw, angle.pitch),
                this.speed.wo().doubleValue(), MovementFix.NORMAL);
    }

    @Override
    public void onEnable() {
        this.index = 0;
        this.frames.clear();
    }

    @Override
    public void onDisable() {
        this.index = 0;
    }

    /** 一帧视角（Java 8 兼容）。 */
    private static final class Angle {
        final float yaw;
        final float pitch;

        Angle(float yaw, float pitch) {
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }
}
