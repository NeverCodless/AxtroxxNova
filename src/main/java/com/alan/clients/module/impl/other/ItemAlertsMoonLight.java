package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * ItemAlerts，移植自 MoonLight：
 * 扫描附近玩家手持的剑/工具、穿着的盔甲和隐身状态，首次发现时在聊天栏提示。
 * 原版按玩家分了一堆集合，这里统一成“玩家 -> 已提示标记”，逻辑等价且更好维护。
 * 为避免每 tick 扫全服，按 10 tick 节流并限制距离。
 */
@ModuleInfo(aliases = {"ItemAlerts - MoonLight"}, description = "附近玩家装备提示（移植自 MoonLight）", category = Category.PLAYER)
public final class ItemAlertsMoonLight extends Module {

    private final BooleanValue swords = new BooleanValue("Swords", this, true);
    private final BooleanValue includeStone = new BooleanValue("Include Stone", this, true);
    private final BooleanValue tools = new BooleanValue("Tools", this, true);
    private final BooleanValue armor = new BooleanValue("Armor", this, true);
    private final BooleanValue invisible = new BooleanValue("Invisible", this, true);
    private final NumberValue range = new NumberValue("Range", this, 64.0, 8.0, 128.0, 8.0);

    private final Map<EntityPlayer, String> heldAlerts = new HashMap<>();
    private final Map<EntityPlayer, String> armorAlerts = new HashMap<>();
    private final Set<EntityPlayer> invisibleAlerts = new HashSet<>();
    private int ticks;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 10 tick 一次，既省性能又能及时发现换装
        if (++this.ticks % 10 != 0) {
            return;
        }
        double max = this.range.wo().doubleValue();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead || player.getDistanceToEntity(aEg.thePlayer) > max) {
                continue;
            }
            this.checkHeld(player);
            if (this.armor.wo()) {
                this.checkArmor(player);
            }
            if (this.invisible.wo()) {
                this.checkInvisible(player);
            }
        }
        // 玩家离开世界/死亡后实体引用不会自动消失，定期清掉，避免跨服长局内存累积
        this.heldAlerts.keySet().removeIf(player -> player.isDead || player.worldObj != aEg.theWorld);
        this.armorAlerts.keySet().removeIf(player -> player.isDead || player.worldObj != aEg.theWorld);
        this.invisibleAlerts.removeIf(player -> player.isDead || player.worldObj != aEg.theWorld);
    };

    private void checkHeld(EntityPlayer player) {
        ItemStack held = player.getHeldItem();
        String alert = null;
        if (held != null) {
            if (this.swords.wo() && held.getItem() instanceof ItemSword) {
                alert = swordAlert(((ItemSword) held.getItem()).getToolMaterialName());
            } else if (this.tools.wo() && held.getItem() instanceof ItemTool) {
                alert = toolAlert(((ItemTool) held.getItem()).getToolMaterialName());
            }
        }
        if (alert == null) {
            // 换回普通物品后清掉记录，下次再掏出来还能提示
            this.heldAlerts.remove(player);
            return;
        }
        if (!alert.equals(this.heldAlerts.put(player, alert))) {
            ChatUtil.b("%s has %s", player.getName(), alert);
        }
    }

    private String swordAlert(String material) {
        String name = materialName(material);
        if (name == null || ("Stone".equals(name) && !this.includeStone.wo())) {
            return null;
        }
        return "an " + name + " Sword";
    }

    private String toolAlert(String material) {
        String name = materialName(material);
        return name == null ? null : "a " + name + " Pickaxe";
    }

    /** 1.8.9 内部把钻石材质叫 EMERALD，这里转成玩家能看懂的名字。 */
    private static String materialName(String material) {
        String lower = material.toLowerCase();
        if (lower.contains("emerald") || lower.contains("diamond")) {
            return "Diamond";
        }
        if (lower.contains("iron")) {
            return "Iron";
        }
        if (lower.contains("stone")) {
            return "Stone";
        }
        if (lower.contains("gold")) {
            return "Golden";
        }
        return null;
    }

    private void checkArmor(EntityPlayer player) {
        String best = null;
        for (ItemStack stack : player.inventory.armorInventory) {
            if (stack != null && stack.getItem() instanceof ItemArmor) {
                String material = ((ItemArmor) stack.getItem()).getArmorMaterial().name().toLowerCase();
                String name = materialName(material);
                if (name != null && (best == null || rank(name) > rank(best))) {
                    best = name;
                }
            }
        }
        if (best == null) {
            this.armorAlerts.remove(player);
            return;
        }
        if (!best.equals(this.armorAlerts.put(player, best))) {
            ChatUtil.b("%s has %s Armor", player.getName(), best);
        }
    }

    private static int rank(String name) {
        if ("Diamond".equals(name)) {
            return 4;
        }
        if ("Iron".equals(name)) {
            return 3;
        }
        if ("Golden".equals(name)) {
            return 2;
        }
        return 1;
    }

    private void checkInvisible(EntityPlayer player) {
        if (player.isInvisible()) {
            if (this.invisibleAlerts.add(player)) {
                ChatUtil.b("%s is Invisible", player.getName());
            }
        } else {
            this.invisibleAlerts.remove(player);
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.heldAlerts.clear();
        this.armorAlerts.clear();
        this.invisibleAlerts.clear();
        this.ticks = 0;
    };

    @Override
    public void onEnable() {
        this.ticks = 0;
        this.heldAlerts.clear();
        this.armorAlerts.clear();
        this.invisibleAlerts.clear();
    }

    @Override
    public void onDisable() {
        this.heldAlerts.clear();
        this.armorAlerts.clear();
        this.invisibleAlerts.clear();
    }
}
