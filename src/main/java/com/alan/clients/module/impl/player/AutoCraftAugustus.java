package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import net.minecraft.client.gui.inventory.GuiCrafting;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;

/**
 * AutoCraft，移植自 Augustus（Crafter 的安全子集）：
 * 在 2×2 合成界面里自动摆材料并合成，产物取回背包——材料来自背包、产物回背包，
 * 全程等价交换，不会丢物。
 * 做法是“试探式填充”：逐个合成格，从背包里逐个物品试放，用 `IRecipe.matches` 判定是否成立，
 * 成立就保留该物品，否则撤回换下一个。配方的材料表在原版是私有字段，拿不到，故用公开 API 反推。
 * 原版 Crafter 是“装备升级”逻辑（用更高阶材料重合成刀剑/护甲/鱼竿，含配方规划器/物品评分器/步骤执行器三个子系统），
 * 依赖其私有子系统未复刻（已记录）；这里实现通用单次自动合成，不做升级挑选。
 */
@ModuleInfo(aliases = {"AutoCraft - Augustus"}, description = "背包内自动合成（移植自 Augustus 安全子集）", category = Category.PLAYER)
public final class AutoCraftAugustus extends Module {

    private final NumberValue delay = new NumberValue("Delay (ms)", this, 120.0, 0.0, 1000.0, 20.0);
    private final BooleanValue onlyEmptyGrid = new BooleanValue("Only Empty Grid", this, true);
    private final BooleanValue repeat = new BooleanValue("Repeat", this, false);
    private final StringValue targetItem = new StringValue("Target Item", this, "");

    /**
     * GuiCrafting 槽位布局：0=产物槽，1.. 为合成格（2x2 界面 4 格 / 3x3 界面 9 格），
     * 之后是背包主栏与热键栏（热键栏固定在 37..45）。
     */
    private static final int RESULT_SLOT = 0;
    private static final int GRID_START = 1;
    private static final int GRID_SLOTS_2X2 = 4;
    private static final int GRID_SLOTS_3X3 = 9;
    private static final int HOTBAR_START = 37;
    private static final int HOTBAR_END = 46;

    private long nextAction;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(aEg.currentScreen instanceof GuiCrafting)) {
            return;
        }
        if (System.currentTimeMillis() < this.nextAction) {
            return;
        }
        GuiCrafting screen = (GuiCrafting) aEg.currentScreen;
        Container grid = screen.inventorySlots;
        if (this.onlyEmptyGrid.wo() && !this.isEmpty(grid)) {
            return;
        }
        IRecipe recipe = this.fill(grid);
        if (recipe == null) {
            return;
        }
        // 取出产物（产物槽为 0）
        this.click(RESULT_SLOT, 0, 0);
        this.nextAction = System.currentTimeMillis() + this.delay.wo().longValue();
        if (!this.repeat.wo()) {
            this.setEnabled(false);
        }
    };

    /** 试探式填充合成格，返回匹配成功的配方；失败则清空合成格。 */
    private IRecipe fill(Container grid) {
        int windowId = aEg.thePlayer.inventoryContainer.windowId;
        int slots = this.gridSlots(grid);
        for (int index = 0; index < slots; index++) {
            int slot = GRID_START + index;
            boolean filled = false;
            for (int invSlot = HOTBAR_START; invSlot < HOTBAR_END; invSlot++) {
                if (aEg.thePlayer.inventory.getStackInSlot(invSlot) == null) {
                    continue;
                }
                // 先把物品拿起（普通左键），再放进目标合成格
                aEg.playerController.windowClick(windowId, invSlot, 0, 0, aEg.thePlayer);
                aEg.playerController.windowClick(windowId, slot, 0, 0, aEg.thePlayer);
                IRecipe recipe = this.match(grid);
                if (recipe != null) {
                    filled = true;
                    break;
                }
                // 不匹配则从格子里撤回，换下一个物品
                aEg.playerController.windowClick(windowId, slot, 0, 1, aEg.thePlayer);
            }
            if (!filled) {
                this.clear(grid);
                return null;
            }
        }
        return this.match(grid);
    }

    private void clear(Container grid) {
        int windowId = aEg.thePlayer.inventoryContainer.windowId;
        int slots = this.gridSlots(grid);
        for (int index = 0; index < slots; index++) {
            int slot = GRID_START + index;
            if (this.stackAt(grid, slot) != null) {
                // shift 点击把格内物品退回背包
                aEg.playerController.windowClick(windowId, slot, 0, 1, aEg.thePlayer);
            }
        }
    }

    private IRecipe match(Container grid) {
        // IRecipe.matches 需要 InventoryCrafting：用 2x2 视图包装当前容器的合成格
        int slots = this.gridSlots(grid);
        int width = slots == GRID_SLOTS_3X3 ? 3 : 2;
        InventoryCrafting view = new InventoryCrafting(grid, GRID_START, width);
        for (int i = 0; i < slots; i++) {
            view.setInventorySlotContents(i, this.stackAt(grid, GRID_START + i));
        }
        for (IRecipe recipe : CraftingManager.getInstance().getRecipeList()) {
            if (recipe.getRecipeSize() > slots) {
                continue;
            }
            try {
                if (!recipe.matches(view, aEg.theWorld)) {
                    continue;
                }
                if (this.targetItem.wo() != null && !this.targetItem.wo().trim().isEmpty()
                        && !this.matchesTarget(recipe.getRecipeOutput())) {
                    continue;
                }
                return recipe;
            } catch (Throwable ignored) {
                // 个别配方在空网格下可能抛异常，跳过
            }
        }
        return null;
    }

    /** 目标物品匹配：按物品名（如 diamond_sword）或显示名包含关系判断。 */
    private boolean matchesTarget(ItemStack output) {
        if (output == null) {
            return false;
        }
        String target = this.targetItem.wo().trim();
        if (output.getItem() != null && output.getItem().getUnlocalizedName().equalsIgnoreCase(target)) {
            return true;
        }
        return output.getItem() != null && output.getItem().getUnlocalizedName().toLowerCase().contains(target.toLowerCase());
    }

    private boolean isEmpty(Container grid) {
        int slots = this.gridSlots(grid);
        for (int i = 0; i < slots; i++) {
            if (this.stackAt(grid, GRID_START + i) != null) {
                return false;
            }
        }
        return true;
    }

    /** 合成格数量：2x2 界面 4 格，3x3（工作台）界面 9 格。 */
    private int gridSlots(Container grid) {
        // 2x2 背包合成界面共 5+36=41 槽；3x3 工作台界面共 10+36=46 槽
        if (grid.inventorySlots == null) {
            return GRID_SLOTS_2X2;
        }
        return grid.inventorySlots.size() >= 46 ? GRID_SLOTS_3X3 : GRID_SLOTS_2X2;
    }

    /** 合成格物品：Container 中 GRID_START 起的连续若干个 slot。 */
    private ItemStack stackAt(Container grid, int slot) {
        if (grid.inventorySlots == null || slot < 0 || slot >= grid.inventorySlots.size()) {
            return null;
        }
        return grid.inventorySlots.get(slot).getStack();
    }

    private void click(int slot, int mouseButton, int mode) {
        aEg.playerController.windowClick(aEg.thePlayer.inventoryContainer.windowId, slot, mouseButton, mode, aEg.thePlayer);
    }

    @Override
    public void onDisable() {
        if (aEg.currentScreen instanceof GuiCrafting) {
            this.clear(((GuiCrafting) aEg.currentScreen).inventorySlots);
        }
    }
}
