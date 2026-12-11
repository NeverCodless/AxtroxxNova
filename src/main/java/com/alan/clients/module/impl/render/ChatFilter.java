package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.StringValue;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import net.minecraft.network.play.server.c;

/** 按关键词/正则隐藏聊天；只改客户端收包，不回发服务器。 */
@ModuleInfo(aliases = {"ChatFilter"}, description = "聊天关键词/正则过滤", category = Category.RENDER)
public final class ChatFilter extends Module {
    private final StringValue keywords = new StringValue("Keywords", this, "");
    private final StringValue regex = new StringValue("Regex", this, "");
    private final BooleanValue ads = new BooleanValue("Ads", this, false);
    private String lastKeywords = "";
    private String lastRegex = "";
    private String[] parsedKeywords = new String[0];
    private Pattern parsedRegex;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !(event.getPacket() instanceof c)
                || ((c) (event.getPacket())).getType() == 2 || ((c) (event.getPacket())).getChatComponent() == null) {
            return;
        }
        String text = ((c) (event.getPacket())).getChatComponent().getUnformattedText();
        if (text.isEmpty()) {
            return;
        }
        this.refreshPatterns();
        String lower = text.toLowerCase(Locale.ROOT);
        for (String keyword : this.parsedKeywords) {
            if (!keyword.isEmpty() && lower.contains(keyword)) {
                event.setCancelled();
                return;
            }
        }
        if (this.ads.wo() && (lower.contains("discord.gg") || lower.contains("http://")
                || lower.contains("https://") || lower.contains(".store") || lower.contains("buy now"))) {
            event.setCancelled();
            return;
        }
        if (this.parsedRegex != null && this.parsedRegex.matcher(text).find()) {
            event.setCancelled();
        }
    };

    private void refreshPatterns() {
        String keywordSetting = this.keywords.wo();
        if (!keywordSetting.equals(this.lastKeywords)) {
            this.lastKeywords = keywordSetting;
            this.parsedKeywords = keywordSetting.toLowerCase(Locale.ROOT).split("\\s*,\\s*");
        }
        String regexSetting = this.regex.wo();
        if (!regexSetting.equals(this.lastRegex)) {
            this.lastRegex = regexSetting;
            if (regexSetting.isEmpty()) {
                this.parsedRegex = null;
            } else {
                try {
                    this.parsedRegex = Pattern.compile(regexSetting, Pattern.CASE_INSENSITIVE);
                } catch (PatternSyntaxException exception) {
                    this.parsedRegex = null;
                }
            }
        }
    }
}