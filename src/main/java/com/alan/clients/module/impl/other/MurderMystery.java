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
import com.alan.clients.util.MainThreadUtil;
import com.alan.clients.util.chat.ChatUtil;
import com.alan.clients.util.player.PlayerUtil;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.network.play.server.e;

@ModuleInfo(aliases = "module.other.murdermystery.name", description = "module.other.murdermystery.description", category = Category.PLAYER)
public final class MurderMystery extends Module {
    private final BooleanValue newestMethod = new BooleanValue("Newest Method", this, true);
    private final BooleanValue callOut = new BooleanValue("Call Out", this, false);
    private volatile EntityPlayer murderer;
    private long generation;
    private final Set<Integer> announced = new HashSet<>();
    @EventLink
    public final Listener<PacketReceiveEvent> onPacketReceive = var1 -> {
        if (aEg.theWorld == null || aEg.thePlayer == null
                || !(var1.getPacket() instanceof e)) {
            return;
        }
        final int slot = ((e) (var1.getPacket())).getEquipmentSlot();
        final int entityId = ((e) (var1.getPacket())).getEntityID();
        final ItemStack stack = ((e) (var1.getPacket())).getItemStack();
        final net.minecraft.world.World world = aEg.theWorld;
        final long taskGeneration = this.generation;
        MainThreadUtil.run(() -> {
            if (!this.isEnabled() || this.generation != taskGeneration
                    || aEg.theWorld != world || aEg.thePlayer == null
                    || slot != 0 || stack == null || !this.isMeleeWeapon(stack) || this.announced.contains(entityId)) {
                return;
            }
            Entity entity = world.getEntityByID(entityId);
            if (entity instanceof EntityPlayer) {
                ChatUtil.b(((EntityPlayer) (entity)).getName() + " is The Murderer.");
                this.announced.add(entityId);
                this.murderer = ((EntityPlayer) (entity));
                if (this.callOut.wo()) {
                    aEg.thePlayer.sendChatMessage(((EntityPlayer) (entity)).getName() + " is The Murderer.");
                }
            }
        });
    };
    @EventLink
    public final Listener<PreMotionEvent> onPreMotionEvent = var1 -> {
        if (aEg.thePlayer == null || aEg.theWorld == null) {
            return;
        }
        if (aEg.thePlayer.ticksExisted % 2 != 0 && this.murderer == null && !this.newestMethod.wo()) {
            for (EntityPlayer entityplayer : aEg.theWorld.playerEntities) {
                if (entityplayer.getHeldItem() != null && entityplayer.getHeldItem().getDisplayName().contains("Knife")) {
                    ChatUtil.b(PlayerUtil.g(entityplayer) + " is The Murderer.");
                    this.murderer = entityplayer;
                }
            }
        }
    };
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> {
        this.murderer = null;
        this.announced.clear();
    };

    @Override
    public void onEnable() {
        ++this.generation;
    }

    @Override
    public void onDisable() {
        ++this.generation;
        this.murderer = null;
        this.announced.clear();
    }

    public MurderMystery() {
    }

    private boolean isMeleeWeapon(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound().hasKey("ExtraAttributes", 10)
            ? stack.getTagCompound().getCompoundTag("ExtraAttributes").hasKey("MELEE", 1)
            : false;
    }
}
