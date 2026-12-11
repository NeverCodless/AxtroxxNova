package com.alan.clients.module.impl.player;

import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.util.BlockPos;

/**
 * 移植自 Raven B4 的 Scaffold。
 * 保留 Raven 的 BlockIn（在面前堵头）与 MultiPlace（一次铺多格）。
 */
@ModuleInfo(aliases = {"Scaffold - Raven"}, description = "Raven 风格 Scaffold（BlockIn + MultiPlace）", category = Category.PLAYER)
public final class ScaffoldRaven extends ScaffoldBase {

    private final NumberValue multiPlaceCount = new NumberValue("Multi Place Count", this, 2.0, 2.0, 4.0, 1.0);

    public ScaffoldRaven() {
        super(new String[]{"Normal", "Telly", "BlockIn", "MultiPlace"}, "Normal", true, true);
    }

    /** Raven 的 MultiPlace 模式：沿移动方向连续补格。 */
    @Override
    protected void placeExtra(String currentMode) {
        if (!"MultiPlace".equals(currentMode) && !this.multiPlace.wo()) {
            return;
        }
        int count = Math.max(2, this.multiPlaceCount.wo().intValue());
        for (int i = 1; i <= count; i++) {
            BlockPos pos = this.aheadPos(i * 0.8);
            if (pos == null) {
                break;
            }
            this.placeBlock(pos);
        }
    }
}
