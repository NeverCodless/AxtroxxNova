package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * ItemCounter，移植自 WizClient 的 ModItemCounter：
 * 可拖动 HUD，图标 + 数字显示背包里箭/金苹果/末影珍珠的总数量，为 0 时变红。
 * 原版只有箭和金苹果，这里补上珍珠（BedWars/UHC 同样刚需）并做成开关。
 * 数量每 5 帧重算一次，图标 ItemStack 只建一次，避免每帧分配。
 */
@ModuleInfo(aliases = {"ItemCounter - WizClient"}, description = "箭/金苹果/珍珠数量 HUD（移植自 WizClient）", category = Category.RENDER)
public final class ItemCounterWizClient extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(6.0, 160.0));
    private final BooleanValue arrows = new BooleanValue("Arrows", this, true);
    private final BooleanValue gapples = new BooleanValue("Golden Apples", this, true);
    private final BooleanValue pearls = new BooleanValue("Ender Pearls", this, true);

    private ItemStack arrowIcon;
    private ItemStack gappleIcon;
    private ItemStack pearlIcon;

    private int arrowCount;
    private int gappleCount;
    private int pearlCount;
    private int frames;

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        if (this.arrowIcon == null) {
            this.arrowIcon = new ItemStack(Items.arrow);
            this.gappleIcon = new ItemStack(Items.golden_apple);
            this.pearlIcon = new ItemStack(Items.ender_pearl);
        }
        if (++this.frames % 5 == 0 || this.frames == 1) {
            this.arrowCount = this.arrows.wo() ? this.count(Items.arrow) : 0;
            this.gappleCount = this.gapples.wo() ? this.count(Items.golden_apple) : 0;
            this.pearlCount = this.pearls.wo() ? this.count(Items.ender_pearl) : 0;
        }
        double x = this.position.apP.x;
        double y = this.position.apP.y;
        if (this.arrows.wo()) {
            x = this.entry(this.arrowIcon, this.arrowCount, x, y);
        }
        if (this.gapples.wo()) {
            x = this.entry(this.gappleIcon, this.gappleCount, x, y);
        }
        if (this.pearls.wo()) {
            this.entry(this.pearlIcon, this.pearlCount, x, y);
        }
    };

    /** 画一个「图标 + 数量」条目，返回下一个条目的起始 x。 */
    private double entry(ItemStack icon, int count, double x, double y) {
        aEg.getRenderItem().b(icon, x, y);
        String text = String.valueOf(count);
        int color = count > 0 ? 0xFFFFFFFF : 0xFFFF5555;
        aEg.fontRendererObj.b(text, (float) (x + 18.0), (float) (y + 4.0), color);
        return x + 18.0 + aEg.fontRendererObj.getStringWidth(text) + 6.0;
    }

    private int count(Item item) {
        int total = 0;
        for (ItemStack stack : aEg.thePlayer.inventory.mainInventory) {
            if (stack != null && stack.getItem() == item) {
                total += stack.stackSize;
            }
        }
        return total;
    }
}