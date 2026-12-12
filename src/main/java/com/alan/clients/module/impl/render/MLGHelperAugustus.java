package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.ColorValue;
import com.alan.clients.value.impl.NumberValue;
import java.awt.Color;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.block.BlockAir;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MovingObjectPosition;

/**
 * MLGHelper，移植自 Augustus：
 * 手持/web 或水桶时，朝准星方向的方块计算落差高度，并按“走路/跳跃/两者/不可能”分类提示，
 * 帮你在极限高度落地前决定是否泼水。落差表与参考实现一致（走/跳/两者三张高度表）。
 * 仅屏幕提示，不自动放水（原版亦不自动）。
 */
@ModuleInfo(aliases = {"MLGHelper - Augustus"}, description = "MLG 极限落地高度提示（移植自 Augustus）", category = Category.RENDER)
public final class MLGHelperAugustus extends Module {

    private static final int[] WALK_HEIGHTS = {
        16, 19, 22, 24, 27, 29, 34, 36, 38, 40, 42, 49, 51, 53, 55, 58, 60, 62, 65, 67, 69,
        72, 74, 77, 79, 82, 85, 87, 90, 93, 95, 98, 101, 104, 106, 109, 112, 115, 118, 119, 121,
        127, 130, 133, 135, 136
    };
    private static final int[] JUMP_HEIGHTS = {
        17, 18, 20, 23, 28, 30, 31, 35, 37, 39, 41, 43, 45, 50, 52, 54, 56, 59, 61, 63, 66, 68,
        71, 73, 76, 78, 81, 83, 86, 89, 91, 94, 97, 100, 103, 105, 107, 108, 111, 114, 117, 122, 125, 128
    };
    private static final int[] BOTH_HEIGHTS = {10, 11, 13, 14, 15, 22, 26, 33, 47};

    private final NumberValue minDistance = new NumberValue("Min Distance", this, 10.0, 0.0, 100.0, 1.0);
    private final NumberValue maxDistance = new NumberValue("Max Distance", this, 100.0, 0.0, 100.0, 1.0);
    private final NumberValue posX = new NumberValue("PosX", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue posY = new NumberValue("PosY", this, 50.0, 0.0, 100.0, 1.0);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 4.0, 0.1);
    private final ColorValue color = new ColorValue("Color", this, new Color(255, 255, 255));

    private final Set<Integer> walk = toSet(WALK_HEIGHTS);
    private final Set<Integer> jump = toSet(JUMP_HEIGHTS);
    private final Set<Integer> both = toSet(BOTH_HEIGHTS);

    /** Java 8 兼容：int[] → Set&lt;Integer&gt;（Stream.toList 是 Java 16+，Forge 栈不可用）。 */
    private static Set<Integer> toSet(int[] values) {
        Set<Integer> set = new HashSet<>();
        for (int value : values) {
            set.add(value);
        }
        return set;
    }

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        String outcome = this.evaluate();
        if (outcome == null) {
            return;
        }
        // 参考用 GL 缩放 + 百分比定位；这里用 FontManager 字体 + 同样的百分比/缩放语义
        double scaleValue = this.scale.wo().doubleValue();
        double width = event.getScaledResolution().getScaledWidth();
        double height = event.getScaledResolution().getScaledHeight();
        Font font = FontManager.MAIN.a((int) (16.0 * scaleValue), FontWeight.BOLD);
        double textWidth = font.getStringWidth(outcome);
        double x = width * this.posX.wo().doubleValue() / 100.0 - textWidth / 2.0;
        double y = height * this.posY.wo().doubleValue() / 100.0;
        font.a(outcome, x, y, this.color.wo().getRGB());
    };

    private String evaluate() {
        if (aEg.thePlayer.prevPosY != aEg.thePlayer.posY) {
            return null;
        }
        ItemStack held = aEg.thePlayer.getHeldItem();
        // 参考实现判断的是蜘蛛网(30)与水桶；空桶放不出水，判成空桶会导致提示永远不出现
        if (held == null || (held.getItem() != Item.getItemById(30) && held.getItem() != Items.water_bucket)) {
            return null;
        }
        MovingObjectPosition hit = aEg.thePlayer.rayTrace(256.0, 1.0F);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            return null;
        }
        BlockPos target = hit.getBlockPos();
        BlockPos origin = aEg.thePlayer.getPosition();
        if (Math.abs(target.getX() - origin.getX()) > this.maxDistance.wo().intValue()
                || Math.abs(target.getZ() - origin.getZ()) > this.maxDistance.wo().intValue()) {
            return null;
        }
        if (!(aEg.theWorld.getBlockState(target.up()).getBlock() instanceof BlockAir)) {
            return null;
        }
        // 参考实现分类的是 (落差 - 1)：站在方块顶面时落差从脚下算起
        int height = origin.getY() - target.getY() - 1;
        if (height <= this.minDistance.wo().intValue()) {
            return null;
        }
        if (this.walk.contains(height)) {
            return "WALK (" + height + ")";
        }
        if (this.jump.contains(height)) {
            return "JUMP (" + height + ")";
        }
        if (this.both.contains(height)) {
            return "BOTH (" + height + ")";
        }
        return "IMPOSSIBLE (" + height + ")";
    }
}
