package com.alan.clients.component.impl.player;

import com.alan.clients.component.Component;
import com.alan.clients.component.impl.player.RotationComponent;
import com.alan.clients.component.impl.player.rotationcomponent.MovementFix;
import com.alan.clients.module.impl.movement.Speed;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.motion.StrafeEvent;
import com.alan.clients.util.player.MoveUtil;
import com.alan.clients.util.vector.Vector2f;
import com.alan.clients.component.impl.player.BadPacketsComponent;
import net.minecraft.potion.Potion;

public class WatchdogJumpComponent extends Component {
    private boolean gC = false;
    private boolean gD = false;
    /** 记录本组件是否把 crd 置真；只有自己写过才复位，避免覆盖其它模块的取值 */
    private boolean appliedCrd;
    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = var1 -> {
        Scaffold scaffold = this.e(Scaffold.class);
        if (scaffold == null || aEg.thePlayer == null) {
            this.resetCrd();
            return;
        }
        // "Watchdog Fast" 不是任何已注册的疾跑模式名（Scaffold.sprint 只有 Watchdog Jump / Watchdog Prediction / Watchdog 等），
        // 之前的死比较没有任何效果，删掉以免误导
        if (scaffold.sprint.wo().getName().equals("Watchdog Jump")) {
            if (this.gD
                && !aEg.gameSettings.keyBindJump.isKeyDown()
                && this.e(Scaffold.class).isEnabled()
                && !this.e(Speed.class).isEnabled()
                && MoveUtil.isMoving()) {
                if (aEg.thePlayer.isPotionActive(Potion.moveSpeed)) {
                    MoveUtil.strafe(-0.1);
                } else {
                    MoveUtil.strafe(-0.1);
                }

                aEg.thePlayer.crd = true;
                this.appliedCrd = true;
                RotationComponent.d(false);
                RotationComponent.setRotations(
                    new Vector2f((float)(aEg.thePlayer.pl - 99.99999999999999 + (Math.random() - 0.5) * 3.0), 86.0F), 10.0, MovementFix.OFF
                );
                this.e(Speed.class).isEnabled();
                this.gD = false;
                this.gC = true;
            } else if (!aEg.gameSettings.keyBindJump.isKeyDown() && this.gC && !this.e(Speed.class).isEnabled() && MoveUtil.isMoving()) {
                if (this.e(Speed.class).isEnabled()) {
                    if (aEg.thePlayer.isPotionActive(Potion.moveSpeed)) {
                        MoveUtil.strafe(-0.03);
                    } else {
                        MoveUtil.strafe(-0.03);
                    }
                }

                if (!this.e(Speed.class).isEnabled() && !BadPacketsComponent.bad(false, false, false, true, false)) {
                    this.e(Scaffold.class).placeOffset = this.e(Scaffold.class).placeOffset.v(0.0, -1.0, 0.0);
                }

                aEg.thePlayer.crd = true;
                this.appliedCrd = true;
                this.gC = false;
            }

            if (!this.e(Scaffold.class).isEnabled() || aEg.thePlayer.Zl < 2) {
                this.gD = false;
            }

            if (aEg.gameSettings.keyBindJump.isKeyDown() && scaffold.isEnabled()) {
                this.gD = true;
            }
        } else {
            // 疾跑模式被切走/Scaffold 关闭：复位本组件写过的 crd，否则会永久禁止自动下蹲/掉落
            this.resetCrd();
        }
    };

    private void resetCrd() {
        this.gC = false;
        this.gD = false;
        if (this.appliedCrd) {
            this.appliedCrd = false;
            if (aEg.thePlayer != null) {
                aEg.thePlayer.crd = false;
            }
        }
    }
    @EventLink
    public final Listener<StrafeEvent> onStrafe = var1 -> {
        if (this.gD
            && !aEg.gameSettings.keyBindJump.isKeyDown()
            && this.e(Scaffold.class).isEnabled()
            && !this.e(Speed.class).isEnabled()
            && MoveUtil.isMoving()) {
            aEg.Az();
        }
    };

    public WatchdogJumpComponent() {
    }
}
