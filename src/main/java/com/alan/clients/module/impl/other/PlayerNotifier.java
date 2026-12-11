package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.player.PlayerUtil;
import java.util.ArrayList;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.Vec3i;

@ModuleInfo(aliases = "module.other.playernotifier.name", description = "module.other.playernotifier.description", category = Category.PLAYER)
public final class PlayerNotifier extends Module {
    private final NumberValue distance = new NumberValue("Notify Distance", this, 35, 10, 50, 1);
    private final BooleanValue notifyOnce = new BooleanValue("Notify Once", this, false);
    private Vec3i bedPosition = new Vec3i(0, 0, 0);
    private final String[] colors = new String[]{"§e", "§6", "§c", "§4"};
    private final ArrayList<EntityLivingBase> notifiedPlayers = new ArrayList<>();
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.ticksExisted % 25 == 0) {
            // 遍历实体表必须在主线程：原来丢到工作线程，实体增删并发会抛 CME；这个循环每 25 tick 一次，主线程无压力
            for (EntityLivingBase entitylivingbase : aEg.theWorld.playerEntities) {
                if (!PlayerUtil.sameTeam(entitylivingbase) && !Client.a.getBotManager().a(entitylivingbase) && entitylivingbase != aEg.thePlayer) {
                    int i = (int)entitylivingbase.getDistance(this.bedPosition.getX(), this.bedPosition.getY(), this.bedPosition.getZ());
                    if (i < this.distance.wo().intValue()) {
                        boolean already = this.notifiedPlayers.contains(entitylivingbase);
                        // notifyOnce：提醒过就不再处理；原来会打一条调试聊天并重复 add，列表无限增长
                        if (already && this.notifyOnce.wo()) {
                            continue;
                        }
                        ChatUtil.b(this.getColor(i) + entitylivingbase.getName() + " is " + i + " blocks away from your bed.");
                        if (!already) {
                            this.notifiedPlayers.add(entitylivingbase);
                        }
                    } else {
                        this.notifiedPlayers.remove(entitylivingbase);
                    }
                }
            }
        }
    };
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.notifiedPlayers.clear();

    public PlayerNotifier() {
    }

    @Override
    public void onEnable() {
        if (aEg.thePlayer != null) {
            this.bedPosition = new Vec3i(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ);
        }
    }

    public String getColor(double var1) {
        double d0 = this.distance.wo().intValue();
        if (var1 < 9.0) {
            return this.colors[this.colors.length - 1];
        }

        for (String s : this.colors) {
            d0 /= 2.0;
            if (var1 > d0) {
                return s;
            }
        }

        return this.colors[this.colors.length - 1];
    }
}
