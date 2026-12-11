package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.component.impl.render.NotificationComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

import java.util.ArrayList;
import java.util.List;

/**
 * AutoDisable，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 被服务器拉回（S08）/死亡/换世界时自动关闭一组「高风险」模块并提示，
 * 避免反作弊继续记录。模块列表用逗号分隔的名字配置（按别名匹配）。
 * 包事件在 Netty 线程，只置 pending 标记，真正的关闭在主线程 PreUpdate 执行。
 */
@ModuleInfo(aliases = {"AutoDisable - AirClient"}, description = "被拉回/死亡时自动关模块（移植自 AirClient）", category = Category.PLAYER)
public final class AutoDisableAirClient extends Module {

    private final BooleanValue onFlag = new BooleanValue("On Flag", this, true);
    private final BooleanValue onWorldChange = new BooleanValue("On World Change", this, false);
    private final BooleanValue onDeath = new BooleanValue("On Death", this, false);
    private final ModeValue warn = new ModeValue("Warn", this)
            .add(new SubMode("Chat")).add(new SubMode("Notification"))
            .setDefault("Chat");
    private final StringValue modules = new StringValue("Modules", this, "KillAura,Scaffold,Flight,Speed");

    private volatile String pendingReason;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (this.onFlag.wo() && event.getPacket() instanceof S08PacketPlayerPosLook) {
            this.pendingReason = "flagged";
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorld = event -> {
        // 先清掉上个服务器残留的 pending，避免开局误关
        this.pendingReason = null;
        if (this.onWorldChange.wo()) {
            this.pendingReason = "world changed";
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.onDeath.wo() && aEg.thePlayer.isDead) {
            this.pendingReason = "deaths";
        }
        String reason = this.pendingReason;
        if (reason == null) {
            return;
        }
        this.pendingReason = null;
        this.disable(reason);
    };

    private void disable(String reason) {
        List<Module> enabled = new ArrayList<>();
        String[] tokens = this.modules.wo().split(",");
        for (Module module : Client.a.g().getAll()) {
            if (module == this || !module.isEnabled()) {
                continue;
            }
            for (String token : tokens) {
                String name = token.trim();
                if (name.isEmpty()) {
                    continue;
                }
                if (matches(module, name)) {
                    enabled.add(module);
                    break;
                }
            }
        }
        if (enabled.isEmpty()) {
            return;
        }
        for (Module module : enabled) {
            module.setEnabled(false);
        }
        if ("Notification".equals(this.warn.wo().getName())) {
            NotificationComponent.e("AutoDisable", "Modules disabled: " + reason);
        } else {
            ChatUtil.b("§eModules have been disabled due to §c%s", reason);
        }
    }

    private static boolean matches(Module module, String name) {
        if (module.getName().equalsIgnoreCase(name)) {
            return true;
        }
        for (String alias : module.getAliases()) {
            if (alias.equalsIgnoreCase(name)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void onEnable() {
        this.pendingReason = null;
    }

    @Override
    public void onDisable() {
        this.pendingReason = null;
    }
}