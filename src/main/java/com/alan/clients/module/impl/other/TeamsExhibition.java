package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.Team;

/**
 * Teams，移植自 Exhibition：
 * 判断目标是否与自己同队，供光环 / ESP 做队友过滤。
 * Scoreboard 模式按计分板队伍名匹配；Color 模式按名字颜色匹配，
 * 兼容没有队伍、只靠名字颜色区分队友的服务器。
 */
@ModuleInfo(aliases = {"Teams - Exhibition"}, description = "队伍识别（移植自 Exhibition）", category = Category.PLAYER)
public final class TeamsExhibition extends Module {

    private static final String MODE_SCOREBOARD = "Scoreboard";
    private static final String MODE_COLOR = "Color";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_SCOREBOARD))
            .add(new SubMode(MODE_COLOR))
            .setDefault(MODE_SCOREBOARD);

    public static boolean isSameTeam(Entity entity) {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || !(entity instanceof EntityPlayer) || entity == aEg.thePlayer) {
            return false;
        }
        TeamsExhibition module = Client.a.g().c(TeamsExhibition.class);
        if (module == null || !module.isEnabled()) {
            return false;
        }
        EntityPlayer other = (EntityPlayer) entity;
        if (MODE_COLOR.equals(module.mode.wo().getName())) {
            String otherColor = colorCode(other);
            // 空颜色（默认白色名字）不作同队判断，避免把所有人当队友
            return !otherColor.isEmpty() && otherColor.equals(colorCode(aEg.thePlayer));
        }
        Team selfTeam = team(aEg.thePlayer);
        Team otherTeam = team(other);
        return selfTeam != null && otherTeam != null
                && selfTeam.getRegisteredName().equals(otherTeam.getRegisteredName());
    }

    private static Team team(EntityPlayer player) {
        return aEg.theWorld.getScoreboard().getPlayersTeam(player.getName());
    }

    /** 取显示名里的第一个颜色代码，例如 \u00a7c。 */
    private static String colorCode(EntityPlayer player) {
        String formatted = player.getDisplayName().getFormattedText();
        int index = formatted.indexOf('\u00a7');
        return index >= 0 && index + 1 < formatted.length() ? formatted.substring(index, index + 2) : "";
    }
}
