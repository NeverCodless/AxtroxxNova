package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import net.minecraft.client.network.NetworkPlayerInfo;

/**
 * ServerInfo：显示当前服务器地址与自身延迟。
 * 只读客户端现有数据，不发包、不访问外部服务。
 */
@ModuleInfo(aliases = {"ServerInfo"}, description = "服务器地址/延迟 HUD", category = Category.RENDER)
public final class ServerInfo extends Module {
    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 100.0), false);
    private final BooleanValue showAddress = new BooleanValue("Address", this, true);
    private final BooleanValue showPing = new BooleanValue("Ping", this, true);
    private final BooleanValue showBrand = new BooleanValue("Brand", this, false);
    private String text = "Server: -";
    private long nextUpdate;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now >= this.nextUpdate) {
            this.nextUpdate = now + 1000L;
            StringBuilder builder = new StringBuilder();
            if (aEg.isSingleplayer()) {
                builder.append("Singleplayer");
            } else if (aEg.getCurrentServerData() != null) {
                if (this.showAddress.wo()) {
                    builder.append(aEg.getCurrentServerData().serverIP);
                }
                if (this.showPing.wo() && aEg.getNetHandler() != null) {
                    NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(aEg.thePlayer.getUniqueID());
                    if (info != null) {
                        if (builder.length() > 0) {
                            builder.append(" | ");
                        }
                        builder.append(info.getResponseTime()).append("ms");
                    }
                }
                if (this.showBrand.wo()) {
                    String brand = aEg.thePlayer.getClientBrand();
                    if (brand != null && !brand.isEmpty()) {
                        if (builder.length() > 0) {
                            builder.append(" | ");
                        }
                        builder.append(brand);
                    }
                }
            }
            this.text = builder.length() == 0 ? "Server: -" : builder.toString();
            this.position.n(new Vector2d(aEg.fontRendererObj.getStringWidth(this.text) + 4.0F,
                    aEg.fontRendererObj.height() + 4.0F));
        }
        aEg.fontRendererObj.b(this.text, (float)this.position.apP.x, (float)this.position.apP.y, 0xFFFFFFFF);
    };
}