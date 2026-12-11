package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.ui.click.styled.screens.OnyxClickGui;

/** ClickGUI - Onyx：打开 Onyx Material 风格窗口。 */
@ModuleInfo(aliases = {"ClickGUI - Onyx"}, description = "Onyx 风格 ClickGUI（Material 紫 + 大圆角）", category = Category.RENDER)
public final class ClickGuiOnyx extends ClientClickGuiModule {
    public ClickGuiOnyx() {
        super(OnyxClickGui::new);
    }
}
