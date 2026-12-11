package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.network.play.server.c;

/**
 * PartySpammer，移植自 Augustus：
 * 批量向在线玩家发送 /party invite，间隔后发送 /party leave；可隐藏含 Party 的聊天提示。
 * 名字需符合 MC 用户名规则（长度 3..16、无 §/#/空格），且排除自己与好友。
 * 聊天隐藏在收包线程直接标记取消；邀请发送在主线程 Tick。
 */
@ModuleInfo(aliases = {"PartySpammer - Augustus"}, description = "批量队伍邀请（移植自 Augustus）", category = Category.PLAYER)
public final class PartySpammerAugustus extends Module {

    private final NumberValue inviteDelay = new NumberValue("Invite Delay", this, 1000.0, 0.0, 4000.0, 1.0);
    private final BooleanValue hidePartyMessage = new BooleanValue("Hide Party Message", this, true);

    private final List<NetworkPlayerInfo> pending = new ArrayList<>();

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.getNetHandler() == null || aEg.thePlayer.isDead) {
            return;
        }
        // 每 tick 复制整个玩家列表没必要：直接读 live map 的规模，真正发送前再按需填充
        if (aEg.getNetHandler().getPlayerInfoMap().size() <= 1) {
            return;
        }
        if (this.pending.isEmpty()) {
            this.pending.addAll(aEg.getNetHandler().getPlayerInfoMap());
        }
        int delay = this.inviteDelay.wo().intValue();
        int inviteInterval = Math.max(1, delay / 50 * 2);
        int leaveInterval = Math.max(1, delay / 50);
        if (aEg.thePlayer.ticksExisted % inviteInterval == 0) {
            this.sendInvite();
        } else if (aEg.thePlayer.ticksExisted % leaveInterval == 0) {
            aEg.thePlayer.sendChatMessage("/party leave");
        }
    };

    private void sendInvite() {
        Iterator<NetworkPlayerInfo> it = this.pending.iterator();
        while (it.hasNext()) {
            NetworkPlayerInfo info = it.next();
            if (info == null || info.getGameProfile() == null) {
                it.remove();
                continue;
            }
            String name = info.getGameProfile().getName();
            if (name == null || !this.validName(name) || name.equals(aEg.thePlayer.getName())
                    || FriendManager.isFriend(name)) {
                it.remove();
                continue;
            }
            aEg.thePlayer.sendChatMessage("/party invite " + name);
            it.remove();
            return;
        }
        if (this.pending.isEmpty()) {
            this.pending.addAll(aEg.getNetHandler().getPlayerInfoMap());
        }
    }

    private boolean validName(String name) {
        return name.length() >= 3 && name.length() < 17
                && !name.contains("§") && !name.contains("#") && !name.contains(" ");
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacket = event -> {
        if (!this.hidePartyMessage.wo() || !(event.getPacket() instanceof c)) {
            return;
        }
        net.minecraft.util.IChatComponent component = ((c) event.getPacket()).getChatComponent();
        if (component == null) {
            return;
        }
        String text = component.getUnformattedText();
        if (text != null && (text.contains("Party") || text.contains("party"))) {
            event.setCancelled();
        }
    };

    @Override
    public void onEnable() {
        this.pending.clear();
        if (aEg.getNetHandler() != null) {
            this.pending.addAll(aEg.getNetHandler().getPlayerInfoMap());
        }
    }

    @Override
    public void onDisable() {
        this.pending.clear();
    }
}
