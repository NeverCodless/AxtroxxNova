package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.NetworkUtil;
import com.alan.clients.util.ThreadUtil;
import java.net.URLEncoder;
import java.util.Locale;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import net.minecraft.event.HoverEvent.Action;
import net.minecraft.event.HoverEvent;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.c;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.s;
import org.json.JSONArray;

@ModuleInfo(aliases = "module.other.translator.name", description = "Translates your chat, might not work with some VPNs", category = Category.RENDER)
public class Translator extends Module {
    Executor translatorThread = Executors.newFixedThreadPool(1, ThreadUtil.daemon("Axtroxx-Translator"));
    private final ModeValue mode = new ModeValue("Mode", this).add(new SubMode("Delay")).add(new SubMode("Resend")).setDefault("Delay");
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var1 -> {
        if (aEg.theWorld != null && aEg.thePlayer != null) {
            Packet packet = var1.getPacket();
            if (packet instanceof c) {
                String s = ((c)packet).getChatComponent().getFormattedText();
                if (s.contains("\n")) {
                    return;
                }

                {
                    String s1 = this.mode.wo().getName();
                    switch (s1) {
                        case "Delay":
                            var1.setCancelled();
                            this.translate(s);
                            return;
                        case "Resend":
                            break;
                        default:
                            return;
                    }
                }

                this.translate(s);
            }
        }
    };

    public Translator() {
    }

    public void translate(String var1) {
        this.translatorThread
            .execute(
                () -> {
                    final String sxx;
                    final String s1;
                    try {
                        JSONArray jsonarray = new JSONArray(
                            NetworkUtil.requestLine("https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=en&dt=t&q=" + URLEncoder.encode(var1), "GET")
                        );
                        sxx = jsonarray.getJSONArray(0).getJSONArray(0).getString(0);
                        s1 = new Locale(jsonarray.getString(2)).getDisplayLanguage(Locale.ENGLISH);
                    } catch (Throwable ignored) {
                        // 网络/解析失败直接放弃这一条，不能让线程池里冒未捕获异常
                        return;
                    }
                    // 聊天组件与界面配置都在主线程构建和追加，避免跨线程改 GuiNewChat
                    MainThreadUtil.run(() -> {
                        if (aEg.thePlayer == null) {
                            return;
                        }
                        s sx = new s(sxx);
                        if (!sxx.equals(var1)) {
                            sx.appendText(" ");
                            s sxx2 = new s(this.rz().getChatAccentColor() + "[T]");
                            ChatStyle chatstyle = new ChatStyle();
                            chatstyle.setChatHoverEvent(new HoverEvent(Action.SHOW_TEXT, new s("Translated from " + s1 + "\n" + var1)));
                            sxx2.setChatStyle(chatstyle);
                            sx.appendSibling(sxx2);
                        }
                        aEg.thePlayer.addChatMessage(sx);
                    });
                }
            );
    }
}
