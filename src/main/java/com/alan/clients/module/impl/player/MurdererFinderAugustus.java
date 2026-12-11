package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemDye;
import net.minecraft.item.ItemStack;

/**
 * MurdererFinder，移植自 Augustus：
 * 扫描在场玩家手持物，命中 Hypixel Murder Mystery 的凶器物品集合（或染料）即记为凶手，首次发现时可选播放提示音。
 * 参考的提示音是自带资源 ClientSounds.AUGUSTUS_TEXTURE7，本工程改用香草 "random.orb" 并按音量缩放；
 * 参考的授权时间戳校验未复刻（本工程无该授权体系）。
 */
@ModuleInfo(aliases = {"MurdererFinder - Augustus"}, description = "Murder Mystery 凶器识别（移植自 Augustus）", category = Category.PLAYER)
public final class MurdererFinderAugustus extends Module {

    // 惰性构建：模块类可能在 Items 注册完成前被加载，静态块里直接取 Item 不安全
    private static Set<Item> WEAPONS;

    private static Set<Item> weapons() {
        if (WEAPONS == null) {
            Set<Item> set = new HashSet<>();
            add(set, Items.iron_sword, Items.stone_sword, Items.diamond_sword, Items.golden_sword, Items.wooden_sword);
            add(set, Items.cooked_chicken, Item.getItemById(364), Items.cooked_fish, Items.bone, Items.blaze_rod);
            add(set, Items.netherbrick, Items.carrot_on_a_stick, Items.boat, Items.golden_pickaxe, Items.diamond_pickaxe);
            add(set, Items.book, Items.apple, Items.prismarine_shard, Items.quartz, Items.name_tag);
            add(set, Items.diamond_shovel, Items.pumpkin_pie, Items.diamond_hoe, Items.carrot);
            add(set, Items.fish, Items.shears, Items.iron_shovel, Items.golden_carrot, Items.stick);
            add(set, Items.stone_shovel, Items.cookie, Items.diamond_axe, Items.wooden_axe);
            add(set, Item.getItemById(130), Item.getItemById(19), Item.getItemById(32), Item.getItemById(382),
                    Item.getItemById(351), Item.getByNameOrId("double_plant"));
            WEAPONS = set;
        }
        return WEAPONS;
    }

    private final BooleanValue acousticWarning = new BooleanValue("Acoustic Warning", this, true);
    private final NumberValue volume = new NumberValue("Volume", this, 93.0, 0.0, 100.0, 1.0,
            () -> this.acousticWarning.wo());

    private final Set<String> detected = new HashSet<>();
    private boolean shouldPlayWarning = true;

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == null || player == aEg.thePlayer || this.detected.contains(player.getName())) {
                continue;
            }
            ItemStack held = player.getHeldItem();
            if (held == null) {
                continue;
            }
            Item item = held.getItem();
            if (item != null && (weapons().contains(item) || item instanceof ItemDye)) {
                this.detected.add(player.getName());
            }
        }
        if (!this.detected.isEmpty() && this.shouldPlayWarning && this.acousticWarning.wo()) {
            // 用香草音效替代参考的自带资源；音量 0~100 映射到 0~1
            aEg.theWorld.playSound(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ,
                    "random.orb", this.volume.wo().floatValue() / 100.0F, 1.0F, false);
        }
        this.shouldPlayWarning = this.detected.isEmpty();
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        this.detected.clear();
        this.shouldPlayWarning = true;
    };

    public boolean isMurderer(String name) {
        return this.isEnabled() && this.detected.contains(name);
    }

    private static void add(Set<Item> set, Item... items) {
        for (Item item : items) {
            if (item != null) {
                set.add(item);
            }
        }
    }

    @Override
    public void onEnable() {
        this.detected.clear();
        this.shouldPlayWarning = true;
    }

    @Override
    public void onDisable() {
        this.detected.clear();
    }
}
