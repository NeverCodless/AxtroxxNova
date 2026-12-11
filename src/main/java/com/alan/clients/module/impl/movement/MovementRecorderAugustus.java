package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.MovementInput;

/**
 * MovementRecorder，移植自 Augustus（内存版）：
 * Record 模式把每 tick 的移动输入（前后/左右/跳/潜行/疾跑）与视角（yaw/pitch）记进内存帧表；
 * Replay 模式按序把这些输入回灌到 movementInput 和视角，复现一段走位（同地形下确定性复现）。
 * 原版落盘成 json 数据集、按周边方块签名自动匹配回放、Timer 调速，未复刻（无文件子系统），
 * 这里用内存帧表 + 可选 Loop 循环；换世界/重启清空。
 */
@ModuleInfo(aliases = {"MovementRecorder - Augustus"}, description = "记录/回放移动输入（移植自 Augustus，内存版）", category = Category.MOVEMENT)
public final class MovementRecorderAugustus extends Module {

    private static final int MAX_FRAMES = 60000;

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Record"))
            .add(new SubMode("Replay"))
            .setDefault("Record");
    private final BooleanValue loop = new BooleanValue("Loop", this, false);
    private final BooleanValue onlyMoving = new BooleanValue("Only While Moving", this, false);

    private final List<Frame> frames = new ArrayList<>();
    private int index;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        MovementInput input = aEg.thePlayer.movementInput;
        if (input == null) {
            return;
        }
        if (this.mode.wo().getName().equals("Record")) {
            this.record(input);
        } else {
            this.replay(input);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    private void record(MovementInput input) {
        if (this.frames.size() >= MAX_FRAMES) {
            return;
        }
        if (this.onlyMoving.wo()
                && input.moveForward == 0.0F && input.moveStrafe == 0.0F && !input.jump && !input.sneak) {
            return;
        }
        Frame frame = new Frame();
        frame.yaw = aEg.thePlayer.pl;
        frame.pitch = aEg.thePlayer.rotationPitch;
        frame.forward = input.moveForward;
        frame.strafe = input.moveStrafe;
        frame.jump = input.jump;
        frame.sneak = input.sneak;
        frame.sprint = aEg.thePlayer.isSprinting();
        this.frames.add(frame);
    }

    private void replay(MovementInput input) {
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
        Frame frame = this.frames.get(this.index++);
        aEg.thePlayer.pl = frame.yaw;
        aEg.thePlayer.rotationPitch = frame.pitch;
        input.moveForward = frame.forward;
        input.moveStrafe = frame.strafe;
        input.jump = frame.jump;
        input.sneak = frame.sneak;
        aEg.thePlayer.setSprinting(frame.sprint);
    }

    @Override
    public void onEnable() {
        this.index = 0;
        this.frames.clear();
    }

    @Override
    public void onDisable() {
        this.reset();
    }

    private void reset() {
        this.index = 0;
    }

    /** 一帧输入/视角快照（Java 8 兼容，不用 record）。 */
    private static final class Frame {
        float yaw;
        float pitch;
        float forward;
        float strafe;
        boolean jump;
        boolean sneak;
        boolean sprint;
    }
}
