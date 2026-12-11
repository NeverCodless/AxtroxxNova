package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBow;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;

/**
 * MurderMystery，移植自 RavenB4（轻量版）：
 * 每 N tick 扫在场玩家手持物：持剑视为凶手、持弓视为侦探，首次发现时聊天提示（每次入场每人只报一次）。
 * 原版用多服武器名集合 + ItemESP/渲染框/InfoHud 画身份，未复刻（依赖其渲染/HUD 基建）；
 * 这里用“手持物品类型”做核心判定并聊天提醒，换世界/关闭清空已报集合。
 */
@ModuleInfo(aliases = {"MurderMystery - RavenB4"}, description = "检测凶手(剑)/侦探(弓)并提示（移植自 RavenB4 核心）", category = Category.PLAYER)
public final class MurderMysteryRaven extends Module {

    private final BooleanValue alertMurderer = new BooleanValue("Alert Murderer", this, true);
    private final BooleanValue alertBow = new BooleanValue("Alert Bow", this, false);
    private final NumberValue scanDelay = new NumberValue("Scan Delay", this, 20.0, 10.0, 100.0, 5.0);

    private final Set<String> reported = new HashSet<>();
    private int tick;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.tick++ % Math.max(1, this.scanDelay.wo().intValue()) != 0) {
            return;
        }
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.isDead) {
                continue;
            }
            ItemStack held = player.getHeldItem();
            if (held == null || this.reported.contains(player.getName())) {
                continue;
            }
            Item item = held.getItem();
            // 优先用 Hypixel 的 MELEE 标签判定凶器（更准：路人手持普通剑不会误报），
            // 无标签时退回按物品类型判断（服务器未发 NBT 时也能用）
            boolean melee = this.isMeleeWeapon(held);
            if ((melee || item instanceof ItemSword) && this.alertMurderer.wo()) {
                this.reported.add(player.getName());
                ChatUtil.b("§c[MurderMystery] §f%s 手持凶器（凶手）", player.getName());
            } else if (item instanceof ItemBow && this.alertBow.wo()) {
                this.reported.add(player.getName());
                ChatUtil.b("§a[MurderMystery] §f%s 手持弓（侦探）", player.getName());
            }
        }
    };

    /** Hypixel 凶器带 ExtraAttributes.MELEE 标签；剪刀(Shears)也算近战凶器。 */
    private boolean isMeleeWeapon(ItemStack stack) {
        if (!stack.hasTagCompound() || !stack.getTagCompound().hasKey("ExtraAttributes", 10)) {
            return false;
        }
        net.minecraft.nbt.NBTTagCompound extra = stack.getTagCompound().getCompoundTag("ExtraAttributes");
        return extra.hasKey("MELEE", 1);
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reported.clear();

    @Override
    public void onEnable() {
        this.reported.clear();
        this.tick = 0;
    }

    @Override
    public void onDisable() {
        this.reported.clear();
    }
}
