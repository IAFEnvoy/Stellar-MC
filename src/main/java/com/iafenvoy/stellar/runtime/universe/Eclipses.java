package com.iafenvoy.stellar.runtime.universe;

import org.joml.Vector3d;

import java.awt.geom.Area;
import java.awt.geom.Path2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Intersect the actual square sky quads in a star's tangent plane. Input is farthest first.
 */
final class Eclipses {
    private Eclipses() {
    }

    static List<Point> apply(List<Point> points) {
        for (int i = 0; i < points.size(); i++) {
            Point star = points.get(i);
            if (!star.star()) continue;
            Basis source = null;
            Area shadow = null;
            for (int j = i + 1; j < points.size(); j++) {
                Point body = points.get(j);
                if (body.distance() >= star.distance()) continue;
                // Bounding spheres in direction space. No geometry allocations for ordinary frames.
                double x = star.x() - body.x(), y = star.y() - body.y(), z = star.z() - body.z();
                double reach = star.size() + body.size();
                if (x * x + y * y + z * z >= 2 * reach * reach) continue;
                if (source == null) source = new Basis(star);
                Area overlap = source.overlap(new Basis(body));
                if (overlap.isEmpty()) continue;
                if (!body.star()) points.set(j, body.shadow(body.coverage(), true));
                if (shadow == null) shadow = overlap;
                else shadow.add(overlap);
            }
            if (shadow != null) points.set(i, star.shadow(coverage(shadow), false));
        }
        return List.copyOf(points);
    }

    // Signed shoelace sum includes disjoint contours and subtracts holes. Unit square area is 4.
    private static double coverage(Area shadow) {
        double[] xy = new double[6];
        double x0 = 0, y0 = 0, x = 0, y = 0, twiceArea = 0;
        for (PathIterator it = shadow.getPathIterator(null); !it.isDone(); it.next()) {
            switch (it.currentSegment(xy)) {
                case PathIterator.SEG_MOVETO -> {
                    x0 = x = xy[0];
                    y0 = y = xy[1];
                }
                case PathIterator.SEG_LINETO -> {
                    twiceArea += x * xy[1] - y * xy[0];
                    x = xy[0];
                    y = xy[1];
                }
                case PathIterator.SEG_CLOSE -> twiceArea += x * y0 - y * x0;
                default -> throw new IllegalStateException("Unexpected curved eclipse boundary");
            }
        }
        return Math.clamp(Math.abs(twiceArea) / 8, 0, 1);
    }

    private static final class Basis {
        final Vector3d ray, u, v;
        final double size;

        Basis(Point p) {
            this.ray = new Vector3d(p.x(), p.y(), p.z());
            this.size = p.size();
            double az = Math.atan2(p.x(), p.z());
            double roll = p.orientation().map(Orientation::rotation).orElse(0F);
            double tilt = Math.acos(Math.clamp(p.y(), -1, 1));
            this.u = new Vector3d(1, 0, 0).rotateY(roll).rotateX(tilt).rotateY(az);
            this.v = new Vector3d(0, 0, 1).rotateY(roll).rotateX(tilt).rotateY(az);
        }

        Area overlap(Basis body) {
            List<Point2D.Double> polygon = List.of(new Point2D.Double(-1, -1), new Point2D.Double(1, -1), new Point2D.Double(1, 1), new Point2D.Double(-1, 1));
            // A ray hits the foreground square if both tangent components are within size * depth.
            for (Vector3d axis : List.of(body.u, body.v))
                for (int sign = -1; sign <= 1; sign += 2) {
                    Vector3d normal = new Vector3d(body.ray).mul(body.size).fma(sign, axis);
                    polygon = clip(polygon, normal.dot(this.u) * this.size, normal.dot(this.v) * this.size, normal.dot(this.ray));
                    if (polygon.size() < 3) return new Area();
                }
            Path2D.Double path = new Path2D.Double();
            path.moveTo(polygon.getFirst().x, polygon.getFirst().y);
            for (int i = 1; i < polygon.size(); i++) path.lineTo(polygon.get(i).x, polygon.get(i).y);
            path.closePath();
            return new Area(path);
        }

        private static List<Point2D.Double> clip(List<Point2D.Double> input, double a, double b, double c) {
            ArrayList<Point2D.Double> result = new ArrayList<>(8);
            Point2D.Double prev = input.getLast();
            double d = a * prev.x + b * prev.y + c;
            for (Point2D.Double next : input) {
                double e = a * next.x + b * next.y + c;
                if ((d >= 0) != (e >= 0)) {
                    double t = d / (d - e);
                    result.add(new Point2D.Double(prev.x + t * (next.x - prev.x), prev.y + t * (next.y - prev.y)));
                }
                if (e >= 0) result.add(next);
                prev = next;
                d = e;
            }
            return result;
        }
    }
}
