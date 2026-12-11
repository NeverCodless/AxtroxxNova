package com.alan.clients.module.impl.other;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.SubMode;
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.packet.PacketUtil;
import com.alan.clients.util.pathfinding.unlegit.MainPathFinder;
import com.alan.clients.util.pathfinding.unlegit.Vec3;
import com.alan.clients.component.impl.player.GUIDetectionComponent;
import java.util.Collections;
import java.util.List;
import net.minecraft.block.BlockAir;
import net.minecraft.entity.player.PlayerCapabilities;
import net.minecraft.network.play.client.C03PacketPlayer.C04PacketPlayerPosition;
import net.minecraft.network.play.client.C03PacketPlayer.C05PacketPlayerLook;
import net.minecraft.network.play.client.C07PacketPlayerDigging.Action;
import net.minecraft.network.play.client.C07PacketPlayerDigging;
import net.minecraft.network.play.client.C13PacketPlayerAbilities;
import net.minecraft.network.play.server.c;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import rip.vantage.commons.util.time.StopWatch;

@ModuleInfo(aliases = "module.other.nuker.name", description = "module.other.nuker.description", category = Category.PLAYER)
public final class Nuker extends Module {
    private final ModeValue mode = new ModeValue("Mode", this).add(new SubMode("Nearby")).add(new SubMode("Teleport")).setDefault("Nearby");
    private final NumberValue delay = new NumberValue("Delay", this, 150, 0, 5000, 50);
    private final NumberValue range = new NumberValue("Range", this, 4, 1, 6, 0.5);
    private final BooleanValue rotations = new BooleanValue("Rotations", this, false);
    private final BooleanValue scatter = new BooleanValue("Scatter", this, false);
    private final BooleanValue swing = new BooleanValue("Swing", this, false);
    private final StopWatch delayStopWatch = new StopWatch();
    /** 工作线程可见的启用标记：禁用后立刻停止后续发包，不能等整轮扫描自然结束。 */
    private volatile boolean running;
    /** 每次启用/禁用都递增，快速重启用时旧任务也不会复活。 */
    private volatile long generation;
    /**
     * 原实现每次触发都 new Thread：默认 delay 150ms 就是每秒 6 个线程，delay=0 时 20 tick/s 全是线程创建，
     * 且扫描可能重叠（上一次没跑完下一次已启动）。改成单个守护工作线程串行执行，跑不完就跳过本次。
     */
    private static final java.util.concurrent.ExecutorService NUKE_WORKER =
            java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
                Thread thread = new Thread(runnable, "Axtroxx-Nuker");
                thread.setDaemon(true);
                return thread;
            });
    private static final java.util.concurrent.atomic.AtomicBoolean NUKE_BUSY = new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicBoolean flightChanged = new java.util.concurrent.atomic.AtomicBoolean();
    private final java.util.concurrent.atomic.AtomicLong flightToken = new java.util.concurrent.atomic.AtomicLong();
    private volatile boolean restoreFlying;
    private volatile net.minecraft.client.entity.EntityPlayerSP flightPlayer;

    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (!GUIDetectionComponent.inGUI()) {
            final net.minecraft.world.World world = aEg.theWorld;
            final double d0 = this.range.wo().doubleValue();
            String s = this.mode.wo().getName();
            switch (s) {
                case "Nearby": {
                    // 坐标先按值捕获，工作线程不能再去读会被复用的事件对象
                    final double px = var1.getPosX();
                    final double py = var1.getPosY();
                    final double pz = var1.getPosZ();
                    if (this.delayStopWatch.T(this.delay.wo().longValue())
                            && this.dispatchWorker(taskGeneration -> this.nuke(d0, px, py, pz, world, taskGeneration))) {
                        this.delayStopWatch.aX();
                    }

                    return;
                }
                case "Teleport":
                    break;
                default:
                    return;
            }

            if (aEg.gameSettings.cgI.isKeyDown() && this.delayStopWatch.T(this.delay.wo().longValue())) {
                // 对着天空/虚空时 rayTrace 返回 null，原来直接 getBlockPos() 会 NPE
                net.minecraft.util.MovingObjectPosition mop = aEg.thePlayer.rayTrace(999.0, 1.0F);
                if (mop == null) {
                    return;
                }
                BlockPos blockpos = mop.getBlockPos();
                if (aEg.theWorld.getBlockState(blockpos).getBlock() instanceof BlockAir) {
                    return;
                }

                final long taskFlightToken = this.forceFlight();

                // PreMotionEvent 实例会被复用，坐标必须按值捕获后再交给工作线程
                final double fromX = var1.getPosX();
                final double fromY = var1.getPosY();
                final double fromZ = var1.getPosZ();
                final BlockPos target = blockpos;
                if (this.dispatchWorker(taskGeneration -> {
                    try {
                        if (!this.isCurrent(taskGeneration, world)) {
                            return;
                        }
                        List list = MainPathFinder.a(
                            new Vec3(fromX, fromY, fromZ), new Vec3(target.getX(), target.getY(), target.getZ()), false
                        );
                        if (list != null && this.isCurrent(taskGeneration, world)) {
                            for (Vec3 ahyx : (Iterable<Vec3>)list) {
                                if (!this.isCurrent(taskGeneration, world)) {
                                    return;
                                }
                                PacketUtil.sendNoEvent(new C04PacketPlayerPosition(ahyx.getX(), ahyx.getY(), ahyx.getZ(), false));
                            }

                            if (!this.nuke(d0, target.getX(), target.getY(), target.getZ(), world, taskGeneration)) {
                                return;
                            }
                            Collections.reverse(list);

                            for (Vec3 ahy : (Iterable<Vec3>)list) {
                                if (!this.isCurrent(taskGeneration, world)) {
                                    return;
                                }
                                PacketUtil.sendNoEvent(new C04PacketPlayerPosition(ahy.getX(), ahy.getY(), ahy.getZ(), false));
                            }
                        }
                    } finally {
                        if (taskFlightToken != 0L) {
                            this.restoreFlight(taskFlightToken);
                        }
                    }
                })) {
                    this.delayStopWatch.aX();
                } else if (taskFlightToken != 0L) {
                    this.restoreFlight(taskFlightToken);
                }
            }
        }
    };
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceiveEvent = var0 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (var0.getPacket() instanceof c && !((c) (var0.getPacket())).isChat() && ((c) (var0.getPacket())).getChatComponent() != null
                && ((c) (var0.getPacket())).getChatComponent().getUnformattedText().equals("You can't build outside the plot!")) {
            var0.setCancelled();
        }
    };
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.toggle();

    public Nuker() {
    }

    @Override
    public void onEnable() {
        ++this.generation;
        this.running = true;
    }

    @Override
    public void onDisable() {
        this.running = false;
        ++this.generation;
        this.restoreFlight(this.flightToken.get());
    }

    /**
     * 串行提交到工作线程；已有任务在跑时直接返回 false，不排队堆积。
     * catch Throwable 是为了不让单次扫描里的异常把线程池任务静默吞掉。
     */
    private boolean dispatchWorker(java.util.function.LongConsumer task) {
        if (!this.running || !NUKE_BUSY.compareAndSet(false, true)) {
            return false;
        }
        final long taskGeneration = this.generation;
        NUKE_WORKER.execute(() -> {
            try {
                if (this.isCurrent(taskGeneration, null)) {
                    task.accept(taskGeneration);
                }
            } catch (Throwable throwable) {
                throwable.printStackTrace();
            } finally {
                NUKE_BUSY.set(false);
            }
        });
        return true;
    }

    private long forceFlight() {
        if (!aEg.thePlayer.capabilities.allowFlying || aEg.thePlayer.capabilities.isFlying) {
            return 0L;
        }
        long token = this.flightToken.incrementAndGet();
        this.restoreFlying = false;
        this.flightPlayer = aEg.thePlayer;
        this.flightChanged.set(true);
        PlayerCapabilities playercapabilities = aEg.thePlayer.capabilities;
        playercapabilities.isFlying = true;
        PacketUtil.sendNoEvent(new C13PacketPlayerAbilities(playercapabilities));
        return token;
    }

    private void restoreFlight(long token) {
        if (token == 0L || !this.flightChanged.get()) {
            return;
        }
        MainThreadUtil.run(() -> {
            // 旧任务的恢复任务排队后，新 Teleport 可能已重新开启飞行；令牌不同就不能覆盖新状态。
            if (this.flightToken.get() != token || !this.flightChanged.compareAndSet(true, false)) {
                return;
            }
            net.minecraft.client.entity.EntityPlayerSP player = this.flightPlayer;
            if (aEg.thePlayer == player && player != null && player.capabilities.allowFlying) {
                player.capabilities.isFlying = this.restoreFlying;
                PacketUtil.sendNoEvent(new C13PacketPlayerAbilities(player.capabilities));
            }
        });
    }

    private boolean isCurrent(long taskGeneration, net.minecraft.world.World world) {
        return this.running
                && this.generation == taskGeneration
                && aEg.thePlayer != null
                && aEg.theWorld != null
                && (world == null || aEg.theWorld == world);
    }

    private boolean nuke(double var1, double var3, double var5, double var7,
                         net.minecraft.world.World world, long taskGeneration) {
        if (!this.isCurrent(taskGeneration, world)) {
            return false;
        }
        final net.minecraft.client.entity.EntityPlayerSP player = aEg.thePlayer;
        final boolean evenTick = (player.ticksExisted & 1) == 0;
        for (double d0 = -var1; d0 < var1; d0++) {
            if (!this.isCurrent(taskGeneration, world)) {
                return false;
            }
            for (double d1 = var1; d1 > -var1; d1--) {
                for (double d2 = -var1; d2 < var1; d2++) {
                    if (!this.isCurrent(taskGeneration, world)) {
                        return false;
                    }
                    if (!this.scatter.wo() || (evenTick ? d0 : d2) % 2.0 == 0.0) {
                        BlockPos blockpos = new BlockPos(var3 + d0, var5 + d1, var7 + d2);
                        if (!(world.getBlockState(blockpos).getBlock() instanceof BlockAir)) {
                            if (this.rotations.wo()) {
                                double dx = blockpos.getX() + 0.5 - player.posX;
                                double dy = blockpos.getY() + 0.5 - (player.posY + player.getEyeHeight());
                                double dz = blockpos.getZ() + 0.5 - player.posZ;
                                double horizontal = Math.sqrt(dx * dx + dz * dz);
                                float yaw = (float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
                                float pitch = (float)(-Math.toDegrees(Math.atan2(dy, horizontal)));
                                PacketUtil.sendNoEvent(new C05PacketPlayerLook(yaw, pitch, false));
                            }

                            PacketUtil.sendNoEvent(new C07PacketPlayerDigging(Action.START_DESTROY_BLOCK, blockpos, EnumFacing.UP));
                            if (this.swing.wo()) {
                                // 动画状态只能回主线程写，执行前再校验一次，避免禁用后补发挥手。
                                MainThreadUtil.run(() -> {
                                    if (this.isCurrent(taskGeneration, world) && aEg.thePlayer != null) {
                                        aEg.thePlayer.swingItem();
                                    }
                                });
                            }
                        }
                    }
                }
            }
        }
        return this.isCurrent(taskGeneration, world);
    }
}
