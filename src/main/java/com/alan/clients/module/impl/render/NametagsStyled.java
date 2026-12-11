package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Nametags（Styled）：实体头顶名牌，缩放/血量显示为选项。
 * 合并自 8 个客户端移植版（Rise 原生 NameTags 是另一实现，保留原名）。
 */
@ModuleInfo(aliases = {"Nametags - Styled"}, description = "实体名牌·样式版（8 个移植版本已合并）", category = Category.RENDER)
public final class NametagsStyled extends NametagsBase {
    public NametagsStyled() {
        super(true, 1.0);
    }
}