package com.alan.clients.module.impl.combat.antibot;

import com.alan.clients.Client;
import com.alan.clients.module.impl.combat.AntiBot;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.motion.PreMotionEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.value.Mode;
import com.alan.clients.util.account.AntiBotProfileLookup;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayer;

public final class Advanced2AntiBot extends Mode<AntiBot> {
    private final Set<UUID> pendingLookups = new HashSet<>();
    private final Set<UUID> invalidProfiles = new HashSet<>();
    private final Set<String> seenNames = new HashSet<>();
    private final Map<String, Integer> entityIdByName = new HashMap<>();
    @EventLink
    public final Listener<PreMotionEvent> onPreMotion = var1x -> {
        if (aEg.theWorld != null && aEg.thePlayer != null) {
            for (Object object : aEg.theWorld.playerEntities) {
                if (object instanceof EntityPlayer && ((EntityPlayer) (object)) != aEg.thePlayer) {
                    String s = ((EntityPlayer) (object)).getName();
                    this.entityIdByName.putIfAbsent(s, ((EntityPlayer) (object)).getEntityId());
                    if (this.seenNames.contains(s) && this.entityIdByName.get(s) != ((EntityPlayer) (object)).getEntityId()) {
                        Client.a.getBotManager().b(this, ((EntityPlayer) (object)));
                    } else {
                        this.seenNames.add(s);
                        if (((EntityPlayer) (object)).getGameProfile() == null) {
                            Client.a.getBotManager().b(this, ((EntityPlayer) (object)));
                        } else {
                            UUID uuid = ((EntityPlayer) (object)).getGameProfile().getId();
                            if (uuid == null) {
                                Client.a.getBotManager().b(this, ((EntityPlayer) (object)));
                            } else if (uuid.version() != 4) {
                                Client.a.getBotManager().b(this, ((EntityPlayer) (object)));
                            } else if (this.invalidProfiles.contains(uuid)) {
                                Client.a.getBotManager().b(this, ((EntityPlayer) (object)));
                            } else if (!this.pendingLookups.contains(uuid)) {
                                this.pendingLookups.add(uuid);
                                AntiBotProfileLookup.a(
                                    uuid,
                                    var2x -> {
                                        this.pendingLookups.remove(uuid);
                                        if (!var2x) {
                                            this.invalidProfiles.add(uuid);
                                            if (aEg.theWorld != null) {
                                                for (Object object1 : aEg.theWorld.playerEntities) {
                                                    if (object1 instanceof EntityPlayer
                                                        && ((EntityPlayer) (object1)).getGameProfile() != null
                                                        && uuid.equals(((EntityPlayer) (object1)).getGameProfile().getId())) {
                                                        Client.a.getBotManager().b(this, ((EntityPlayer) (object1)));
                                                    }
                                                }
                                            }
                                        } else if (aEg.theWorld != null) {
                                            for (Object object2 : aEg.theWorld.playerEntities) {
                                                if (object2 instanceof EntityPlayer
                                                    && ((EntityPlayer) (object2)).getGameProfile() != null
                                                    && uuid.equals(((EntityPlayer) (object2)).getGameProfile().getId())) {
                                                    Client.a.getBotManager().c(this, ((EntityPlayer) (object2)));
                                                }
                                            }
                                        }
                                    }
                                );
                            }
                        }
                    }
                }
            }
        }
    };
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1x -> {
        Client.a.getBotManager().a(this);
        this.pendingLookups.clear();
        this.invalidProfiles.clear();
        this.seenNames.clear();
        this.entityIdByName.clear();
        AntiBotProfileLookup.sb();
    };

    public Advanced2AntiBot(String var1, AntiBot antiBot) {
        super(var1, antiBot);
    }

    @Override
    public void onDisable() {
        Client.a.getBotManager().a(this);
        this.pendingLookups.clear();
        this.invalidProfiles.clear();
        this.seenNames.clear();
        this.entityIdByName.clear();
    }
}
