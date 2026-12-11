package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/**
 * InventoryTracker，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 逐 tick 对比背包快照，把物品增/删/换/数量变化写成带颜色的滚动日志，
 * 每条按寿命淡出。位置可拖动（DragValue）。
 */
@ModuleInfo(aliases = {"InventoryTracker - FDPClient"}, description = "背包变化滚动日志（移植自 FDPClient）", category = Category.PLAYER)
public final class InventoryTrackerFDPClient extends Module {

    private final DragValue position = new DragValue("Position", this, new Vector2d(4.0, 60.0));
    private final NumberValue maxEntries = new NumberValue("Max Entries", this, 6.0, 1.0, 20.0, 1.0);
    private final NumberValue lifetime = new NumberValue("Lifetime", this, 5000.0, 1000.0, 30000.0, 500.0);
    private final NumberValue fadeTime = new NumberValue("Fade Time", this, 500.0, 0.0, 3000.0, 50.0);
    private final BooleanValue showSlot = new BooleanValue("Show Slot", this, true);
    private final BooleanValue showCount = new BooleanValue("Show Count", this, true);

    private final Deque<LogEntry> log = new ArrayDeque<>();
    private final Map<Integer, Snapshot> previous = new HashMap<>();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        ItemStack[] main = aEg.thePlayer.inventory.mainInventory;
        for (int slot = 0; slot < main.length; slot++) {
            ItemStack stack = main[slot];
            Snapshot old = this.previous.get(slot);
            if (stack == null || stack.stackSize <= 0) {
                if (old != null) {
                    this.push("§c- " + this.describe(old) + this.slotLabel(slot));
                    this.previous.remove(slot);
                }
                continue;
            }
            // 先用廉价字段比较，只有新增/换物品时才取显示名建对象，避免每 tick 全量分配
            int id = Item.getIdFromItem(stack.getItem());
            int meta = stack.getItemDamage();
            int count = stack.stackSize;
            if (old == null) {
                Snapshot current = snapshot(stack);
                this.push("§a+ " + this.describe(current) + this.slotLabel(slot));
                this.previous.put(slot, current);
            } else if (old.itemId != id || old.meta != meta) {
                Snapshot current = snapshot(stack);
                this.push("§b~ " + old.name + " §7-> §b" + this.describe(current) + this.slotLabel(slot));
                this.previous.put(slot, current);
            } else if (this.showCount.wo() && old.count != count) {
                int diff = count - old.count;
                String sign = diff > 0 ? "§a+" + diff : "§c" + diff;
                this.push("§b~ " + old.name + " §7(" + sign + "§7)" + this.slotLabel(slot));
                this.previous.put(slot, new Snapshot(old.name, count, id, meta));
            }
        }
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings.hideGUI) {
            return;
        }
        long now = System.currentTimeMillis();
        long life = this.lifetime.wo().longValue();
        long fade = Math.min(this.fadeTime.wo().longValue(), life);
        this.log.removeIf(entry -> now - entry.time > life);
        if (this.log.isEmpty()) {
            return;
        }
        float x = (float) this.position.apP.x;
        float y = (float) this.position.apP.y;
        float lineHeight = aEg.fontRendererObj.height() + 2.0F;
        for (LogEntry entry : this.log) {
            long age = now - entry.time;
            float alpha = 1.0F;
            if (fade > 0 && age > life - fade) {
                alpha = Math.max(0.0F, Math.min(1.0F, (life - age) / (float) fade));
            }
            int a = Math.max(0, Math.min(255, (int) (alpha * 255.0F)));
            if (a <= 0) {
                y += lineHeight;
                continue;
            }
            int width = aEg.fontRendererObj.getStringWidth(entry.text);
            RenderUtil.d(x - 2.0, y - 1.0, width + 4.0, lineHeight,
                    new Color(0, 0, 0, Math.min(160, (int) (a * 0.5F))));
            aEg.fontRendererObj.b(entry.text, x, y, new Color(255, 255, 255, a).getRGB(), true);
            y += lineHeight;
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    private void push(String text) {
        this.log.addFirst(new LogEntry(text, System.currentTimeMillis()));
        while (this.log.size() > this.maxEntries.wo().intValue()) {
            this.log.removeLast();
        }
    }

    private String slotLabel(int slot) {
        if (!this.showSlot.wo()) {
            return "";
        }
        return slot <= 8 ? " §7[hotbar " + (slot + 1) + "]" : " §7[slot " + slot + "]";
    }

    private String describe(Snapshot snap) {
        return this.showCount.wo() && snap.count > 1 ? snap.name + " §7x" + snap.count : snap.name;
    }

    private static Snapshot snapshot(ItemStack stack) {
        if (stack == null || stack.stackSize <= 0) {
            return null;
        }
        String name = stack.getDisplayName();
        return new Snapshot(name == null ? "Item" : name, stack.stackSize,
                Item.getIdFromItem(stack.getItem()), stack.getItemDamage());
    }

    private void reset() {
        this.log.clear();
        this.previous.clear();
    }

    @Override
    public void onEnable() {
        this.reset();
    }

    @Override
    public void onDisable() {
        this.reset();
    }

    private static final class LogEntry {
        private final String text;
        private final long time;

        private LogEntry(String text, long time) {
            this.text = text;
            this.time = time;
        }
    }

    private static final class Snapshot {
        private final String name;
        private final int count;
        private final int itemId;
        private final int meta;

        private Snapshot(String name, int count, int itemId, int meta) {
            this.name = name;
            this.count = count;
            this.itemId = itemId;
            this.meta = meta;
        }
    }
}