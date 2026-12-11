package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.StringValue;

/**
 * FakeChat，移植自 Raven：
 * 启用时把配置的文本作为本地聊天消息发给自己，不经过服务器。
 * 支持 & 颜色码；用字面量 \n 分行。
 */
@ModuleInfo(aliases = {"FakeChat - Raven"}, description = "本地假聊天预览（移植自 Raven）", category = Category.PLAYER)
public final class FakeChatRaven extends Module {

    private final StringValue message = new StringValue("Message", this, "&eThis is a fake chat message.");

    private boolean pending;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (!this.pending || aEg.thePlayer == null) {
            return;
        }
        this.pending = false;
        String text = this.message.wo().replace('&', '§');
        for (String line : text.split("\\\\n")) {
            ChatUtil.d(line);
        }
        // 一次性工具，发完自动关闭
        this.setEnabled(false);
    };

    @Override
    public void onEnable() {
        this.pending = true;
    }

    @Override
    public void onDisable() {
        this.pending = false;
    }
}
