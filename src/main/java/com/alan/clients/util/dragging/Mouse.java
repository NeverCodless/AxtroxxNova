package com.alan.clients.util.dragging;

import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.util.vector.Vector2d;
import net.minecraft.client.gui.ScaledResolution;

public class Mouse implements InstanceAccess {
    public Mouse() {
    }

    public static Vector2d getMouse() {
        ScaledResolution scaledresolution = aEg.jY;
        int dw = Math.max(1, aEg.displayWidth);
        int dh = Math.max(1, aEg.displayHeight);
        int i = org.lwjgl.input.Mouse.getX() * scaledresolution.getScaledWidth() / dw;
        int j = scaledresolution.getScaledHeight() - org.lwjgl.input.Mouse.getY() * scaledresolution.getScaledHeight() / dh - 1;
        return new Vector2d(i, j);
    }
}
