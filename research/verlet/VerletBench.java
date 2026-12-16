import java.util.Arrays;
import java.util.Locale;

/** Single-threaded velocity Verlet; normalized units, G = 1. */
public final class VerletBench {
    static final double EPS2 = 1e-8;
    static volatile double[] published;
    final double[] p, v, a, mass;
    final boolean guard;

    VerletBench(int n, boolean guard) {
        this.guard = guard;
        mass = new double[n];
        p = new double[3*n];
        v = new double[p.length];
        a = new double[p.length];
        // Heavy central body and light satellites on slightly tilted rings.
        mass[0] = 1;
        for (int i = 1; i < n; i++) {
            mass[i] = 1e-9;
            double r = 1 + i * 0.01, theta = i * 2.399963229728653;
            double c = Math.cos(theta), s = Math.sin(theta);
            p[3*i] = r*c;
            p[3*i+1] = r*s;
            p[3*i+2] = 0.01*Math.sin(i);
            v[3*i] = -s/Math.sqrt(r);
            v[3*i+1] = c/Math.sqrt(r);
            v[3*i+2] = 0.001*c;
        }
        gravity(0);
    }

    // At the drift endpoint, reconstruct the segment backwards using vHalf.
    void gravity(double h) {
        Arrays.fill(a, 0);
        for (int i = 0; i < p.length; i += 3) {
            double mi = mass[i/3];
            for (int j = i+3; j < p.length; j += 3) {
                double mj = mass[j/3];
                double x = p[j]-p[i], y = p[j+1]-p[i+1], z = p[j+2]-p[i+2];
                if (guard) {
                    double dx = v[j]-v[i], dy = v[j+1]-v[i+1], dz = v[j+2]-v[i+2];
                    double vv = dx*dx+dy*dy+dz*dz;
                    double t = vv == 0 ? 0 : Math.clamp((x*dx+y*dy+z*dz)/vv, 0.0, h);
                    double u = x-t*dx, w = y-t*dy, q = z-t*dz;
                    double d2 = u*u+w*w+q*q;
                    double limit = 2500*h*h;
                    if (d2 <= 4e-10 || limit*vv > d2 || limit*(mi+mj) > d2*Math.sqrt(d2))
                        throw new ArithmeticException("Unsafe encounter: discard run");
                }
                double r2 = x*x+y*y+z*z+EPS2;
                double k = 1/(r2*Math.sqrt(r2));
                double ki = mj*k, kj = mi*k;
                a[i] += ki*x; a[i+1] += ki*y; a[i+2] += ki*z;
                a[j] -= kj*x; a[j+1] -= kj*y; a[j+2] -= kj*z;
            }
        }
    }

    void step(double h) {
        for (int i = 0; i < p.length; i++) {
            v[i] += 0.5*h*a[i];
            p[i] += h*v[i];
        }
        gravity(h);
        for (int i = 0; i < p.length; i++) v[i] += 0.5*h*a[i];
    }

    double energy() {
        double e = 0;
        for (int i = 0; i < p.length; i += 3) {
            for (int k = i; k < i+3; k++) e += 0.5*mass[i/3]*v[k]*v[k];
            for (int j = i+3; j < p.length; j += 3) {
                double r2 = EPS2;
                for (int k = 0; k < 3; k++) r2 += Math.pow(p[j+k]-p[i+k], 2);
                e -= mass[i/3]*mass[j/3]/Math.sqrt(r2);
            }
        }
        return e;
    }

    static void verify() {
        VerletBench b = new VerletBench(2, true);
        Arrays.fill(b.p, 0); Arrays.fill(b.v, 0);
        b.mass[1] = 1;
        b.p[0] = -0.5; b.p[3] = 0.5;
        double omega = Math.sqrt(2/Math.pow(1+EPS2, 1.5));
        b.v[1] = -omega/2; b.v[4] = omega/2;
        b.gravity(0);
        double start = b.energy(), max = 0, posError = 0;
        for (int i = 1; i <= 100_000; i++) {
            b.step(2*Math.PI/(1000*omega));
            max = Math.max(max, Math.abs(b.energy()/start-1));
            if (i == 1000) posError = Math.hypot(b.p[0]+0.5, b.p[1]);
        }
        if (!(max < 1e-4 && posError < 1e-4)) throw new AssertionError();
        System.out.printf("# energy100=%.4g position1=%.4g%n", max, posError);
    }

    void tick(int steps) {
        for (int i = 0; i < steps; i++) step(1e-5);
        double[] copy = Arrays.copyOf(p, p.length*2);
        System.arraycopy(v, 0, copy, p.length, v.length);
        published = copy;
    }

    static void measure(int n, boolean checked, int steps) {
        VerletBench b = new VerletBench(n, checked);
        long until = System.nanoTime()+150_000_000L;
        do { b.tick(steps); } while (System.nanoTime() < until);
        int count = Math.clamp(200_000_000L/(n*n*steps), 101, 10001);
        long[] times = new long[count];
        int over = 0;
        for (int i = 0; i < count; i++) {
            long t = System.nanoTime();
            b.tick(steps);
            times[i] = System.nanoTime()-t;
            if (times[i] > 2_000_000) over++;
        }
        if (!Double.isFinite(b.energy())) throw new AssertionError();
        Arrays.sort(times);
        System.out.printf("%d,%b,%d,%d,%.6f,%.6f,%.6f,%d%n", n, checked, steps, count,
            times[count/2]/1e6, times[count*95/100]/1e6, times[count*99/100]/1e6, over);
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        verify();
        System.out.println("n,guard,steps,samples,p50_ms,p95_ms,p99_ms,over2ms");
        for (int n : new int[]{3, 16, 32, 64, 128, 256, 512}) {
            measure(n, false, 10);
            measure(n, true, 10);
            measure(n, true, 32);
        }
    }
}
