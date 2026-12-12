package com.alan.clients.module.impl.player;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.newevent.impl.render.Render2DEvent;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.font.FontManager;
import com.alan.clients.util.font.FontWeight;
import com.alan.clients.util.render.RenderUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.util.sound.SoundUtil;
import com.alan.clients.util.vector.Vector2d;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.DragValue;
import com.alan.clients.value.impl.ModeValue;
import com.alan.clients.value.impl.NumberValue;
import com.alan.clients.value.impl.StringValue;
import com.alan.clients.value.impl.SubMode;
import java.awt.Color;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.network.play.server.S22PacketMultiBlockChange;
import net.minecraft.network.play.server.S23PacketBlockChange;
import net.minecraft.network.play.server.S24PacketBlockAction;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

/**
 * BedTracker，移植自 Myau：
 * 开局根据服务端开场白 + 传送包定位自家床，之后提示靠近床的敌人与末影珍珠。
 * 扫描按 tick 分片执行，避免一次性扫 51³ 个方块把主线程卡死。
 */
@ModuleInfo(aliases = {"BedTracker"}, description = "床定位与敌人预警（移植自 Myau）", category = Category.PLAYER)
public final class BedTracker extends Module {

    private static final int SCAN_BUDGET = 8000;

    private final NumberValue scanRadius = new NumberValue("Scan Radius", this, 25.0, 10.0, 40.0, 1.0);
    private final StringValue keywords = new StringValue("Keywords", this, "protect your bed,destroy the enemy bed");

    private final BooleanValue alerts = new BooleanValue("Alerts", this, true);
    private final NumberValue alertRange = new NumberValue("Alert Range", this, 48.0, 8.0, 128.0, 1.0);
    private final BooleanValue alertOnPearl = new BooleanValue("Alert On Pearl", this, true);
    private final ModeValue sound = new ModeValue("Sound", this)
            .add(new SubMode("None")).add(new SubMode("Meow")).add(new SubMode("Anvil")).setDefault("Meow");
    private final NumberValue frequency = new NumberValue("Frequency", this, 5.0, 1.0, 30.0, 1.0);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);
    private final BooleanValue hud = new BooleanValue("HUD", this, true);
    private static final Color BED_NEAR = new Color(85, 255, 85);
    private static final Color BED_MID = new Color(255, 255, 85);
    private static final Color BED_FAR = new Color(255, 85, 85);
    private static final Color HUD_BG = new Color(0, 0, 0, 120);

    private final DragValue position = new DragValue("Position", this, new Vector2d(6.0, 130.0));

    // 仅主线程访问
    private final Map<String, Long> cooldowns = new HashMap<>();
    private final Set<Integer> seenPearls = new HashSet<>();
    private boolean scanning;
    private int originX;
    private int originY;
    private int originZ;
    private int scanX;
    private int scanY;
    private int scanZ;
    // 网络线程会读它做方块变动过滤，必须 volatile
    private volatile BlockPos bedPos;
    // 网络线程写入，主线程消费
    private volatile boolean pendingScan;
    private volatile boolean scanReady;
    private volatile long pendingSince;
    private volatile boolean bedBrokenCheck;

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null) {
            return;
        }
        // 床方块变动：只记坐标，主线程再验方块类型
        if (this.bedPos != null) {
            if (event.getPacket() instanceof S24PacketBlockAction
                    && this.isBedNear(((S24PacketBlockAction) (event.getPacket())).getBlockPosition())) {
                this.bedBrokenCheck = true;
            } else if (event.getPacket() instanceof S23PacketBlockChange
                    && this.isBedNear(((S23PacketBlockChange) (event.getPacket())).getBlockPosition())) {
                this.bedBrokenCheck = true;
            } else if (event.getPacket() instanceof S22PacketMultiBlockChange) {
                // 批量方块更新（一次改多格）也要覆盖，否则拆床可能漏报
                for (S22PacketMultiBlockChange.BlockUpdateData update : ((S22PacketMultiBlockChange) (event.getPacket())).getChangedBlocks()) {
                    if (update != null && this.isBedNear(update.getPos())) {
                        this.bedBrokenCheck = true;
                        break;
                    }
                }
            }
        }
        // 开局提示：Hypixel 等服务器的床战开场白
        if (event.getPacket() instanceof net.minecraft.network.play.server.c
                && ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent() != null) {
            String text = ((net.minecraft.network.play.server.c) (event.getPacket())).getChatComponent().getUnformattedText();
            if (text != null && this.matchesKeyword(text.toLowerCase())) {
                this.pendingScan = true;
                this.scanReady = false;
                this.pendingSince = System.currentTimeMillis();
            }
        }
        // 传送包到达后再扫，坐标才落在自家基地
        if (event.getPacket() instanceof net.minecraft.network.play.server.S08PacketPlayerPosLook && this.pendingScan) {
            this.scanReady = true;
        }
    };

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (this.pendingScan && (this.scanReady || System.currentTimeMillis() - this.pendingSince > 10000L)) {
            // 个别服务器不发传送包，10 秒兜底直接扫当前位置
            this.pendingScan = false;
            this.scanReady = false;
            this.startScan();
        }
        if (this.scanning) {
            this.scanStep();
        }
        if (this.bedBrokenCheck) {
            this.bedBrokenCheck = false;
            this.verifyBed();
        }
        if (this.bedPos != null) {
            this.tickAlerts();
        }
        this.tickPearls();
    };

    /** 大床两半任意一半变化都要判定。 */
    private boolean isBedNear(BlockPos pos) {
        BlockPos bed = this.bedPos;
        if (bed == null || pos == null) {
            return false;
        }
        if (bed.equals(pos)) {
            return true;
        }
        return Math.abs(bed.getX() - pos.getX()) + Math.abs(bed.getY() - pos.getY())
                + Math.abs(bed.getZ() - pos.getZ()) == 1;
    }

    private void verifyBed() {
        if (this.bedPos == null) {
            return;
        }
        // 区块未加载时 getBlockState 返回空气，会误判成床被破坏
        if (!aEg.theWorld.isBlockLoaded(this.bedPos)) {
            return;
        }
        if (aEg.theWorld.getBlockState(this.bedPos).getBlock() == Blocks.bed) {
            return;
        }
        // 另一半可能还在，补查一次再判定
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                BlockPos neighbor = this.bedPos.add(dx, 0, dz);
                if (aEg.theWorld.getBlockState(neighbor).getBlock() == Blocks.bed) {
                    this.bedPos = neighbor;
                    return;
                }
            }
        }
        this.bedPos = null;
        ChatUtil.d("§7[§bBedTracker§7] §cYour bed was destroyed");
        this.playSound(this.sound.wo().getName());
    }

    /** 关键词用逗号分隔，方便中文/其他服务端自行加词。 */
    private boolean matchesKeyword(String lowerText) {
        String raw = this.keywords.wo();
        if (raw == null || raw.isEmpty()) {
            return false;
        }
        for (String keyword : raw.split(",")) {
            String trimmed = keyword.trim().toLowerCase();
            if (!trimmed.isEmpty() && lowerText.contains(trimmed)) {
                return true;
            }
        }
        return false;
    }

    private void startScan() {
        this.originX = MathHelper.floor_double(aEg.thePlayer.posX);
        this.originY = MathHelper.floor_double(aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
        this.originZ = MathHelper.floor_double(aEg.thePlayer.posZ);
        this.scanX = 0;
        this.scanY = 0;
        this.scanZ = 0;
        this.scanning = true;
    }

    /** 每 tick 只处理固定数量方块，剩下的留到下一 tick。 */
    private void scanStep() {
        int radius = this.scanRadius.wo().intValue();
        int budget = SCAN_BUDGET;
        while (budget-- > 0) {
            BlockPos pos = new BlockPos(
                    this.originX + this.scanX - radius,
                    this.originY + this.scanY - radius,
                    this.originZ + this.scanZ - radius
            );
            // 未加载的区块跳过：getBlockState 会同步加载区块，整片扫会把主线程卡住
            if (aEg.theWorld.isBlockLoaded(pos) && aEg.theWorld.getBlockState(pos).getBlock() == Blocks.bed) {
                this.bedPos = pos;
                this.scanning = false;
                ChatUtil.d("§7[§bBedTracker§7] §aBed found at §f"
                        + pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
                // 找到床固定用 pling，和预警音效分开
                SoundUtil.playSound("note.pling", 1.0F, 1.0F);
                return;
            }
            if (++this.scanX > radius * 2) {
                this.scanX = 0;
                if (++this.scanY > radius * 2) {
                    this.scanY = 0;
                    if (++this.scanZ > radius * 2) {
                        this.scanning = false;
                        ChatUtil.d("§7[§bBedTracker§7] §cNo bed found nearby");
                        return;
                    }
                }
            }
        }
    }

    private void tickAlerts() {
        long now = System.currentTimeMillis();
        double range = this.alertRange.wo().doubleValue();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (player == aEg.thePlayer || player.deathTime > 0 || player.getHealth() <= 0.0F) {
                continue;
            }
            if (FriendManager.isFriend(player.getName())) {
                continue;
            }
            if (this.teams.wo() && aEg.thePlayer.getTeam() != null && aEg.thePlayer.getTeam() == player.getTeam()) {
                continue;
            }
            String name = player.getName();
            Long last = this.cooldowns.get(name);
            boolean cooledDown = last == null || last + (long) (this.frequency.wo().doubleValue() * 1000.0) <= now;

            double distance = player.getDistanceSqToCenter(this.bedPos);
            boolean holdingPearl = player.getHeldItem() != null && player.getHeldItem().getItem() == Items.ender_pearl;

            if (this.alerts.wo() && distance <= range * range && cooledDown) {
                this.cooldowns.put(name, now);
                ChatUtil.d("§7[§bBedTracker§7] §f" + name + " §7is §e"
                        + ((int) Math.sqrt(distance) + 1) + "§7 blocks from your bed");
                this.playSound(this.sound.wo().getName());
            } else if (this.alertOnPearl.wo() && holdingPearl && cooledDown) {
                this.cooldowns.put(name, now);
                ChatUtil.d("§7[§bBedTracker§7] §f" + name + " §7has an §5Ender Pearl");
                this.playSound(this.sound.wo().getName());
            }
        }
    }

    private void tickPearls() {
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (entity instanceof EntityEnderPearl && this.seenPearls.add(entity.getEntityId())) {
                // 自己扔的珍珠不预警
                if (((EntityEnderPearl) (entity)).getThrower() == aEg.thePlayer) {
                    continue;
                }
                if (this.alertOnPearl.wo()) {
                    ChatUtil.d("§7[§bBedTracker§7] §5Ender Pearl §7thrown nearby");
                    this.playSound(this.sound.wo().getName());
                }
            }
        }
    }

    private void playSound(String mode) {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        switch (mode) {
            case "Meow": SoundUtil.playSound("mob.cat.meow", 1.0F, 1.0F); break;
            case "Anvil": SoundUtil.playSound("random.anvil_land", 1.0F, 1.0F); break;
            default: {
            
                break;
            }
        }
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> {
        // 换局/回大厅后旧的床坐标会误导预警
        this.bedPos = null;
        this.scanning = false;
        this.pendingScan = false;
        this.scanReady = false;
        this.cooldowns.clear();
        this.seenPearls.clear();
    };

    @EventLink
    public final Listener<Render2DEvent> onRender2D = event -> {
        if (!this.hud.wo() || aEg.thePlayer == null || aEg.theWorld == null
                || aEg.gameSettings == null || aEg.gameSettings.hideGUI) {
            return;
        }
        boolean hasBed = this.bedPos != null;
        int distance = hasBed
                ? (int) Math.sqrt(aEg.thePlayer.getDistanceSqToCenter(this.bedPos)) + 1
                : 0;
        String text = hasBed ? "Bed " + distance + "m" : "Bed -";
        Color color = !hasBed ? Color.RED
                : distance <= 32 ? BED_NEAR
                : distance <= 64 ? BED_MID
                : BED_FAR;

        double x = this.position.apP.x;
        double y = this.position.apP.y;
        float width = FontManager.MAIN.a(18, FontWeight.MEDIUM).getStringWidth(text) + 10.0F;
        double height = 16.0;
        RenderUtil.roundedRectangle(x, y, width, height, 4.0, HUD_BG);
        FontManager.MAIN.a(18, FontWeight.MEDIUM)
                .b(text, x + 5.0, y + height / 2.0 - FontManager.MAIN.a(18, FontWeight.MEDIUM).height() / 4.0, color.getRGB());
        this.position.n(new Vector2d(width, height));
    };

    @Override
    public void onEnable() {
        this.bedPos = null;
        this.scanning = false;
        this.pendingScan = false;
        this.scanReady = false;
        this.cooldowns.clear();
        this.seenPearls.clear();
    }

    @Override
    public void onDisable() {
        this.bedPos = null;
        this.scanning = false;
        this.pendingScan = false;
        this.scanReady = false;
        this.cooldowns.clear();
        this.seenPearls.clear();
    }
}
