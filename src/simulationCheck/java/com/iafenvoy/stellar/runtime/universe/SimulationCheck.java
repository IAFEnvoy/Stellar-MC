package com.iafenvoy.stellar.runtime.universe;

import com.iafenvoy.stellar.api.BackgroundProcessor;
import com.iafenvoy.stellar.api.BodyRendererType;
import com.iafenvoy.stellar.api.SkyBody;
import com.iafenvoy.stellar.api.SkySnapshot;
import com.iafenvoy.stellar.data.Background;
import com.iafenvoy.stellar.data.MoonPhase;
import com.iafenvoy.stellar.data.background.MilkyWayBackground;
import com.iafenvoy.stellar.data.background.RandomStarsBackground;
import com.iafenvoy.stellar.data.background.StarCatalogBackground;
import com.iafenvoy.stellar.data.body.*;
import com.iafenvoy.stellar.data.stars.StarCatalog;
import com.iafenvoy.stellar.data.stars.StarCatalogFiles;
import com.iafenvoy.stellar.registry.StellarRegistries;
import com.iafenvoy.stellar.screen.AtlasView;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.Registry;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.iafenvoy.stellar.runtime.universe.Universe.*;

public final class SimulationCheck {
    private static final Map<String, MapCodec<? extends BackgroundProcessor>> LAYERS = Map.of(
            "stellar:random_stars", RandomStarsBackground.CODEC, "stellar:milky_way", MilkyWayBackground.CODEC,
            "stellar:star_catalog", StarCatalogBackground.CODEC, "example:beacon", Beacon.CODEC);
    private static final Map<String, MapCodec<? extends BodyRendererType>> RENDERERS = Map.of(
            "stellar:planet", PlanetBodyRenderer.CODEC, "stellar:moon", MoonBodyRenderer.CODEC,
            "stellar:satellite", SatelliteBodyRenderer.CODEC, "stellar:corona", CoronaBodyRenderer.CODEC,
            "stellar:black_hole", BlackHoleBodyRenderer.CODEC);

    private static <T> T parse(Codec<T> codec, String text) {
        return codec.parse(JsonOps.INSTANCE, GsonHelper.parse(text)).getOrThrow(IllegalArgumentException::new);
    }

    private static <T> T roundTrip(Codec<T> codec, T value) {
        return codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow()).getOrThrow();
    }

    private static Universe universe(Definition definition, State state) {
        return new Universe(definition, state);
    }

    private static PlanetBodyRenderer renderer(String texture) {
        return new PlanetBodyRenderer(0xddeaff, .8f, Identifier.parse(texture), Optional.empty(), Optional.empty());
    }

    private static Identifier texture(BodyRendererType renderer) {
        return switch (renderer) {
            case PlanetBodyRenderer p -> p.texture();
            case MoonBodyRenderer m -> m.texture();
            case SatelliteBodyRenderer s -> s.texture();
            case CoronaBodyRenderer c -> c.texture();
            default -> throw new AssertionError(renderer);
        };
    }

    private static String source(String name) throws Exception {
        return Files.readString(Path.of("src/main/resources/data/stellar/stellar/systems/" + name + ".json"));
    }

    static Definition load(String name) throws Exception {
        return parse(Definition.CODEC, source(name));
    }

    private static void starCatalog() throws Exception {
        Path directory = Files.createTempDirectory("stellar-stars-");
        Path bundled = directory.resolve("stars_0_0v0_21.cat");
        Path added = directory.resolve("extra.CAT");
        Path readme = directory.resolve("README.md");
        try {
            StarCatalogFiles.installDefaults(directory);
            require(Files.isRegularFile(readme), "catalog README installed");
            List<StarCatalog.Star> stars = StarCatalog.load(directory);
            require(stars.size() == 5046, "bundled catalog record count");
            StarCatalog.Star sirius = stars.getFirst();
            require(sirius.hip() == 32349 && sirius.magnitudeMillis() == -1460, "Sirius identifier and magnitude");
            require(Math.abs(Math.toDegrees(Math.atan2(sirius.x(), sirius.y())) - 101.2846) < .001
                            && Math.abs(Math.toDegrees(Math.asin(-sirius.z())) + 16.7216) < .001,
                    "catalog direction in observer coordinates at phase zero");
            Files.move(bundled, added);
            Files.writeString(bundled, "Invalid catalog supplied by user");
            StarCatalogFiles.installDefaults(directory);
            require(Files.readString(bundled).equals("Invalid catalog supplied by user"), "preserve user catalog");
            require(stars.equals(StarCatalog.load(directory)), "skip invalid files and load added catalogs");
            Files.delete(bundled);
            StarCatalogFiles.installDefaults(directory);
            require(!Files.exists(bundled), "remember removed defaults");
        } finally {
            Files.deleteIfExists(bundled);
            Files.deleteIfExists(added);
            Files.deleteIfExists(readme);
            Files.deleteIfExists(directory.resolve(".defaults-installed"));
            Files.deleteIfExists(directory);
        }
    }

    static Point sun(List<Point> sky) {
        return sky.stream().filter(p -> p.bodyId().equals("sun")).findFirst().orElseThrow();
    }

    record Sample(float x, float y, float z, float size, int color, boolean cloud) {
    }

    static List<Sample> samples(Background bg) {
        ArrayList<Sample> out = new ArrayList<>();
        bg.prepare().generate((x, y, z, size, color, cloud) -> out.add(new Sample(x, y, z, size, color, cloud)));
        return out;
    }

    private static void rejectInvalid(Runnable task) {
        try {
            task.run();
        } catch (IllegalArgumentException expected) {
            return;
        }
        throw new AssertionError("Expected invalid configuration to be rejected");
    }

    private static void rendererChecks() throws Exception {
        for (String name : List.of("sol", "three", "fixed", "ring", "black_hole")) {
            Definition system = load(name);
            require(universe(system, null).renderers.size() == system.bodies().size(), "Missing renderer in " + name);
        }
        String solar = source("sol");
        for (String invalid : List.of(solar.replace("stellar:moon", "example:missing"),
                solar.replace("\"phaseLight\": \"sun\"", "\"phaseLight\": \"moon\""),
                solar.replace("phaseLight", "other"), solar.replace("renderer", "other"), solar.replace("texture", "other")))
            rejectInvalid(() -> universe(parse(Definition.CODEC, invalid), null));
        rejectInvalid(() -> parse(BodyRendererType.CODEC, "{\"type\":\"stellar:black_hole\",\"intensity\":5}"));
        for (String name : List.of("sol", "three", "fixed", "ring", "black_hole")) {
            Definition system = load(name);
            String key = SimulationKey.of(name, system);
            require(key.equals(SimulationKey.of(name, roundTrip(Definition.CODEC, system))), "state key round trip");
            System.out.println(key);
        }
    }

    private static void extensions() {
        Background bg = parse(Background.CODEC, """
                {"seed":27,"processors":[{"type":"example:beacon","color":42},
                  {"type":"stellar:random_stars","count":1},{"type":"example:beacon","color":43}]}
                """);
        Background.Plan plan = roundTrip(Background.CODEC, bg).prepare();
        ArrayList<Integer> colors = new ArrayList<>();
        plan.generate((x, y, z, size, color, cloud) -> colors.add(color));
        require(colors.size() == 3 && colors.getFirst() == 42 && colors.getLast() == 43, "extension parameters");
        require(plan.layers().get(1).seed() == 27 && plan.layers().getFirst().seed() != plan.layers().getLast().seed(), "layer streams");
        rejectInvalid(() -> bg.prepare(id -> null));
        rejectInvalid(() -> new Background(1, Collections.nCopies(3, new RandomStarsBackground(12000, 1)))
                .prepare());
        for (int count : new int[]{0, 2}) {
            BackgroundProcessor.Layer broken = new BackgroundProcessor.Layer(count, sink -> sink.add(0, 1, 0, .01f, 42, false));
            Background.Entry entry = new Background.Entry(Identifier.parse("example:beacon"), 0, new Beacon(42), broken);
            rejectInvalid(() -> new Background.Plan(count, List.of(entry)).generate((x, y, z, size, color, cloud) -> {
            }));
        }
    }

    private static void checkEclipses(Universe sol) throws Exception {
        Light light = new Light(0xffffff, 1, false);
        Point a = new Point("a", 0, 0, 1, 0, .02, 100, light, true, null);
        Point b = new Point("b", 0, .6, .8, 0, .02, 80, light, true, null);
        Point first = new Point("one", 0, 0, 1, 0, .01, 10, light);
        Point second = new Point("two", 0, 0, 1, 0, .01, 5, light);
        List<Point> transit = Eclipses.apply(new ArrayList<>(List.of(a, b, first, second)));
        require(Math.abs(transit.getFirst().coverage() - .25) < 1e-9, "overlapping moons counted once");
        require(transit.get(1).coverage() == 0, "second star unblocked");
        Universe triple = universe(load("three"), null);
        require(triple.daylight(transit) == 1, "second star keeps daylight");
        for (int tick : new int[]{13112500, 13113000, 13113361, 13113700, 13114500, 368186600}) {
            sol.syncClock(tick);
            List<Point> sky = sol.sky("earth");
            Point sun = sun(sky);
            double day = sol.daylight(sky);
            System.out.println("Eclipse " + tick + " coverage=" + sun.coverage() + " daylight=" + day);
            require(Math.abs(day + sun.coverage() - 1) < 1e-9, "eclipse lighting");
            if (tick == 13113361) {
                require(day == 0 && lightingTime(day) == 18000, "total eclipse night lighting");
                require(sky.getLast().silhouette() && sky.getLast().skyVisibility(1) == 1, "opaque new moon");
                require(sol.blindnessTicks(sun) == 0, "totality exposure");
                SkySnapshot snapshot = new SkySnapshot("stellar:solar", "minecraft:overworld", "stellar:sol",
                        sol.observer("earth", sol.observerPhase("earth")), sol.time, day, sol.observedBodies(sky));
                require(snapshot.isEclipsed() && snapshot.directHeat() == 0, "totality API");
            }
        }
        sol.syncClock(0);
    }

    private static void checkPlanets(Universe sol) {
        for (String site : new String[]{"earth", "mars"}) {
            for (double phase : new double[]{0, .6, 1.7, 3.4, 5.1}) {
                for (Point p : sol.sky(site, phase)) {
                    if (p.star() || p.bodyId().equals("moon")) continue;
                    if (site.equals("earth")) require(p.skyVisibility(1) == 0, "daytime contrast: " + p.bodyId());
                    if (p.light().satellite()) continue;
                    Orientation axis = p.orientation().orElse(null);
                    require(axis != null && axis.rings() == p.bodyId().equals("saturn"), "planet orientation: " + p.bodyId());
                    Vector3d ray = new Vector3d(p.x(), p.y(), p.z());
                    Vector3d pole = new Vector3d(0, 0, 1).rotateY(axis.rotation()).rotateX(Math.acos(p.y()))
                            .rotateY(Math.atan2(p.x(), p.z())).mul(Math.sqrt(Math.max(0, 1 - axis.opening() * axis.opening())))
                            .fma(axis.opening(), ray);
                    Vector3d world = new Vector3d(pole.y, pole.x, -pole.z).rotateZ(phase);
                    for (Body child : sol.moving) {
                        Orbit orbit = child.orbit();
                        if (orbit == null || !orbit.parent().equals(p.bodyId()) || child.id().equals("moon")) continue;
                        Vector3d normal = orbit.offset(0, new Vector3d()).cross(orbit.offset(Math.PI / 2, new Vector3d())).normalize();
                        double tilt = Math.toDegrees(world.angle(normal));
                        require(child.id().equals("triton") ? Math.abs(tilt - 156.8) < .01 : tilt < 8, "relative inclination: " + child.id());
                    }
                }
            }
        }
    }

    private static void checkSaturn(List<Point> sky) {
        Point saturn = sky.stream().filter(p -> p.bodyId().equals("saturn")).findFirst().orElseThrow();
        Point moon = sky.stream().filter(p -> p.bodyId().equals("enceladus")).findFirst().orElseThrow();
        require(saturn.skyVisibility(0) == 1 && saturn.skyVisibility(.3) > 0 && saturn.skyVisibility(.3) < 1
                && saturn.skyVisibility(1) == 0 && moon.skyVisibility(1) == 0, "planet and satellite daylight fade");
        require(sun(sky).skyVisibility(1) == 1, "daylight keeps the Sun");
        // Recover the shader plane in sky coordinates and test the actual satellite displacement.
        Orientation ring = saturn.orientation().orElse(null);
        require(ring.rings(), "Saturn retains rings");
        Vector3d line = new Vector3d(saturn.x(), saturn.y(), saturn.z());
        Vector3d pole = new Vector3d(0, 0, 1).rotateY(ring.rotation())
                .rotateX(Math.acos(saturn.y())).rotateY(Math.atan2(saturn.x(), saturn.z()))
                .mul(Math.sqrt(1 - ring.opening() * ring.opening())).fma(ring.opening(), line);
        Vector3d offset = new Vector3d(moon.x(), moon.y(), moon.z()).mul(moon.distance())
                .fma(-saturn.distance(), line).normalize();
        require(Math.abs(pole.dot(offset)) < 1e-6, "ring plane contains Enceladus");
    }

    private static Body moving(String id, double mass, double radius, double x, double y, double vy) {
        return new Body(id, renderer("stellar:red"), radius, mass, new Vec3(x, y, 0), new Vec3(0, vy, 0), false, null, null, false, 0, 0, 0, 1, null);
    }

    private static void encounters() {
        List<Body> old = List.of(moving("a", 1e24, 2e5, -1e7, 0, -1800), moving("b", 1e24, 2e5, 1e7, 0, 1400), moving("c", 5e23, 1.5e5, 0, 1.5e7, 800));
        Universe u = universe(new Definition(2, "gravity", 10, 1, 1000, old, null, Background.EMPTY, null, false), null);
        for (int i = 0; i < 1000 && u.fault == null; i++) u.tick(Long.MAX_VALUE);
        System.out.println("Old triple: " + u.time + " " + u.fault);
        require(u.time > 6511 && u.fault == null, "old triple stalled during surface crossing");
        for (String type : new String[]{"direct", "barnes_hut"}) {
            Solver solver = new Solver(type, Optional.empty(), Optional.of(1), Optional.empty(), Optional.empty());
            for (int offset : new int[]{-1, 0, 30}) {
                boolean collisions = offset >= 0;
                List<Body> pair = List.of(moving("a", 1, 10, 0, 0, 0), moving("b", 1, 10, Math.max(0, offset), -1000, 100));
                Universe fly = universe(new Definition(2, "gravity", 1, 1, 1, pair, solver, Background.EMPTY, null, collisions), null);
                fly.tick(0);
                require(fly.time == 0 && fly.pos[1].y == -1000 && fly.fault == null, "rejected trial must not commit");
                for (int i = 0; i < 200 && fly.fault == null; i++) fly.tick(Long.MAX_VALUE);
                if (offset == 0)
                    require(fly.fault != null && fly.fault.startsWith("Surface contact") && fly.pos[1].y <= -20, "collision guard");
                else
                    require(fly.fault == null && fly.time > 100 && Math.abs(fly.pos[1].y + 1000 - 100 * fly.time) < 1e-6, "flyby recovery");
            }
        }
    }

    static double apsis(double strength, boolean tree) {
        double mu = 9e21;
        Body star = new Body("primary", renderer("stellar:sun"), 1e6, mu / Gravity.G, Vec3.ZERO, Vec3.ZERO, false, null, null, false, 0, 0, 0, 1, null);
        Body probe = new Body("probe", renderer("stellar:red"), 1, 1e10, new Vec3(1e9, 0, 0), new Vec3(0, Math.sqrt(mu * 1.3 / 1e9), 0), false, null, null, false, 0, 0, 0, 1, null);
        Relativity config = new Relativity("schwarzschild_1pn", List.of("primary"), strength);
        Solver solver = tree ? new Solver("barnes_hut", Optional.empty(), Optional.of(1), Optional.empty(), Optional.empty()) : null;
        Definition def = new Definition(2, "gravity", 1, 1, 1, List.of(star, probe), solver, Background.EMPTY, config, false);
        Universe system = universe(def, null);
        double prev = 0;
        for (int i = 0; i < 5000; i++) {
            Vector3d p = system.pos[1];
            double x = p.x, y = p.y;
            system.gravity.step();
            double radial = p.dot(system.vel[1]);
            if (prev < 0 && radial >= 0) {
                double f = -prev / (radial - prev);
                return Math.atan2(y + f * (p.y - y), x + f * (p.x - x));
            }
            prev = radial;
        }
        throw new AssertionError("Missing periapsis");
    }

    static void main(String[] args) throws Exception {
        LAYERS.forEach((id, codec) -> Registry.register(StellarRegistries.BACKGROUND_PROCESSOR, Identifier.parse(id), codec));
        RENDERERS.forEach((id, codec) -> Registry.register(StellarRegistries.BODY_RENDERER, Identifier.parse(id), codec));
        starCatalog();
        Definition threeBody = load("three");
        State initialState = universe(threeBody, null).snapshot();
        State decoded = State.CODEC.parse(NbtOps.INSTANCE, State.CODEC.encodeStart(NbtOps.INSTANCE, initialState).getOrThrow()).getOrThrow();
        require(initialState.equals(universe(threeBody, decoded).snapshot()), "simulation state save and restore");
        Orbit angles = parse(Orbit.CODEC, """
                {"parent":"sun","a":1,"period":1,"longitudeOfAscendingNode":37,"argumentOfPeriapsis":81}
                """);
        require(angles.longitudeOfAscendingNode() == 37 && angles.argumentOfPeriapsis() == 81, "English orbit keys");
        require(angles.equals(roundTrip(Orbit.CODEC, angles)), "orbit round trip");
        double baseline = apsis(0, false), advance = apsis(1, false) - baseline;
        double expected = 6 * Math.PI * 9e21 / (1.3e9 * 299792458.0 * 299792458.0);
        System.out.println("1PN radians/orbit: " + advance + " expected " + expected);
        require(Math.abs(advance / expected - 1) < .005, "1PN periapsis advance");
        require(Math.abs(apsis(1, true) - baseline - advance) < 1e-9, "1PN tree parity");
        Universe field = universe(load("three"), null);
        Point hidden = new Point("a", 0, 0, -0.5, 0, 0.01, 1, null);
        Point visible = new Point("b", 0, 0, 0.7, 0, 0.01, 1, null);
        Point setting = new Point("c", 0, 0, -0.005, 0, 0.01, 1, null);
        require(lightingTime(field.daylight(List.of(hidden, visible))) == 730, "one remaining sun");
        require(lightingTime(field.daylight(List.of(hidden, setting))) > 22330, "visible upper limb");
        require(lightingTime(field.daylight(List.of(hidden))) == 18000, "last sun below horizon");
        Point distant = new Point("a", 0, 0, 1, 0, .01, 6.5e9, null);
        Point fading = new Point("b", 0, 0, 1, 0, .01, 5.5e9, null);
        require(field.daylight(List.of(distant)) == 0, "distant star at cutoff");
        require(field.daylight(List.of(distant, fading)) == .5, "distance fade midpoint");
        require(field.daylight(List.of(distant, visible)) == 1, "near star keeps daylight");
        Light glow = new Light(0xffffff, 1, false);
        Point star = new Point("a", 0, 0, 0, -1, .01, 1, glow);
        Point occluder = new Point("moon", 0, 0, 0, -1, .005, .5, glow);
        List<Point> eclipse = List.of(star, occluder);
        require(field.sightedBody(eclipse, 0, 0, -1) == occluder && field.blindnessTicks(occluder) == 0, "eclipsed star");
        require(field.sightedBody(eclipse, .009, .009, -1) == star, "square star corner");
        require(field.sightedBody(eclipse, .011, 0, -1) == null, "halo is safe");
        require(field.sightedBody(eclipse, 0, 0, 1) == null, "behind viewer");
        require(field.blindnessTicks(star) == 110, "normal exposure");
        require(field.blindnessTicks(new Point("a", 0, 0, 0, -1, .01, 6.2e9, glow)) == 0, "distance fade below threshold");
        require(field.blindnessTicks(new Point("a", 0, 0, 0, -1, .01, 1, new Light(0xffffff, .1f, false))) > 0, "exposure threshold");
        require(field.blindnessTicks(new Point("a", 0, 0, 0, -1, .01, 5.5e9, glow)) == 80, "fading exposure");
        require(field.blindnessTicks(new Point("a", 0, 0, 0, -1, .01, 6.5e9, glow)) == 0, "star beyond daylight cutoff");
        require(field.blindnessTicks(new Point("a", 0, 0, 0, -1, .01, 1, new Light(0xffffff, 4, false))) == 164, "bright exposure");
        double light = 0;
        for (int i = 1; i <= 40; i++) {
            light = approachLight(light, 1);
            require(Math.abs(light - i / 40.0) < 1e-12, "sudden brightening");
        }
        for (int i = 1; i <= 40; i++) {
            light = approachLight(light, 0);
            require(Math.abs(light - (40 - i) / 40.0) < 1e-12, "sudden dimming");
        }
        AtlasView camera = new AtlasView();
        camera.rotate(0, Math.PI / 2);
        require(camera.y(0, 0, 10) == 10 && camera.z(0, 1, 0) < 0, "edge-on altitude and depth");
        camera.rotate(1.1, .63);
        double sx = camera.x(3, 4), sy = camera.y(3, 4, 12), sz = camera.z(3, 4, 12);
        require(Math.abs(sx * sx + sy * sy + sz * sz - 169) < 1e-10, "3D camera preserves spatial distances");
        encounters();
        Universe holeSystem = universe(load("black_hole"), null);
        List<Point> holeSky = holeSystem.sky(null);
        Point hole = holeSky.getFirst();
        require(hole.star() && holeSystem.daylight(holeSky) == .08, "dim black hole daylight");
        require(holeSystem.blindnessTicks(hole) == 0, "dim black hole is safe to observe");
        SkyBody holeBody = holeSystem.observedBodies(holeSky).getFirst();
        require(holeBody.star().orElseThrow().distanceWeight() == 1 && Math.abs(holeBody.directHeat() - .04) < 1e-10,
                "black hole luminosity independent of distance weight");
        Universe fixed = universe(load("fixed"), null);
        Universe luminous = universe(parse(Definition.CODEC, source("fixed").replace("\"locked\":", "\"daylight\":{},\"locked\":")), null);
        SkyBody beacon = luminous.observedBodies(luminous.sky(null)).getFirst();
        require(fixed.observer(null, 0).isEmpty() && beacon.geometry().isEmpty(), "static geometry absent");
        require(Math.abs(beacon.directHeat() - .5) < 1e-12, "locked source");
        List<SkyBody> sources = field.observedBodies(List.of(visible, fading, hidden, distant));
        SkySnapshot tripleSky = new SkySnapshot("stellar:triple", "minecraft:overworld", "stellar:three",
                field.observer("planet", 0), 0, 1, sources);
        require(Math.abs(tripleSky.directHeat() - 1.2) < 1e-12, "sum of projected stellar heat");
        require(sources.getLast().star().isPresent() && sources.getLast().directHeat() == 0, "cold distant star");
        Universe tuned = universe(parse(Definition.CODEC, source("three").replace("\"daylight\": {", "\"daylight\": {\"heat\":2,")), null);
        require(tuned.observedBodies(List.of(fading)).getFirst().directHeat() == 1, "datapack heat");
        require(fixed.pos.length == 0 && Math.abs(fixed.sky(null).getFirst().y() - 0.5) < 1e-12, "locked altitude");
        Universe sol = universe(load("sol"), null);
        checkEclipses(sol);
        List<Point> solarSky = sol.sky("earth");
        Map<String, Float> distanceVisibility = new HashMap<>();
        solarSky.forEach(point -> distanceVisibility.put(point.bodyId(), point.distanceVisibility()));
        require(distanceVisibility.get("moon") == 1 && distanceVisibility.get("sun") == 1, "nearby Moon and Sun retain brightness");
        require(distanceVisibility.get("uranus") < .05 && distanceVisibility.get("neptune") < distanceVisibility.get("uranus"),
                "outer planets dim with distance");
        Body charon = sol.moving.get(sol.index.get("charon"));
        require(charon.orbit().parent().equals("pluto") && charon.renderer().satellite(), "Charon orbits Pluto as a satellite");
        double moonPeriod = sol.moving.get(sol.index.get("moon")).orbit().period();
        for (int sample = 0; sample < 24; sample++) {
            sol.time = sample * moonPeriod / 24;
            sol.orbit();
            double phase = sol.observerPhase("moon", 180);
            Point earthFromMoon = sol.sky("moon", phase).stream().filter(point -> point.bodyId().equals("earth")).findFirst().orElseThrow();
            require(earthFromMoon.y() > .98, "Earth stays above the lunar observer throughout its orbit");
        }
        sol.time = 0;
        sol.orbit();
        Vector3d earth = new Vector3d(sol.pos[1]);
        sol.time = 31557600;
        sol.orbit();
        require(sol.pos[1].distance(earth) < 0.01 && sol.sky("earth").size() == 31, "orbit closure");
        int moons = 0;
        for (Body body : sol.moving) {
            Orbit orbit = body.orbit();
            if (orbit == null || orbit.parent().equals("sun")) continue;
            int parent = sol.index.get(orbit.parent()), child = sol.index.get(body.id());
            sol.time = 0;
            sol.orbit();
            Vector3d start = new Vector3d(sol.pos[child]).sub(sol.pos[parent]);
            sol.time = orbit.period();
            sol.orbit();
            Vector3d finish = new Vector3d(sol.pos[child]).sub(sol.pos[parent]);
            require(start.distance(finish) < 0.01, "relative orbit closure: " + body.id());
            require(orbit.a() * (1 - orbit.e()) > sol.moving.get(parent).radius() + body.radius(), "intersecting orbit");
            moons++;
        }
        require(moons == 22, "satellite count");
        sol.syncClock(0);
        Point titan = sol.sky("earth").stream().filter(p -> p.bodyId().equals("titan")).findFirst().orElseThrow();
        Point saturn = sol.sky("earth").stream().filter(p -> p.bodyId().equals("saturn")).findFirst().orElseThrow();
        double separation = Math.hypot(Math.hypot(titan.x() - saturn.x(), titan.y() - saturn.y()), titan.z() - saturn.z());
        require(titan.light().satellite() && separation > saturn.size() * 2, "Titan visible outside Saturn at epoch");
        List<Point> pair = List.of(saturn, titan);
        require(sightedBody(pair, titan.x(), titan.y(), titan.z(), 0, 2 * separation) == saturn,
                "Unresolved moons should not steal the planet label");
        require(sightedBody(pair, titan.x(), titan.y(), titan.z(), 0, separation / 10) == titan,
                "Resolved moon can be selected at high magnification");
        require(sightedBody(pair, saturn.x(), saturn.y(), saturn.z(), 1, separation) == null,
                "No labels on invisible daytime planets");
        for (long day : new long[]{0, 180, 365}) {
            long noon = day * 24000 + 6000;
            sol.syncClock(noon);
            List<Point> midday = sol.sky("earth");
            checkPlanets(sol);
            checkSaturn(midday);
            checkSaturn(sol.sky("earth", 0.2));
            checkSaturn(sol.sky("earth", 2.4));
            SkySnapshot snapshot = new SkySnapshot("stellar:solar", "minecraft:overworld", "stellar:sol",
                    sol.observer("earth", sol.observerPhase("earth")), sol.time, 1, sol.observedBodies(midday));
            require(snapshot.observer().orElseThrow().radiusMeters() == 6371000, "observer radius");
            require(snapshot.body("sun").orElseThrow().geometry().orElseThrow().distanceMeters() == sun(midday).distance(), "physical distance");
            require(snapshot.body("moon").orElseThrow().star().isEmpty(), "moon excluded from heat");
            double normal = sol.observerPhase("earth");
            Vector3d towardSun = new Vector3d(sol.pos[sol.index.get("sun")]).sub(sol.pos[sol.index.get("earth")]).normalize();
            require(towardSun.dot(Math.cos(normal), Math.sin(normal), 0) > .99, "observer arrow faces noon sun");
            require(lightingTime(sol.daylight(midday)) == 730, "solar noon lighting");
            require(fixed.daylight(midday) == 0, "starless sky");
            require(sun(midday).y() > 0.999 && Math.abs(Math.toDegrees(2 * Math.atan(sun(midday).size())) - 1.599) < 0.04, "solar noon and size");
            require(Math.abs(Math.toDegrees(2 * Math.atan(midday.getLast().size())) - 1.61) < 0.16, "moon size");
            sol.syncClock(day * 24000 + 13000);
            require(Math.cos(sol.observerPhase("earth") - normal) < -.25, "observer arrow rotates at night");
            require(sun(sol.sky("earth")).y() < -0.25, "night jump");
            require(sol.observedBodies(sol.sky("earth")).stream().allMatch(body -> body.directHeat() == 0), "night heat");
            require(snapshot.directHeat() > .999, "retained noon snapshot");
            require(lightingTime(sol.daylight(sol.sky("earth"))) == 18000, "moon does not light day");
            if (day == 0) require(sol.sky("earth").getLast().y() > 0, "first night moonrise");
            sol.syncClock(noon);
            require(midday.equals(sol.sky("earth")), "clock rewind");
        }
        extensions();
        rendererChecks();
        Background catalog = sol.def.background();
        require(catalog.processors().equals(List.of(new StarCatalogBackground(1))) && samples(catalog).isEmpty(), "Solar System catalog background");
        require(catalog.equals(roundTrip(Background.CODEC, catalog)), "catalog background sync round trip");
        Background bg = holeSystem.def.background();
        List<Sample> stars = samples(bg);
        require(stars.size() == 14400 && samples(fixed.def.background()).isEmpty(), "background defaults");
        require(stars.equals(samples(roundTrip(Background.CODEC, bg))), "background sync round trip");
        require(!stars.equals(samples(new Background(bg.seed() + 1, bg.processors()))), "different seeds");
        require(stars.subList(0, 4800).equals(samples(new Background(bg.seed(), bg.processors().subList(0, 1)))), "galaxy must not change star field");
        HashSet<String> phases = new HashSet<>();
        for (int tick = 0; tick < 31 * 24000; tick += 3000) {
            sol.syncClock(tick);
            List<Point> points = sol.sky("earth");
            String moon = MoonPhase.texture(texture(sol.renderers.get("moon")), points.getLast().phase()).toString();
            if (tick == 0) require(moon.equals("stellar:moon"), "initial full moon");
            if (tick == 360000) require(moon.equals("stellar:moon_phase_8"), "new moon at half cycle");
            phases.add(moon);
            for (Point point : points) {
                Identifier texture = MoonPhase.texture(texture(sol.renderers.get(point.bodyId())), point.phase());
                require(Files.isRegularFile(Path.of("src/main/resources/assets/stellar/textures/sky/" + texture.getPath() + ".png")), texture.toString());
            }
        }
        require(phases.size() == 16, "missing moon phases");
        for (String name : new String[]{"three", "ring"}) {
            Definition d = load(name);
            Universe u = universe(d, null);
            for (int t = 0; t < 100; t++) u.tick(Long.MAX_VALUE);
            require(u.fault == null && u.time == 1000, "progress " + name);
            Universe restored = universe(d, roundTrip(State.CODEC, u.snapshot()));
            u.tick(Long.MAX_VALUE);
            restored.tick(Long.MAX_VALUE);
            require(Arrays.equals(u.pos, restored.pos), "restore " + name);
            if (u.gravity.tree) {
                Universe direct = universe(new Definition(2, "gravity", d.secondsPerTick(), d.step(), d.epsilon(), d.bodies(), null, Background.EMPTY, null, false), u.snapshot());
                double max = 0;
                for (int i = 1; i < u.pos.length; i++)
                    max = Math.max(max, u.gravity.accel[i].distance(direct.gravity.accel[i]) / direct.gravity.accel[i].length());
                require(max < 0.01, "tree accuracy");
                System.out.println("Ring satellite max relative force error: " + max);
            }
        }
        // The previous triple stalled after 6484 s. Exercise more than six outer orbits.
        Universe triple = universe(load("three"), null);
        int planet = triple.index.get("planet");
        require(triple.sky("planet").size() == 3, "three suns from planetary surface");
        double closest = Double.POSITIVE_INFINITY;
        for (int tick = 0; tick < 100000; tick++) {
            triple.tick(Long.MAX_VALUE);
            if (triple.fault != null) throw new AssertionError(triple.time + ": " + triple.fault);
            double distance = triple.pos[planet].length();
            require(distance > 3e9 && distance < 7e9, "triple planet left its outer orbit");
            for (int i = 0; i < triple.pos.length; i++)
                for (int j = 0; j < i; j++)
                    closest = Math.min(closest, triple.pos[i].distance(triple.pos[j]));
        }
        require(triple.time == 1000000 && closest > 4e8, "triple encounter margin");
        System.out.println("Triple minimum sampled separation (m): " + closest);
        System.out.println("Simulation checks passed");
    }
}
