package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.util.ResourceLocation;

/**
 * Shaders，移植自 RavenB4：
 * 在客户端的 "Super Secret Settings" 光影列表里选一个原版光影预设并强制生效
 * （原版只允许 F4 轮换，这里可指定某个 shader）。关闭时调用 stopUseShader 恢复。
 *
 * 运行时 EntityRenderer 被 merged-mc 替换成 SRG 名，所以 shaderIndex / shaderResourceLocations /
 * loadShader 走反射并优先按 SRG 名找。
 */
@ModuleInfo(aliases = {"Shaders - RavenB4"}, description = "切换原版光影预设（移植自 RavenB4）", category = Category.RENDER)
public final class ShadersRavenB4 extends Module {

    private final Map<String, Integer> indexByName = new HashMap<>();
    private ModeValue shader;
    private Field shaderIndexField;
    private Field shaderResourcesField;
    private Method loadShaderMethod;
    private boolean reflectionFailed;

    public ShadersRavenB4() {
        ModeValue mv = new ModeValue("Shader", this);
        try {
            Field resources = field("field_147712_ad", "shaderResourceLocations");
            ResourceLocation[] locs = (ResourceLocation[]) resources.get(null);
            if (locs != null) {
                for (int i = 0; i < locs.length; i++) {
                    String name = shaderName(locs[i]);
                    if (!this.indexByName.containsKey(name)) {
                        this.indexByName.put(name, i);
                        mv.add(new SubMode(name));
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        if (this.indexByName.isEmpty()) {
            mv.add(new SubMode("Notch"));
            this.indexByName.put("Notch", 0);
        }
        mv.setDefault(this.indexByName.keySet().iterator().next());
        this.shader = mv;
    }

    @Override
    public void onEnable() {
        if (!OpenGlHelper.shadersSupported) {
            ChatUtil.b("Shaders not supported on this GPU.");
            this.setEnabled(false);
        }
    }

    @Override
    public void onDisable() {
        if (aEg.entityRenderer != null) {
            aEg.entityRenderer.stopUseShader();
        }
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (this.reflectionFailed || aEg.entityRenderer == null || aEg.theWorld == null) {
            return;
        }
        if (!OpenGlHelper.shadersSupported) {
            return;
        }
        try {
            if (this.loadShaderMethod == null) {
                this.shaderIndexField = field("field_147713_ae", "shaderIndex");
                this.shaderResourcesField = field("field_147712_ad", "shaderResourceLocations");
                this.loadShaderMethod = method("func_175069_a", "loadShader", ResourceLocation.class);
            }
            int index = this.indexByName.getOrDefault(this.shader.wo().getName(), 0);
            ResourceLocation[] locs = (ResourceLocation[]) this.shaderResourcesField.get(null);
            if (locs == null || index < 0 || index >= locs.length) {
                return;
            }
            if (!aEg.entityRenderer.isShaderActive()
                    || this.shaderIndexField.getInt(aEg.entityRenderer) != index) {
                this.shaderIndexField.setInt(aEg.entityRenderer, index);
                this.loadShaderMethod.invoke(aEg.entityRenderer, locs[index]);
            }
        } catch (Throwable throwable) {
            // 字段缺失（不同版本映射）时只报一次，不擅自关闭用户模块
            this.reflectionFailed = true;
            System.out.println("[Shaders] reflection failed: " + throwable);
        }
    };

    private static String shaderName(ResourceLocation location) {
        String path = location.getResourcePath();
        int slash = path.lastIndexOf('/');
        if (slash >= 0) {
            path = path.substring(slash + 1);
        }
        if (path.endsWith(".json")) {
            path = path.substring(0, path.length() - 5);
        }
        return path.toUpperCase();
    }

    private static Field field(String srg, String mcp) throws NoSuchFieldException {
        try {
            Field f = EntityRenderer.class.getDeclaredField(srg);
            f.setAccessible(true);
            return f;
        } catch (NoSuchFieldException ignored) {
            Field f = EntityRenderer.class.getDeclaredField(mcp);
            f.setAccessible(true);
            return f;
        }
    }

    private static Method method(String srg, String mcp, Class<?>... args) throws NoSuchMethodException {
        try {
            Method m = EntityRenderer.class.getDeclaredMethod(srg, args);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException ignored) {
            Method m = EntityRenderer.class.getDeclaredMethod(mcp, args);
            m.setAccessible(true);
            return m;
        }
    }
}
