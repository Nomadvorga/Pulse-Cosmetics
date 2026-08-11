package dev.pulse.cosmetics;

import com.google.gson.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

/** Shared Phaze backend connection: heartbeat, Pulse state, roster query and SSE. */
public final class PulseOnlineCosmetics {
    private static final PulseOnlineCosmetics INSTANCE = new PulseOnlineCosmetics();
    private static final String DEFAULT_API = "https://phazeclient.ru";
    private static final String GAME_VERSION = FabricLoader.getInstance().getModContainer("minecraft")
            .map(container -> container.getMetadata().getVersion().getFriendlyString())
            .orElse("unknown");
    private static final long QUERY_FALLBACK_MS = 10L * 60L * 1000L;
    private static final long JOIN_NETWORK_DELAY_MS = 3_000L;
    private static final int EVENT_READ_TIMEOUT_MS = 40_000;
    private static final int MAX_QUERY_PLAYERS = 200;
    private static final String[] SYNC_CATEGORIES = {"WINGS", "CAPE", "HAT", "BODYWEAR", "PET"};

    // One thread is occupied by the long-lived SSE stream. Keep request work
    // on separate daemon threads so a reconnect cannot queue cosmetic updates.
    private final ScheduledExecutorService io = Executors.newScheduledThreadPool(3, r -> {
        Thread thread = new Thread(r, "pulse-online-cosmetics");
        thread.setDaemon(true);
        return thread;
    });
    private final ExecutorService connectionCloser = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "pulse-online-connection-closer");
        thread.setDaemon(true);
        return thread;
    });
    private final Map<UUID, RemoteSelection> remote = new ConcurrentHashMap<>();
    private final AtomicBoolean queryInFlight = new AtomicBoolean();
    private final AtomicBoolean graffitiQueryInFlight = new AtomicBoolean();
    private final AtomicReference<GraffitiQuery> pendingGraffitiQuery = new AtomicReference<>();
    private final AtomicBoolean eventLoopStarted = new AtomicBoolean();
    private final AtomicLong eventContextRevision = new AtomicLong();
    private final String clientId = loadClientId();
    private final String apiBase = System.getProperty("pulse.cosmetics.api", DEFAULT_API).replaceAll("/+$", "");

    private UUID localUuid;
    private Object contextWorld;
    private String cachedServerKey;
    private String cachedDimension;
    private volatile String cachedServerHost;
    private long onlineStartAt;
    private String rosterFingerprint = "";
    private long lastRosterCheck;
    private long lastQuery;
    private long nextHeartbeat;
    private volatile String graffitiContext = "";
    private volatile String renderServerKey;
    private volatile String renderDimension;
    private long lastGraffitiQuery;
    private volatile long lastCosmeticRevision;
    private volatile long lastGraffitiRevision;
    private volatile boolean forceRefresh = true;
    private volatile boolean publishOnJoin = true;
    private volatile String eventServerKey;
    private volatile String eventDimension;
    private volatile HttpURLConnection activeEventConnection;
    private ScheduledFuture<?> pendingPublish;

    public static PulseOnlineCosmetics getInstance() { return INSTANCE; }

    public String renderServerKey() { return renderServerKey; }

    public String renderDimension() { return renderDimension; }

    public void start() {
        if (eventLoopStarted.compareAndSet(false, true)) io.execute(this::eventLoop);
    }

    /** Called every client tick. Network work is always moved to daemon threads. */
    public void tick(MinecraftClient client) {
        if (client == null || client.player == null || client.world == null) {
            localUuid = null;
            rosterFingerprint = "";
            remote.clear();
            graffitiContext = "";
            renderServerKey = null;
            renderDimension = null;
            publishOnJoin = true;
            onlineStartAt = 0L;
            contextWorld = null;
            cachedServerKey = null;
            cachedDimension = null;
            cachedServerHost = null;
            updateEventContext(null, null);
            return;
        }
        long now = System.currentTimeMillis();
        UUID current = client.player.getUuid();
        if (!current.equals(localUuid)) {
            localUuid = current;
            rosterFingerprint = "";
            publishOnJoin = true;
            forceRefresh = true;
            onlineStartAt = now + JOIN_NETWORK_DELAY_MS;
            nextHeartbeat = onlineStartAt + 2_000L;
        }
        // Networking and large snapshots must not compete with terrain loading.
        // Local cosmetics still render while online sync waits for the world.
        if (now < onlineStartAt) return;
        start();
        if (publishOnJoin) {
            publishOnJoin = false;
            publishLocalState();
        }

        if (now >= nextHeartbeat) {
            nextHeartbeat = now + ThreadLocalRandom.current().nextLong(75_000L, 105_001L);
            io.execute(this::postHeartbeat);
        }
        if (!forceRefresh && now - lastRosterCheck < 2_000L) return;
        lastRosterCheck = now;
        List<UUID> players = loadedPlayerUuids(client);
        String fingerprint = players.toString();
        boolean rosterChanged = !fingerprint.equals(rosterFingerprint);
        if (forceRefresh || rosterChanged || now - lastQuery >= QUERY_FALLBACK_MS) {
            forceRefresh = false;
            rosterFingerprint = fingerprint;
            query(players);
            if (rosterChanged) {
                // The remote player's join-state POST can race our first roster
                // snapshot. One delayed retry closes that tiny window.
                io.schedule(() -> forceRefresh = true, 2L, TimeUnit.SECONDS);
            }
        }
        if (contextWorld != client.world) {
            contextWorld = client.world;
            cachedServerKey = SharedWorldKey.get(client);
            cachedDimension = SharedWorldKey.dimension(client);
            cachedServerHost = SharedWorldKey.serverAddress(client);
            nextHeartbeat = Math.min(nextHeartbeat, now + 1_000L);
        }
        String serverKey = cachedServerKey;
        String dimension = cachedDimension;
        // Render callbacks run once per frame. Publish the already calculated
        // context for them instead of doing address/interface lookups there.
        renderServerKey = serverKey;
        renderDimension = dimension;
        updateEventContext(serverKey, dimension);
        String context = String.valueOf(serverKey) + '|' + dimension;
        if (serverKey != null && dimension != null
                && (!context.equals(graffitiContext) || now - lastGraffitiQuery >= QUERY_FALLBACK_MS)) {
            graffitiContext = context;
            // Fetch the shared state before queuing a potentially large
            // snapshot. The backend is authoritative; no local graffiti is
            // persisted or replayed into a world on join.
            queryGraffiti(serverKey, dimension);
        }
    }

    public synchronized void publishLocalState() {
        if (pendingPublish != null) pendingPublish.cancel(false);
        pendingPublish = io.schedule(this::postLocalState, 150L, TimeUnit.MILLISECONDS);
    }

    public CosmeticEntry entryForEntity(int entityId, CosmeticCategory category) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.world == null || client.player == null) return null;
        Entity entity = client.world.getEntityById(entityId);
        if (!(entity instanceof AbstractClientPlayerEntity player)) return null;
        // Potion invisibility must hide cosmetics too. Armour can still render
        // in vanilla, but Pulse cosmetics must never reveal the invisible player.
        if (player.isInvisible()) return null;
        if (player == client.player) return CosmeticSelection.getEntry(category);
        if (!CosmeticDisplaySettings.showOther(category)) return null;
        return entryFor(player.getUuid(), category);
    }

    public CosmeticEntry entryFor(UUID uuid, CosmeticCategory category) {
        RemoteSelection selection = remote.get(uuid);
        if (selection == null || !selection.equipped) return null;
        int id = selection.id(category);
        CosmeticEntry entry = CosmeticCatalog.byId(id);
        return entry != null && entry.category() == category ? entry : null;
    }

    public void publishGraffiti(String action, String serverKey, String dimension,
                                BlockPos pos, Direction face, int graffitiId) {
        if (serverKey == null || dimension == null || pos == null || face == null || localUuid == null) return;
        UUID playerUuid = localUuid;
        io.execute(() -> {
            JsonObject body = new JsonObject();
            body.addProperty("clientId", clientId);
            body.addProperty("playerUuid", playerUuid.toString());
            body.addProperty("action", action);
            body.addProperty("serverKey", serverKey);
            body.addProperty("dimension", dimension);
            body.addProperty("x", pos.getX()); body.addProperty("y", pos.getY()); body.addProperty("z", pos.getZ());
            body.addProperty("face", face.asString());
            if ("upsert".equals(action)) body.addProperty("graffitiId", graffitiId);
            try { request("/api/graffiti/state", body); }
            catch (Throwable ignored) {
                // The backend can deny a stale/racing placement or an attempt
                // against a non-owned surface. Re-read that one world so an
                // optimistic local change is immediately corrected.
                lastGraffitiQuery = 0L;
                queryGraffiti(serverKey, dimension);
            }
        });
    }

    private void postHeartbeat() {
        MinecraftClient client = MinecraftClient.getInstance();
        JsonObject body = new JsonObject();
        body.addProperty("clientId", clientId);
        if (client != null && client.player != null) body.addProperty("username", client.player.getName().getString());
        body.addProperty("modVersion", "1.0.0");
        body.addProperty("gameVersion", GAME_VERSION);
        if (cachedServerHost != null) body.addProperty("serverHost", cachedServerHost);
        try { request("/api/pulse-cosmetics/heartbeat", body); } catch (Throwable ignored) { }
    }

    private void postLocalState() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || client.player == null) { publishOnJoin = true; return; }
        JsonObject body = new JsonObject();
        body.addProperty("clientId", clientId);
        body.addProperty("playerUuid", client.player.getUuid().toString());
        body.addProperty("source", "pulse");
        body.addProperty("cosmetic", encodeLocal());
        body.addProperty("equipped", hasAnyLocalSelection());
        try { request("/api/cosmetics/state", body); }
        catch (Throwable ignored) { publishOnJoin = true; }
    }

    private String encodeLocal() {
        return String.join("|",
                Integer.toString(CosmeticSelection.get(CosmeticCategory.WINGS)),
                Integer.toString(CosmeticSelection.get(CosmeticCategory.CAPE)),
                Integer.toString(CosmeticSelection.get(CosmeticCategory.HAT)),
                Integer.toString(CosmeticSelection.get(CosmeticCategory.BODYWEAR)),
                Integer.toString(CosmeticSelection.get(CosmeticCategory.PET)));
    }

    private boolean hasAnyLocalSelection() {
        return CosmeticSelection.get(CosmeticCategory.WINGS) >= 0
                || CosmeticSelection.get(CosmeticCategory.CAPE) >= 0
                || CosmeticSelection.get(CosmeticCategory.HAT) >= 0
                || CosmeticSelection.get(CosmeticCategory.BODYWEAR) >= 0
                || CosmeticSelection.get(CosmeticCategory.PET) >= 0;
    }

    private void query(List<UUID> players) {
        if (players.isEmpty()) { remote.clear(); return; }
        if (!queryInFlight.compareAndSet(false, true)) return;
        List<UUID> requested = List.copyOf(players);
        io.execute(() -> {
            try {
                JsonObject body = new JsonObject();
                JsonArray ids = new JsonArray();
                requested.forEach(uuid -> ids.add(uuid.toString()));
                body.add("playerUuids", ids);
                JsonArray sources = new JsonArray(); sources.add("pulse"); body.add("sources", sources);
                JsonArray states = request("/api/cosmetics/query", body).getAsJsonArray("states");
                Set<UUID> returned = new HashSet<>();
                if (states != null) for (JsonElement element : states) {
                    if (!element.isJsonObject()) continue;
                    JsonObject state = element.getAsJsonObject();
                    if (state.has("source") && !"pulse".equals(state.get("source").getAsString())) continue;
                    UUID uuid = UUID.fromString(state.get("playerUuid").getAsString());
                    returned.add(uuid);
                    putIfNewer(uuid, decode(state.get("cosmetic").getAsString(),
                            state.get("equipped").getAsBoolean(), state.get("updatedAt").getAsLong()));
                }
                requested.stream().filter(uuid -> !returned.contains(uuid)).forEach(remote::remove);
                lastQuery = System.currentTimeMillis();
            } catch (Throwable ignored) { }
            finally { queryInFlight.set(false); }
        });
    }

    private void queryGraffiti(String serverKey, String dimension) {
        pendingGraffitiQuery.set(new GraffitiQuery(serverKey, dimension));
        startGraffitiQueryDrain();
    }

    private void startGraffitiQueryDrain() {
        if (!graffitiQueryInFlight.compareAndSet(false, true)) return;
        io.execute(() -> {
            try {
                GraffitiQuery query;
                while ((query = pendingGraffitiQuery.getAndSet(null)) != null) {
                    try {
                        GraffitiQuery currentQuery = query;
                        JsonObject body = new JsonObject();
                        body.addProperty("serverKey", currentQuery.serverKey());
                        body.addProperty("dimension", currentQuery.dimension());
                        JsonArray graffiti = request("/api/graffiti/query", body).getAsJsonArray("graffiti");
                        // The server may retain 10,000 placements, but a
                        // client must not materialize all of them on the
                        // render thread when entering a world.
                        if (graffiti != null && graffiti.size() > 1_000) {
                            JsonArray limited = new JsonArray();
                            for (int i = 0; i < 1_000; i++) limited.add(graffiti.get(i));
                            graffiti = limited;
                        }
                        final JsonArray renderGraffiti = graffiti;
                        MinecraftClient client = MinecraftClient.getInstance();
                        if (client != null) client.execute(() -> GraffitiManager.replaceOnline(
                                currentQuery.serverKey(), currentQuery.dimension(), renderGraffiti));
                        lastGraffitiQuery = System.currentTimeMillis();
                    } catch (Throwable ignored) { }
                }
            } finally {
                graffitiQueryInFlight.set(false);
                // Close the tiny race where a new context was queued after the
                // drain observed null but before the in-flight flag was reset.
                if (pendingGraffitiQuery.get() != null) startGraffitiQueryDrain();
            }
        });
    }

    private void eventLoop() {
        long retry = 2_000L;
        while (!Thread.currentThread().isInterrupted()) {
            HttpURLConnection connection = null;
            long contextRevision = eventContextRevision.get();
            String subscribedServer = eventServerKey;
            String subscribedDimension = eventDimension;
            try {
                String path = "/api/events?clientId="
                        + URLEncoder.encode(clientId, StandardCharsets.UTF_8);
                if (subscribedServer != null && subscribedDimension != null) {
                    path += "&graffitiServerKey="
                            + URLEncoder.encode(subscribedServer, StandardCharsets.UTF_8)
                            + "&graffitiDimension="
                            + URLEncoder.encode(subscribedDimension, StandardCharsets.UTF_8);
                }
                connection = open(path, "GET");
                activeEventConnection = connection;
                if (contextRevision != eventContextRevision.get()) {
                    connection.disconnect();
                    continue;
                }
                // The server writes a keepalive every 25s. Forty seconds leaves
                // room for jitter while detecting a half-dead socket much
                // sooner than the old 90-second timeout.
                connection.setReadTimeout(EVENT_READ_TIMEOUT_MS);
                if (connection.getResponseCode() != 200) throw new IOException("HTTP " + connection.getResponseCode());
                retry = 2_000L;
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                    String event = null, data = null, line;
                    while ((line = reader.readLine()) != null) {
                        if (line.startsWith("event:")) event = line.substring(6).trim();
                        else if (line.startsWith("data:")) data = line.substring(5).trim();
                        else if (line.isEmpty()) {
                            if ("pulse_cosmetic".equals(event) && data != null) {
                                JsonObject payload = JsonParser.parseString(data).getAsJsonObject();
                                noteRevision(payload, false);
                                acceptEvent(payload);
                            }
                            else if ("pulse_graffiti".equals(event) && data != null) {
                                JsonObject payload = JsonParser.parseString(data).getAsJsonObject();
                                noteRevision(payload, true);
                                acceptGraffitiEvent(payload);
                            }
                            else if ("hello".equals(event)) {
                                forceRefresh = true;
                                lastGraffitiQuery = 0L;
                            }
                            else if ("ping".equals(event) && data != null) {
                                acceptCheckpoint(JsonParser.parseString(data).getAsJsonObject());
                            }
                            event = null; data = null;
                        }
                    }
                }
            } catch (Throwable ignored) {
                if (contextRevision == eventContextRevision.get()) {
                    try { Thread.sleep(retry + ThreadLocalRandom.current().nextLong(500L)); }
                    catch (InterruptedException stop) { Thread.currentThread().interrupt(); break; }
                    retry = Math.min(60_000L, retry * 2L);
                } else {
                    retry = 2_000L;
                }
            } finally {
                if (activeEventConnection == connection) activeEventConnection = null;
                if (connection != null) connection.disconnect();
            }
        }
    }

    private void updateEventContext(String serverKey, String dimension) {
        if (Objects.equals(eventServerKey, serverKey) && Objects.equals(eventDimension, dimension)) return;
        eventServerKey = serverKey;
        eventDimension = dimension;
        eventContextRevision.incrementAndGet();
        HttpURLConnection connection = activeEventConnection;
        if (connection != null) {
            // HttpURLConnection.disconnect() may block on Windows until the
            // SSE reader/socket wakes up. Never do that on Minecraft's thread.
            activeEventConnection = null;
            connectionCloser.execute(() -> {
                try { connection.disconnect(); } catch (Throwable ignored) { }
            });
        }
    }

    private void acceptEvent(JsonObject state) {
        try {
            UUID uuid = UUID.fromString(state.get("playerUuid").getAsString());
            RemoteSelection decoded = decode(state.get("cosmetic").getAsString(),
                    state.get("equipped").getAsBoolean(), state.get("updatedAt").getAsLong());
            MinecraftClient client = MinecraftClient.getInstance();
            if (client != null) client.execute(() -> putIfNewer(uuid, decoded));
        } catch (Throwable ignored) { }
    }

    private void acceptGraffitiEvent(JsonObject event) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return;
        client.execute(() -> {
            String eventContext = event.get("serverKey").getAsString() + '|'
                    + event.get("dimension").getAsString();
            // Use the context for which the initial snapshot was requested.
            // Re-reading the connection address while a proxy/LAN connection
            // is settling can transiently produce another address and used to
            // discard an otherwise valid push event forever.
            if (Objects.equals(graffitiContext, eventContext)) {
                GraffitiManager.acceptOnlineEvent(event);
                if (graffitiQueryInFlight.get()) {
                    queryGraffiti(event.get("serverKey").getAsString(),
                            event.get("dimension").getAsString());
                }
            }
        });
    }

    private void noteRevision(JsonObject event, boolean graffiti) {
        if (!event.has("revision")) return;
        long revision = event.get("revision").getAsLong();
        if (graffiti) lastGraffitiRevision = Math.max(lastGraffitiRevision, revision);
        else lastCosmeticRevision = Math.max(lastCosmeticRevision, revision);
    }

    private void acceptCheckpoint(JsonObject payload) {
        try {
            JsonObject revisions = payload.getAsJsonObject("pulseRevisions");
            if (revisions == null) return;
            long cosmetic = revisions.get("cosmetic").getAsLong();
            long graffiti = revisions.get("graffiti").getAsLong();
            if (cosmetic > lastCosmeticRevision) {
                lastCosmeticRevision = cosmetic;
                forceRefresh = true;
            }
            // A world-filtered stream intentionally does not receive events
            // from other servers, while the legacy checkpoint is global.
            // Reconnect/hello already snapshots this subscribed world.
            if (eventServerKey == null && graffiti > lastGraffitiRevision) {
                lastGraffitiRevision = graffiti;
                lastGraffitiQuery = 0L;
            }
        } catch (Throwable ignored) { }
    }

    private JsonObject request(String path, JsonObject body) throws Exception {
        HttpURLConnection connection = open(path, "POST");
        connection.setDoOutput(true);
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream out = connection.getOutputStream()) { out.write(payload); }
        int status = connection.getResponseCode();
        if (status < 200 || status >= 300) throw new IOException("HTTP " + status);
        if (status == 204 || connection.getContentLengthLong() == 0L) {
            connection.disconnect();
            return new JsonObject();
        }
        try (Reader reader = new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8)) {
            JsonElement json = JsonParser.parseReader(reader);
            return json.isJsonObject() ? json.getAsJsonObject() : new JsonObject();
        } finally { connection.disconnect(); }
    }

    private HttpURLConnection open(String path, String method) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) URI.create(apiBase + path).toURL().openConnection();
        connection.setRequestMethod(method);
        connection.setConnectTimeout(10_000);
        connection.setReadTimeout(15_000);
        connection.setRequestProperty("Accept", "application/json, text/event-stream");
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("User-Agent", "Mozilla/5.0 PulseCosmetics/1.0");
        return connection;
    }

    private List<UUID> loadedPlayerUuids(MinecraftClient client) {
        List<UUID> result = new ArrayList<>();
        for (AbstractClientPlayerEntity player : client.world.getPlayers()) {
            if (player == client.player) continue;
            result.add(player.getUuid());
            if (result.size() >= MAX_QUERY_PLAYERS) break;
        }
        result.sort(Comparator.comparing(UUID::toString));
        return result;
    }

    private void putIfNewer(UUID uuid, RemoteSelection next) {
        if (localUuid != null && localUuid.equals(uuid)) return;
        remote.compute(uuid, (key, old) -> old == null || next.updatedAt >= old.updatedAt ? next : old);
    }

    private static RemoteSelection decode(String encoded, boolean equipped, long updatedAt) {
        String[] parts = encoded == null ? new String[0] : encoded.split("\\|", -1);
        int[] ids = {-1, -1, -1, -1, -1};
        for (int i = 0; i < Math.min(ids.length, parts.length); i++) {
            try { ids[i] = Integer.parseInt(parts[i]); } catch (NumberFormatException ignored) { }
        }
        return new RemoteSelection(ids, equipped, updatedAt);
    }

    private static String loadClientId() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("pulse_cosmetics_online.json");
        try {
            if (Files.isRegularFile(file)) {
                JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                return UUID.fromString(root.get("clientId").getAsString()).toString();
            }
        } catch (Throwable ignored) { }
        String id = UUID.randomUUID().toString();
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject(); root.addProperty("clientId", id);
            Files.writeString(file, new GsonBuilder().setPrettyPrinting().create().toJson(root),
                    StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        } catch (Throwable ignored) { }
        return id;
    }

    private record RemoteSelection(int[] ids, boolean equipped, long updatedAt) {
        int id(CosmeticCategory category) {
            int index = switch (category) {
                case WINGS -> 0; case CAPE -> 1; case HAT -> 2; case BODYWEAR -> 3; case PET -> 4;
                default -> -1;
            };
            return index < 0 ? -1 : ids[index];
        }
    }

    private record GraffitiQuery(String serverKey, String dimension) { }

    private PulseOnlineCosmetics() { }
}
