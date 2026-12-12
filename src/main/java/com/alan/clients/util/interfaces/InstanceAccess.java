package com.alan.clients.util.interfaces;

import com.alan.clients.Client;
import com.alan.clients.component.Component;
import com.alan.clients.module.Module;
import com.alan.clients.ui.click.standard.AxtroxxClickGUI;
import com.google.gson.Gson;
import com.alan.clients.ui.theme.Themes;
import com.alan.clients.util.shader.ShaderRenderQueue;
import com.alan.clients.util.shader.ShaderRenderManager;
import com.alan.clients.util.shader.ShaderQueueType;
import net.minecraft.client.Minecraft;

public interface InstanceAccess {
    Minecraft aEg = Minecraft.getMinecraft();

    default Client rN() {
        return Client.a;
    }

    default ShaderRenderManager u() {
        return this.rN().u();
    }

    default AxtroxxClickGUI getStandardClickGUI() {
        return this.rN().getStandardClickGUI();
    }

    default ShaderRenderQueue b(ShaderQueueType var1) {
        return this.u().a(var1);
    }

    default ShaderRenderQueue b(ShaderQueueType var1, int var2) {
        return this.u().a(var1, var2);
    }

    default <T extends Component> T d(Class<T> type) {
        // 与 e() 同理：启动早期 ComponentManager 可能尚未就绪
        Client client = this.rN();
        if (client == null || client.h() == null) {
            return null;
        }
        return client.h().b(type);
    }

    default Themes rz() {
        return this.rN().getThemeManager().getTheme();
    }

    default <T extends Module> T e(Class<T> type) {
        // 启动早期 / 关闭时 Client 或 ModuleManager 可能尚未就绪，统一返回 null 由调用方判空
        Client client = this.rN();
        if (client == null || client.g() == null) {
            return null;
        }
        return client.g().c(type);
    }

    default Gson A() {
        return this.rN().A();
    }

    default Minecraft rO() {
        return Minecraft.getMinecraft();
    }
}
