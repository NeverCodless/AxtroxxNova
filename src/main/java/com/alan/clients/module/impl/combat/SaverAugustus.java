package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;

/**
 * Saver，移植自 Augustus：
 * 每 tick 记录玩家 yaw/pitch，关闭模块时写成 run/Axtroxx/saver-时间戳.json。
 * 用 float 数组存 20000 条，避免每 tick new JsonObject；关闭时才构建 JSON。
 */
@ModuleInfo(aliases = {"Saver - Augustus"}, description = "录制旋转轨迹（移植自 Augustus）", category = Category.COMBAT)
public final class SaverAugustus extends Module {

    private static final int MAX_SAMPLES = 20000;
    private final float[] samples = new float[MAX_SAMPLES * 2];
    private int sampleCount;
    private final Gson gson = new Gson();

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || this.sampleCount >= MAX_SAMPLES) {
            return;
        }
        int index = this.sampleCount * 2;
        this.samples[index] = aEg.thePlayer.pl;
        this.samples[index + 1] = aEg.thePlayer.rotationPitch;
        this.sampleCount++;
    };

    @Override
    public void onEnable() {
        this.sampleCount = 0;
    }

    @Override
    public void onDisable() {
        if (this.sampleCount == 0) {
            return;
        }
        JsonArray array = new JsonArray();
        for (int i = 0; i < this.sampleCount; i++) {
            JsonObject point = new JsonObject();
            point.addProperty("Yaw", this.samples[i * 2]);
            point.addProperty("Pitch", this.samples[i * 2 + 1]);
            array.add(point);
        }
        File directory = new File("run", "Axtroxx");
        File output = new File(directory, "saver-" + System.currentTimeMillis() + ".json");
        try {
            directory.mkdirs();
            try (FileWriter writer = new FileWriter(output)) {
                gson.toJson(array, writer);
            }
        } catch (IOException ignored) {
        }
        this.sampleCount = 0;
    }
}