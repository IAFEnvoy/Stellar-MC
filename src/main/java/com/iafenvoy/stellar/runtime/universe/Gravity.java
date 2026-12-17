package com.iafenvoy.stellar.runtime.universe;

import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.Arrays;

import static com.iafenvoy.stellar.runtime.universe.Universe.positive;
import static com.iafenvoy.stellar.runtime.universe.Universe.require;

/**
 * Velocity Verlet with trial buffers. No state is committed before all pairs pass.
 */
final class Gravity {
    static final double G = 6.67430e-11;
    final Universe u;
    final double eps2, theta;
    private double h;
    private int subdivision, accepted;
    private static final int MAX_SUBDIVISION = 16;

    private static final class Retry extends RuntimeException {
        Retry() {
            super(null, null, false, false);
        }
    }

    private final Retry retry = new Retry();
    final int capacity, depth;
    final boolean tree;
    private final PostNewtonian pn;
    final Vector3d[] trial, half;
    Vector3d[] accel, next;
    final double[] mass, radius;
    final int[] order, scratch, rank;
    final ArrayList<Node> pool = new ArrayList<>();
    int used;

    static Vector3d[] vectors(int n) {
        Vector3d[] a = new Vector3d[n];
        Arrays.setAll(a, i -> new Vector3d());
        return a;
    }

    Gravity(Universe system) {
        this.u = system;
        this.h = this.u.def.step();
        this.eps2 = this.u.def.epsilon() * this.u.def.epsilon();
        require(positive(this.h) && positive(this.eps2) && this.u.def.epsilon() > 0, "Invalid integration parameters");
        int n = this.u.pos.length;
        Solver opt = this.u.def.solver();
        this.theta = opt == null || opt.theta().isEmpty() ? 0.5 : opt.theta().get();
        this.capacity = opt == null || opt.leafCapacity().isEmpty() ? 8 : opt.leafCapacity().get();
        this.depth = opt == null || opt.maxDepth().isEmpty() ? 24 : opt.maxDepth().get();
        require(this.theta > 0 && this.theta <= 1 && this.capacity >= 1 && this.capacity <= 64 && this.depth >= 1 && this.depth <= 48, "Bad octree parameters");
        this.tree = opt != null && switch (opt.type()) {
            case "direct" -> false;
            case "barnes_hut" -> true;
            case "auto" -> {
                require(opt.minBodies().isPresent() && opt.minBodies().get() > 0, "Missing minBodies");
                yield n >= opt.minBodies().get();
            }
            default -> throw new IllegalArgumentException("Unknown solver");
        };
        this.order = new int[n];
        this.scratch = new int[n];
        this.rank = new int[n];
        this.mass = new double[n];
        this.radius = new double[n];
        this.trial = vectors(n);
        this.half = vectors(n);
        this.accel = vectors(n);
        this.next = vectors(n);
        for (int i = 0; i < n; i++) {
            this.mass[i] = this.u.moving.get(i).mass();
            this.radius[i] = this.u.moving.get(i).radius();
            this.trial[i].set(this.u.pos[i]);
        }
        Relativity config = this.u.def.relativity();
        this.pn = config == null || config.strength() == 0 ? null : new PostNewtonian(config, n);
        // Initial acceleration is evaluated at a point, not across a trial interval.
        this.h = 0;
        this.solve();
        if (this.pn != null) this.pn.add(this.u.vel, this.accel);
    }

    // One trial per scheduler slot. Rejection leaves positions, velocities and
    // cached acceleration untouched: solve() swaps buffers only after all checks.
    double attempt(double available) {
        this.h = Math.min(available, Math.scalb(this.u.def.step(), -this.subdivision));
        if (!(this.h > 0) || this.u.time + this.h == this.u.time)
            throw new ArithmeticException("Timestep below clock resolution");
        try {
            this.integrate();
        } catch (Retry rejected) {
            this.subdivision++;
            this.accepted = 0;
            return 0;
        }
        if (this.subdivision > 0 && ++this.accepted >= 8) {
            this.subdivision--;
            this.accepted = 0;
        }
        return this.h;
    }

    void step() {
        double remaining = this.u.def.step();
        while (remaining > 0) remaining -= this.attempt(remaining);
    }

    private void integrate() {
        for (int i = 0; i < this.trial.length; i++) {
            this.half[i].set(this.u.vel[i]).fma(this.h / 2, this.accel[i]);
            this.trial[i].set(this.u.pos[i]).fma(this.h, this.half[i]);
        }
        this.solve();
        if (this.pn != null) this.pn.correct();
        for (int i = 0; i < this.trial.length; i++) {
            this.half[i].fma(this.h / 2, this.accel[i]);
            if (!this.half[i].isFinite() || !this.trial[i].isFinite())
                throw new ArithmeticException("Non-finite state");
        }
        for (int i = 0; i < this.trial.length; i++) {
            this.u.vel[i].set(this.half[i]);
            this.u.pos[i].set(this.trial[i]);
        }
    }

    // Weak-field test-particle approximation. The tree supplies only Newtonian gravity.
    private final class PostNewtonian {
        static final double C2 = 299792458.0 * 299792458.0;
        final int[] sources;
        final double scale;
        final Vector3d[] predicted, base;

        PostNewtonian(Relativity config, int n) {
            this.sources = config.sources().stream().mapToInt(Gravity.this.u.index::get).toArray();
            this.scale = config.strength() / C2;
            this.predicted = vectors(n);
            this.base = vectors(n);
        }

        void add(Vector3d[] velocity, Vector3d[] result) {
            for (int j : this.sources) {
                double mu = G * Gravity.this.mass[j];
                for (int i = 0; i < Gravity.this.trial.length; i++) {
                    if (i == j) continue;
                    double r2 = Gravity.this.trial[i].sub(Gravity.this.trial[j], Gravity.this.delta).lengthSquared();
                    double r = Math.sqrt(r2), potential = mu / r;
                    double v2 = velocity[i].sub(velocity[j], Gravity.this.dv).lengthSquared();
                    if (!(Math.max(potential, v2) * Math.max(this.scale, 1 / C2) < 0.01))
                        throw new ArithmeticException("1PN weak-field limit exceeded: " + Gravity.this.u.moving.get(i).id());
                    double k = this.scale * potential / r2;
                    result[i].fma(k * (4 * potential - v2), Gravity.this.delta).fma(4 * k * Gravity.this.delta.dot(Gravity.this.dv), Gravity.this.dv);
                }
            }
        }

        void correct() {
            for (int i = 0; i < this.base.length; i++) this.base[i].set(Gravity.this.accel[i]);
            // Solve v_end = v_half + h/2 * (a_Newton + a_PN(x_end,v_end)).
            // All sources see the same predicted velocity snapshot on each pass.
            for (int pass = 0; pass < 3; pass++) {
                for (int i = 0; i < this.base.length; i++) {
                    this.predicted[i].set(Gravity.this.half[i]).fma(Gravity.this.h / 2, Gravity.this.accel[i]);
                    Gravity.this.accel[i].set(this.base[i]);
                }
                this.add(this.predicted, Gravity.this.accel);
            }
        }
    }

    void solve() {
        for (Vector3d v : this.next) v.zero();
        int n = this.trial.length;
        if (this.tree) {
            this.used = 0;
            Vector3d min = new Vector3d(Double.MAX_VALUE), max = new Vector3d(-Double.MAX_VALUE);
            for (int i = 0; i < n; i++) {
                this.order[i] = i;
                min.min(this.trial[i]);
                max.max(this.trial[i]);
            }
            Vector3d center = new Vector3d(min).lerp(max, 0.5);
            max.sub(min);
            Node root = this.build(0, n, center.x, center.y, center.z, Math.max(Math.sqrt(this.eps2), Math.max(max.x, Math.max(max.y, max.z))), 0);
            for (int i = 0; i < n; i++) this.rank[this.order[i]] = i;
            for (int i = 0; i < n; i++) this.visit(root, i, true, true);
        } else for (int i = 0; i < n; i++)
            for (int j = i + 1; j < n; j++) {
                this.check(i, j);
                double k = this.force(i, this.trial[j], this.mass[j]);
                this.next[j].fma(-this.mass[i] * k, this.delta);
            }
        Vector3d[] swap = this.accel;
        this.accel = this.next;
        this.next = swap;
    }

    final Vector3d delta = new Vector3d(), dv = new Vector3d();

    double force(int i, Vector3d source, double m) {
        double r2 = source.sub(this.trial[i], this.delta).lengthSquared() + this.eps2;
        double k = G / (r2 * Math.sqrt(r2));
        this.next[i].fma(m * k, this.delta);
        return k;
    }

    void check(int i, int j) {
        double vv = this.half[j].sub(this.half[i], this.dv).lengthSquared();
        this.trial[j].sub(this.trial[i], this.delta);
        double t = vv == 0 ? 0 : Math.clamp(this.delta.dot(this.dv) / vv, 0, this.h);
        double d = this.delta.fma(-t, this.dv).length();
        // TODO: implement collision response. Until then, enabled contacts stop at the last safe state.
        boolean contact = this.u.def.collisions() && d <= this.radius[i] + this.radius[j];
        if (!Double.isFinite(d)) throw new ArithmeticException("Non-finite separation");
        // Use the force softening length for point bodies, including exact center crossings.
        double separation = this.u.def.collisions() ? d : Math.sqrt(d * d + this.eps2);
        if (contact || separation * separation < 2500 * this.h * this.h * vv ||
                separation * separation * separation < 2500 * this.h * this.h * G * (this.mass[i] + this.mass[j])) {
            if (this.h > 0 && this.subdivision < MAX_SUBDIVISION) throw this.retry;
            String reason = contact ? "Surface contact: " : "Minimum timestep reached: ";
            throw new ArithmeticException(reason + this.u.moving.get(i).id() + " / " + this.u.moving.get(j).id());
        }
    }

    static final class Node {
        final Vector3d com = new Vector3d(), min = new Vector3d(), max = new Vector3d();
        final Node[] children = new Node[8];
        final int[] ends = new int[8];
        int start, end, count;
        double total, limit, r, m, speed;
    }

    int octant(int i, double x, double y, double z) {
        Vector3d p = this.trial[i];
        return (p.x >= x ? 1 : 0) | (p.y >= y ? 2 : 0) | (p.z >= z ? 4 : 0);
    }

    Node build(int start, int end, double x, double y, double z, double side, int level) {
        if (this.used == this.pool.size()) this.pool.add(new Node());
        Node a = this.pool.get(this.used++);
        a.start = start;
        a.end = end;
        a.count = 0;
        a.total = a.r = a.m = a.speed = 0;
        a.com.zero();
        a.min.set(Double.MAX_VALUE);
        a.max.set(-Double.MAX_VALUE);
        Arrays.fill(a.ends, 0);
        for (int k = start; k < end; k++) {
            int i = this.order[k];
            a.ends[this.octant(i, x, y, z)]++;
            a.com.fma(this.mass[i], this.trial[i]);
            a.total += this.mass[i];
            a.min.min(this.u.pos[i]).min(this.trial[i]);
            a.max.max(this.u.pos[i]).max(this.trial[i]);
            a.r = Math.max(a.r, this.radius[i]);
            a.m = Math.max(a.m, this.mass[i]);
            a.speed = Math.max(a.speed, this.half[i].length());
        }
        a.com.div(a.total);
        a.limit = side / this.theta + a.com.distance(x, y, z);
        if (end - start <= this.capacity || level >= this.depth) return a;
        int cursor = start;
        for (int k = 0; k < 8; k++) {
            int size = a.ends[k];
            a.ends[k] = cursor;
            cursor += size;
        }
        for (int k = start; k < end; k++) this.scratch[a.ends[this.octant(this.order[k], x, y, z)]++] = this.order[k];
        System.arraycopy(this.scratch, start, this.order, start, end - start);
        double q = side / 4;
        for (int k = 0; k < 8; k++)
            if (a.ends[k] > start) {
                a.children[a.count++] = this.build(start, a.ends[k], x + ((k & 1) == 0 ? -q : q), y + ((k & 2) == 0 ? -q : q), z + ((k & 4) == 0 ? -q : q), side / 2, level + 1);
                start = a.ends[k];
            }
        return a;
    }

    void visit(Node a, int i, boolean pull, boolean guard) {
        if (guard) {
            double d2 = 0;
            for (int k = 0; k < 3; k++) {
                double x = this.u.pos[i].get(k), y = this.trial[i].get(k);
                double gap = Math.max(0, Math.max(a.min.get(k) - Math.max(x, y), Math.min(x, y) - a.max.get(k)));
                d2 += gap * gap;
            }
            double d = Math.nextDown(Math.sqrt(d2));
            guard = !((!this.u.def.collisions() || d > this.radius[i] + a.r) && d > 50 * this.h * (this.half[i].length() + a.speed) && d * d * d > 2500 * this.h * this.h * G * (this.mass[i] + a.m));
        }
        if (a.count == 0) {
            for (int k = a.start; k < a.end; k++) {
                int j = this.order[k];
                if (guard && j > i) this.check(i, j);
                if (pull && i != j) this.force(i, this.trial[j], this.mass[j]);
            }
            return;
        }
        if (pull && (this.rank[i] < a.start || this.rank[i] >= a.end) && a.com.distance(this.trial[i]) > a.limit) {
            this.force(i, a.com, a.total);
            pull = false;
        }
        if (pull || guard) for (int k = 0; k < a.count; k++) this.visit(a.children[k], i, pull, guard);
    }
}
