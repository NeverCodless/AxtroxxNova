package com.alan.clients.bots;

import com.alan.clients.Client;
import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import java.util.ArrayList;
import java.util.HashMap;
import net.minecraft.entity.Entity;

public class BotManager {
    private final HashMap<Object, ArrayList<Integer>> bn = new HashMap<>();
    private final HashMap<Integer, Integer> entityMarkCounts = new HashMap<>();
    @EventLink
    public final Listener<WorldChangeEvent> onWorldChange = var1 -> this.clear();

    public BotManager() {
    }

    public void init() {
        Client.a.e().b(this);
    }

    public boolean a(Entity entity) {
        return this.entityMarkCounts.containsKey(entity.getEntityId());
    }

    public boolean a(Object var1, Entity entity) {
        return !this.bn.containsKey(var1) ? false : this.bn.get(var1).contains(entity.getEntityId());
    }

    public void b(Object var1, Entity entity) {
        int i = entity.getEntityId();
        ArrayList<Integer> list = this.bn.computeIfAbsent(var1, ignored -> new ArrayList<>());
        if (!list.contains(i)) {
            list.add(i);
            this.entityMarkCounts.merge(i, 1, Integer::sum);
        }
    }

    public void c(Object var1, Entity entity) {
        ArrayList<Integer> list = this.bn.get(var1);
        if (list != null && list.remove(Integer.valueOf(entity.getEntityId()))) {
            int count = this.entityMarkCounts.getOrDefault(entity.getEntityId(), 0) - 1;
            if (count <= 0) {
                this.entityMarkCounts.remove(entity.getEntityId());
            } else {
                this.entityMarkCounts.put(entity.getEntityId(), count);
            }
        }
    }

    public void clear() {
        this.bn.clear();
        this.entityMarkCounts.clear();
    }

    public void a(Object var1) {
        ArrayList<Integer> list = this.bn.remove(var1);
        if (list != null) {
            for (int entityId : list) {
                int count = this.entityMarkCounts.getOrDefault(entityId, 0) - 1;
                if (count <= 0) {
                    this.entityMarkCounts.remove(entityId);
                } else {
                    this.entityMarkCounts.put(entityId, count);
                }
            }
        }
    }
}
