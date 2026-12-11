package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.StringValue;
import net.minecraft.util.IChatComponent;

/**
 * NickHider，移植自 Myau：
 * 在聊天栏把本地玩家名替换成自定义别名。
 * 直接在聊天组件的原文上就地替换，不重建组件，避免丢掉点击/悬停事件。
 */
@ModuleInfo(aliases = {"NickHider"}, description = "聊天栏隐藏自己的名字（移植自 Myau）", category = Category.RENDER)
public final class NickHider extends Module {

    private final StringValue alias = new StringValue("Name", this, "You");

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        // 此版本 jar 的聊天包是 net.minecraft.network.play.server.c
        if (!(event.getPacket() instanceof net.minecraft.network.play.server.c)) {
            return;
        }
        String myName = aEg.thePlayer.getName();
        String replacement = this.alias.wo();
        if (myName == null || myName.isEmpty() || replacement == null || replacement.isEmpty()
                || myName.equals(replacement)) {
            return;
        }
        IChatComponent component = ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent();
        if (component != null) {
            this.replaceInPlace(component, myName, replacement);
        }
    };

    /** 递归替换：聊天文本可能被服务端拆成多个 sibling，逐个处理才能全替换。 */
    private void replaceInPlace(IChatComponent component, String name, String replacement) {
        if (component instanceof net.minecraft.util.s) {
            if (((net.minecraft.util.s) (component)).XS != null && ((net.minecraft.util.s) (component)).XS.contains(name)) {
                ((net.minecraft.util.s) (component)).XS = ((net.minecraft.util.s) (component)).XS.replace(name, replacement);
            }
        }
        for (IChatComponent sibling : component.getSiblings()) {
            if (sibling != null) {
                this.replaceInPlace(sibling, name, replacement);
            }
        }
    }

    /** Tab 列表里自己的那一行也换成别名；玩家列表刷新后会自动再写一次。 */
    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.getNetHandler() == null) {
            return;
        }
        String myName = aEg.thePlayer.getName();
        String replacement = this.alias.wo();
        if (myName == null || replacement == null || replacement.isEmpty() || myName.equals(replacement)) {
            return;
        }
        for (net.minecraft.client.network.NetworkPlayerInfo info : aEg.getNetHandler().getPlayerInfoMap()) {
            if (info == null || info.getGameProfile() == null
                    || !myName.equals(info.getGameProfile().getName())) {
                continue;
            }
            IChatComponent display = info.getDisplayName();
            if (display == null || !replacement.equals(display.getUnformattedText())) {
                info.setDisplayName(new net.minecraft.util.s(replacement));
            }
        }
    };

    @Override
    public void onDisable() {
        if (aEg.thePlayer == null || aEg.getNetHandler() == null) {
            return;
        }
        String myName = aEg.thePlayer.getName();
        for (net.minecraft.client.network.NetworkPlayerInfo info : aEg.getNetHandler().getPlayerInfoMap()) {
            if (info != null && info.getGameProfile() != null && myName.equals(info.getGameProfile().getName())
                    && info.getDisplayName() != null) {
                info.setDisplayName(null);
            }
        }
    }
}
