package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.util.chat.ChatUtil;

/**
 * VPN Status，移植自 RavenB4：
 * 上游模块依赖服务端状态接口，客户端模式下始终不可用，开启时提示并立即关闭。
 */
@ModuleInfo(aliases = {"VPN Status - RavenB4"}, description = "VPN 状态（移植自 RavenB4）", category = Category.PLAYER)
public final class VpnStatusRavenB4 extends Module {

    @Override
    public void onEnable() {
        // 上游依赖服务端状态接口，客户端侧拿不到 VPN 检测数据；说明原因后立即关闭。
        // 不用 toggle()：在 onEnable 里再进 setEnabled 会走一遍完整的启用/回滚流程，且语义更绕。
        ChatUtil.d("VPN Status needs the server-side status API and is unavailable in the client.");
        this.setEnabled(false);
    }
}
