package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.value.impl.BooleanValue;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.event.ClickEvent;
import net.minecraft.event.HoverEvent;
import net.minecraft.network.play.server.c;
import net.minecraft.util.ChatStyle;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.s;
import net.minecraft.world.World;

/** 给收到的聊天追加复制按钮；点击由原版 SUGGEST_COMMAND 填入输入框，不直接写系统剪贴板。 */
@ModuleInfo(aliases = {"ChatCopy"}, description = "聊天消息一键复制（OpenAugustus 参考）", category = Category.RENDER)
public final class ChatCopy extends Module {
    private final BooleanValue systemMessages = new BooleanValue("System Messages", this, true);
    private final Map<IChatComponent, IChatComponent> decorations = new IdentityHashMap<>();

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !(event.getPacket() instanceof c)) {
            return;
        }
        byte type = ((c) (event.getPacket())).getType();
        if (type == 2 || (type == 1 && !this.systemMessages.wo())) {
            return;
        }
        IChatComponent component = ((c) (event.getPacket())).getChatComponent();
        if (component == null) {
            return;
        }
        String message = component.getUnformattedText().replace('\n', ' ').replace('\r', ' ').trim();
        if (message.isEmpty() || message.length() > 256) {
            return;
        }
        final World world = aEg.theWorld;
        // 收包在 Netty 线程；聊天组件和装饰表都由渲染/主线程读写，禁用与切世界才能安全清理。
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || aEg.thePlayer == null || aEg.theWorld != world
                    || this.decorations.containsKey(component)) {
                return;
            }
            s marker = new s(" " + EnumChatFormatting.DARK_GRAY + "\u270D");
            marker.setChatStyle(new ChatStyle()
                    .setChatClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, message))
                    .setChatHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, new s("Copy message"))));
            component.appendSibling(marker);
            this.decorations.put(component, marker);
        });
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.clearDecorations();

    @Override
    public void onDisable() {
        MainThreadUtil.run(this::clearDecorations);
    }

    private void clearDecorations() {
        for (Map.Entry<IChatComponent, IChatComponent> entry : this.decorations.entrySet()) {
            entry.getKey().getSiblings().remove(entry.getValue());
        }
        this.decorations.clear();
        if (aEg.ingameGUI != null && aEg.ingameGUI.getChatGUI() != null) {
            aEg.ingameGUI.getChatGUI().refreshChat();
        }
    }
}
