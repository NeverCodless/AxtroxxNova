package com.alan.clients.module.impl.combat;

import com.alan.clients.Client;
import com.alan.clients.component.impl.player.BlinkComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemHoe;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import java.util.Comparator;

/**
 * LagRange，移植自 Myau（只移植 Delay Blink 模式）：
 * 范围内有敌人时进入 blink，把移动/交互包扣住，每隔 Blink Ticks 放行一次，
 * 让服务端看到的位置落后于本地，从而放大攻击判定距离。
 */
@ModuleInfo(aliases = {"LagRange"}, description = "范围延迟（移植自 Myau）", category = Category.COMBAT)
public final class LagRange extends Module {

    private final NumberValue range = new NumberValue("Range", this, 10.0, 3.0, 100.0, 1.0);
    private final NumberValue blinkTicks = new NumberValue("Blink Ticks", this, 3.0, 1.0, 10.0, 1.0);
    private final BooleanValue weaponsOnly = new BooleanValue("Weapons Only", this, true);
    private final BooleanValue allowTools = new BooleanValue("Allow Tools", this, false);
    private final BooleanValue botCheck = new BooleanValue("Bot Check", this, true);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);

    private boolean holding;
    private int ticks;
    private int drainTicks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 目标离开后通道可能还扣着最后几十毫秒的包，多冲几 tick 确保清干净
        if (this.drainTicks > 0) {
            this.drainTicks--;
            BlinkComponent.dispatch();
        }
        // 开界面、挖方块、吃东西/拉弓时卡包会把交互也一起卡死，直接放行
        if (aEg.currentScreen != null
                || aEg.playerController.getIsHittingBlock()
                || (aEg.thePlayer.isUsingItem() && !aEg.thePlayer.isBlocking())) {
            this.release();
            return;
        }
        if (!this.holdingWeapon()) {
            this.release();
            return;
        }
        if (this.findTarget() == null) {
            this.release();
            return;
        }

        if (!this.holding) {
            BlinkComponent.blink();
            this.holding = true;
            this.ticks = 0;
        }
        // 每 N tick 放行一次，否则服务端会认为玩家掉线/卡住
        if (++this.ticks > this.blinkTicks.wo().intValue()) {
            BlinkComponent.dispatch();
            this.ticks = 0;
        }
    };

    private boolean holdingWeapon() {
        if (!this.weaponsOnly.wo()) {
            return true;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null) {
            return false;
        }
        Item item = held.getItem();
        if (item instanceof ItemSword || item instanceof ItemAxe) {
            return true;
        }
        // 此版本 jar 没有 ItemPickaxe / ItemShovel，用 ItemTool 覆盖镐铲斧
        return this.allowTools.wo() && (item instanceof ItemTool || item instanceof ItemHoe);
    }

    private EntityPlayer findTarget() {
        double max = this.range.wo().doubleValue();
        return aEg.theWorld.playerEntities.stream()
                .filter(player -> player != aEg.thePlayer)
                .filter(player -> player.deathTime <= 0 && player.getHealth() > 0.0F)
                .filter(player -> !FriendManager.isFriend(player.getName()))
                .filter(player -> !this.teams.wo()
                        || aEg.thePlayer.getTeam() == null
                        || aEg.thePlayer.getTeam() != player.getTeam())
                .filter(player -> !this.botCheck.wo() || !Client.a.getBotManager().a(player))
                .filter(player -> aEg.thePlayer.getDistanceToEntity(player) <= max)
                .min(Comparator.comparingDouble(aEg.thePlayer::getDistanceToEntity))
                .orElse(null);
    }

    private void release() {
        if (this.holding) {
            // 把扣住的包全部补发，避免留下半截状态
            BlinkComponent.dispatch();
            this.holding = false;
            this.ticks = 0;
            this.drainTicks = 3;
        }
    }

    @Override
    public void onDisable() {
        this.release();
        this.drainTicks = 0;
    }
}
