package com.alan.clients.module.impl.combat;

import com.alan.clients.component.impl.player.SlotComponent;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;

/**
 * AutoGapple，移植自 NightX：
 * 血量低于阈值时静默吃金苹果（切槽 → 使用 → 补 35 个 C03 跳过进食时间 → 切回）。
 * Head 模式改用头颅。
 */
@ModuleInfo(aliases = {"AutoGapple"}, description = "自动吃金苹果（移植自 NightX）", category = Category.COMBAT)
public final class AutoGapple extends Module {

    private static final String MODE_AUTO = "Auto";
    private static final String MODE_ONCE = "Once";
    private static final String MODE_HEAD = "Head";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_AUTO)).add(new SubMode(MODE_ONCE)).add(new SubMode(MODE_HEAD)).setDefault(MODE_AUTO);
    private final NumberValue health = new NumberValue("Health", this, 10.0, 1.0, 20.0, 0.5);
    private final NumberValue delay = new NumberValue("Delay", this, 150.0, 0.0, 1000.0, 10.0);
    private final BooleanValue noAbsorption = new BooleanValue("No Absorption", this, true);

    private long lastEat;
    private boolean eatenOnce;
    private boolean warnedMissing;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - this.lastEat < this.delay.wo().doubleValue()) {
            return;
        }
        String current = this.mode.wo().getName();
        // 有伤害吸收时不浪费金苹果；头颅不吃这套判断
        if (!MODE_HEAD.equals(current) && this.noAbsorption.wo()
                && aEg.thePlayer.getAbsorptionAmount() > 0.0F) {
            return;
        }
        if (MODE_ONCE.equals(current)) {
            if (!this.eatenOnce) {
                this.lastEat = now;
                if (this.eat(Items.golden_apple)) {
                    // 只有真正吃到才标记完成，没苹果时下一 tick 还能重试
                    this.eatenOnce = true;
                } else if (!this.warnedMissing) {
                    this.warnedMissing = true;
                    ChatUtil.d("§7[§bAutoGapple§7] §cNo gapple in hotbar");
                }
            }
            return;
        }

        if (aEg.thePlayer.getHealth() > this.health.wo().floatValue()) {
            return;
        }
        this.lastEat = now;
        if (MODE_HEAD.equals(current)) {
            if (!this.eat(Items.skull)) {
                ChatUtil.d("§7[§bAutoGapple§7] §cNo head in hotbar");
            }
        } else {
            this.eat(Items.golden_apple);
        }
    };

    /** 静默吃：用 SlotComponent 发切槽包，不改变本地手持显示。 */
    private boolean eat(Item item) {
        int slot = this.findHotbarItem(item);
        if (slot < 0) {
            return false;
        }
        ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
        int previous = aEg.thePlayer.inventory.currentItem;

        SlotComponent.setSlot(slot);
        PacketUtil.sendNoEvent(new C08PacketPlayerBlockPlacement(stack));
        // 原版进食/用药需要 32 tick，这里补满，服务端会直接判定完成
        for (int i = 0; i < 35; i++) {
            PacketUtil.sendNoEvent(new C03PacketPlayer(aEg.thePlayer.onGround));
        }
        SlotComponent.setSlot(previous);
        return true;
    }

    private int findHotbarItem(Item item) {
        for (int slot = 0; slot < 9; slot++) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(slot);
            if (stack != null && stack.getItem() == item) {
                return slot;
            }
        }
        return -1;
    }

    @Override
    public void onEnable() {
        this.lastEat = 0L;
        this.eatenOnce = false;
        this.warnedMissing = false;
    }

    @Override
    public void onDisable() {
        this.lastEat = 0L;
        this.eatenOnce = false;
        this.warnedMissing = false;
    }
}
