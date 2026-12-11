package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;

/**
 * BedWars，移植自 RavenB4（床状态 HUD 核心）：
 * 从侧边栏（display slot 1）镜像带床状态标记（✔/✖）的行，可拖拽常驻显示队伍/床存活。
 * 只镜像服务端真实下发的行，其他模式无此类行时不显示，避免误报。
 * 原版积分板队伍解析 + 敌人/球门定位未做（依赖其计分板子系统）。
 */
@ModuleInfo(aliases = {"BedWars - RavenB4"}, description = "BedWars 床状态 HUD（移植自 RavenB4 核心）", category = Category.RENDER)
public final class BedWarsRaven extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(8.0, 120.0));
    private final ColorValue color = new ColorValue("Color", this, new Color(0xE0E0E0));
    private final NumberValue maxLines = new NumberValue("Max Lines", this, 8.0, 1.0, 16.0, 1.0);

    private final List<String> lines = new ArrayList<>();
    private int tick;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            this.lines.clear();
            return;
        }
        if (this.tick++ % 10 != 0) {
            return;
        }
        this.scan();
    };

    private void scan() {
        List<String> result = new ArrayList<>();
        Collection<Score> scores;
        try {
            if (aEg.theWorld.getScoreboard() == null) {
                this.lines.clear();
                return;
            }
            ScoreObjective objective = aEg.theWorld.getScoreboard().getObjectiveInDisplaySlot(1);
            if (objective == null) {
                this.lines.clear();
                return;
            }
            scores = objective.getScoreboard().getSortedScores(objective);
            int cap = this.maxLines.wo().intValue();
            for (Score score : scores) {
                if (result.size() >= cap) {
                    break;
                }
                String name = score.getPlayerName();
                if (name == null || name.startsWith("#")) {
                    continue;
                }
                String formatted = ScorePlayerTeam.formatPlayerName(
                        objective.getScoreboard().getPlayersTeam(name), name);
                if (formatted.contains("✔") || formatted.contains("✖")) {
                    result.add(formatted);
                }
            }
        } catch (Throwable ignored) {
            return;
        }
        this.lines.clear();
        this.lines.addAll(result);
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null
                || aEg.gameSettings.hideGUI || this.lines.isEmpty()) {
            return;
        }
        Font font = FontManager.MAIN.a(14, FontWeight.REGULAR);
        int rgb = this.color.wo().getRGB();
        for (int i = 0; i < this.lines.size(); i++) {
            font.a(this.lines.get(i), this.position.apP.x, this.position.apP.y + i * 12.0, rgb);
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.lines.clear();

    @Override
    public void onDisable() {
        this.lines.clear();
    }
}
