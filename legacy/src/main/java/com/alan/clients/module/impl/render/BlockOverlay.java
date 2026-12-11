package com.alan.clients.module.impl.render;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;

/**
 * Block Overlay：挖掘方块描边覆盖。合并自 8 个客户端移植版，颜色/透明度可调。
 */
@ModuleInfo(aliases = {"Block Overlay"}, description = "方块描边覆盖（8 个移植版本已合并）", category = Category.RENDER)
public final class BlockOverlay extends BlockOverlayBase {
    public BlockOverlay() {
        super(0x7C9CFF, 100.0, false);
    }
}