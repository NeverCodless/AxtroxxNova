package com.alan.clients.module.impl.render;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.module.impl.player.Scaffold;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.value.impl.BooleanValue;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

/**
 * ScaffoldCounter，移植自 MoonLight：
 * Scaffold 开启时在准星下方显示手持方块数量，64 以下红、128 以下黄、以上绿。
 * MoonLight 读取 Scaffold 内部选块，这里按“当前手持方块类型”统计，
 * 并可选只统计快捷栏，避免依赖 Scaffold 的私有实现。
 */
@ModuleInfo(aliases = {"ScaffoldCounter - MoonLight"}, description = "Scaffold 方块数量显示（移植自 MoonLight）", category = Category.RENDER)
public final class ScaffoldCounterMoonLight extends Module {

    private final BooleanValue hotbarOnly = new BooleanValue("Hotbar Only", this, true);

    private Scaffold scaffold;
    private Item heldItem;
    private int cachedCount = -1;
    private int ticks;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        // 模块实例常驻，只查一次，避免每帧在 850 个模块里线性搜索
        if (this.scaffold == null) {
            this.scaffold = Client.a.g().c(Scaffold.class);
        }
        if (this.scaffold == null || !this.scaffold.isEnabled()) {
            return;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        if (held == null || !(held.getItem() instanceof ItemBlock)) {
            return;
        }
        // 每 5 帧或换方块时重算，背包数量不需要逐帧刷新
        if (this.cachedCount < 0 || held.getItem() != this.heldItem || ++this.ticks % 5 == 0) {
            this.heldItem = held.getItem();
            this.cachedCount = this.count(held);
        }
        int count = this.cachedCount;
        String text = String.valueOf(count);
        ScaledResolution resolution = event.getScaledResolution();
        float x = resolution.getScaledWidth() / 2.0F - aEg.fontRendererObj.getStringWidth(text) / 2.0F;
        float y = resolution.getScaledHeight() / 2.0F + 12.0F;
        aEg.fontRendererObj.b(text, x, y, this.color(count));
    };

    private int count(ItemStack held) {
        int end = this.hotbarOnly.wo() ? 9 : aEg.thePlayer.inventory.mainInventory.length;
        int total = 0;
        for (int i = 0; i < end; i++) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == held.getItem()) {
                total += stack.stackSize;
            }
        }
        return total;
    }

    /** 与原版一致：<64 红，<128 黄，其余绿。 */
    private int color(int count) {
        if (count >= 128) {
            return 0xFF55FF55;
        }
        if (count >= 64) {
            return 0xFFFFFF55;
        }
        return 0xFFFF5555;
    }
}
