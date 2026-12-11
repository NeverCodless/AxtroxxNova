package com.alan.clients.module.impl.render;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.TickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.font.Font;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.c;

/**
 * BridgeInfo，移植自 RavenB4：
 * Hypixel 桥梁模式（The Bridge）HUD：显示对手名、到目标点距离、对手到己方点距离、携带方块数。
 * 通过聊天解析对手名、扫描盔甲架定位 Defend/Jump 目标点，仅本地绘制。
 */
@ModuleInfo(aliases = {"BridgeInfo - RavenB4"}, description = "桥梁模式信息 HUD（移植自 RavenB4）", category = Category.RENDER)
public final class BridgeInfoRavenB4 extends Module {

    private final NumberValue posX = new NumberValue("PosX", this, 5.0, 0.0, 100.0, 0.5);
    private final NumberValue posY = new NumberValue("PosY", this, 70.0, 0.0, 100.0, 0.5);
    private final NumberValue scale = new NumberValue("Scale", this, 1.0, 0.5, 2.0, 0.1);

    // Netty 线程(S02)写、主线程(Tick/Render2D)读，volatile 保证可见性
    private volatile String enemy = "";
    private volatile boolean awaitingOpponent;
    private volatile boolean started;
    private double defendX, defendY, defendZ;
    private double scoreX, scoreY, scoreZ;
    private boolean hasDefend, hasScore;
    private double distance, enemyDistance;
    private int blocks;

    // 渲染线程按千分位缓存格式化结果，避免每帧两次 String.format
    private int lastDistanceKey = Integer.MIN_VALUE;
    private int lastEnemyDistanceKey = Integer.MIN_VALUE;
    private String distanceText = "";
    private String enemyDistanceText = "";
    private String enemyText = "Enemy: ";
    private String blocksText = "Blocks: 0";
    private String lastEnemy;
    private int lastBlocks = -1;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (!(event.getPacket() instanceof c)) {
            return;
        }
        c packet = (c) event.getPacket();
        if (packet.getType() == 2 || packet.getChatComponent() == null) {
            return;
        }
        String text = packet.getChatComponent().getUnformattedText();
        if (text.isEmpty()) {
            return;
        }
        if (text.contains("First player to score 5 goals wins")) {
            this.started = true;
            this.awaitingOpponent = true;
        } else if (this.awaitingOpponent && text.contains("Opponent:")) {
            String name = text.split(":", 2)[1].trim();
            if (name.contains("] ")) {
                name = name.split("] ", 2)[1];
            }
            this.enemy = name;
            this.awaitingOpponent = false;
        }
    };

    @EventLink
    public final Listener<TickEvent> onTick = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || this.enemy.isEmpty()) {
            return;
        }
        EntityPlayer opponent = null;
        this.hasDefend = false;
        this.hasScore = false;
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityPlayer) {
                if (entity.getName().equals(this.enemy)) {
                    opponent = (EntityPlayer) entity;
                }
            } else if (entity instanceof EntityArmorStand) {
                String name = ((EntityArmorStand) entity).getCustomNameTag();
                if (name == null || name.isEmpty()) {
                    name = entity.getName();
                }
                if (name.contains("Defend!")) {
                    this.defendX = entity.posX;
                    this.defendY = entity.posY;
                    this.defendZ = entity.posZ;
                    this.hasDefend = true;
                } else if (name.contains("Jump in to score!")) {
                    this.scoreX = entity.posX;
                    this.scoreY = entity.posY;
                    this.scoreZ = entity.posZ;
                    this.hasScore = true;
                }
            }
        }
        if (this.hasDefend && this.hasScore) {
            this.distance = Math.max(0.0, dist(aEg.thePlayer.posX, aEg.thePlayer.posY, aEg.thePlayer.posZ, this.scoreX, this.scoreY, this.scoreZ) - 1.4);
            this.enemyDistance = opponent == null ? 0.0
                    : Math.max(0.0, dist(opponent.posX, opponent.posY, opponent.posZ, this.defendX, this.defendY, this.defendZ) - 1.4);
        }
        int count = 0;
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = aEg.thePlayer.inventory.getStackInSlot(i);
            if (stack != null && stack.getItem() == Item.getItemFromBlock(Blocks.stained_hardened_clay)) {
                count += stack.stackSize;
            }
        }
        this.blocks = count;
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (aEg.thePlayer == null || aEg.gameSettings.hideGUI || this.enemy.isEmpty()) {
            return;
        }
        Font font = FontManager.MAIN.a((int) (14.0 * this.scale.wo().floatValue()), FontWeight.REGULAR);
        int width = event.getScaledResolution().getScaledWidth();
        int height = event.getScaledResolution().getScaledHeight();
        double x = (width - 160.0) * (this.posX.wo().doubleValue() / 100.0);
        double y = (height - 60.0) * (this.posY.wo().doubleValue() / 100.0);
        int color = 0xFF00A0A8;
        double line = 11.0 * this.scale.wo().doubleValue();
        String enemy = this.enemy;
        if (!enemy.equals(this.lastEnemy)) {
            this.lastEnemy = enemy;
            this.enemyText = "Enemy: " + enemy;
        }
        font.a(this.enemyText, x, y, color);
        int distanceKey = (int) Math.round(this.distance * 10.0);
        if (distanceKey != this.lastDistanceKey) {
            this.lastDistanceKey = distanceKey;
            this.distanceText = String.format(java.util.Locale.ROOT, "Distance: %.1f", distanceKey / 10.0);
        }
        int enemyDistanceKey = (int) Math.round(this.enemyDistance * 10.0);
        if (enemyDistanceKey != this.lastEnemyDistanceKey) {
            this.lastEnemyDistanceKey = enemyDistanceKey;
            this.enemyDistanceText = String.format(java.util.Locale.ROOT, "Enemy dist: %.1f", enemyDistanceKey / 10.0);
        }
        font.a(this.distanceText, x, y + line, color);
        font.a(this.enemyDistanceText, x, y + line * 2, color);
        if (this.blocks != this.lastBlocks) {
            this.lastBlocks = this.blocks;
            this.blocksText = "Blocks: " + this.blocks;
        }
        font.a(this.blocksText, x, y + line * 3, color);
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
    }

    private static double dist(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x1 - x2;
        double dy = y1 - y2;
        double dz = z1 - z2;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private void reset() {
        this.enemy = "";
        this.awaitingOpponent = false;
        this.started = false;
        this.hasDefend = false;
        this.hasScore = false;
        this.distance = 0.0;
        this.enemyDistance = 0.0;
        this.blocks = 0;
    }
}