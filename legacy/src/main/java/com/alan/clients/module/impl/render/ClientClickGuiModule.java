package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.ui.click.styled.StyledClickGui;

/**
 * 各客户端 ClickGUI 入口模块的公共底座：开启即打开对应风格界面，关闭时收尾。
 * 具体样式由子类传入的工厂决定，不在这里做任何视觉逻辑。
 */
public abstract class ClientClickGuiModule extends Module {

    protected interface ScreenFactory {
        StyledClickGui create(Runnable onClose);
    }

    private final ScreenFactory factory;

    protected ClientClickGuiModule(ScreenFactory factory) {
        this.factory = factory;
    }

    @Override
    public void onEnable() {
        // 从主 ClickGUI 里点开客户端界面时，先把主界面模块关掉，避免两个 GUI 状态互相打架
        ClickGUI main = this.e(ClickGUI.class);
        if (main != null && main.isEnabled()) {
            main.setEnabled(false);
        }
        aEg.displayGuiScreen(this.factory.create(() -> {
            if (this.isEnabled()) {
                this.setEnabled(false);
            }
        }));
    }

    @Override
    public void onDisable() {
        if (aEg.currentScreen instanceof StyledClickGui) {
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
