package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.Mode;
import com.alan.clients.value.impl.NumberValue;

/**
 * Tower，移植自 RavenB4：
 * 独立入口驱动已移植的 Scaffold tower 实现；关闭时恢复 Scaffold 原 tower 模式。
 */
@ModuleInfo(aliases = {"Tower - RavenB4"}, description = "垂直塔搭（移植自 RavenB4）", category = Category.PLAYER)
public final class TowerRavenB4 extends Module {

    private static final String[] MODES = {"Normal", "Vanilla", "Watchdog", "Vulcan", "Matrix", "Legit"};

    private final NumberValue mode = new NumberValue("Mode", this, 0.0, 0.0, MODES.length - 1, 1.0);

    private Scaffold scaffold;
    private boolean enabledScaffold;
    private String previousTower;
    private String appliedTower;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.scaffold == null) {
            this.scaffold = this.e(Scaffold.class);
        }
        if (this.scaffold == null || !this.scaffold.isEnabled()) {
            this.toggle();
            return;
        }
        this.applyTowerMode();
    };

    private void applyTowerMode() {
        String wanted = MODES[Math.min(MODES.length - 1, this.mode.wo().intValue())];
        if (wanted.equals(this.appliedTower)) {
            return;
        }
        for (Mode<?> candidate : this.scaffold.tower.getModes()) {
            if (candidate.getName().equals(wanted)) {
                this.scaffold.tower.update(candidate);
                this.appliedTower = wanted;
                return;
            }
        }
    }

    private void restoreTowerMode(String name) {
        if (name == null) {
            return;
        }
        for (Mode<?> candidate : this.scaffold.tower.getModes()) {
            if (candidate.getName().equals(name)) {
                this.scaffold.tower.update(candidate);
                return;
            }
        }
    }

    @Override
    public void onEnable() {
        this.scaffold = this.e(Scaffold.class);
        if (this.scaffold == null || aEg.thePlayer == null) {
            ChatUtil.d("Tower requires Scaffold.");
            this.toggle();
            return;
        }
        this.previousTower = this.scaffold.tower.wo().getName();
        this.enabledScaffold = !this.scaffold.isEnabled();
        if (this.enabledScaffold) {
            this.scaffold.setEnabled(true);
        }
        this.appliedTower = null;
        this.applyTowerMode();
    }

    @Override
    public void onDisable() {
        if (this.scaffold != null) {
            this.restoreTowerMode(this.previousTower);
            if (this.enabledScaffold) {
                this.scaffold.setEnabled(false);
            }
        }
        this.enabledScaffold = false;
        this.previousTower = null;
        this.appliedTower = null;
    }
}
