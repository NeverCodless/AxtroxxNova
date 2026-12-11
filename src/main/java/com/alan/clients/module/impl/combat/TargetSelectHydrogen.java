package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.chat.ChatUtil;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.input.Mouse;

/** TargetSelect - Hydrogen：中键指向实体设为 AimBot 的优先目标。 */
@ModuleInfo(aliases = {"TargetSelect - Hydrogen"}, description = "中键指定优先目标（移植自 Hydrogen）", category = Category.COMBAT)
public final class TargetSelectHydrogen extends Module {
    public static EntityLivingBase selected;
    private long nextSelect;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || !Mouse.isButtonDown(2)
                || System.currentTimeMillis() < this.nextSelect) {
            return;
        }
        if (aEg.objectMouseOver != null && aEg.objectMouseOver.entityHit instanceof EntityLivingBase) {
            selected = ((EntityLivingBase) (aEg.objectMouseOver.entityHit));
            this.nextSelect = System.currentTimeMillis() + 300L;
            ChatUtil.b("New target selected: " + ((EntityLivingBase) (aEg.objectMouseOver.entityHit)).getName());
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> selected = null;

    @Override
    public void onDisable() {
        selected = null;
    }
}