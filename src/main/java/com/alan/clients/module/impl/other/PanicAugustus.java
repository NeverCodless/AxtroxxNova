package com.alan.clients.module.impl.other;

import com.alan.clients.Client;
import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.BooleanValue;

/**
 * Panic，移植自 Augustus：
 * 紧急开关——按下后把勾选分类里所有已开启的模块一次性关闭，然后本模块自动关闭（so 不会常驻）。
 * 用于临时“熄火”上分/被查/进服前把一堆开关全关掉，比挨个点省事。
 * 参考实现在 tick 里做并排序模块；这里在 onEnable 直接执行（切换瞬间完成），效果一致且更简单。
 * 不关自己、不关未开启的模块，避免多发包。
 */
@ModuleInfo(aliases = {"Panic - Augustus"}, description = "紧急关闭指定分类的全部模块（移植自 Augustus）", category = Category.PLAYER)
public final class PanicAugustus extends Module {

    private final BooleanValue combat = new BooleanValue("Combat", this, true);
    private final BooleanValue movement = new BooleanValue("Movement", this, true);
    private final BooleanValue player = new BooleanValue("Player", this, true);
    private final BooleanValue render = new BooleanValue("Render", this, true);
    private final BooleanValue exploit = new BooleanValue("Exploit", this, true);
    private final BooleanValue ghost = new BooleanValue("Ghost", this, true);

    @Override
    public void onEnable() {
        // 主菜单/初始化早期 moduleManager 可能为空，直接自关避免 NPE
        if (Client.a == null || Client.a.g() == null) {
            this.setEnabled(false);
            return;
        }
        for (Module module : Client.a.g().getAll()) {
            if (module == this || !module.isEnabled()) {
                continue;
            }
            if (this.isSelected(module.getModuleInfo().category())) {
                module.setEnabled(false);
            }
        }
        // 关闭完成后自己退出，Panic 不常驻
        this.setEnabled(false);
    }

    private boolean isSelected(Category category) {
        switch (category) {
            case COMBAT:
                return this.combat.wo();
            case MOVEMENT:
                return this.movement.wo();
            case PLAYER:
                return this.player.wo();
            case RENDER:
                return this.render.wo();
            case EXPLOIT:
                return this.exploit.wo();
            case GHOST:
                return this.ghost.wo();
            default:
                return false;
        }
    }
}
