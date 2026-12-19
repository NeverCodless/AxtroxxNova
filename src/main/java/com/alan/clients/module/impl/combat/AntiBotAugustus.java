package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketReceiveEvent;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S29PacketSoundEffect;

/**
 * AntiBot，移植自 Augustus：
 * 综合 TabList、 ticksExisted、非法 pitch、从不落地、不挥手、无物品、无护甲、脚步声音等特征标记假人。
 * bots 集合供 TargetComponent 过滤；调试信息只保留内部集合，不刷屏。
 */
@ModuleInfo(aliases = {"AntiBot - Augustus"}, description = "综合假人检测（移植自 Augustus）", category = Category.COMBAT)
public final class AntiBotAugustus extends Module {

    private static AntiBotAugustus instance;

    private final BooleanValue tabList = new BooleanValue("Tab List", this, true);
    private final BooleanValue ticksExisted = new BooleanValue("Ticks Existed", this, false);
    private final NumberValue minTicks = new NumberValue("Min Ticks", this, 20.0, 1.0, 100.0, 1.0);
    private final BooleanValue illegalPitch = new BooleanValue("Illegal Pitch", this, true);
    private final BooleanValue neverGround = new BooleanValue("Never On Ground", this, true);
    private final BooleanValue swing = new BooleanValue("Swing", this, true);
    private final BooleanValue item = new BooleanValue("Item", this, true);
    private final BooleanValue armor = new BooleanValue("Armor", this, true);
    private final BooleanValue sound = new BooleanValue("Sound", this, true);
    private final BooleanValue invalidName = new BooleanValue("Invalid Name", this, true);
    private final BooleanValue distanceCheck = new BooleanValue("Distance Check", this, true);
    private final NumberValue checkDistance = new NumberValue("Check Distance", this, 10.0, 6.0, 40.0, 1.0);

    // 收包监听器在 Netty 线程 add/clear，主线程 onPreUpdate 遍历修改，isBot() 还会被其它模块跨线程读；
    // 普通 HashSet 并发读写会抛 ConcurrentModificationException 或把桶链表写坏，必须用并发集合。
    private final Set<EntityPlayer> bots = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> temporaryBots = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> grounded = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> swung = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> soundPlayers = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> heldItems = ConcurrentHashMap.newKeySet();
    private final Set<EntityPlayer> armored = ConcurrentHashMap.newKeySet();

    public AntiBotAugustus() {
        instance = this;
    }

    public static boolean isBot(Entity entity) {
        return instance != null && instance.isEnabled() && instance.bots.contains(entity);
    }

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.thePlayer.ticksExisted <= 5
                || aEg.thePlayer.ticksExisted % 5 != 0) {
            return;
        }
        for (Entity entity : aEg.theWorld.loadedEntityList) {
            if (!(entity instanceof EntityPlayer) || ((EntityPlayer) (entity)) == aEg.thePlayer) {
                continue;
            }
            if (this.check(((EntityPlayer) (entity)))) {
                this.bots.add(((EntityPlayer) (entity)));
            } else if (this.temporaryBots.remove(((EntityPlayer) (entity)))) {
                this.bots.remove(((EntityPlayer) (entity)));
            }
        }
        this.bots.removeIf(player -> !aEg.theWorld.loadedEntityList.contains(player));
        this.temporaryBots.removeIf(player -> !aEg.theWorld.loadedEntityList.contains(player));
    };

    private boolean check(EntityPlayer player) {
        NetworkPlayerInfo info = aEg.getNetHandler().getPlayerInfo(player.getUniqueID());
        if (this.illegalPitch.wo() && Math.abs(player.rotationPitch) > 90.0F) {
            return true;
        }
        if (this.invalidName.wo() && !player.getName().matches("[a-zA-Z0-9_]{3,16}")) {
            return true;
        }
        if (this.tabList.wo() && info == null && player.ticksExisted > 20) {
            this.temporaryBots.add(player);
            return true;
        }
        if (this.ticksExisted.wo() && player.ticksExisted < this.minTicks.wo().intValue()) {
            this.temporaryBots.add(player);
            return true;
        }
        if (!this.withinDistance(player)) {
            return false;
        }
        if (this.neverGround.wo()) {
            if (player.onGround) {
                this.grounded.add(player);
            }
            if (!this.grounded.contains(player)) {
                this.temporaryBots.add(player);
                return true;
            }
        }
        if (this.swing.wo()) {
            if (player.isSwingInProgress) {
                this.swung.add(player);
            }
            if (!this.swung.contains(player)) {
                this.temporaryBots.add(player);
                return true;
            }
        }
        if (this.item.wo()) {
            if (player.getHeldItem() != null) {
                this.heldItems.add(player);
            }
            if (!this.heldItems.contains(player)) {
                this.temporaryBots.add(player);
                return true;
            }
        }
        if (this.armor.wo()) {
            if (this.hasArmor(player)) {
                this.armored.add(player);
            }
            if (!this.armored.contains(player)) {
                this.temporaryBots.add(player);
                return true;
            }
        }
        return this.sound.wo() && !this.soundPlayers.contains(player);
    }

    private boolean withinDistance(EntityPlayer player) {
        return !this.distanceCheck.wo() || aEg.thePlayer.getDistanceToEntity(player) < this.checkDistance.wo().doubleValue();
    }

    private boolean hasArmor(EntityPlayer player) {
        for (net.minecraft.item.ItemStack stack : player.inventory.armorInventory) {
            if (stack != null) {
                return true;
            }
        }
        return false;
    }

    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        // 收包在 Netty 线程：读世界（getClosestPlayer 遍历 playerEntities）和 clear 都回主线程，
        // 否则会和主线程的实体/集合修改并发
        if (event.getPacket() instanceof S07PacketRespawn) {
            com.alan.clients.util.MainThreadUtil.run(this::clear);
            return;
        }
        if (event.getPacket() instanceof S29PacketSoundEffect && ((S29PacketSoundEffect) (event.getPacket())).getSoundName().contains("step")) {
            S29PacketSoundEffect packet = (S29PacketSoundEffect) (event.getPacket());
            final double x = packet.getX();
            final double y = packet.getY();
            final double z = packet.getZ();
            com.alan.clients.util.MainThreadUtil.run(() -> {
                if (aEg.theWorld == null) {
                    return;
                }
                EntityPlayer closest = aEg.theWorld.getClosestPlayer(x, y, z, 1.0);
                if (closest != null) {
                    this.soundPlayers.add(closest);
                }
            });
        }
    };

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.clear();

    @Override
    public void onDisable() {
        this.clear();
    }

    private void clear() {
        this.bots.clear();
        this.temporaryBots.clear();
        this.grounded.clear();
        this.swung.clear();
        this.soundPlayers.clear();
        this.heldItems.clear();
        this.armored.clear();
    }
}