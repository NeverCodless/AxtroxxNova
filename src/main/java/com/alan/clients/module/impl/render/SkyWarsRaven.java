package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.potion.Potion;

/**
 * SkyWars，移植自 RavenB4（敌方 HUD 核心）：
 * 按距离列出最近的若干敌人，显示名字、距离，力量药水生效时标记 [STR]。
 * 与 Radar（相对位置小地图）不同，这里是文本名单。
 * 原版的 Time-warp 幽灵渲染、Hypixel bridge 模式计分板判定未复刻（依赖其渲染/Overlay 基建）；
 * 本模块不做服务器判定，附近有玩家即显示，可按需关闭。
 */
@ModuleInfo(aliases = {"SkyWars - RavenB4"}, description = "敌方距离/力量 HUD（移植自 RavenB4 核心）", category = Category.RENDER)
public final class SkyWarsRaven extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(8.0, 60.0));
    private final NumberValue enemies = new NumberValue("Enemies", this, 5.0, 1.0, 10.0, 1.0);
    private final BooleanValue showDistance = new BooleanValue("Show Distance", this, true);
    private final BooleanValue showStrength = new BooleanValue("Show Strength", this, true);
    private final ColorValue color = new ColorValue("Color", this, new Color(0x7C9CFF));

    private final List<EntityPlayer> sorted = new ArrayList<>();
    private final List<String> lines = new ArrayList<>();

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        this.lines.clear();
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.sorted.clear();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead) {
                continue;
            }
            this.sorted.add(player);
        }
        if (this.sorted.isEmpty()) {
            return;
        }
        this.sorted.sort(Comparator.comparingDouble(p -> p.getDistanceToEntity(aEg.thePlayer)));
        int count = Math.min(this.enemies.wo().intValue(), this.sorted.size());
        for (int i = 0; i < count; i++) {
            EntityPlayer player = this.sorted.get(i);
            StringBuilder text = new StringBuilder(player.getName());
            if (this.showDistance.wo()) {
                text.append(' ').append(String.format("%.1fm", aEg.thePlayer.getDistanceToEntity(player)));
            }
            if (this.showStrength.wo() && player.getActivePotionEffect(Potion.damageBoost) != null) {
                text.append(" [STR]");
            }
            this.lines.add(text.toString());
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (this.lines.isEmpty()) {
            return;
        }
        Font font = FontManager.MAIN.a(14, FontWeight.REGULAR);
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        int rgb = this.color.wo().getRGB();
        for (int i = 0; i < this.lines.size(); i++) {
            font.a(this.lines.get(i), x, y + i * 12.0, rgb);
        }
    };
}
