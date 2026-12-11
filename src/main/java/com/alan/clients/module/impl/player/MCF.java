package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.combat.AntiBot;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.input.MouseButtonEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.social.FriendManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;

/**
 * MCF（Middle Click Friend），移植自 Myau：
 * 准星对着玩家时按鼠标中键，切换其好友状态。
 * 好友名单直接复用客户端的 FriendManager，KillAura / AutoProjectiles 等会立即生效。
 */
@ModuleInfo(aliases = {"MCF"}, description = "中键添加/移除好友（移植自 Myau）", category = Category.PLAYER, autoEnabled = true)
public final class MCF extends Module {

    @EventLink
    public final Listener<MouseButtonEvent> onMouseButton = event -> {
        // 只处理中键；事件本身只在按下的那一帧派发，不需要额外去抖
        if (event.cW() != 2) {
            return;
        }
        // 打开界面时玩家仍在 tick，避免在背包里点中键误加好友
        if (aEg.currentScreen != null || aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.objectMouseOver == null
                || aEg.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY
                || !(aEg.objectMouseOver.entityHit instanceof EntityPlayer)) {
            return;
        }
        // AntiBot 的“中键标记机器人”也占用中键，两者同时开启时让位，避免一次点击既加好友又标机器人
        AntiBot antiBot = this.e(AntiBot.class);
        if (antiBot != null && antiBot.isEnabled() && antiBot.isMiddleClickBotEnabled()) {
            return;
        }

        String name = ((EntityPlayer) (aEg.objectMouseOver.entityHit)).getName();
        if (FriendManager.isFriend(name)) {
            FriendManager.k(name);
            ChatUtil.d("§7[§bMCF§7] §cRemoved §f" + name + " §7from friends");
        } else {
            FriendManager.j(name);
            ChatUtil.d("§7[§bMCF§7] §aAdded §f" + name + " §7to friends");
        }
    };
}
