package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import net.minecraft.client.entity.EntityPlayerSP;

import java.lang.reflect.Field;

/**
 * PerfectHorseJump，移植自 AirClient / LiquidBounce legacy（GPL-3.0，按逻辑独立重写）：
 * 每 tick 把马跳蓄力计数置 9、蓄力置满，骑马时永远满跳。
 * 本 jar 里 horseJumpPowerCounter/horseJumpPower 是 private（LB 假设公有），用一次性反射写入。
 */
@ModuleInfo(aliases = {"PerfectHorseJump - AirClient"}, description = "骑马永远满跳（移植自 AirClient）", category = Category.MOVEMENT)
public final class PerfectHorseJumpAirClient extends Module {

    private static Field counterField;
    private static Field powerField;
    private static boolean checked;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        ensureFields();
        if (counterField == null || powerField == null) {
            return;
        }
        try {
            counterField.setInt(aEg.thePlayer, 9);
            powerField.setFloat(aEg.thePlayer, 1.0F);
        } catch (Throwable ignored) {
        }
    };

    private static void ensureFields() {
        if (checked) {
            return;
        }
        checked = true;
        try {
            counterField = EntityPlayerSP.class.getDeclaredField("horseJumpPowerCounter");
            counterField.setAccessible(true);
            powerField = EntityPlayerSP.class.getDeclaredField("horseJumpPower");
            powerField.setAccessible(true);
        } catch (Throwable throwable) {
            counterField = null;
            powerField = null;
        }
    }
}