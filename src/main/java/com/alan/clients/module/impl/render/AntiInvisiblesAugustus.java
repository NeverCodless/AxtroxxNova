package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;

/**
 * AntiInvisibles，移植自 Augustus：
 * 每 tick 清掉其他玩家的隐身标记，让隐身玩家正常渲染；关闭或换世界时恢复。
 */
@ModuleInfo(aliases = {"AntiInvisibles - Augustus"}, description = "反隐身（移植自 Augustus）", category = Category.RENDER)
public final class AntiInvisiblesAugustus extends Module {

    private final Set<EntityPlayer> revealed = new HashSet<>();

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.theWorld == null || aEg.thePlayer == null) {
            return;
        }
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player != aEg.thePlayer && player.isInvisible()) {
                player.setInvisible(false);
                this.revealed.add(player);
            }
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.restoreAll();

    @Override
    public void onDisable() {
        this.restoreAll();
    }

    private void restoreAll() {
        for (EntityPlayer player : this.revealed) {
            if (player != null && !player.isDead) {
                player.setInvisible(true);
            }
        }
        this.revealed.clear();
    }
}
