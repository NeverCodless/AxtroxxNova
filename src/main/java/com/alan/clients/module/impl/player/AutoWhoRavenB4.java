package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * AutoWho，移植自 RavenB4：
 * 进服后自动发送 /who；Artificial 模式直接列出当前 NetworkPlayerInfo 名单。
 */
@ModuleInfo(aliases = {"AutoWho - RavenB4"}, description = "进服自动查询在线玩家（移植自 RavenB4）", category = Category.PLAYER)
public final class AutoWhoRavenB4 extends Module {

    private final BooleanValue artificial = new BooleanValue("Artificial", this, false);

    private boolean joined;
    private long joinedAt;

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.joined = true;
        this.joinedAt = System.currentTimeMillis();
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.joined || aEg.thePlayer == null || System.currentTimeMillis() - this.joinedAt < 500L) {
            return;
        }
        this.joined = false;
        if (!this.artificial.wo()) {
            ChatUtil.send("/who");
            return;
        }
        StringBuilder builder = new StringBuilder("ONLINE: ");
        if (aEg.getNetHandler() != null) {
            boolean first = true;
            for (NetworkPlayerInfo info : aEg.getNetHandler().getPlayerInfoMap()) {
                if (info == null || info.getGameProfile() == null
                        || info.getGameProfile().getId() == null
                        || info.getGameProfile().getId().equals(aEg.thePlayer.getUniqueID())) {
                    continue;
                }
                if (!first) builder.append(", ");
                builder.append(info.getGameProfile().getName());
                first = false;
            }
        }
        ChatUtil.d(builder.toString());
    };

    @Override
    public void onDisable() {
        this.joined = false;
        this.joinedAt = 0L;
    }
}
