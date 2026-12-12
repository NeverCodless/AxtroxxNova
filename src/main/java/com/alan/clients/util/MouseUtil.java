package com.alan.clients.util;

import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.vector.Vector2d;
import org.lwjgl.input.Mouse;

public class MouseUtil implements InstanceAccess {
    public MouseUtil() {
    }

    public static boolean isHovered(double var0, double var2, double var4, double var6, int var8, int var9) {
        return var8 >= var0 && var8 < var0 + var4 && var9 >= var2 && var9 < var2 + var6;
    }

    public static boolean e(double var0, double var2, double var4, double var6) {
        Vector2d vector2d = rU();
        return vector2d.x >= var0 && vector2d.x < var0 + var4 && vector2d.y >= var2 && vector2d.y < var2 + var6;
    }

    public static Vector2d rU() {
        int i = aEg.jY.getScaledWidth();
        int j = aEg.jY.getScaledHeight();
        // displayHeight/Width 在窗口最小化或 Android 切后台时可能为 0，直接除会得 NaN/Infinity 让点击坐标失效
        int dw = Math.max(1, aEg.displayWidth);
        int dh = Math.max(1, aEg.displayHeight);
        int k = Mouse.getX() * i / dw;
        int l = j - Mouse.getY() * j / dh - 1;
        return new Vector2d(k, l);
    }
}
