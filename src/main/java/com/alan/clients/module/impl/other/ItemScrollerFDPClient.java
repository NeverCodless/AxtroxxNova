package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.lwjgl.input.Mouse;

import java.lang.reflect.Field;

/**
 * ItemScroller，移植自 FDPClient（GPL-3.0，按逻辑独立重写）：
 * 在容器界面按住鼠标拖过格子，逐个 shift 转移物品（quick-move），每格只触发一次。
 * FDP 用 Mixin accessor 取 hoveredSlot，这里改为反射 guiLeft/guiTop + 鼠标坐标推算槽位。
 * 光标上有物品时不介入，避免干扰原版拖拽分配。
 */
@ModuleInfo(aliases = {"ItemScroller - FDPClient"}, description = "容器内拖拽批量转移物品（移植自 FDPClient）", category = Category.PLAYER)
public final class ItemScrollerFDPClient extends Module {

    private final ModeValue button = new ModeValue("Button", this)
            .add(new SubMode("Left")).add(new SubMode("Right")).add(new SubMode("Both"))
            .setDefault("Both");

    private static Field guiLeftField;
    private static Field guiTopField;
    private static boolean fieldsChecked;

    private int lastSlot = -1;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!(aEg.currentScreen instanceof GuiContainer)) {
            this.lastSlot = -1;
            return;
        }
        String mode = this.button.wo().getName();
                boolean axtroxx$switch0;
        switch ((mode)) {
            case "Left":
                axtroxx$switch0 = Mouse.isButtonDown(0);
                break;
            case "Right":
                axtroxx$switch0 = Mouse.isButtonDown(1);
                break;
            default:
                axtroxx$switch0 = Mouse.isButtonDown(0) || Mouse.isButtonDown(1);
                break;
        }
boolean held = axtroxx$switch0;
        if (!held) {
            this.lastSlot = -1;
            return;
        }
        // 光标上有物品时交给原版拖拽分配
        if (aEg.thePlayer.inventory.getItemStack() != null) {
            return;
        }
        Slot slot = this.hoveredSlot(((GuiContainer) (aEg.currentScreen)));
        if (slot == null || slot.slotNumber == this.lastSlot) {
            return;
        }
        this.lastSlot = slot.slotNumber;
        if (!slot.getHasStack()) {
            return;
        }
        // mode 1 = quick-move（shift-click）
        aEg.playerController.windowClick(aEg.thePlayer.openContainer.windowId, slot.slotNumber, 0, 1, aEg.thePlayer);
    };

    private Slot hoveredSlot(GuiContainer screen) {
        int guiLeft = readField(guiLeftField(), screen);
        int guiTop = readField(guiTopField(), screen);
        if (guiLeft == Integer.MIN_VALUE || guiTop == Integer.MIN_VALUE) {
            return null;
        }
        ScaledResolution resolution = new ScaledResolution(aEg);
        int mouseX = Mouse.getX() * resolution.getScaledWidth() / aEg.displayWidth;
        int mouseY = resolution.getScaledHeight() - Mouse.getY() * resolution.getScaledHeight() / Math.max(1, aEg.displayHeight) - 1;
        int x = mouseX - guiLeft;
        int y = mouseY - guiTop;
        for (Slot slot : screen.inventorySlots.inventorySlots) {
            if (x >= slot.xDisplayPosition - 1 && x < slot.xDisplayPosition + 17
                    && y >= slot.yDisplayPosition - 1 && y < slot.yDisplayPosition + 17) {
                return slot;
            }
        }
        return null;
    }

    private static int readField(Field field, GuiContainer screen) {
        if (field == null) {
            return Integer.MIN_VALUE;
        }
        try {
            return field.getInt(screen);
        } catch (Throwable throwable) {
            return Integer.MIN_VALUE;
        }
    }

    private static Field guiLeftField() {
        ensureFields();
        return guiLeftField;
    }

    private static Field guiTopField() {
        ensureFields();
        return guiTopField;
    }

    private static void ensureFields() {
        if (fieldsChecked) {
            return;
        }
        fieldsChecked = true;
        try {
            guiLeftField = GuiContainer.class.getDeclaredField("guiLeft");
            guiLeftField.setAccessible(true);
            guiTopField = GuiContainer.class.getDeclaredField("guiTop");
            guiTopField.setAccessible(true);
        } catch (Throwable throwable) {
            guiLeftField = null;
            guiTopField = null;
        }
    }

    @Override
    public void onDisable() {
        this.lastSlot = -1;
    }
}