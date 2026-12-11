package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.scoreboard.ScorePlayerTeam;

/**
 * Teams，移植自 Augustus：
 * 按 Name（记分板队名）/Color（颜色前缀）/Clan（显示名中的 §7 [§e 标签）重建队友集合。
 * AutoTeams 关闭时仅在检测到多支队伍后生效；供 TargetComponent 过滤。
 */
@ModuleInfo(aliases = {"Teams - Augustus"}, description = "综合队伍识别（移植自 Augustus）", category = Category.COMBAT)
public final class TeamsAugustus extends Module {

    private static TeamsAugustus instance;
    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode("Name")).add(new SubMode("Color")).add(new SubMode("Clan")).setDefault("Color");
    private final BooleanValue autoTeams = new BooleanValue("Auto Teams", this, false);

    private final Set<EntityPlayer> teammates = new HashSet<>();
    private boolean multipleTeams;
    private String localClanTag = "";

    public TeamsAugustus() {
        instance = this;
    }

    public static boolean isTeammate(Entity entity) {
        return instance != null && instance.isEnabled() && (instance.multipleTeams || instance.autoTeams.wo())
                && instance.teammates.contains(entity);
    }

    public static boolean isTeammateName(String name) {
        if (instance == null || !instance.isEnabled() || !instance.multipleTeams && !instance.autoTeams.wo()) {
            return false;
        }
        for (EntityPlayer player : instance.teammates) {
            if (player.getName().equals(name)) {
                return true;
            }
        }
        return false;
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted % 10 != 0) {
            return;
        }
        this.teammates.clear();
        this.multipleTeams = false;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityPlayer && this.matches(((EntityPlayer) (entity)))) {
                this.teammates.add(((EntityPlayer) (entity)));
            }
        }
    };

    private boolean matches(EntityPlayer player) {
        ScorePlayerTeam team = aEg.theWorld.getScoreboard().getPlayersTeam(player.getName());
        ScorePlayerTeam own = aEg.theWorld.getScoreboard().getPlayersTeam(aEg.thePlayer.getName());
        if (team != null && own != null) {
            if ("Color".equals(this.mode.wo().getName()) && team.getColorPrefix().equals(own.getColorPrefix())) {
                return true;
            }
            if ("Name".equals(this.mode.wo().getName()) && team.getTeamName().equals(own.getTeamName())) {
                return true;
            }
            this.multipleTeams = true;
        }
        if (!"Clan".equals(this.mode.wo().getName()) || player.getDisplayName() == null) {
            return false;
        }
        String[] parts = player.getDisplayName().getFormattedText().split("\u00a77 \\[\u00a7e");
        if (parts.length <= 1) {
            return false;
        }
        if (this.localClanTag.isEmpty()) {
            String[] ownParts = aEg.thePlayer.getDisplayName() == null
                    ? new String[0] : aEg.thePlayer.getDisplayName().getFormattedText().split("\u00a77 \\[\u00a7e");
            this.localClanTag = ownParts.length > 1 ? ownParts[1] : "NO_CLAN";
        }
        return parts[1].equals(this.localClanTag);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.teammates.clear();
        this.localClanTag = "";
        this.multipleTeams = false;
    };

    @Override
    public void onDisable() {
        this.teammates.clear();
        this.localClanTag = "";
        this.multipleTeams = false;
    }
}