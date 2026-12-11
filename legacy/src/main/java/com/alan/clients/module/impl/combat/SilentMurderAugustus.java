package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.Arrays;
import java.util.List;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.l;

/**
 * SilentMurder，移植自 Augustus：
 * 攻击前只发 C09 切到 Murder 武器槽，不改变客户端 currentItem；非 Timer 模式攻击后立刻发回原槽，
 * Timer 模式下一 tick 才还原，并可在 elapsedTicks==1 时补 1 tick，下一帧扣回平衡 Timer。
 * 武器表按 Augustus MurdererFinder（剑/斧/锹/食物/染料等）重建。
 */
@ModuleInfo(aliases = {"SilentMurder - Augustus"}, description = "纯发包切武器（移植自 Augustus）", category = Category.COMBAT)
public final class SilentMurderAugustus extends Module {

    static final List<Item> WEAPONS = Arrays.asList(
            Items.iron_sword, Item.getItemById(130), Items.cooked_chicken, Items.bone,
            Items.blaze_rod, Items.netherbrick, Items.carrot_on_a_stick, Items.stone_sword,
            Item.getItemById(19), Item.getItemById(32), Items.boat, Item.getItemById(382),
            Items.golden_pickaxe, Item.getItemById(320), Items.book, Items.apple,
            Items.prismarine_shard, Items.quartz, Items.diamond_sword, Items.name_tag,
            Items.diamond_shovel, Item.getByNameOrId("double_plant"), Items.pumpkin_pie,
            Items.diamond_hoe, Items.carrot, Item.getItemById(351), Items.fish,
            Items.cooked_fish, Items.shears, Items.iron_shovel, Items.golden_carrot,
            Items.wooden_sword, Items.stick, Items.stone_shovel, Items.cookie,
            Items.diamond_axe, Items.golden_sword, Items.wooden_axe
    );

    private final NumberValue tickDelay = new NumberValue("Tick Delay", this, 10.0, 0.0, 20.0, 1.0);
    private final BooleanValue timer = new BooleanValue("Timer", this, false);
    private final BooleanValue bypassBalance = new BooleanValue("Bypass balance checks", this, true);

    private int lastAttackTick = Integer.MIN_VALUE;
    private int previousSlot = -1;
    private boolean pendingBalanceSkip;
    private boolean usedTimerBoost;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.previousSlot = -1;
        int slot = this.findWeaponSlot();
        if (slot == -1 || slot == aEg.thePlayer.inventory.currentItem
                || aEg.thePlayer.ticksExisted - this.lastAttackTick <= this.tickDelay.wo().intValue()) {
            return;
        }
        this.lastAttackTick = aEg.thePlayer.ticksExisted;
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        PacketUtil.sendNoEvent(new l(slot));
        if (this.timer.wo() && aEg.timer.elapsedTicks == 1) {
            aEg.timer.elapsedTicks = 2;
            this.usedTimerBoost = true;
        }
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (!this.timer.wo() && this.previousSlot != -1) {
            this.restore();
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        if (this.timer.wo() && this.previousSlot != -1) {
            this.restore();
            if (this.usedTimerBoost && this.bypassBalance.wo()) {
                this.pendingBalanceSkip = true;
            }
            this.usedTimerBoost = false;
        }
        if (this.pendingBalanceSkip && aEg.timer.elapsedTicks > 0) {
            aEg.timer.elapsedTicks--;
            aEg.timer.bWm = 0.0F;
            this.pendingBalanceSkip = false;
        }
    };

    private int findWeaponSlot() {
        for (int i = 36; i < 45; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack != null && (WEAPONS.contains(stack.getItem()) || stack.getItem() instanceof ItemDye)) {
                return i - 36;
            }
        }
        return -1;
    }

    private void restore() {
        if (this.previousSlot != -1 && aEg.thePlayer != null) {
            PacketUtil.sendNoEvent(new l(this.previousSlot));
        }
        this.previousSlot = -1;
    }

    @Override
    public void onDisable() {
        this.restore();
        this.pendingBalanceSkip = false;
        this.usedTimerBoost = false;
    }
}