package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.value.impl.NumberValue;
import java.lang.reflect.Field;

/**
 * Extend Camera，移植自 RavenB4：
 * 调整第三人称相机距离，关闭时恢复原版 4.0。
 */
@ModuleInfo(aliases = {"Extend Camera - RavenB4"}, description = "扩展第三人称相机距离（移植自 RavenB4）", category = Category.RENDER)
public final class ExtendCameraRavenB4 extends Module {

    private final NumberValue distance = new NumberValue("Distance", this, 8.0, 2.0, 20.0, 0.5);
    private Field thirdPersonDistance;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.entityRenderer != null) {
            this.setDistance(this.distance.wo().floatValue());
        }
    };

    private void setDistance(float value) {
        try {
            if (this.thirdPersonDistance == null) {
                for (String name : new String[]{"thirdPersonDistance", "field_78490_B"}) {
                    try {
                        Field field = aEg.entityRenderer.getClass().getDeclaredField(name);
                        field.setAccessible(true);
                        this.thirdPersonDistance = field;
                        break;
                    } catch (NoSuchFieldException ignored) {
                    }
                }
            }
            if (this.thirdPersonDistance != null) {
                this.thirdPersonDistance.setFloat(aEg.entityRenderer, value);
            }
        } catch (ReflectiveOperationException ignored) {
        }
    }

    @Override
    public void onDisable() {
        if (aEg.entityRenderer != null) {
            this.setDistance(4.0F);
        }
    }
}
