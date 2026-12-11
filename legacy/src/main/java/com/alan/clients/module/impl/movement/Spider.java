package com.alan.clients.module.impl.movement;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PostMotionEvent;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.SubMode;

/**
 * Spider，移植自 NightX：
 * 贴墙时持续获得向上速度，实现徒手爬墙。
 * NightX 原版还带 CheckerClimb / Clip 模式，但依赖本客户端不存在的 BlockBBEvent，
 * 这里只保留不依赖方块碰撞箱改写的三种主流模式。
 */
@ModuleInfo(aliases = {"Spider - NightX"}, description = "贴墙攀爬（移植自 NightX）", category = Category.MOVEMENT)
public final class Spider extends Module {

    private static final String MODE_SIMPLE = "Simple";
    private static final String MODE_JUMP = "Jump";
    private static final String MODE_AAC_GLIDE = "AAC Glide";

    private final ModeValue mode = new ModeValue("Mode", this)
            .add(new SubMode(MODE_SIMPLE))
            .add(new SubMode(MODE_JUMP))
            .add(new SubMode(MODE_AAC_GLIDE))
            .setDefault(MODE_SIMPLE);

    @EventLink
    public final Listener<PostMotionEvent> onPostMotion = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 只在真正贴墙时接管纵向速度，梯子/水里/岩浆里交给原版
        if (!aEg.thePlayer.isCollidedHorizontally || aEg.thePlayer.isOnLadder()
                || aEg.thePlayer.isInWater() || aEg.thePlayer.isInLava()) {
            return;
        }
        String current = this.mode.wo().getName();
        if (MODE_SIMPLE.equals(current)) {
            // 每 tick 给固定上浮速度，比直接踩墙跳稳定
            aEg.thePlayer.motionY = 0.2;
        } else if (MODE_JUMP.equals(current)) {
            if (aEg.thePlayer.ticksExisted % 8 == 0) {
                aEg.thePlayer.motionY = 0.42;
            }
        } else if (MODE_AAC_GLIDE.equals(current)) {
            // 蜘蛛网里不贴速，避免被服反作弊抓住异常下落速度
            if (!aEg.thePlayer.isInWeb) {
                aEg.thePlayer.motionY = -0.189;
            }
        }
    };
}
