package com.alan.clients.component.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.Component;
import com.alan.clients.module.impl.combat.AntiBotAugustus;
import com.alan.clients.module.impl.combat.KillAura;
import com.alan.clients.module.impl.combat.TeamsAugustus;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.social.FriendManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.INpc;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.monster.IMob;
import net.minecraft.entity.passive.EntityAmbientCreature;
import net.minecraft.entity.passive.EntityAnimal;
import net.minecraft.entity.passive.EntityWaterMob;
import net.minecraft.entity.player.EntityPlayer;

public class TargetComponent extends Component implements InstanceAccess {
    private static KillAura gj;

    public TargetComponent() {
    }

    public static EntityLivingBase e(double var0) {
        List<EntityLivingBase> list = f(var0);
        return list.isEmpty() ? null : list.get(0);
    }

    public static List<EntityLivingBase> f(double var0) {
        if (gj == null) {
            gj = Client.a.g().c(KillAura.class);
        }

        return b(var0, gj.player.wo(), gj.invisibles.wo(), gj.animals.wo(), gj.mobs.wo(), gj.playerTeammates.wo());
    }

    public static List<EntityLivingBase> a(double var0, boolean var2, boolean var3, boolean var4, boolean var5, boolean var6) {
        return b(var0, var2, var3, var4, var5, var6);
    }

    public static List<EntityLivingBase> bR() {
        if (gj == null) {
            gj = Client.a.g().c(KillAura.class);
        }

        return b(gj.player.wo(), gj.invisibles.wo(), gj.animals.wo(), gj.mobs.wo(), gj.playerTeammates.wo());
    }

    public static List<EntityLivingBase> b(boolean var0, boolean var1, boolean var2, boolean var3, boolean var4) {
        return b(var0, var1, var2, var3, var4, false);
    }

    // 渲染专用缓存：Nametags/Tracers/ESP 等每帧都要同一份过滤结果，
    // 按参数组合缓存 50ms（≈20Hz）；参数组合只有 64 种，用数组避免 HashMap/Long 装箱。
    private static final RenderEntry[] renderCache = new RenderEntry[64];

    private static final class RenderEntry {
        private final List<EntityLivingBase> list;
        private final long time;

        private RenderEntry(List<EntityLivingBase> list, long time) {
            this.list = list;
            this.time = time;
        }
    }

    public static List<EntityLivingBase> renderCached(boolean players, boolean invisibles, boolean animals, boolean mobs, boolean teams) {
        return renderCached(players, invisibles, animals, mobs, teams, false);
    }

    public static List<EntityLivingBase> renderCached(boolean players, boolean invisibles, boolean animals, boolean mobs, boolean teams, boolean includeFriends) {
        int key = (players ? 1 : 0) | (invisibles ? 2 : 0) | (animals ? 4 : 0)
                | (mobs ? 8 : 0) | (teams ? 16 : 0) | (includeFriends ? 32 : 0);
        long now = System.currentTimeMillis();
        RenderEntry entry = renderCache[key];
        if (entry == null || now - entry.time > 50L) {
            entry = new RenderEntry(b(players, invisibles, animals, mobs, teams, includeFriends), now);
            renderCache[key] = entry;
        }
        return entry.list;
    }

    public static List<EntityLivingBase> b(boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
        List<EntityLivingBase> result = new ArrayList<>();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (matches(entity, var0, var1, var2, var3, var4, var5)) {
                result.add((EntityLivingBase)entity);
            }
        }
        return result;
    }

    // 距离版：在过滤过程中一次算完距离，避免先建全量 list 再二次过滤
    private static List<EntityLivingBase> b(double maxDistance, boolean var0, boolean var1, boolean var2, boolean var3, boolean var4) {
        return b(maxDistance, var0, var1, var2, var3, var4, false);
    }

    private static List<EntityLivingBase> b(double maxDistance, boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
        List<EntityLivingBase> result = new ArrayList<>();
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityLivingBase) || PlayerUtil.v(((EntityLivingBase) (entity))) > maxDistance) {
                continue;
            }
            if (matches(entity, var0, var1, var2, var3, var4, var5)) {
                result.add(((EntityLivingBase) (entity)));
            }
        }
        return result;
    }

    private static boolean matches(Entity entity, boolean var0, boolean var1, boolean var2, boolean var3, boolean var4, boolean var5) {
        if (!(entity instanceof EntityLivingBase)
                || Client.a.getBotManager().a(entity)
                || AntiBotAugustus.isBot(entity)
                || entity == aEg.getRenderViewEntity()
                || FriendManager.isFriend(entity.getName()) && !var5
                || entity instanceof EntityPlayer && !var0
                || (entity instanceof IMob || entity instanceof INpc) && !var3
                || (entity instanceof EntityAnimal || entity instanceof EntityAmbientCreature || entity instanceof EntityWaterMob) && !var2
                || entity.isInvisible() && !var1
                || entity instanceof EntityArmorStand) {
            return false;
        }
        return !(((EntityLivingBase) (entity)) instanceof EntityPlayer) || var4
                || !PlayerUtil.sameTeam(((EntityLivingBase) (entity))) && !TeamsAugustus.isTeammate(((EntityLivingBase) (entity)));
    }
}
