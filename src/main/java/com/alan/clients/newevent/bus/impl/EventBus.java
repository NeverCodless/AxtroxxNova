package com.alan.clients.newevent.bus.impl;

import com.alan.clients.newevent.Listener;
import com.alan.clients.newevent.annotations.EventLink;
import com.alan.clients.newevent.bus.Bus;
import com.alan.clients.newevent.impl.other.GameEvent;
import com.alan.clients.newevent.impl.other.ServerJoinEvent;
import com.alan.clients.newevent.impl.other.ServerKickEvent;
import com.alan.clients.newevent.impl.other.WorldChangeEvent;
import com.alan.clients.newevent.impl.packet.PacketSendEvent;
import com.alan.clients.util.interfaces.InstanceAccess;
import com.alan.clients.newevent.impl.other.BackendS2CEvent;
import com.alan.clients.newevent.impl.render.RenderGuiEvent;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Function;
import lombok.Generated;

public final class EventBus<Event>
implements InstanceAccess,
Bus<Event> {
    private final Map<Type, List<CallSite<Event>>> callSiteMap;
    /**
     * 派发缓存必须并发安全：模块开关在主线程，PacketReceive/PacketSend 事件在 Netty 线程派发，
     * 普通 HashMap 并发读写在切换服务器/进出世界时会出现可见性问题甚至死循环。
     */
    private final Map<Type, List<Listener<Event>>> listenerCache;
    private final ConcurrentLinkedQueue<Function<Event, Boolean>> iX = new ConcurrentLinkedQueue();
    private static final MethodHandles.Lookup LOOKUP = MethodHandles.lookup();

    public EventBus() {
        this.callSiteMap = new ConcurrentHashMap<>();
        this.listenerCache = new ConcurrentHashMap<>();
    }

    /**
     * 注册/注销期间的互斥锁。
     * 模块开关在主线程、PacketReceive/PacketSend 在 Netty 线程派发，且个别模块会在收包
     * 监听器里 setEnabled/toggle。若两边同时改 callSiteMap 里同一个 ArrayList（add/sort 与
     * removeIf 并发），会抛 ArrayIndexOutOfBounds 甚至让监听器表错乱。
     * 这里统一在锁内"复制-替换"列表，让派发侧永远只读到完整快照。
     */
    private final Object registryLock = new Object();

    @Override
    public void b(Object object) {
        try {
            // 先在锁外反射收集本对象的监听器，缩短持锁时间
            java.util.List<CallSite<Event>> found = new ArrayList<>();
            for (Class<?> clazz = object.getClass(); clazz != null && clazz != Object.class; clazz = clazz.getSuperclass()) {
                for (Field field : clazz.getDeclaredFields()) {
                    EventLink eventLink = field.getAnnotation(EventLink.class);
                    if (eventLink == null) continue;
                    Type type = ((ParameterizedType)field.getGenericType()).getActualTypeArguments()[0];
                    if (!field.isAccessible()) {
                        field.setAccessible(true);
                    }
                    try {
                        Listener listener = (Listener)LOOKUP.unreflectGetter(field).invokeWithArguments(object);
                        found.add(new CallSite(object, listener, eventLink.value(), type));
                    }
                    catch (Throwable throwable) {
                        continue;
                    }
                }
            }
            synchronized (this.registryLock) {
                for (CallSite<Event> callSite : found) {
                    java.util.List<CallSite<Event>> current = this.callSiteMap.get(callSite.type);
                    ArrayList<CallSite<Event>> copy = current == null ? new ArrayList<>(1) : new ArrayList<>(current);
                    // 同一对象 + 同一监听器字段重复注册（如 Scaffold 反复开关时 helper.onEnable 被多次调用）
                    // 会叠加派发次数。这里按实例去重，作为全局兜底，不依赖每个调用方自觉。
                    boolean duplicate = false;
                    for (CallSite<Event> existing : copy) {
                        if (existing.owner == callSite.owner && existing.listener == callSite.listener) {
                            duplicate = true;
                            break;
                        }
                    }
                    if (duplicate) {
                        continue;
                    }
                    copy.add(callSite);
                    copy.sort((a, b) -> b.priority - a.priority);
                    this.callSiteMap.put(callSite.type, Collections.unmodifiableList(copy));
                }
                this.populateListenerCacheLocked();
            }
        }
        catch (Exception exception) {
            exception.printStackTrace();
        }
    }

    // 调用方必须已持有 registryLock
    private void populateListenerCacheLocked() {
        for (Map.Entry<Type, java.util.List<CallSite<Event>>> entry : this.callSiteMap.entrySet()) {
            java.util.List<CallSite<Event>> list = entry.getValue();
            ArrayList<Listener<Event>> listeners = new ArrayList<>(list.size());
            for (CallSite<Event> callSite : list) {
                listeners.add(callSite.listener);
            }
            this.listenerCache.put(entry.getKey(), Collections.unmodifiableList(listeners));
        }
    }

    @Override
    public void c(Object object) {
        synchronized (this.registryLock) {
            for (Map.Entry<Type, java.util.List<CallSite<Event>>> entry : this.callSiteMap.entrySet()) {
                java.util.List<CallSite<Event>> current = entry.getValue();
                boolean removed = false;
                for (CallSite<Event> callSite : current) {
                    if (callSite.owner == object) {
                        removed = true;
                        break;
                    }
                }
                if (!removed) {
                    continue;
                }
                ArrayList<CallSite<Event>> copy = new ArrayList<>(current.size());
                for (CallSite<Event> callSite : current) {
                    if (callSite.owner != object) {
                        copy.add(callSite);
                    }
                }
                this.callSiteMap.put(entry.getKey(), Collections.unmodifiableList(copy));
            }
            this.populateListenerCacheLocked();
        }
    }

    @Override
    public void d(Event event) {
        try {
            if (!(EventBus.aEg.theWorld != null && aEg.getNetHandler() != null && (EventBus.aEg.getNetHandler().doneLoadingTerrain || event instanceof PacketSendEvent) || event instanceof BackendS2CEvent || event instanceof RenderGuiEvent || event instanceof ServerKickEvent || event instanceof GameEvent || event instanceof WorldChangeEvent || event instanceof ServerJoinEvent)) {
                return;
            }
            List list = this.listenerCache.getOrDefault(event.getClass(), Collections.emptyList());
            int n2 = 0;
            int size = list.size();
            while (n2 < size) {
                // 单个监听器抛错不能拖垮整条事件链，否则后面所有模块这一 tick 全部失效
                try {
                    ((Listener)list.get(n2)).call(event);
                } catch (Throwable throwable) {
                    reportListenerError(event.getClass(), throwable);
                }
                n2++;
            }
            if (!this.iX.isEmpty()) {
                this.iX.removeIf(function -> (Boolean)function.apply(event));
            }
            return;
        }
        catch (Exception exception) {
            return;
        }
    }

    private static final java.util.Set<Class<?>> reportedErrors = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** 同一个事件只打印第一次，避免每 tick 刷屏。 */
    private static void reportListenerError(Class<?> eventType, Throwable throwable) {
        if (reportedErrors.add(eventType)) {
            System.out.println("[Event] listener error on " + eventType.getSimpleName() + ": " + throwable);
            throwable.printStackTrace();
        }
    }

    public void a(Function<Event, Boolean> function) {
        this.iX.add(function);
    }

    static class CallSite<Event> {
        final Object owner;
        final Listener<Event> listener;
        final byte priority;
        final Type type;

        public CallSite(Object object, Listener<Event> listener, byte priority) {
            this(object, listener, priority, null);
        }

        public CallSite(Object object, Listener<Event> listener, byte priority, Type type) {
            this.owner = object;
            this.listener = listener;
            this.priority = priority;
            this.type = type;
        }
    }
}
