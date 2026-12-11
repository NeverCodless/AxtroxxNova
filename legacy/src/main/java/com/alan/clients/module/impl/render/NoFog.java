package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.render.Render3DEvent;
import org.lwjgl.opengl.GL11;

/**
 * NoFog：关闭世界雾效，保留原状态供禁用时恢复。
 */
@ModuleInfo(aliases = {"NoFog"}, description = "关闭世界雾效", category = Category.RENDER)
public final class NoFog extends Module {
    private boolean fogWasEnabled;

    @EventLink
    public final Listener<Render3DEvent> onRender3D = event -> {
        if (aEg.theWorld == null) {
            return;
        }
        this.fogWasEnabled = GL11.glIsEnabled(GL11.GL_FOG);
        GL11.glDisable(GL11.GL_FOG);
    };

    @Override
    public void onDisable() {
        // 主菜单没有 GL 上下文，不能在这里调 glEnable；下一帧原版会自行设置雾状态
        if (aEg.theWorld != null) {
            if (this.fogWasEnabled) {
                GL11.glEnable(GL11.GL_FOG);
            } else {
                GL11.glDisable(GL11.GL_FOG);
            }
        }
    }
}