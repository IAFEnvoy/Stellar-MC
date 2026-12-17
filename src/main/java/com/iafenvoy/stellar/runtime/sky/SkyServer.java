package com.iafenvoy.stellar.runtime.sky;

import com.iafenvoy.stellar.Stellar;
import com.iafenvoy.stellar.api.SkySnapshot;
import com.iafenvoy.stellar.data.Background;
import com.iafenvoy.stellar.network.payload.AtlasS2CPayload;
import com.iafenvoy.stellar.network.payload.BackgroundS2CPayload;
import com.iafenvoy.stellar.network.payload.SkyS2CPayload;
import com.iafenvoy.stellar.runtime.universe.*;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.BufferedReader;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static com.iafenvoy.stellar.runtime.universe.Universe.lightingTime;
import static com.iafenvoy.stellar.runtime.universe.Universe.require;

@EventBusSubscriber
public final class SkyServer {
    private static final Codec<String> STARTUP = Codec.STRING.fieldOf("defaultProfile").codec();

    private static SkyServer current;

    private final MinecraftServer owner;
    private final SkySavedData savedData;
    // The newest datapack catalog is separate from the immutable catalog used by
    // the currently running universe. Reloading resources must not activate it.
    private Map<String, SkyProfile> availableProfiles = Map.of();
    private Map<String, Definition> availableSystems = Map.of();
    private Map<String, SkyProfile> profiles = Map.of();
    private String defaultId, active;
    private long generation, clockTicks;
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().daemon().name("Stellar simulation").factory());
    private CompletableFuture<SkyFrame> pending;
    private volatile SkyFrame frame;
    private final Map<String, Double> brightness = new HashMap<>();
    private final TelescopeObservation telescope = new TelescopeObservation();
    private volatile Map<String, SkyS2CPayload> litSkies = Map.of();

    private final Map<String, SkySnapshot> snapshots = new HashMap<>();

    public static SkySnapshot snapshot(ServerLevel level) {
        SkyServer server = current;
        if (server == null || server.owner != level.getServer()) return null;
        String dim = level.dimension().identifier().toString();
        SkyS2CPayload sky = server.litSkies.get(dim);
        if (sky == null) return null;
        return server.snapshots.computeIfAbsent(dim, key -> {
            DimensionBinding binding = server.profiles.get(server.active).dimensions().get(key);
            Universe system = server.running.get(binding.system());
            SkyFrame frame = server.frame;
            return new SkySnapshot(server.active, key, binding.system(),
                    system.observer(binding.body(), frame.phases().get(key)),
                    frame.states().get(server.keys.get(binding.system())).time(), server.brightness.get(key),
                    system.observedBodies(sky.points()));
        });
    }

    private void updateLighting() {
        this.snapshots.clear();
        HashMap<String, SkyS2CPayload> result = new HashMap<>();
        this.frame.skies().forEach((dim, sky) -> {
            double level = this.brightness.merge(dim, this.frame.targets().get(dim), Universe::approachLight);
            int ticks = lightingTime(level);
            result.put(dim, (float) level == sky.daylight() ? sky : new SkyS2CPayload(dim, sky.epoch(), true, ticks, (float) level, sky.observerPhase(), sky.points()));
        });
        this.litSkies = result;
    }

    public static int lightTicks(String dimension) {
        SkyServer server = current;
        Map<String, SkyS2CPayload> snapshot = server == null ? null : server.litSkies;
        SkyS2CPayload sky = snapshot == null ? null : snapshot.get(dimension);
        return sky == null ? -1 : sky.lightTicks();
    }

    private final Map<ServerGamePacketListenerImpl, BackgroundS2CPayload> sentBackgrounds = new WeakHashMap<>();
    private Map<String, Universe> running = Map.of();
    private Map<String, String> keys = Map.of();

    private SkyServer(MinecraftServer server) {
        this.owner = server;
        this.savedData = server.overworld().getDataStorage().computeIfAbsent(SkySavedData.TYPE);
        this.clockTicks = server.overworld().getOverworldClockTime();
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        current = new SkyServer(server);
        current.reload(server);
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        SkyServer sky = current;
        if (sky == null || sky.owner != event.getServer()) return;
        sky.worker.shutdownNow();
        current = null;
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        SkyServer sky = current;
        MinecraftServer server = event.getServer();
        if (sky != null && sky.owner == server) sky.tick(server);
    }

    @SubscribeEvent
    public static void onDatapackSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() != null) return;
        SkyServer sky = current;
        MinecraftServer server = event.getPlayerList().getServer();
        if (sky != null && sky.owner == server) sky.reload(server);
    }

    static <T> Map<String, T> files(ResourceManager rm, String folder, Codec<T> codec) {
        FileToIdConverter files = FileToIdConverter.json(folder);
        Map<Identifier, T> decoded = new HashMap<>();
        SimpleJsonResourceReloadListener.scanDirectory(rm, files, JsonOps.INSTANCE, codec, decoded);
        // Vanilla skips invalid files. Reject partial catalogs to keep the previous selection intact.
        for (Identifier file : files.listMatchingResources(rm).keySet())
            require(decoded.containsKey(files.fileToId(file)), "Invalid resource " + file);
        Map<String, T> values = new TreeMap<>();
        decoded.forEach((id, value) -> values.put(id.toString(), value));
        return values;
    }

    void reload(MinecraftServer server) {
        ResourceManager rm = server.getResourceManager();
        try (BufferedReader reader = rm.getResourceOrThrow(Identifier.fromNamespaceAndPath(Stellar.MOD_ID, "stellar/startup.json")).openAsReader()) {
            String fallback = STARTUP.parse(JsonOps.INSTANCE, GsonHelper.parse(reader)).getOrThrow();
            Map<String, Definition> defs = files(rm, "stellar/systems", Definition.CODEC);
            Map<String, Universe> validated = new HashMap<>();
            defs.forEach((id, def) -> {
                try {
                    def.background().prepare();
                    Universe universe = new Universe(def, null);
                    validated.put(id, universe);
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("Invalid system " + id + ": " + e.getMessage(), e);
                }
            });
            Map<String, SkyProfile> options = files(rm, "stellar/profiles", SkyProfile.CODEC);
            require(options.containsKey(fallback), "Unknown default profile " + fallback);
            Set<String> dims = new HashSet<>();
            server.levelKeys().forEach(k -> dims.add(k.identifier().toString()));
            for (Map.Entry<String, SkyProfile> e : options.entrySet()) {
                try {
                    require(e.getValue().schema() == 1, "Profile schema");
                    for (Map.Entry<String, DimensionBinding> item : e.getValue().dimensions().entrySet()) {
                        DimensionBinding b = item.getValue();
                        Universe u = Objects.requireNonNull(validated.get(b.system()), "Unknown system " + b.system());
                        require(dims.contains(item.getKey()) && u.hasObserver(b.body()), "Unknown dimension/site: " + item);
                    }
                } catch (Exception bad) {
                    throw new IllegalArgumentException(e.getKey(), bad);
                }
            }
            this.defaultId = fallback;
            this.availableProfiles = Map.copyOf(options);
            this.availableSystems = Map.copyOf(defs);

            // Startup applies the saved selection once. Later datapack reloads
            // only refresh the catalog; an operator command applies new data.
            if (this.active == null) {
                String override = this.savedData.profileOverride();
                boolean hasOverride = options.containsKey(override);
                this.activate(hasOverride ? override : fallback, hasOverride ? override : "", options, defs);
            }
        } catch (Exception e) {
            Stellar.LOGGER.error("Cannot reload Stellar; keeping previous sky", e);
        }
    }

    private void activate(String id, String override, Map<String, SkyProfile> options, Map<String, Definition> defs) {
        SkyProfile profile = options.get(id);
        require(profile != null, "Unknown profile: " + id);
        Map<String, Universe> next = new LinkedHashMap<>();
        Map<String, String> hashes = new HashMap<>();
        for (DimensionBinding binding : profile.dimensions().values())
            next.computeIfAbsent(binding.system(), key -> {
                Definition def = defs.get(key);
                String hash = SimulationKey.of(key, def);
                hashes.put(key, hash);
                return new Universe(def, this.savedData.state(hash));
            });
        require(next.size() <= 4, "Too many active systems");
        this.profiles = options;
        this.active = id;
        this.generation++;
        this.running = next;
        this.keys = hashes;
        this.savedData.setProfileOverride(override);
        this.frame = build(next, profile, hashes, this.generation, false, this.clockTicks);
        this.brightness.clear();
        this.updateLighting();
    }

    static SkyFrame build(Map<String, Universe> sims, SkyProfile profile, Map<String, String> keys, long epoch, boolean advance, long ticks) {
        HashMap<String, State> states = new HashMap<>();
        HashMap<String, SkyS2CPayload> packets = new HashMap<>();
        StringBuilder faults = new StringBuilder();
        long deadline = System.nanoTime() + 2_000_000;
        sims.forEach((id, u) -> {
            if (!u.usesGravity()) u.syncClock(ticks);
            else if (advance) u.tick(deadline);
            states.put(keys.get(id), u.snapshot());
            if (u.fault() != null) faults.append(id).append(": ").append(u.fault());
        });
        Map<String, Double> targets = new HashMap<>();
        Map<String, Double> phases = new HashMap<>();
        profile.dimensions().forEach((dim, b) -> {
            Universe system = sims.get(b.system());
            double phase = system.observerPhase(b.body(), b.phaseOffsetDeg());
            phases.put(dim, phase);
            List<Point> points = system.sky(b.body(), phase);
            double target = system.daylight(points);
            targets.put(dim, target);
            packets.put(dim, new SkyS2CPayload(dim, epoch, true, lightingTime(target), (float) target, phase, points));
        });
        Map<String, List<Vec3>> coordinates = new HashMap<>();
        sims.forEach((id, u) -> coordinates.put(id, !u.usesGravity()
                ? u.positions() : states.get(keys.get(id)).positions()));
        return new SkyFrame(states, packets, faults.toString(), coordinates, phases, targets);
    }

    private long taskEpoch;

    void tick(MinecraftServer server) {
        if (this.active == null || server.isPaused()) return;
        long ticks = this.clockTicks = server.overworld().getOverworldClockTime();
        if (this.pending != null && this.pending.isDone()) {
            try {
                if (this.taskEpoch == this.generation) {
                    this.frame = this.pending.join();
                    this.savedData.updateStates(this.frame.states());
                }
            } catch (CompletionException e) {
                Stellar.LOGGER.error("Stellar worker failed", e);
            }
            this.pending = null;
        }
        if (this.pending == null && this.running.values().stream().anyMatch(Universe::hasMovingBodies)) {
            Map<String, Universe> sims = this.running;
            SkyProfile profile = this.profiles.get(this.active);
            Map<String, String> hashes = this.keys;
            long epoch = this.generation;
            this.taskEpoch = epoch;
            this.pending = CompletableFuture.supplyAsync(() -> build(sims, profile, hashes, epoch, true, ticks), this.worker);
        }
        this.updateLighting();
        if (!this.viewers.isEmpty() && server.getTickCount() % 10 == 0) {
            this.viewers.entrySet().removeIf(entry -> {
                ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
                if (player == null) return true;
                boolean allowed = isOperator(player) && !this.profiles.get(this.active).dimensions().isEmpty();
                PacketDistributor.sendToPlayer(player, allowed ? this.atlas(entry.getValue(), false) : new AtlasS2CPayload(entry.getValue(), this.generation, false, "", List.of()));
                return !allowed;
            });
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            String dim = player.level().dimension().identifier().toString();
            SkyS2CPayload sky = this.litSkies.get(dim);
            DimensionBinding binding = this.profiles.get(this.active).dimensions().get(dim);
            this.telescope.tick(server, player, sky, binding, binding == null ? null : this.running.get(binding.system()));
            BackgroundS2CPayload previous = this.sentBackgrounds.get(player.connection);
            if (previous == null || previous.epoch() != this.generation || !previous.dimension().equals(dim)) {
                Background background = binding == null ? Background.EMPTY : this.running.get(binding.system()).definition().background();
                BackgroundS2CPayload update = new BackgroundS2CPayload(dim, this.generation, binding == null ? "" : binding.system(), background, binding == null ? Map.of() : this.running.get(binding.system()).renderers());
                PacketDistributor.sendToPlayer(player, update);
                this.sentBackgrounds.put(player.connection, update);
            }
            PacketDistributor.sendToPlayer(player, sky != null ? sky : new SkyS2CPayload(dim, this.generation, false, -1, 0, 0, List.of()));
        }
    }

    public static SkyServer current() {
        return current;
    }

    public String activeProfile() {
        return this.active;
    }

    public Set<String> availableProfileIds() {
        return Collections.unmodifiableSet(this.availableProfiles.keySet());
    }

    public Map<String, DimensionBinding> dimensionBindings() {
        return Collections.unmodifiableMap(this.profiles.get(this.active).dimensions());
    }

    public String simulationFaults() {
        return this.frame.faults();
    }

    public void selectProfile(String override) {
        this.activate(override.isEmpty() ? this.defaultId : override, override, this.availableProfiles, this.availableSystems);
    }

    private long serial;
    private final Map<UUID, Long> viewers = new HashMap<>();

    public static boolean isOperator(ServerPlayer player) {
        if (player == null) return false;
        MinecraftServer server = player.level().getServer();
        return server.getPlayerList().getOps().get(player.nameAndId()) != null || (server.isSingleplayerOwner(player.nameAndId()) && server.getWorldData().isAllowCommands());
    }

    private AtlasS2CPayload atlas(long session, boolean open) {
        ArrayList<AtlasS2CPayload.Chart> charts = new ArrayList<>();
        this.profiles.get(this.active).dimensions().forEach((dim, b) -> {
            Universe u = this.running.get(b.system());
            List<Vec3> coordinates = this.frame.coordinates().get(b.system());
            List<AtlasS2CPayload.Dot> dots = new ArrayList<>();
            for (Body body : u.definition().bodies()) {
                Vec3 position = body.locked() ? Vec3.ZERO : coordinates.get(u.bodyIndex(body.id()));
                dots.add(new AtlasS2CPayload.Dot(body.id(), u.bodyColor(body.id()),
                        body.locked() ? body.azDeg() : position.x, body.locked() ? body.altDeg() : position.y,
                        body.locked() ? 0 : position.z, body.locked() ? body.widthDeg() : body.radius(), body.locked(), Optional.ofNullable(body.orbit())));
            }
            charts.add(new AtlasS2CPayload.Chart(dim, b.system(), Objects.toString(b.body(), "-"), u.definition().mode(),
                    this.frame.states().get(this.keys.get(b.system())).time(), this.frame.phases().get(dim), dots));
        });
        return new AtlasS2CPayload(session, this.generation, open, this.active, charts);
    }

    public static void unsubscribe(UUID player, long session) {
        if (current != null) current.viewers.remove(player, session);
    }

    public boolean openAtlas(ServerPlayer player) {
        if (!isOperator(player) || this.active == null || this.dimensionBindings().isEmpty()) return false;
        long session = ++this.serial;
        this.viewers.put(player.getUUID(), session);
        PacketDistributor.sendToPlayer(player, this.atlas(session, true));
        return true;
    }
}
