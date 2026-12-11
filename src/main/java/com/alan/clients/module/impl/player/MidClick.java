package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import java.util.ConcurrentModificationException;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import org.lwjgl.input.Mouse;
import rip.vantage.commons.util.time.StopWatch;

/**
 * MidClick，移植自 Augustus：
 * 中键点玩家切换好友名单，直接走 FriendManager 的持久化，重启后仍生效。
 */
@ModuleInfo(aliases = {"MidClick"}, description = "中键添加/移除好友；可选每 5 秒清理服务器离线好友（移植自 Augustus）", category = Category.PLAYER)
public final class MidClick extends Module {

    private boolean middleDown;
    /** Augustus 的 AutoUnfriend：定期移除当前服务器 Tab 列表里不存在的好友，默认关闭避免误删。 */
    private final BooleanValue autoUnfriend = new BooleanValue("Auto Unfriend", this, false);
    private final BooleanValue notifications = new BooleanValue("Notifications", this, true);
    private final StopWatch cleanupTimer = new StopWatch();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.middleDown = false;
            return;
        }
        boolean down = Mouse.isButtonDown(2);
        if (down && !this.middleDown && aEg.objectMouseOver != null
                && aEg.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
                && aEg.objectMouseOver.entityHit instanceof EntityPlayer
                && ((EntityPlayer) (aEg.objectMouseOver.entityHit)) != aEg.thePlayer) {
            String name = ((EntityPlayer) (aEg.objectMouseOver.entityHit)).getName();
            if (FriendManager.isFriend(name)) {
                FriendManager.k(name);
                if (this.notifications.wo()) {
                    ChatUtil.b("§cRemoved §r" + name + " §cfrom friends.");
                }
            } else {
                FriendManager.j(name);
                if (this.notifications.wo()) {
                    ChatUtil.b("§aAdded §r" + name + " §ato friends.");
                }
            }
        }
        this.middleDown = down;

        if (this.autoUnfriend.wo() && !aEg.isSingleplayer() && aEg.getNetHandler() != null
                && this.cleanupTimer.T(5000L)) {
            this.cleanupTimer.aX();
            this.cleanupOfflineFriends();
        }
    };

    private void cleanupOfflineFriends() {
        Set<String> online = new HashSet<>();
        try {
            // Netty 线程会更新 Tab 列表；快照失败就等下一个 5 秒周期，不能影响主线程
            for (NetworkPlayerInfo info : new ArrayList<>(aEg.getNetHandler().getPlayerInfoMap())) {
                if (info != null && info.getGameProfile() != null) {
                    online.add(info.getGameProfile().getName());
                }
            }
        } catch (ConcurrentModificationException ignored) {
            return;
        }

        String self = aEg.thePlayer.getName();
        int removed = 0;
        for (String friend : new ArrayList<>(FriendManager.getFriends())) {
            if (!friend.equals(self) && !online.contains(friend)) {
                FriendManager.k(friend);
                removed++;
            }
        }
        if (removed > 0 && this.notifications.wo()) {
            ChatUtil.b("§cRemoved §r" + removed + " §coffline friend(s).");
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> {
        this.middleDown = false;
        this.cleanupTimer.aX();
    };

    @Override
    public void onEnable() {
        this.middleDown = false;
        this.cleanupTimer.aX();
    }

    @Override
    public void onDisable() {
        this.middleDown = false;
        this.cleanupTimer.aX();
    }
}
