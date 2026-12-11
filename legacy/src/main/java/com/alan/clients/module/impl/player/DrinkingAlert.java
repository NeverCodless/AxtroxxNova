package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemStack;

/**
 * DrinkingAlert，移植自 NightX：
 * 周围玩家开始喝药水时在聊天栏提示，只在“开始喝”的那一 tick 提示一次，
 * 原版 3 秒整体清空会导致同一人反复提示，这里改为按人记录状态。
 */
@ModuleInfo(aliases = {"DrinkingAlert"}, description = "敌人喝药水提示（移植自 NightX）", category = Category.PLAYER)
public final class DrinkingAlert extends Module {

    private final Set<String> drinking = new HashSet<>();
    private final Set<String> stillDrinking = new HashSet<>();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 复用同一个集合，避免每 tick 新建对象给 GC 添负担
        this.stillDrinking.clear();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || !player.isUsingItem()) {
                continue;
            }
            ItemStack held = player.getHeldItem();
            if (held == null || !(held.getItem() instanceof ItemPotion)) {
                continue;
            }
            String name = player.getName();
            this.stillDrinking.add(name);
            if (this.drinking.add(name)) {
                ChatUtil.b("§e" + name + " §7is drinking!");
            }
        }
        // 已经喝完/离开视野的人移除，下次再喝才会重新提示
        this.drinking.retainAll(this.stillDrinking);
    };

    @Override
    public void onEnable() {
        this.drinking.clear();
        this.stillDrinking.clear();
    }

    @Override
    public void onDisable() {
        this.drinking.clear();
        this.stillDrinking.clear();
    }
}
