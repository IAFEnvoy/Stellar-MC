package com.iafenvoy.stellar.screen;

import com.iafenvoy.stellar.network.payload.AtlasCloseC2SPayload;
import com.iafenvoy.stellar.network.payload.AtlasS2CPayload;
import com.iafenvoy.stellar.runtime.universe.Orbit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import org.joml.Matrix3x2fStack;
import org.joml.Vector3d;
import org.jspecify.annotations.NonNull;

import java.util.*;

import static com.iafenvoy.stellar.network.payload.AtlasS2CPayload.Chart;
import static com.iafenvoy.stellar.network.payload.AtlasS2CPayload.Dot;

public final class AtlasScreen extends Screen {
    private static final int INK = 0xffedf6ff, MUTED = 0xff99b1c8, AQUA = 0xff6be3d5;
    private AtlasS2CPayload data;
    private int page, selected, scroll;
    private double zoom = 1;
    private boolean follow, pressed, drag;
    private double yaw, tilt, x0, y0, yaw0, tilt0;
    private final AtlasView view = new AtlasView();
    private double[] depth;
    private Integer[] order;
    private static final int MIN_RADIUS = 2;
    private int[] xs, ys, radii;
    private final Map<String, ArrayDeque<Chart>> history = new HashMap<>();
    private static final int SAMPLES = 120;

    private void recordFrame(AtlasS2CPayload packet) {
        if (this.data != null && this.data.generation() != packet.generation()) this.history.clear();
        for (Chart c : packet.charts())
            if (c.mode().equals("gravity")) {
                ArrayDeque<Chart> queue = this.history.computeIfAbsent(c.dimension(), k -> new ArrayDeque<>());
                if (!queue.isEmpty() && c.seconds() < queue.getLast().seconds()) queue.clear();
                if (!queue.isEmpty() && c.seconds() == queue.getLast().seconds()) continue;
                if (queue.size() == SAMPLES) queue.removeFirst();
                queue.addLast(c);
            }
    }

    public static void receive(AtlasS2CPayload p) {
        Minecraft mc = Minecraft.getInstance();
        if (p.open() && !p.charts().isEmpty()) mc.setScreen(new AtlasScreen(p));
        else if (mc.screen instanceof AtlasScreen screen && screen.data.session() == p.session()) {
            if (p.charts().isEmpty()) {
                screen.onClose();
                return;
            }
            Chart old = screen.chart();
            screen.recordFrame(p);
            boolean changed = screen.data.generation() != p.generation();
            screen.data = p;
            if (changed || screen.page >= p.charts().size() || !screen.chart().dimension().equals(old.dimension())
                    || !screen.chart().system().equals(old.system()) || screen.chart().dots().size() != old.dots().size())
                screen.reset(0);
        }
    }

    private AtlasScreen(AtlasS2CPayload p) {
        super(Component.translatable("gui.stellar.atlas.title"));
        this.recordFrame(p);
        this.data = p;
        ClientLevel level = Minecraft.getInstance().level;
        int first = 0;
        if (level != null) for (int i = 0; i < p.charts().size(); i++)
            if (p.charts().get(i).dimension().equals(level.dimension().identifier().toString())) first = i;
        this.reset(first);
    }

    private Chart chart() {
        return this.data.charts().get(this.page);
    }

    private void reset(int index) {
        this.page = index;
        this.selected = this.scroll = 0;
        this.zoom = 1;
        this.follow = false;
        this.pressed = this.drag = false;
        this.yaw = 0;
        this.tilt = this.chart().dots().stream().allMatch(Dot::fixed) ? 0 : Math.toRadians(32);
        this.depth = new double[this.chart().dots().size()];
        this.order = new Integer[this.depth.length];
        Arrays.setAll(this.order, i -> i);
        this.xs = new int[this.chart().dots().size()];
        this.ys = new int[this.xs.length];
        this.radii = new int[this.xs.length];
        for (int i = 0; i < this.xs.length; i++)
            if (this.chart().dots().get(i).id().equals(this.chart().observer())) this.selected = i;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void removed() {
        ClientPacketListener connection = Minecraft.getInstance().getConnection();
        if (connection != null) connection.send(new AtlasCloseC2SPayload(this.data.session()));
        super.removed();
    }

    private void line(GuiGraphicsExtractor g, double x, double y, double u, double v, int color) {
        if (Math.max(x, u) < 0 || Math.min(x, u) > this.split() || Math.max(y, v) < 32 || Math.min(y, v) > this.height - 18)
            return;
        double dx = u - x, dy = v - y, len = Math.hypot(dx, dy);
        if (!(len > .01)) return;
        Matrix3x2fStack pose = g.pose();
        pose.pushMatrix();
        pose.translate((float) x, (float) y);
        pose.rotate((float) Math.atan2(dy, dx));
        pose.translate(0f, -.5f);
        pose.scale((float) len, 1f);
        g.fill(0, 0, 1, 1, color);
        pose.popMatrix();
    }

    private void paths(GuiGraphicsExtractor g, Chart c, int cx, int cy, double ox, double oy, double oz, double scale) {
        ArrayDeque<Chart> trail = this.history.get(c.dimension());
        Vector3d offset = new Vector3d();
        for (int i = 0; i < c.dots().size(); i++) {
            Dot d = c.dots().get(i);
            if (d.fixed()) continue;
            int rgb = d.color() & 0xffffff;
            Optional<Orbit> orbit = d.orbit();
            if (orbit.isPresent()) {
                Orbit o = orbit.get();
                double size = o.a() * scale;
                if (size < 2) continue;
                Dot parent = null;
                for (Dot candidate : c.dots())
                    if (candidate.id().equals(o.parent())) {
                        parent = candidate;
                        break;
                    }
                if (parent == null) continue;
                double px = cx + this.view.x(parent.x() - ox, parent.y() - oy) * scale;
                double py = cy - this.view.y(parent.x() - ox, parent.y() - oy, parent.z() - oz) * scale;
                if (px + 2 * size < 0 || px - 2 * size > this.split() || py + 2 * size < 32 || py - 2 * size > this.height - 18)
                    continue;
                int segments = Math.clamp((int) (6 * Math.sqrt(size)), 32, 1024);
                o.offset(0, offset);
                double x = px + this.view.x(offset.x, offset.y) * scale, y = py - this.view.y(offset.x, offset.y, offset.z) * scale;
                for (int k = 1; k <= segments; k++) {
                    o.offset(Math.TAU * k / segments, offset);
                    double u = px + this.view.x(offset.x, offset.y) * scale, v = py - this.view.y(offset.x, offset.y, offset.z) * scale;
                    this.line(g, x, y, u, v, (i == this.selected ? 0xc0000000 : 0x60000000) | rgb);
                    x = u;
                    y = v;
                }
            } else if (trail != null) {
                double x = 0, y = 0;
                int k = 0;
                for (Chart frame : trail) {
                    Dot sample = frame.dots().get(i);
                    double u = cx + this.view.x(sample.x() - ox, sample.y() - oy) * scale;
                    double v = cy - this.view.y(sample.x() - ox, sample.y() - oy, sample.z() - oz) * scale;
                    if (k > 0) {
                        double weight = 1. - (trail.size() - 1 - k) / (double) SAMPLES;
                        int alpha = (int) ((i == this.selected ? 235 : 165) * weight * weight);
                        this.line(g, x, y, u, v, (alpha << 24) | rgb);
                    }
                    k++;
                    x = u;
                    y = v;
                }
            }
        }
    }

    private boolean visible(int i) {
        int r = this.radii[i];
        return this.xs[i] + r >= 0 && this.xs[i] - r < this.split() && this.ys[i] + r >= 32 && this.ys[i] - r < this.height - 18;
    }

    // Clip the scan lines to the viewport even for a star larger than the screen.
    private void disk(GuiGraphicsExtractor g, int x, int y, int r, int color) {
        int last = Math.min(r, this.height - 19 - y);
        for (int dy = Math.max(-r, 32 - y); dy <= last; dy++) {
            int dx = (int) Math.sqrt((double) r * r - (double) dy * dy + r);
            g.fill(x - dx, y + dy, x + dx + 1, y + dy + 1, color);
        }
    }

    private int pickBody(double mx, double my) {
        int best = -1;
        double nearest = Double.POSITIVE_INFINITY;
        List<Dot> dots = this.chart().dots();
        for (int i = 0; i < this.xs.length; i++) {
            if (!this.visible(i)) continue;
            double dx = this.xs[i] - mx, dy = this.ys[i] - my, distance = dx * dx + dy * dy;
            int reach = Math.max(6, this.radii[i] + 1);
            if (distance >= (double) reach * reach) continue;
            Dot candidate = dots.get(i);
            // Fixed markers store angular width, not physical radius.
            if (best >= 0) {
                Dot current = dots.get(best);
                int size = candidate.fixed() == current.fixed() ? Double.compare(candidate.radius(), current.radius()) : 0;
                if (size < 0 || (size == 0 && distance >= nearest)) continue;
            }
            best = i;
            nearest = distance;
        }
        return best;
    }

    private int split() {
        return this.width - Math.clamp(this.width / 3, 124, 185);
    }

    private int rows() {
        return Math.max(1, (this.height - 121) / 13);
    }

    private String fit(String s, int w) {
        return this.font.plainSubstrByWidth(s, Math.max(1, w));
    }

    private static String tr(String key, Object... args) {
        return Component.translatable("gui.stellar.atlas." + key, args).getString();
    }

    private static String named(String category, String id) {
        return Component.translatableWithFallback("gui.stellar.atlas." + category + "." + id.replace(':', '.'), id).getString();
    }

    private String body(String id) {
        return named("body." + this.chart().system().replace(':', '.'), id);
    }

    private static String km(double meters) {
        return tr("km", String.format(Locale.ROOT, "%.4g", meters / 1000));
    }

    private void label(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(this.font, s, x, y, color, false);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partial) {
        Chart c = this.chart();
        Dot focus = c.dots().get(this.selected);
        int w = this.split(), cx = w / 2, cy = (this.height + 16) / 2, side = this.width - w - 14;
        int radius = Math.max(10, Math.min(w - 32, this.height - 82) / 2);
        g.fill(0, 0, this.width, this.height, 0xff070f20);
        g.fill(w, 32, this.width, this.height - 18, 0xff101e32);
        g.fill(0, 0, this.width, 32, 0xff14283d);
        this.label(g, this.fit(tr("header", named("profile", this.data.profile()), named("system", c.system())), this.width - 68), 8, 6, AQUA);
        this.label(g, this.fit(tr("status", named("dimension", c.dimension()), named("mode", c.dots().stream().allMatch(Dot::fixed) ? "fixed" : c.mode()), (long) c.seconds()), this.width - 65), 8, 19, MUTED);
        this.label(g, "< " + (this.page + 1) + "/" + this.data.charts().size() + " >", this.width - 54, 12, INK);
        g.enableScissor(0, 32, w, this.height - 18);
        this.view.rotate(this.yaw, this.tilt);
        double spacing = Math.max(16, radius / 4.0), edge = 8 * spacing;
        for (int k = -8; k <= 8; k++) {
            double a = k * spacing;
            int col = k == 0 ? 0xff24435b : 0xff102038;
            this.line(g, cx + this.view.x(a, -edge), cy - this.view.y(a, -edge, 0), cx + this.view.x(a, edge), cy - this.view.y(a, edge, 0), col);
            this.line(g, cx + this.view.x(-edge, a), cy - this.view.y(-edge, a, 0), cx + this.view.x(edge, a), cy - this.view.y(edge, a, 0), col);
        }
        double oz = this.follow && !focus.fixed() ? focus.z() : 0;
        double ox = this.follow && !focus.fixed() ? focus.x() : 0, oy = this.follow && !focus.fixed() ? focus.y() : 0;
        double span = 1;
        for (Dot d : c.dots())
            if (!d.fixed())
                span = Math.max(span, Math.hypot(Math.hypot(d.x() - ox, d.y() - oy), d.z() - oz) + d.radius());
        double scale = radius * this.zoom / span;
        this.paths(g, c, cx, cy, ox, oy, oz, scale);
        for (int i = 0; i < this.xs.length; i++) {
            Dot d = c.dots().get(i);
            double az = Math.toRadians(d.x()), distance = radius * this.zoom * (90 - d.y()) / 180;
            this.xs[i] = cx + (int) Math.round(d.fixed() ? distance * Math.sin(az) : this.view.x(d.x() - ox, d.y() - oy) * scale);
            this.ys[i] = cy - (int) Math.round(d.fixed() ? distance * Math.cos(az) : this.view.y(d.x() - ox, d.y() - oy, d.z() - oz) * scale);
            // Fixed sky markers carry angular width in degrees, not a radius in meters.
            this.radii[i] = d.fixed() ? MIN_RADIUS : Math.clamp(Math.round(d.radius() * scale), MIN_RADIUS, 1 << 28);
            this.depth[i] = d.fixed() ? Double.POSITIVE_INFINITY : this.view.z(d.x() - ox, d.y() - oy, d.z() - oz);
        }
        Arrays.sort(this.order, Comparator.comparingDouble(i -> this.depth[i]));
        for (int i : this.order) {
            Dot d = c.dots().get(i);
            int x = this.xs[i], y = this.ys[i];
            if (!this.visible(i)) continue;
            int r = this.radii[i];
            if (i == this.selected) {
                this.disk(g, x, y, r + 3, AQUA);
                this.disk(g, x, y, r + 2, 0xff070f20);
            }
            this.disk(g, x, y, r, 0xff000000 | d.color());
        }
        for (int i = 0; i < this.xs.length; i++) {
            Dot d = c.dots().get(i);
            if (!d.fixed() && d.id().equals(c.observer())) {
                this.normalArrow(g, i, c.observerPhase());
                break;
            }
        }
        int hover = !this.drag && mx >= 0 && mx < w && my >= 32 && my < this.height - 18 ? this.pickBody(mx, my) : -1;
        int tag = hover >= 0 ? hover : this.selected;
        if (this.xs[tag] >= 0 && this.xs[tag] < w && this.ys[tag] >= 32 && this.ys[tag] < this.height - 18) {
            String text = this.fit(this.body(c.dots().get(tag).id()), w - 6);
            int dy = c.dots().get(tag).id().equals(c.observer()) ? 15 : 4;
            this.label(g, text, Math.max(2, Math.min(w - this.font.width(text) - 3, this.xs[tag] + this.radii[tag] + 6)), Math.max(33, this.ys[tag] - dy), INK);
        }
        this.label(g, String.format(Locale.ROOT, "%.1fx   %s", this.zoom, tr(focus.fixed() ? "horizontal" : "plane")), 6, 38, MUTED);
        if (c.dots().stream().anyMatch(d -> !d.fixed())) {
            this.axis(g, "X", 1, 0, 0, 0xffff9382);
            this.axis(g, "Y", 0, 1, 0, 0xff85deb1);
            this.axis(g, "Z", 0, 0, 1, 0xff80bcff);
        }
        g.disableScissor();
        this.label(g, this.fit(tr("observer", c.observer().equals("-") ? tr("none") : this.body(c.observer()), this.xs.length), side), w + 7, 38, AQUA);
        for (int i = this.scroll; i < Math.min(this.xs.length, this.scroll + this.rows()); i++) {
            int y = 51 + (i - this.scroll) * 13;
            Dot d = c.dots().get(i);
            if (i == this.selected || mx >= w && my >= y && my < y + 13)
                g.fill(w, y, this.width, y + 13, i == this.selected ? 0xff235063 : 0xff233750);
            g.fill(w + 7, y + 4, w + 12, y + 9, 0xff000000 | d.color());
            this.label(g, this.fit(this.body(d.id()), side - 12), w + 18, y + 2, INK);
        }
        int y = this.height - 68;
        this.label(g, this.fit(this.body(focus.id()), side), w + 7, y, AQUA);
        String[] detail = focus.fixed() ? new String[]{tr("az", focus.x()), tr("alt", focus.y()), tr("width", focus.radius())} :
                new String[]{tr("radius", km(focus.radius())), "X " + km(focus.x()), "Y " + km(focus.y()), "Z " + km(focus.z())};
        for (String line : detail) this.label(g, this.fit(line, side), w + 7, y += 10, MUTED);
        this.label(g, this.fit(tr("help"), this.width - 12), 6, this.height - 13, MUTED);
    }

    private void normalArrow(GuiGraphicsExtractor g, int i, double phase) {
        double nx = Math.cos(phase), ny = Math.sin(phase);
        double dx = this.view.x(nx, ny), dy = -this.view.y(nx, ny, 0);
        double length = Math.hypot(dx, dy);
        int color = 0xffffd45e;
        double x = this.xs[i] + dx * this.radii[i], y = this.ys[i] + dy * this.radii[i];
        if (length < .12) {
            int u = (int) Math.round(x), v = (int) Math.round(y);
            this.disk(g, u, v, 4, color);
            this.disk(g, u, v, 3, 0xff070f20);
            if (this.view.z(nx, ny, 0) > 0) this.disk(g, u, v, 1, color);
            else {
                this.line(g, u - 2, v - 2, u + 2, v + 2, color);
                this.line(g, u - 2, v + 2, u + 2, v - 2, color);
            }
            return;
        }
        dx /= length;
        dy /= length;
        double tx = x + dx * (10 + 15 * length), ty = y + dy * (10 + 15 * length);
        this.line(g, x, y, tx, ty, color);
        for (int sign = -1; sign <= 1; sign += 2)
            this.line(g, tx, ty, tx - 6 * dx + sign * 4 * dy, ty - 6 * dy - sign * 4 * dx, color);
    }

    private void axis(GuiGraphicsExtractor g, String name, int x, int y, int z, int color) {
        double dx = this.view.x(x, y), dy = -this.view.y(x, y, z);
        int left = 31, top = this.height - 51;
        this.line(g, left, top, left + dx * 19, top + dy * 19, color);
        this.label(g, name, left + (int) Math.round(dx * 25) - 3, top + (int) Math.round(dy * 25) - 4, color);
    }

    @Override
    public boolean mouseDragged(@NonNull MouseButtonEvent e, double dx, double dy) {
        if (!this.pressed || e.button() != 0) return false;
        if (Math.hypot(e.x() - this.x0, e.y() - this.y0) > 3) this.drag = true;
        if (this.drag) {
            this.yaw = Math.IEEEremainder(this.yaw0 + (e.x() - this.x0) * .012, Math.TAU);
            this.tilt = Math.clamp(this.tilt0 + (e.y() - this.y0) * .012, -Math.PI, Math.PI);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(@NonNull MouseButtonEvent e) {
        if (!this.pressed || e.button() != 0) return false;
        this.pressed = false;
        if (!this.drag && Math.hypot(e.x() - this.x0, e.y() - this.y0) <= 3)
            this.selectBody(this.pickBody(this.x0, this.y0));
        this.drag = false;
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (x >= this.split())
            this.scroll = Math.clamp(this.scroll - (int) Math.signum(dy), 0, Math.max(0, this.xs.length - this.rows()));
        else this.zoom = Math.clamp(this.zoom * Math.pow(1.5, dy), 0.5, 65536);
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        if (e.button() == 1) {
            this.reset(this.page);
            return true;
        }
        if (e.button() != 0) return false;
        if (e.y() < 32 && e.x() >= this.width - 60) {
            this.reset(Math.floorMod(this.page + (e.x() < this.width - 30 ? -1 : 1), this.data.charts().size()));
            return true;
        }
        int hit = -1;
        if (e.x() >= this.split()) {
            if (e.y() >= 51 && e.y() < 51 + 13 * this.rows()) hit = this.scroll + (int) (e.y() - 51) / 13;
        } else if (e.y() >= 32 && e.y() < this.height - 18) {
            this.pressed = true;
            this.drag = false;
            this.x0 = e.x();
            this.y0 = e.y();
            this.yaw0 = this.yaw;
            this.tilt0 = this.tilt;
            return true;
        }
        return this.selectBody(hit);
    }

    private boolean selectBody(int hit) {
        if (hit >= 0 && hit < this.xs.length) {
            this.selected = hit;
            this.follow = true;
            if (hit < this.scroll || hit >= this.scroll + this.rows()) this.scroll = Math.max(0, hit - this.rows() / 2);
        }
        return true;
    }
}
