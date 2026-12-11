package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.AttackEvent;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import java.util.Locale;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.client.l;

/** 攻击前切到名称匹配的武器槽，下一 tick 切回；用于 Murder Mystery 等模式。 */
@ModuleInfo(aliases = {"SilentMurder"}, description = "攻击时静默切换到指定武器（Augustus 参考）", category = Category.COMBAT)
public final class SilentMurder extends Module {
    private final StringValue names = new StringValue("Weapon Names", this, "knife,sword");
    private final NumberValue delay = new NumberValue("Delay (ticks)", this, 0.0, 0.0, 20.0, 1.0);
    private int previousSlot = -1;
    private int restoreTick = -1;
    private int lastSwitchTick = -100;
    private String[] parsedNames = new String[0];
    private String lastSetting = "";

    @EventLink
    public final Listener<AttackEvent> onAttack = event -> {
        if (event.isCancelled() || event.getLiving() == null || aEg.thePlayer == null || aEg.theWorld == null
                || this.restoreTick != -1 || aEg.thePlayer.ticksExisted - this.lastSwitchTick < this.delay.wo().intValue()) {
            return;
        }
        int slot = this.findWeaponSlot();
        if (slot < 0 || slot == aEg.thePlayer.inventory.currentItem) {
            return;
        }
        this.previousSlot = aEg.thePlayer.inventory.currentItem;
        aEg.thePlayer.inventory.currentItem = slot;
        PacketUtil.sendNoEvent(new l(slot));
        this.restoreTick = aEg.thePlayer.ticksExisted + 1;
        this.lastSwitchTick = aEg.thePlayer.ticksExisted;
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (this.restoreTick != -1 && aEg.thePlayer != null && aEg.thePlayer.ticksExisted >= this.restoreTick) {
            this.restore();
        }
    };

    private int findWeaponSlot() {
        String setting = this.names.wo();
        if (!setting.equals(this.lastSetting)) {
            this.lastSetting = setting;
            this.parsedNames = setting.toLowerCase(Locale.ROOT).split("\\s*,\\s*");
        }
        for (int slot = 0; slot < 9; ++slot) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[slot];
            if (stack == null) {
                continue;
            }
            String name = stack.getDisplayName() == null ? "" : stack.getDisplayName().toLowerCase(Locale.ROOT);
            for (String weapon : this.parsedNames) {
                if (!weapon.isEmpty() && name.contains(weapon)) {
                    return slot;
                }
            }
        }
        return -1;
    }

    private void restore() {
        if (aEg.thePlayer != null && this.previousSlot >= 0) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
            PacketUtil.sendNoEvent(new l(this.previousSlot));
        }
        this.previousSlot = -1;
        this.restoreTick = -1;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.previousSlot = -1;
        this.restoreTick = -1;
    };

    @Override
    public void onDisable() {
        this.restore();
    }
}