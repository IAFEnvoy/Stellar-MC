package com.iafenvoy.stellar.runtime.universe;

import com.iafenvoy.stellar.api.BodyRendererType;
import com.iafenvoy.stellar.api.SkyBody;
import com.iafenvoy.stellar.api.SkySnapshot;
import com.iafenvoy.stellar.data.MoonPhase;
import com.iafenvoy.stellar.data.body.Equator;
import com.iafenvoy.stellar.data.body.PlanetBodyRenderer;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;

import java.util.*;

/**
 * SI units, angles in degrees on disk. Only the simulation worker mutates state.
 */
public final class Universe {
    final Map<String, BodyRendererType> renderers = new HashMap<>();
    private final Map<String, String> phaseLights = new HashMap<>();
    private final Set<String> ringed = new HashSet<>();

    final Map<String, Light> lights = new HashMap<>();

    private final Map<String, Vector3d> equatorPoles = new HashMap<>();

    final Definition def;
    final List<Body> moving = new ArrayList<>();
    final List<Point> fixed = new ArrayList<>();
    final Map<String, Integer> index = new HashMap<>();
    final Vector3d[] pos, vel;
    final Gravity gravity;
    double time, remainder;
    String fault;

    public static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static boolean positive(double x) {
        return x > 0 && Double.isFinite(x);
    }

    static Vector3d vector(Vec3 v) {
        require(v != null && Double.isFinite(v.x) && Double.isFinite(v.y) && Double.isFinite(v.z), "Expected three finite coordinates");
        return new Vector3d(v.x, v.y, v.z);
    }

    public Universe(Definition d, State state) {
        this.def = d;
        boolean physical = "gravity".equals(d.mode());
        require(d.schema() == 2 && (physical || "orbit".equals(d.mode()) && d.solver() == null), "Invalid schema/mode/solver");
        Map<String, Body> pending = new LinkedHashMap<>();
        Set<String> ids = new HashSet<>();
        for (Body b : d.bodies()) {
            require(b.id() != null && !b.id().isBlank() && ids.add(b.id()), "Invalid or duplicate body ID");
            require(b.id().length() <= 160, "Body id too long: " + b.id());
            BodyRendererType renderer = Objects.requireNonNull(b.renderer(), "Missing renderer for " + b.id());
            if (renderer.phaseLight() != null) this.phaseLights.put(b.id(), renderer.phaseLight());
            require(renderer.intensity() >= 0 && renderer.intensity() <= 4, "Invalid intensity for " + b.id());
            Light light = new Light(renderer.color(), renderer.intensity(), renderer.satellite());
            this.renderers.put(b.id(), renderer);
            this.lights.put(b.id(), light);
            if (b.daylight() != null) {
                require(!b.locked() || b.daylight().maxDistance().isEmpty(), "Fixed stars have no physical distance: " + b.id());
                this.stars.put(b.id(), b.daylight());
            }
            if (b.locked()) {
                require(b.orbit() == null && !b.origin() && b.p() == null && b.v() == null && b.mass() == 0 && Math.abs(b.altDeg()) <= 90 && Double.isFinite(b.azDeg()) && b.widthDeg() > 0 && b.widthDeg() <= 170, "Invalid lock: " + b.id());
                double az = Math.toRadians(b.azDeg()), alt = Math.toRadians(b.altDeg());
                this.fixed.add(new Point(b.id(), 0, Math.cos(alt) * Math.sin(az), Math.sin(alt), -Math.cos(alt) * Math.cos(az), Math.tan(Math.toRadians(b.widthDeg() / 2)), Double.MAX_VALUE, light));
                continue;
            }
            require(positive(b.radius()) && b.visualScale() >= 0 && Double.isFinite(b.visualScale()) && (b.spin() == null || positive(b.spin().period()) && Double.isFinite(b.spin().phaseDeg())), "Invalid size/spin: " + b.id());
            if (physical)
                require(!b.origin() && b.orbit() == null && positive(b.mass()), "Invalid gravity body: " + b.id());
            else {
                Orbit o = b.orbit();
                require(b.origin() ? o == null : o != null && positive(o.a()) && positive(o.period()) && o.e() >= 0 && o.e() < 1
                        && Double.isFinite(o.i() + o.longitudeOfAscendingNode() + o.argumentOfPeriapsis() + o.M0()), "Invalid orbit: " + b.id());
            }
            pending.put(b.id(), b);
        }
        require(!ids.isEmpty() && ids.size() <= 1024 && pending.size() <= (physical ? Integer.getInteger("stellar.maxBodies", 64) : 256), "Body limit exceeded or empty");
        require(pending.isEmpty() || positive(d.secondsPerTick()), "Invalid secondsPerTick");
        require(physical || pending.isEmpty() || pending.values().stream().filter(Body::origin).count() == 1, "Expected one origin");
        while (!pending.isEmpty()) {
            int previous = pending.size();
            for (Iterator<Body> it = pending.values().iterator(); it.hasNext(); ) {
                Body b = it.next();
                if (b.orbit() != null && !this.index.containsKey(b.orbit().parent())) continue;
                this.index.put(b.id(), this.moving.size());
                this.moving.add(b);
                it.remove();
            }
            require(pending.size() < previous, "Orbit cycle or missing parent " + pending.keySet());
        }
        for (Body b : this.moving)
            if (b.spin() != null && b.spin().relativeTo().isPresent()) {
                String relativeTo = b.spin().relativeTo().get();
                require(!physical && this.index.containsKey(relativeTo) && !b.id().equals(relativeTo), "Invalid spin reference: " + b.id());
            }
        for (Body b : d.bodies()) {
            String source = this.phaseLights.get(b.id());
            if (source != null)
                require(!b.locked() && this.index.containsKey(source) && !b.id().equals(source), "Invalid phase light: " + b.id());
            if (!(b.renderer() instanceof PlanetBodyRenderer planet)) continue;
            if (planet.equator().isPresent()) {
                require(!b.locked() && planet.ringOrbit().isEmpty(), "Invalid equator: " + b.id());
                this.equatorPoles.put(b.id(), planet.equator().get().pole());
            } else if (planet.ringOrbit().isPresent()) {
                Integer satellite = this.index.get(planet.ringOrbit().get());
                Orbit plane = satellite == null ? null : this.moving.get(satellite).orbit();
                require(plane != null && plane.parent().equals(b.id()), "Invalid ring orbit: " + b.id());
                this.equatorPoles.put(b.id(), new Equator(plane.i(), plane.longitudeOfAscendingNode()).pole());
                this.ringed.add(b.id());
            }
        }
        this.pos = new Vector3d[this.moving.size()];
        this.vel = new Vector3d[this.pos.length];
        if (state != null) {
            int count = physical ? this.pos.length : 0;
            require(state.positions().size() == count && state.velocities().size() == count, "Saved coordinates do not match the body count");
            this.time = state.time();
            this.remainder = state.remainder();
        }
        for (int i = 0; i < this.pos.length; i++) {
            Body b = this.moving.get(i);
            this.pos[i] = physical ? vector(b.p()) : new Vector3d();
            this.vel[i] = physical ? vector(b.v()) : new Vector3d();
            if (physical && state != null) {
                this.pos[i] = vector(state.positions().get(i));
                this.vel[i] = vector(state.velocities().get(i));
            }
        }
        if (d.relativity() != null) {
            require(physical, "Relativity requires gravity mode");
            for (String id : d.relativity().sources())
                require(this.index.containsKey(id), "Unknown or locked relativity source: " + id);
        }
        this.gravity = physical && this.pos.length > 0 ? new Gravity(this) : null;
        if (!physical) this.orbit();
    }

    public Definition definition() {
        return this.def;
    }

    public boolean hasMovingBodies() {
        return this.pos.length > 0;
    }

    public boolean hasObserver(String body) {
        return this.moving.isEmpty() ? body == null : this.index.containsKey(body);
    }

    public boolean usesGravity() {
        return this.gravity != null;
    }

    public String fault() {
        return this.fault;
    }

    public List<Vec3> positions() {
        return copyCoordinates(this.pos);
    }

    public int bodyIndex(String body) {
        return this.index.get(body);
    }

    public int bodyColor(String body) {
        return this.lights.get(body).rgb();
    }

    public Map<String, BodyRendererType> renderers() {
        return Collections.unmodifiableMap(this.renderers);
    }

    public State snapshot() {
        if (this.gravity == null) return new State(this.time, this.remainder, List.of(), List.of());
        return new State(this.time, this.remainder, copyCoordinates(this.pos), copyCoordinates(this.vel));
    }

    private static List<Vec3> copyCoordinates(Vector3d[] vectors) {
        return Arrays.stream(vectors).map(v -> new Vec3(v.x, v.y, v.z)).toList();
    }

    void orbit() {
        for (int i = 0; i < this.pos.length; i++) {
            Orbit o = this.moving.get(i).orbit();
            if (o == null) continue;
            double m = Math.IEEEremainder(Math.toRadians(o.M0()) + Math.TAU * (this.time % o.period()) / o.period(), Math.TAU);
            double lo = -Math.PI, hi = Math.PI, E = m;
            for (int k = 0; k < 60; k++) {
                double residual = E - o.e() * Math.sin(E) - m;
                if (Math.abs(residual) < 1e-13) break;
                if (residual > 0) hi = E;
                else lo = E;
                double next = E - residual / (1 - o.e() * Math.cos(E));
                E = k < 10 && next > lo && next < hi ? next : (lo + hi) / 2;
            }
            o.offset(E, this.pos[i]).add(this.pos[this.index.get(o.parent())]);
        }
    }

    public void syncClock(long clockTicks) {
        if (this.gravity == null && this.pos.length != 0) {
            this.time = clockTicks * this.def.secondsPerTick();
            this.orbit();
        }
    }

    public void tick(long deadline) {
        if (this.fault != null || this.pos.length == 0) return;
        if (this.gravity == null) return;
        this.remainder = Math.min(this.remainder + this.def.secondsPerTick(), 32 * this.def.step());
        try {
            for (int i = 0; i < 32 && this.remainder >= this.def.step(); i++) {
                if (i > 0 && System.nanoTime() >= deadline) break;
                double elapsed = this.gravity.attempt(this.def.step());
                this.time += elapsed;
                this.remainder -= elapsed;
            }
        } catch (ArithmeticException e) {
            this.fault = e.getMessage();
        }
    }

    final Map<String, Daylight> stars = new HashMap<>();

    private double starWeight(Point p) {
        Daylight source = this.stars.get(p.bodyId());
        if (source != null) return source.weight(p.distance());
        return -1;
    }

    // Keep the distance-only API weight independent of luminosity and heat.
    private double incidentLight(Point point) {
        Daylight source = this.stars.get(point.bodyId());
        if (source != null) return source.brightness() * source.weight(point.distance());
        return -1;
    }

    public Optional<SkySnapshot.Observer> observer(String id, double phase) {
        if (id == null) return Optional.empty();
        return Optional.of(new SkySnapshot.Observer(id, this.moving.get(this.index.get(id)).radius(), phase));
    }

    public List<SkyBody> observedBodies(List<Point> points) {
        ArrayList<SkyBody> bodies = new ArrayList<>(points.size());
        for (Point p : points) {
            Integer i = this.index.get(p.bodyId());
            Optional<SkyBody.Geometry> geometry = i == null ? Optional.empty()
                    : Optional.of(new SkyBody.Geometry(this.moving.get(i).radius(), p.distance()));
            double weight = this.starWeight(p);
            Daylight source = this.stars.get(p.bodyId());
            Optional<SkyBody.Star> star = weight < 0 ? Optional.empty()
                    : Optional.of(new SkyBody.Star(weight, source.heat(), p.coverage()));
            bodies.add(new SkyBody(p.bodyId(), p.x(), p.y(), p.z(), Math.atan(p.size()), geometry, star));
        }
        return List.copyOf(bodies);
    }

    public double daylight(List<Point> points) {
        double brightest = 0;
        for (Point p : points) {
            double weight = this.incidentLight(p);
            if (weight <= 0) continue;
            double limb = p.y() + p.size() / Math.hypot(1, p.size());
            double altitude = Math.clamp(limb / .20, 0, 1);
            brightest = Math.max(brightest, altitude * weight * (1 - p.coverage()));
        }
        return brightest;
    }

    // Reverse draw order: a nearer body can eclipse the star. Project the ray
    // onto the same square billboard as StellarSkyRenderer, excluding its halo.
    public Point sightedBody(List<Point> points, double x, double y, double z) {
        return sightedBody(points, x, y, z, 0, 0);
    }

    public static Point sightedBody(List<Point> points, double x, double y, double z, double daylight, double tolerance) {
        Point candidate = null;
        double bestOffset = tolerance;
        for (int i = points.size() - 1; i >= 0; i--) {
            Point p = points.get(i);
            if (p.skyVisibility(daylight) <= 0) continue;
            double dot = x * p.x() + y * p.y() + z * p.z();
            if (dot <= 0) continue;
            double horizontal = Math.hypot(p.x(), p.z());
            double sin = horizontal == 0 ? 0 : p.x() / horizontal;
            double cos = horizontal == 0 ? 1 : p.z() / horizontal;
            double right = x * cos - z * sin;
            double down = (x * sin + z * cos) * p.y() - y * horizontal;
            if (p.orientation().isPresent()) {
                Orientation orientation = p.orientation().get();
                double c = Math.cos(orientation.rotation()), s = Math.sin(orientation.rotation());
                double u = right * c - down * s;
                down = right * s + down * c;
                right = u;
            }
            boolean hit = Math.max(Math.abs(right), Math.abs(down)) <= p.size() * dot;
            // Exact rays (including server exposure) and resolved disks keep foreground priority.
            if (hit && (p.size() >= tolerance || p.silhouette())) return p;
            if (tolerance <= 0) continue;
            // Several unresolved moons can occupy one reticle. Prefer the largest apparent disk.
            double offset = Math.hypot(right, down) / dot;
            if ((hit || offset <= tolerance) && (candidate == null || p.size() > candidate.size()
                    || p.size() == candidate.size() && offset < bestOffset)) {
                candidate = p;
                bestOffset = offset;
            }
        }
        return candidate;
    }

    private static final double BLINDNESS_THRESHOLD = 0.1;

    public int blindnessTicks(Point target) {
        if (target == null) return 0;
        double weight = this.incidentLight(target);
        if (weight < 0) return 0;
        double brightness = weight * target.light().power() * (1 - target.coverage());
        if (brightness < BLINDNESS_THRESHOLD) return 0;
        return 20 + (int) Math.round(180 * brightness / (1 + brightness));
    }

    public static int lightingTime(double brightness) {
        return brightness <= 0 ? 18000 : (22330 + (int) Math.round(2400 * brightness)) % 24000;
    }

    // Limit abrupt changes to a full transition in 40 server ticks. Never interpolate wrapped clock ticks.
    public static double approachLight(double previous, double target) {
        return Math.clamp(target, previous - .025, previous + .025);
    }

    public double observerPhase(String observer) {
        return this.observerPhase(observer, 0);
    }

    // At the equator the outward normal is (cos(phase), sin(phase), 0).
    public double observerPhase(String observer, double phaseOffsetDeg) {
        if (observer == null) return 0;
        int site = this.index.get(observer);
        Spin spin = this.moving.get(site).spin();
        double phase = spin == null ? 0 : Math.toRadians(spin.phaseDeg()) + Math.TAU * (this.time % spin.period()) / spin.period();
        // Relative rotation keeps local solar noon fixed throughout the orbit.
        if (spin != null && spin.relativeTo().isPresent()) {
            Vector3d ref = this.pos[this.index.get(spin.relativeTo().get())];
            phase += Math.atan2(ref.y - this.pos[site].y, ref.x - this.pos[site].x);
        }
        return phase + Math.toRadians(phaseOffsetDeg % 360);
    }

    List<Point> sky(String observer) {
        return this.sky(observer, this.observerPhase(observer));
    }

    public List<Point> sky(String observer, double phase) {
        List<Point> out = new ArrayList<>(this.fixed.size() + this.pos.length);
        for (Point p : this.fixed)
            out.add(new Point(p.bodyId(), p.phase(), p.x(), p.y(), p.z(), p.size(), p.distance(), p.light(), this.starWeight(p) >= 0, null));
        if (this.pos.length == 0) return List.copyOf(out);
        int site = this.index.get(observer);
        Body home = this.moving.get(site);
        double c = Math.cos(phase), s = Math.sin(phase);
        for (int i = 0; i < this.pos.length; i++)
            if (i != site) {
                Body b = this.moving.get(i);
                Vector3d q = new Vector3d(this.pos[i]).sub(this.pos[site]);
                double east = c * q.y - s * q.x, up = c * q.x + s * q.y - home.radius();
                double d = Math.sqrt(east * east + up * up + q.z * q.z);
                if (!(d > b.radius()) || !Double.isFinite(d)) continue;
                double angle = Math.min(Math.toRadians(85), Math.asin(b.radius() / d) * (b.visualScale() == 0 ? 1 : b.visualScale()));
                Light style = this.lights.get(b.id());
                int frame = 0;
                String source = this.phaseLights.get(b.id());
                if (source != null) {
                    Vector3d light = new Vector3d(this.pos[this.index.get(source)]).sub(this.pos[i]);
                    Vector3d viewer = new Vector3d(q).negate().add(c * home.radius(), s * home.radius(), 0);
                    frame = MoonPhase.frame(light, viewer);
                    style = new Light(style.rgb(), style.power() * MoonPhase.illumination(frame), style.satellite());
                }
                Vector3d pole = this.equatorPoles.get(b.id());
                Orientation orientation = pole == null ? null : Orientation.project(pole, phase, east / d, up / d, -q.z / d, this.ringed.contains(b.id()));
                out.add(new Point(b.id(), frame, east / d, up / d, -q.z / d, Math.tan(angle), d, style,
                        this.stars.containsKey(b.id()), orientation));
            }
        out.sort(Comparator.comparingDouble(Point::distance).reversed());
        return Eclipses.apply(out);
    }
}
