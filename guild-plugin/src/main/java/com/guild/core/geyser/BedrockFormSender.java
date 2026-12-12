package com.guild.core.geyser;

import com.guild.GuildPlugin;
import com.guild.comm.api.BungeeClientAPI;
import com.guild.core.utils.CompatibleScheduler;
import com.guild.core.utils.ScheduledTaskHandle;
import com.google.gson.JsonObject;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginEnableEvent;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.Plugin;
import org.geysermc.cumulus.form.CustomForm;
import org.geysermc.cumulus.form.Form;
import org.geysermc.cumulus.form.ModalForm;
import org.geysermc.cumulus.form.SimpleForm;
import org.geysermc.cumulus.form.impl.FormDefinitions;
import org.geysermc.cumulus.form.util.FormType;

import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 基岩版表单发送 — 本地 Geyser-Spigot（与 Bungee FormForwardHandler 相同的 API+JSON 路径）
 * 或 Bungee 代理转发。
 */
public final class BedrockFormSender {

    private static final String GEYSER_PLUGIN_NAME = "Geyser-Spigot";
    private static final String FLOODGATE_FORM_CHANNEL = "floodgate:form";
    /** Geyser 关 Java 箱子后往往需要下一 tick 才能弹表单 */
    private static final long LOCAL_SEND_DELAY_TICKS = 2L;

    private static Object localApiInstance;
    private static Method connectionByUuidMethod;
    private static boolean localGeyserReady;
    private static volatile boolean delayedInitScheduled;
    private static volatile boolean floodgateChannelsRegistered;

    private static Logger logger;

    private static final ConcurrentHashMap<String, Form> pendingForms = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, UUID> pendingFormOwners = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Integer, String> floodgateFormKeys = new ConcurrentHashMap<>();
    private static final AtomicInteger floodgateIdSequence = new AtomicInteger(1);
    /** 短时间内的重复 sendForm 合并为一次下发，避免客户端叠多张表单。 */
    private static final ConcurrentHashMap<UUID, CoalescedLocalSend> coalescedLocalSends = new ConcurrentHashMap<>();

    private static final class CoalescedLocalSend {
        private final Object lock = new Object();
        private ScheduledTaskHandle task;
        private String formId;
        private String json;
        private int typeOrdinal;
        private CountDownLatch resultLatch;
        private AtomicBoolean resultOk;
    }

    /** 实体线程上延迟发送完成后回调（由 GUIManager 注册）。 */
    public interface DeferredSendListener {
        void onDeferredSendResult(UUID playerId, boolean success);
    }

    private static volatile DeferredSendListener deferredSendListener;
    private static volatile Runnable bedrockTestCommandRegistrar;

    private BedrockFormSender() {}

    public static void setDeferredSendListener(DeferredSendListener listener) {
        deferredSendListener = listener;
    }

    /** GuildPlugin 在 onEnable 注册一次；Geyser 晚加载时由 {@link #initLocalGeyser()} 补挂。 */
    public static void setBedrockTestCommandRegistrar(Runnable registrar) {
        bedrockTestCommandRegistrar = registrar;
    }

    private static void ensureBedrockTestCommandRegistered() {
        if (localGeyserReady && bedrockTestCommandRegistrar != null) {
            bedrockTestCommandRegistrar.run();
        }
    }

    public static void initialize(Logger pluginLogger) {
        logger = pluginLogger;
        ensureFloodgateChannelsRegistered();
        initLocalGeyser();
        scheduleDelayedInitRetries();
    }

    /** GuildPlugin 往往早于 Geyser-Spigot 启用，需在 Geyser 完成加载后重试本地初始化。 */
    public static void registerGeyserEnableHook(org.bukkit.plugin.Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(new Listener() {
            @EventHandler
            public void onPluginEnable(PluginEnableEvent event) {
                if (GEYSER_PLUGIN_NAME.equals(event.getPlugin().getName())) {
                    initLocalGeyser();
                }
            }

            @EventHandler
            public void onServerLoad(ServerLoadEvent event) {
                initLocalGeyser();
            }
        }, plugin);
    }

    /** Geyser API 可能在 GuildPlugin onEnable 之后才 register，补几次轻量重试即可（不必整体延长插件启动）。 */
    private static void scheduleDelayedInitRetries() {
        if (delayedInitScheduled) {
            return;
        }
        GuildPlugin plugin = GuildPlugin.getInstance();
        if (plugin == null || Bukkit.getPluginManager().getPlugin(GEYSER_PLUGIN_NAME) == null) {
            return;
        }
        delayedInitScheduled = true;
        long[] delays = {20L, 60L, 100L};
        for (long ticks : delays) {
            CompatibleScheduler.runTaskLater(plugin, () -> {
                if (!localGeyserReady) {
                    initLocalGeyser();
                }
            }, ticks);
        }
    }

    public static void onBedrockPlayerReady() {
        if (!localGeyserReady) {
            initLocalGeyser();
        }
    }

    private static void ensureLocalGeyser() {
        if (!localGeyserReady) {
            initLocalGeyser();
        }
    }

    private static void initLocalGeyser() {
        try {
            Plugin geyserPlugin = Bukkit.getPluginManager().getPlugin(GEYSER_PLUGIN_NAME);
            if (geyserPlugin == null) {
                return;
            }

            ClassLoader geyserLoader = geyserPlugin.getClass().getClassLoader();
            Class<?> geyserClass = Class.forName("org.geysermc.api.Geyser", true, geyserLoader);
            if (!(boolean) geyserClass.getMethod("isRegistered").invoke(null)) {
                return;
            }

            Object api = geyserClass.getMethod("api").invoke(null);
            if (api == null) {
                return;
            }

            localApiInstance = api;
            try {
                connectionByUuidMethod = api.getClass().getMethod("connectionByUuid", UUID.class);
            } catch (NoSuchMethodException e) {
                connectionByUuidMethod = null;
            }

            GeyserFormBridgeInstaller.install(geyserPlugin, logger);
            ensureFloodgateChannelsRegistered();
            localGeyserReady = true;

            if (logger != null) {
                boolean bridge = GeyserFormBridgeInstaller.isReady();
                boolean floodgate = GeyserFloodgateAuth.isFloodgateAuthEnabled();
                if (bridge || floodgate) {
                    logger.info("[BedrockForm] Local Geyser ready (bridge=" + bridge + ", floodgateAuth="
                            + floodgate + ").");
                } else {
                    logger.warning("[BedrockForm] Geyser detected but no working form transport "
                            + "(bridge missing from JAR? rebuild with mvn package).");
                }
            }
            ensureBedrockTestCommandRegistered();
        } catch (ClassNotFoundException e) {
            if (logger != null) {
                logger.info("[BedrockForm] Geyser API not on classpath of " + GEYSER_PLUGIN_NAME + ".");
            }
        } catch (Exception e) {
            if (logger != null) {
                logger.info("[BedrockForm] Local Geyser init failed: " + e.getMessage());
            }
        }
    }

    /** 必须由 GuildPlugin 注册并向其发送，否则会报 unregistered channel。 */
    private static void ensureFloodgateChannelsRegistered() {
        GuildPlugin plugin = GuildPlugin.getInstance();
        if (plugin == null || !plugin.isEnabled()) {
            return;
        }
        if (floodgateChannelsRegistered) {
            return;
        }
        synchronized (BedrockFormSender.class) {
            if (floodgateChannelsRegistered) {
                return;
            }
            var messenger = Bukkit.getMessenger();
            if (!messenger.isOutgoingChannelRegistered(plugin, FLOODGATE_FORM_CHANNEL)) {
                messenger.registerOutgoingPluginChannel(plugin, FLOODGATE_FORM_CHANNEL);
            }
            if (!messenger.isIncomingChannelRegistered(plugin, FLOODGATE_FORM_CHANNEL)) {
                messenger.registerIncomingPluginChannel(plugin, FLOODGATE_FORM_CHANNEL,
                        (channel, player, message) -> {
                            if (FLOODGATE_FORM_CHANNEL.equals(channel)) {
                                handleFloodgatePluginMessage(message);
                            }
                        });
            }
            floodgateChannelsRegistered = true;
        }
    }

    private static void handleFloodgatePluginMessage(byte[] message) {
        if (message == null || message.length < 2) {
            return;
        }
        int key = ((message[0] & 0xFF) << 8) | (message[1] & 0xFF);
        String formId = floodgateFormKeys.remove(key);
        if (formId == null) {
            return;
        }
        String responseData = message.length > 2
                ? new String(message, 2, message.length - 2, StandardCharsets.UTF_8)
                : null;
        handleFormResponse(formId, responseData);
    }

    public static boolean isAvailable() {
        ensureLocalGeyser();
        return localGeyserReady || shouldUseProxyForward();
    }

    private static boolean shouldUseProxyForward() {
        if (Bukkit.getPluginManager().getPlugin(GEYSER_PLUGIN_NAME) != null) {
            return false;
        }
        return BungeeClientAPI.isInitialized();
    }

    public static boolean sendForm(UUID uuid, Object formObj) {
        if (!(formObj instanceof Form form)) {
            return false;
        }

        Player player = Bukkit.getPlayer(uuid);
        if (player != null && player.isOnline()) {
            if (!CompatibleScheduler.isEntityThread(player)) {
                GuildPlugin plugin = GuildPlugin.getInstance();
                if (plugin != null) {
                    AtomicBoolean result = new AtomicBoolean(false);
                    CountDownLatch latch = new CountDownLatch(1);
                    CompatibleScheduler.runTask(plugin, player, () -> {
                        try {
                            result.set(sendForm(uuid, formObj));
                        } finally {
                            latch.countDown();
                        }
                    });
                    try {
                        latch.await(8, TimeUnit.SECONDS);
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                    }
                    return result.get();
                }
            }
            player.closeInventory();
        }

        String formId = UUID.randomUUID().toString();
        String json;
        int typeOrdinal;
        try {
            json = FormDefinitions.instance().codecFor(form).jsonData(form);
            if (form instanceof SimpleForm) {
                typeOrdinal = FormType.SIMPLE_FORM.ordinal();
            } else if (form instanceof ModalForm) {
                typeOrdinal = FormType.MODAL_FORM.ordinal();
            } else if (form instanceof CustomForm) {
                typeOrdinal = FormType.CUSTOM_FORM.ordinal();
            } else {
                return false;
            }
        } catch (Exception e) {
            if (logger != null) {
                logger.warning("[BedrockForm] Serialization failed: " + e.getMessage());
            }
            return false;
        }

        pendingForms.put(formId, form);
        pendingFormOwners.put(formId, uuid);
        ensureLocalGeyser();

        Player online = Bukkit.getPlayer(uuid);
        GuildPlugin plugin = GuildPlugin.getInstance();
        if (!localGeyserReady || online == null || !online.isOnline() || plugin == null) {
            return dispatchTransports(uuid, formId, json, typeOrdinal);
        }

        return scheduleDelayedDispatch(plugin, online, uuid, formId, json, typeOrdinal);
    }

    /**
     * 关箱后延迟发送；实体线程不能 await，结果通过 {@link DeferredSendListener} 通知。
     */
    private static boolean scheduleDelayedDispatch(GuildPlugin plugin, Player online, UUID uuid,
                                                   String formId, String json, int typeOrdinal) {
        CoalescedLocalSend slot = coalescedLocalSends.computeIfAbsent(uuid, ignored -> new CoalescedLocalSend());
        CountDownLatch latch = new CountDownLatch(1);
        AtomicBoolean ok = new AtomicBoolean(false);
        synchronized (slot.lock) {
            if (slot.formId != null && !slot.formId.equals(formId)) {
                cleanupPending(slot.formId);
            }
            if (slot.resultLatch != null) {
                if (slot.resultOk != null) {
                    slot.resultOk.set(false);
                }
                slot.resultLatch.countDown();
            }
            slot.formId = formId;
            slot.json = json;
            slot.typeOrdinal = typeOrdinal;
            slot.resultLatch = latch;
            slot.resultOk = ok;
            if (slot.task != null && !slot.task.isCancelled()) {
                slot.task.cancel();
            }
            slot.task = CompatibleScheduler.runTaskLater(plugin, () -> flushCoalescedLocalSend(plugin, uuid, slot),
                    LOCAL_SEND_DELAY_TICKS);
        }

        if (CompatibleScheduler.isEntityThread(online)) {
            return false;
        }

        try {
            if (!latch.await(8, TimeUnit.SECONDS)) {
                cleanupPending(formId);
                return false;
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            cleanupPending(formId);
            return false;
        }
        return ok.get();
    }

    private static void flushCoalescedLocalSend(GuildPlugin plugin, UUID uuid, CoalescedLocalSend slot) {
        String sendId;
        String sendJson;
        int sendOrd;
        CountDownLatch latch;
        AtomicBoolean ok;
        synchronized (slot.lock) {
            sendId = slot.formId;
            sendJson = slot.json;
            sendOrd = slot.typeOrdinal;
            latch = slot.resultLatch;
            ok = slot.resultOk;
            slot.formId = null;
            slot.json = null;
            slot.resultLatch = null;
            slot.resultOk = null;
            slot.task = null;
        }
        Player online = Bukkit.getPlayer(uuid);
        if (sendId == null) {
            completeDeferredDispatch(plugin, online, uuid, latch, ok, false);
            return;
        }
        boolean success = dispatchTransports(uuid, sendId, sendJson, sendOrd);
        completeDeferredDispatch(plugin, online, uuid, latch, ok, success);
    }

    private static void completeDeferredDispatch(GuildPlugin plugin, Player online, UUID uuid,
                                                 CountDownLatch latch, AtomicBoolean ok, boolean success) {
        if (ok != null) {
            ok.set(success);
        }
        if (latch != null) {
            latch.countDown();
        }
        if (!success && online == null) {
            return;
        }
        DeferredSendListener listener = deferredSendListener;
        if (listener != null && online != null && online.isOnline() && plugin != null) {
            CompatibleScheduler.runTask(plugin, online,
                    () -> listener.onDeferredSendResult(uuid, success));
        } else if (!success && logger != null) {
            logger.warning("[BedrockForm] Deferred local send failed for " + uuid);
        }
    }

    private static void cleanupPending(String formId) {
        pendingForms.remove(formId);
        pendingFormOwners.remove(formId);
    }

    private static boolean dispatchTransports(UUID uuid, String formId, String json, int typeOrdinal) {
        if (localGeyserReady) {
            if (sendViaGeyserBridge(uuid, formId, json, typeOrdinal)) {
                if (logger != null) {
                    logger.info("[BedrockForm] Sent via GeyserFormBridge to " + uuid);
                }
                return true;
            }
            if (GeyserFloodgateAuth.isFloodgateAuthEnabled()) {
                if (sendViaFloodgateChannel(uuid, formId, json, typeOrdinal)) {
                    if (logger != null) {
                        logger.info("[BedrockForm] Sent via floodgate:form to " + uuid);
                    }
                    return true;
                }
            } else if (logger != null) {
                logger.fine("[BedrockForm] Skipping floodgate:form (Geyser auth-type is not floodgate)");
            }
        }

        if (shouldUseProxyForward() && sendViaProxy(uuid, formId, json, typeOrdinal)) {
            if (logger != null) {
                logger.info("[BedrockForm] Forwarded to proxy for " + uuid);
            }
            return true;
        }

        cleanupPending(formId);
        if (logger != null) {
            logger.warning("[BedrockForm] All transports failed for " + uuid);
        }
        return false;
    }

    public static void handleFormResponse(String formId, String responseData) {
        Form form = pendingForms.remove(formId);
        UUID owner = pendingFormOwners.remove(formId);
        if (form == null) {
            return;
        }
        Runnable finishSession = () -> {
            if (owner == null) {
                return;
            }
            Player player = Bukkit.getPlayer(owner);
            GuildPlugin plugin = GuildPlugin.getInstance();
            if (player != null && plugin != null && plugin.getGuiManager() != null) {
                plugin.getGuiManager().endBedrockFormSession(player);
            }
        };
        Runnable handle = () -> {
            try {
                String data = responseData != null ? responseData : "";
                FormDefinitions.instance().definitionFor(form).handleFormResponse(form, data);
            } catch (Exception e) {
                if (logger != null) {
                    logger.warning("[BedrockForm] Response handling failed: " + e.getMessage());
                }
            } finally {
                finishSession.run();
            }
        };
        if (owner != null) {
            Player player = Bukkit.getPlayer(owner);
            GuildPlugin plugin = GuildPlugin.getInstance();
            if (player != null && plugin != null) {
                CompatibleScheduler.runTask(plugin, player, handle);
                return;
            }
        }
        handle.run();
    }

    public static void shutdown() {
        for (CoalescedLocalSend slot : coalescedLocalSends.values()) {
            synchronized (slot.lock) {
                if (slot.task != null) {
                    slot.task.cancel();
                }
            }
        }
        coalescedLocalSends.clear();
        pendingForms.clear();
        pendingFormOwners.clear();
        floodgateFormKeys.clear();
        GuildPlugin plugin = GuildPlugin.getInstance();
        if (plugin != null) {
            var messenger = Bukkit.getMessenger();
            if (messenger.isOutgoingChannelRegistered(plugin, FLOODGATE_FORM_CHANNEL)) {
                messenger.unregisterOutgoingPluginChannel(plugin, FLOODGATE_FORM_CHANNEL);
            }
            if (messenger.isIncomingChannelRegistered(plugin, FLOODGATE_FORM_CHANNEL)) {
                messenger.unregisterIncomingPluginChannel(plugin, FLOODGATE_FORM_CHANNEL);
            }
        }
        localGeyserReady = false;
        delayedInitScheduled = false;
        localApiInstance = null;
        connectionByUuidMethod = null;
        floodgateChannelsRegistered = false;
        deferredSendListener = null;
    }

    private static boolean sendViaGeyserBridge(UUID uuid, String formId, String json, int typeOrdinal) {
        if (localApiInstance == null || connectionByUuidMethod == null) {
            return false;
        }
        Plugin geyserPlugin = Bukkit.getPluginManager().getPlugin(GEYSER_PLUGIN_NAME);
        if (geyserPlugin == null || !GeyserFormBridgeInstaller.install(geyserPlugin, logger)
                || !GeyserFormBridgeInstaller.isReady()) {
            return false;
        }
        try {
            Object connection = connectionByUuidMethod.invoke(localApiInstance, uuid);
            if (connection == null) {
                if (logger != null) {
                    logger.warning("[BedrockForm] connectionByUuid null for " + uuid);
                }
                return false;
            }
            Method bridgeSend = GeyserFormBridgeInstaller.sendMethod();
            Object result = bridgeSend.invoke(null, connection, json, typeOrdinal,
                    (java.util.function.Consumer<String>) data -> handleFormResponse(formId, data));
            return result instanceof Boolean && (Boolean) result;
        } catch (Exception e) {
            if (logger != null) {
                Throwable root = e;
                while (root.getCause() != null && root.getCause() != root) {
                    root = root.getCause();
                }
                logger.log(Level.WARNING, "[BedrockForm] GeyserFormBridge send failed: "
                        + root.getClass().getSimpleName() + ": " + root.getMessage(), e);
            }
            return false;
        }
    }

    private static boolean sendViaFloodgateChannel(UUID uuid, String formId, String json, int typeOrdinal) {
        Player player = Bukkit.getPlayer(uuid);
        GuildPlugin guildPlugin = GuildPlugin.getInstance();
        if (player == null || !player.isOnline() || guildPlugin == null) {
            return false;
        }

        ensureFloodgateChannelsRegistered();
        int key = allocateFloodgateKey(formId);
        byte[] jsonBytes = json.getBytes(StandardCharsets.UTF_8);
        byte[] payload = new byte[3 + jsonBytes.length];
        payload[0] = (byte) typeOrdinal;
        payload[1] = (byte) (key >> 8);
        payload[2] = (byte) key;
        System.arraycopy(jsonBytes, 0, payload, 3, jsonBytes.length);

        try {
            player.sendPluginMessage(guildPlugin, FLOODGATE_FORM_CHANNEL, payload);
            return true;
        } catch (Exception e) {
            floodgateFormKeys.remove(key);
            if (logger != null) {
                logger.warning("[BedrockForm] floodgate:form failed: " + e.getMessage());
            }
            return false;
        }
    }

    private static int allocateFloodgateKey(String formId) {
        int key;
        do {
            key = floodgateIdSequence.getAndIncrement() & 0xFFFF;
            if (key == 0) {
                key = floodgateIdSequence.getAndIncrement() & 0xFFFF;
            }
        } while (floodgateFormKeys.putIfAbsent(key, formId) != null);
        return key;
    }

    private static boolean sendViaProxy(UUID uuid, String formId, String json, int typeOrdinal) {
        try {
            JsonObject payload = new JsonObject();
            payload.addProperty("uuid", uuid.toString());
            payload.addProperty("formId", formId);
            payload.addProperty("formType", typeOrdinal);
            payload.addProperty("formJson", json);
            BungeeClientAPI.sendToBungee("guild.form.send", payload.toString());
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}