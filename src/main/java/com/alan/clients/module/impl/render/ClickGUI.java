package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.GuiKeyEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.ui.click.styled.StyledClickGui;
import com.alan.clients.ui.click.styled.screens.ExpoClickGui;
import com.alan.clients.ui.click.styled.screens.LiquidBounceClickGui;
import com.alan.clients.ui.click.styled.screens.LoftilyClickGui;
import com.alan.clients.ui.click.styled.screens.MyauClickGui;
import com.alan.clients.ui.click.styled.screens.OnyxClickGui;
import com.alan.clients.ui.click.styled.screens.RavenClickGui;
import com.alan.clients.ui.click.styled.screens.VapeClickGui;
import com.alan.clients.ui.click.styled.screens.ZenClickGui;
import com.alan.clients.util.shader.ShaderQueueType;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import org.lwjgl.input.Keyboard;
import rip.vantage.commons.util.time.StopWatch;

@ModuleInfo(aliases = "module.render.clickgui.name", description = "module.render.clickgui.description", category = Category.RENDER, keyBind = 54)
public final class ClickGUI extends Module {
    private final StopWatch openStopWatch = new StopWatch();
    public final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Modern")).add(new SubMode("Dropdown"))
            .add(new SubMode("Vape")).add(new SubMode("LiquidBounce"))
            .add(new SubMode("Zen")).add(new SubMode("Raven")).add(new SubMode("Myau"))
            .add(new SubMode("Onyx")).add(new SubMode("Expo")).add(new SubMode("Loftily"))
            .add(new SubMode("Vision"))
            .setDefault("Modern");

    @EventLink(value = 3)
    public final Listener<Render2DEvent> onRender2D = var1 -> {
        String current = this.mode.wo().getName();
        if (current.equals("Modern")) {
            this.b(ShaderQueueType.REGULAR, 2).c(() -> Client.a.getStandardClickGUI().cj());
            this.b(ShaderQueueType.BLOOM, 3).c(() -> Client.a.getStandardClickGUI().ci());
        } else if (current.equals("Dropdown")) {
            this.b(ShaderQueueType.REGULAR, 2).c(() -> Client.a.z().cj());
            this.b(ShaderQueueType.BLOOM, 3).c(() -> Client.a.z().ci());
        }
    };

    @EventLink
    public final Listener<GuiKeyEvent> onGuiKey = var1 -> {
        if (this.openStopWatch.T(50L)) {
            // 只在客户端自己的界面上用该键关闭；否则在聊天/背包里按同一键会误关界面
            if (var1.cO() == this.getKey() && this.isClientScreen(aEg.currentScreen)) {
                aEg.displayGuiScreen(null);
                if (aEg.currentScreen == null) {
                    aEg.Av();
                }
            }
        }
    };

    private static boolean isClientScreen(net.minecraft.client.gui.GuiScreen screen) {
        return screen instanceof com.alan.clients.ui.click.standard.AxtroxxClickGUI
                || screen instanceof com.alan.clients.ui.click.dropdown.DropdownClickGUI
                || screen instanceof StyledClickGui
                || screen instanceof com.alan.clients.ui.vision.VisionClickGui;
    }

    public ClickGUI() {
    }

    @Override
    public void onEnable() {
        String current = this.mode.wo().getName();
        switch (current) {
            case "Modern": aEg.displayGuiScreen(Client.a.getStandardClickGUI()); break;
            case "Dropdown": aEg.displayGuiScreen(Client.a.z()); break;
            case "Vape": aEg.displayGuiScreen(new VapeClickGui(this::disableSelf)); break;
            case "LiquidBounce": aEg.displayGuiScreen(new LiquidBounceClickGui(this::disableSelf)); break;
            case "Zen": aEg.displayGuiScreen(new ZenClickGui(this::disableSelf)); break;
            case "Raven": aEg.displayGuiScreen(new RavenClickGui(this::disableSelf)); break;
            case "Myau": aEg.displayGuiScreen(new MyauClickGui(this::disableSelf)); break;
            case "Onyx": aEg.displayGuiScreen(new OnyxClickGui(this::disableSelf)); break;
            case "Expo": aEg.displayGuiScreen(new ExpoClickGui(this::disableSelf)); break;
            case "Loftily": aEg.displayGuiScreen(new LoftilyClickGui(this::disableSelf)); break;
            case "Vision": aEg.displayGuiScreen(new com.alan.clients.ui.vision.VisionClickGui(this::disableSelf)); break;
            default: {
            
                break;
            }
        }
        this.openStopWatch.aX();
    }

    private void disableSelf() {
        if (this.isEnabled()) {
            this.setEnabled(false);
        }
    }

    @Override
    public void onDisable() {
        // 被按键/其它模块（如 Panic）直接关闭时，界面还开着的也要一起收掉，
        // 否则会留下一个没有监听器的“空壳”界面
        if (aEg.currentScreen instanceof StyledClickGui
                || aEg.currentScreen instanceof com.alan.clients.ui.click.standard.AxtroxxClickGUI
                || aEg.currentScreen instanceof com.alan.clients.ui.click.dropdown.DropdownClickGUI
                || aEg.currentScreen instanceof com.alan.clients.ui.vision.VisionClickGui) {
            aEg.displayGuiScreen(null);
        }
        aEg.Av();
        Keyboard.enableRepeatEvents(false);
        Client.a.e().c(Client.a.getStandardClickGUI());
        Client.a.e().c(Client.a.z());
        // 未登录/未初始化 latest 配置时 getConfigfile() 为 null；快照在主线程生成，后台只写盘。
        com.alan.clients.util.file.config.ConfigFile configfile = Client.a.getConfigManager().getConfigfile();
        if (configfile != null) {
            final com.google.gson.JsonObject snapshot = configfile.snapshot();
            configfile.writeAsync(snapshot);
        }
    }
}
