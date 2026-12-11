package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.world.WorldSettings.GameType;

/**
 * FakeGamemode，移植自 Augustus：
 * 把玩家控制器显示的游戏模式伪装成指定类型（生存/创造/冒险/旁观），关闭时恢复原模式。
 */
@ModuleInfo(aliases = {"FakeGamemode - Augustus"}, description = "伪装游戏模式（移植自 Augustus）", category = Category.PLAYER)
public final class FakeGamemodeAugustus extends Module {

    private final ModeValue gamemode = new ModeValue("Gamemode", this)
            .add(new SubMode("Survival"))
            .add(new SubMode("Creative"))
            .add(new SubMode("Adventure"))
            .add(new SubMode("Spectator"))
            .setDefault("Creative");
    private GameType previousGameType;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.playerController == null) {
            return;
        }
        String selected = this.gamemode.wo().getName();
        GameType target;
        if ("Survival".equals(selected)) {
            target = GameType.SURVIVAL;
        } else if ("Creative".equals(selected)) {
            target = GameType.CREATIVE;
        } else if ("Adventure".equals(selected)) {
            target = GameType.ADVENTURE;
        } else if ("Spectator".equals(selected)) {
            target = GameType.SPECTATOR;
        } else {
            target = aEg.playerController.getCurrentGameType();
        }
        aEg.playerController.setGameType(target);
    };

    @Override
    public void onEnable() {
        if (aEg.playerController != null) {
            this.previousGameType = aEg.playerController.getCurrentGameType();
        }
    }

    @Override
    public void onDisable() {
        if (aEg.playerController != null && this.previousGameType != null) {
            aEg.playerController.setGameType(this.previousGameType);
        }
    }
}
