package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import java.awt.Color;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * Ping，移植自 RavenB4：
 * 可拖拽 HUD 显示自身当前延迟（取自 tab 列表玩家信息 getResponseTime）。延迟未知时显示 "?"。
 */
@ModuleInfo(aliases = {"Ping - RavenB4"}, description = "显示自身延迟 HUD（移植自 RavenB4）", category = Category.RENDER)
public final class PingRaven extends Module {
    private final com.alan.clients.util.font.Font font = FontManager.MAIN.a(14, FontWeight.REGULAR);
    private long nextRefresh;
    private String text = "Ping: ?ms";

    private void refreshText() {
        long now = System.currentTimeMillis();
        if (now < this.nextRefresh) {
            return;
        }
        this.nextRefresh = now + 500L;
        NetworkPlayerInfo info = aEg.getNetHandler() == null || aEg.thePlayer == null
                ? null : aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
        int ping = info == null ? -1 : info.getResponseTime();
        this.text = "Ping: " + (ping < 0 ? "?" : String.valueOf(ping)) + "ms";
    }

    private final DragValue position = new DragValue("Position", this, new Vector2d(6.0, 22.0));
    private final ColorValue color = new ColorValue("Color", this, new Color(0x7C9CFF));

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.getNetHandler() == null || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // ping 每 500ms 才刷新一次，避免每帧查 tab 列表并拼接字符串
        this.refreshText();
        this.font.a(this.text, this.position.apP.x, this.position.apP.y, this.color.wo().getRGB());
    };
}
