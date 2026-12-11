package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.vision.VisionClickGui;

/** ClickGUI - Vision：打开 Nova Vision 独立视觉系统的 ClickGUI。 */
@ModuleInfo(aliases = {"ClickGUI - Vision"}, description = "Nova Vision 独立 ClickGUI", category = Category.RENDER)
public final class ClickGuiVision extends Module {

    @Override
    public void onEnable() {
        ClickGUI main = this.e(ClickGUI.class);
        if (main != null && main.isEnabled()) {
            main.setEnabled(false);
        }
        aEg.displayGuiScreen(new VisionClickGui(() -> {
            if (this.isEnabled()) {
                this.setEnabled(false);
            }
        }));
    }

    @Override
    public void onDisable() {
        if (aEg.currentScreen instanceof VisionClickGui) {
            aEg.displayGuiScreen(null);
        }
        // 快照在主线程生成，后台线程不再读取模块值。
        com.alan.clients.util.file.config.ConfigFile configfile = Client.a.getConfigManager().getConfigfile();
        if (configfile != null) {
            final com.google.gson.JsonObject snapshot = configfile.snapshot();
            configfile.writeAsync(snapshot);
        }
    }
}
