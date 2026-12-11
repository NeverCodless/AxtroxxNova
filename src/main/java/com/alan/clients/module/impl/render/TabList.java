package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.util.IChatComponent;
import org.lwjgl.opengl.GL11;

/** 常驻文本玩家列表；数据每 500ms 刷新一次，渲染帧不排序、不复制网络集合。 */
@ModuleInfo(aliases = {"TabList"}, description = "常驻玩家列表与 Ping（OpenAugustus 参考）", category = Category.RENDER)
public final class TabList extends Module {
    private static final Comparator<NetworkPlayerInfo> PLAYER_ORDER = (first, second) -> {
        int order = String.CASE_INSENSITIVE_ORDER.compare(playerName(first), playerName(second));
        return order != 0 ? order : Integer.compare(first.getResponseTime(), second.getResponseTime());
    };

    private final DragValue position = new DragValue("Position", this, new Vector2d(5.0, 5.0), false);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);
    private final NumberValue columns = new NumberValue("Columns", this, 2.0, 1.0, 4.0, 1.0);
    private final NumberValue maxRows = new NumberValue("Max Rows", this, 15.0, 5.0, 30.0, 1.0);
    private final BooleanValue showPing = new BooleanValue("Ping", this, true);
    private final BooleanValue background = new BooleanValue("Background", this, true);
    private final List<NetworkPlayerInfo> players = new ArrayList<>();
    private String[] names = new String[0];
    private String[] pings = new String[0];
    private String header = "Players: 0";
    private long nextRefresh;
    private int cachedColumns = -1;
    private int cachedRows = -1;
    private float cachedScale = -1.0F;
    private boolean cachedPing;
    private boolean cachedBackground;
    private float columnWidth;
    private float panelWidth;
    private float panelHeight;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI
                || aEg.thePlayer.sendQueue == null) {
            return;
        }
        int columnCount = this.columns.wo().intValue();
        int rowLimit = this.maxRows.wo().intValue();
        float renderScale = this.scale.wo().floatValue();
        boolean ping = this.showPing.wo();
        boolean drawBackground = this.background.wo();
        long now = System.currentTimeMillis();
        if (now >= this.nextRefresh || columnCount != this.cachedColumns || rowLimit != this.cachedRows
                || renderScale != this.cachedScale || ping != this.cachedPing || drawBackground != this.cachedBackground) {
            this.refresh(columnCount, rowLimit, renderScale, ping, drawBackground);
            this.nextRefresh = now + 500L;
        }

        GL11.glPushMatrix();
        GL11.glTranslated(this.position.apP.x, this.position.apP.y, 0.0);
        GL11.glScaled(renderScale, renderScale, 1.0);
        if (drawBackground) {
            Gui.drawRect(0, 0, (int)Math.ceil(this.panelWidth), (int)Math.ceil(this.panelHeight), 0xB0101418);
            Gui.drawRect(0, 0, (int)Math.ceil(this.panelWidth), 1, 0xFF35C4C1);
        }
        aEg.fontRendererObj.b(this.header, 4.0F, 3.0F, 0xFFFFFFFF);
        for (int index = 0; index < this.names.length; ++index) {
            int column = index / this.cachedRows;
            int row = index % this.cachedRows;
            float x = 4.0F + column * this.columnWidth;
            float y = 13.0F + row * 10.0F;
            aEg.fontRendererObj.b(this.names[index], x, y, 0xFFE6EDF3);
            if (this.cachedPing) {
                String pingText = this.pings[index];
                float pingWidth = aEg.fontRendererObj.getStringWidth(pingText);
                aEg.fontRendererObj.b(pingText, x + this.columnWidth - 8.0F - pingWidth, y, 0xFF7F8C99);
            }
        }
        GL11.glPopMatrix();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.players.clear();
        this.names = new String[0];
        this.pings = new String[0];
        this.nextRefresh = 0L;
    };

    @Override
    public void onDisable() {
        this.players.clear();
        this.nextRefresh = 0L;
    }

    private void refresh(int columnCount, int rowLimit, float renderScale, boolean ping, boolean drawBackground) {
        this.players.clear();
        this.players.addAll(aEg.thePlayer.sendQueue.getPlayerInfoMap());
        this.players.sort(PLAYER_ORDER);
        int shown = Math.min(this.players.size(), columnCount * rowLimit);
        this.names = new String[shown];
        this.pings = new String[shown];
        float nameWidth = 0.0F;
        float pingWidth = 0.0F;
        for (int index = 0; index < shown; ++index) {
            NetworkPlayerInfo info = this.players.get(index);
            this.names[index] = playerName(info);
            this.pings[index] = info.getResponseTime() + "ms";
            nameWidth = Math.max(nameWidth, aEg.fontRendererObj.getStringWidth(this.names[index]));
            if (ping) {
                pingWidth = Math.max(pingWidth, aEg.fontRendererObj.getStringWidth(this.pings[index]));
            }
        }
        this.header = "Players: " + this.players.size() + (shown < this.players.size() ? " +" : "");
        this.cachedColumns = columnCount;
        this.cachedRows = rowLimit;
        this.cachedScale = renderScale;
        this.cachedPing = ping;
        this.cachedBackground = drawBackground;
        this.columnWidth = nameWidth + (ping ? pingWidth + 12.0F : 8.0F);
        this.panelWidth = this.columnWidth * columnCount + 8.0F;
        this.panelHeight = Math.max(1, (shown + columnCount - 1) / columnCount) * 10.0F + 16.0F;
        float dragWidth = this.panelWidth * renderScale;
        float dragHeight = this.panelHeight * renderScale;
        if (this.position.aHe.x != dragWidth || this.position.aHe.y != dragHeight) {
            this.position.n(new Vector2d(dragWidth, dragHeight));
        }
    }

    private static String playerName(NetworkPlayerInfo info) {
        IChatComponent displayName = info.getDisplayName();
        if (displayName != null) {
            String name = displayName.getUnformattedText();
            if (!name.isEmpty()) {
                return name;
            }
        }
        return info.getGameProfile().getName();
    }
}
