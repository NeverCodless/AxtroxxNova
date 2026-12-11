package com.alan.clients.module.impl.combat;

import com.alan.clients.module.Module;
import com.alan.clients.module.api.Category;
import com.alan.clients.module.api.ModuleInfo;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreUpdateEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.util.player.PlayerUtil;
import com.alan.clients.util.social.FriendManager;
import com.alan.clients.value.impl.BooleanValue;
import com.alan.clients.value.impl.NumberValue;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;

/** AutoLava - LeaderClient：在贴近的地面玩家脚下放置岩浆，随后切回原槽。 */
@ModuleInfo(aliases = {"AutoLava - LeaderClient"}, description = "自动岩浆（移植自 LeaderClient）", category = Category.COMBAT)
public final class AutoLavaLeaderClient extends Module {
    private final NumberValue range = new NumberValue("Range", this, 4.5, 3.0, 6.0, 0.1);
    private final NumberValue delay = new NumberValue("Place Delay", this, 200.0, 50.0, 1000.0, 10.0);
    private final BooleanValue rotations = new BooleanValue("Rotations", this, true);
    private final BooleanValue autoSwitch = new BooleanValue("Auto Switch", this, true);
    private final BooleanValue onlyGround = new BooleanValue("Only Ground", this, true);
    private final BooleanValue teams = new BooleanValue("Teams", this, true);
    private EntityPlayer target;
    private int previousSlot = -1;
    private int state;
    private long lastPlace;

    @EventLink
    public final Listener<PreUpdateEvent> onPreUpdate = event -> {
        if (aEg.thePlayer == null || aEg.theWorld == null || aEg.currentScreen != null) {
            this.reset();
            return;
        }
        int bucketSlot = this.findBucket();
        if (bucketSlot < 0) {
            this.reset();
            return;
        }
        switch (this.state) {
            case 0: {
                if (System.currentTimeMillis() - this.lastPlace < this.delay.wo().longValue()) {
                    return;
                }
                this.target = this.findTarget();
                if (this.target != null) {
                    this.state = 1;
                }
            
                break;
            }
            case 1: {
                if (this.target == null) {
                    this.state = 0;
                    return;
                }
                if (this.autoSwitch.wo()) {
                    this.previousSlot = aEg.thePlayer.inventory.currentItem;
                    aEg.thePlayer.inventory.currentItem = bucketSlot;
                }
                this.state = 2;
            
                break;
            }
            case 2: {
                if (this.target == null) {
                    this.reset();
                    return;
                }
                if (this.rotations.wo()) {
                    BlockPos pos = new BlockPos(this.target.posX, this.target.posY - 0.01, this.target.posZ);
                    double dx = pos.getX() + 0.5 - aEg.thePlayer.posX;
                    double dy = pos.getY() + 0.5 - (aEg.thePlayer.posY + aEg.thePlayer.getEyeHeight());
                    double dz = pos.getZ() + 0.5 - aEg.thePlayer.posZ;
                    double horizontal = Math.sqrt(dx * dx + dz * dz);
                    aEg.thePlayer.pl = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
                    aEg.thePlayer.rotationPitch = (float)-Math.toDegrees(Math.atan2(dy, horizontal));
                }
                aEg.entityRenderer.getMouseOver(1.0F);
                ItemStack held = aEg.thePlayer.getHeldItem();
                if (held != null && held.getItem() == Items.lava_bucket) {
                    aEg.playerController.sendUseItem(aEg.thePlayer, aEg.theWorld, held);
                }
                this.lastPlace = System.currentTimeMillis();
                this.state = 3;
            
                break;
            }
            case 3: this.reset(); break;
            default: {
            
                break;
            }
        }
    };

    private EntityPlayer findTarget() {
        double max = this.range.wo().doubleValue();
        for (EntityPlayer player : aEg.theWorld.playerEntities) {
            if (!(player instanceof EntityOtherPlayerMP) || player.isDead || player.deathTime > 0
                    || aEg.thePlayer.getDistanceToEntity(player) > max
                    || this.onlyGround.wo() && !player.onGround
                    || FriendManager.isFriend(player.getName())
                    || this.teams.wo() && PlayerUtil.sameTeam(player)) {
                continue;
            }
            return player;
        }
        return null;
    }

    private int findBucket() {
        for (int i = 0; i < 9; ++i) {
            ItemStack stack = aEg.thePlayer.inventory.mainInventory[i];
            if (stack != null && stack.getItem() == Items.lava_bucket) {
                return i;
            }
        }
        return -1;
    }

    private void reset() {
        if (this.previousSlot >= 0 && aEg.thePlayer != null) {
            aEg.thePlayer.inventory.currentItem = this.previousSlot;
        }
        this.previousSlot = -1;
        this.target = null;
        this.state = 0;
    }

    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = event -> this.reset();

    @Override
    public void onDisable() {
        this.reset();
    }
}