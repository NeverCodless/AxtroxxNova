package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.LiquidBounceClickGui;

/** ClickGUI - LiquidBounce：打开 LB 风格分类面板。 */
@ModuleInfo(aliases = {"ClickGUI - LiquidBounce"}, description = "LiquidBounce 风格 ClickGUI（100 宽分类面板 + 紫色激活条）", category = Category.RENDER)
public final class ClickGuiLiquidBounce extends ClientClickGuiModule {
    public ClickGuiLiquidBounce() {
        super(LiquidBounceClickGui::new);
    }
}
