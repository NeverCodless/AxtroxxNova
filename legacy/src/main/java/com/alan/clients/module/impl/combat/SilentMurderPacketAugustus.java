package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.l;

/**
 * SilentMurder Packet，移植自 Augustus 非 Timer 模式：
 * 攻击前只发 C09 切 Murder 武器，PostMotion 立即发回原槽，不碰客户端 currentItem。
 * 与 SilentMurder - Augustus（双模式）、SilentMurder Timer - Augustus 独立。
 */
@ModuleInfo(aliases = {"SilentMurder Packet - Augustus"}, description = "纯发包切武器（Augustus Packet 变体）", category = Category.COMBAT)
public final class SilentMurderPacketAugustus extends Module {

    private final NumberValue tickDelay = new NumberValue("Tick Delay", this, 10.0, 0.0, 20.0, 1.0);

    private int lastAttackTick = Integer.MIN_VALUE;
    private int previousSlot = -1;

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        this.previousSlot = -1;
        int slot = this.findWeaponSlot();
        // lastAttackTick 初值为 Integer.MIN_VALUE，直接相减会整型溢出，首次攻击被误判为冷却中
        boolean coolingDown = this.lastAttackTick != Integer.MIN_VALUE
                && aEg.thePlayer.ticksExisted - this.lastAttackTick <= this.tickDelay.wo().intValue();
        if (slot == -1 || slot == aEg.thePlayer.inventory.currentItem || coolingDown) {
            return;
        }
        this.lastAttackTick = aEg.thePlayer.ticksExisted;
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        PacketUtil.sendNoEvent(new l(slot));
    };

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (this.previousSlot != -1) {
            PacketUtil.sendNoEvent(new l(this.previousSlot));
            this.previousSlot = -1;
        }
    };

    private int findWeaponSlot() {
        for (int i = 36; i < 45; i++) {
            ItemStack stack = aEg.thePlayer.inventoryContainer.getSlot(i).getStack();
            if (stack != null && (SilentMurderAugustus.WEAPONS.contains(stack.getItem()) || stack.getItem() instanceof ItemDye)) {
                return i - 36;
            }
        }
        return -1;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.previousSlot = -1;

    @Override
    public void onDisable() {
        if (this.previousSlot != -1) {
            PacketUtil.sendNoEvent(new l(this.previousSlot));
        }
        this.previousSlot = -1;
    }
}