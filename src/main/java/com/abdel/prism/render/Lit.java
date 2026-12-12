package com.abdel.prism.render;

import net.minecraft.util.math.Vec3d;

import java.util.List;

/**
 * Освещённые поверхности для реалистичной косметики: свет по нормали, мягкая тень,
 * контровой свет по краю и блик. Поверхности двусторонние, нормаль разворачивается к камере.
 */
public final class Lit {
    private static final Vec3d LIGHT = new Vec3d(0.35, 0.82, 0.45).normalize();

    private final Mesh mesh;
    private final Vec3d cam;
    private final float bright, ambient, spec;
    /** Доля собственного свечения: 0 обычный материал, 1 светится сам. */
    public float emissive;

    public Lit(Mesh mesh, float bright, float ambient, float spec) {
        this.mesh = mesh;
        this.cam = mesh.cam();
        this.bright = bright;
        this.ambient = ambient;
        this.spec = spec;
    }

    public Mesh mesh() { return mesh; }

    /** Видит ли камера сторону, в которую смотрит normal. */
    public boolean facesCamera(Vec3d normal, Vec3d point) {
        return normal.dotProduct(cam.subtract(point)) > 0;
    }

    /** Цвет точки с учётом света. rgb без альфы, результат ARGB. */
    public int color(int rgb, Vec3d normal, Vec3d point, float alpha, float gloss) {
        int a = (int) (Math.max(0f, Math.min(1f, alpha)) * 255);
        Vec3d view = cam.subtract(point);
        double length = view.length();
        if (length < 1.0e-6) return (a << 24) | (rgb & 0xFFFFFF);
        view = view.multiply(1 / length);
        double facing = normal.dotProduct(view);
        Vec3d n = facing < 0 ? normal.multiply(-1) : normal;

        double nl = n.dotProduct(LIGHT);
        double wrap = 0.5 + 0.5 * nl;
        double lambert = ambient + (1 - ambient) * (0.5 * Math.max(0, nl) + 0.5 * wrap * wrap);
        double k = lambert * bright;
        k = k * (1 - emissive) + emissive;

        double rim = Math.pow(1 - Math.min(1, Math.abs(facing)), 3) * 0.30 * bright;
        Vec3d half = LIGHT.add(view).normalize();
        double shine = Math.pow(Math.max(0, n.dotProduct(half)), 28) * spec * gloss * bright;
        double lift = Math.min(1, rim + shine);

        int r = channel((rgb >> 16) & 255, k, lift);
        int g = channel((rgb >> 8) & 255, k, lift);
        int b = channel(rgb & 255, k, lift);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int channel(int c, double k, double lift) {
        double v = c * k;
        v = v + (255 - v) * lift;
        return (int) Math.max(0, Math.min(255, v));
    }

    public void tri(Vec3d a, Vec3d b, Vec3d c, int rgb, float alpha, float gloss) {
        Vec3d n = b.subtract(a).crossProduct(c.subtract(a)).normalize();
        int col = color(rgb, n, a.add(b).add(c).multiply(1 / 3.0), alpha, gloss);
        mesh.tri(a, b, c, col, col, col);
    }

    /** Плоский четырёхугольник с одной нормалью. */
    public void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int rgb, float alpha, float gloss) {
        Vec3d n = b.subtract(a).crossProduct(d.subtract(a)).normalize();
        int col = color(rgb, n, a.add(b).add(c).add(d).multiply(0.25), alpha, gloss);
        mesh.quad(a, b, c, d, col, col, col, col);
    }

    /** Четырёхугольник с нормалью и цветом в каждой вершине (гладкая заливка). */
    public void smooth(Vec3d a, Vec3d b, Vec3d c, Vec3d d, Vec3d na, Vec3d nb, Vec3d nc, Vec3d nd,
                       int ra, int rb, int rc, int rd, float alpha, float gloss) {
        mesh.quad(a, b, c, d,
                color(ra, na, a, alpha, gloss), color(rb, nb, b, alpha, gloss),
                color(rc, nc, c, alpha, gloss), color(rd, nd, d, alpha, gloss));
    }

    /** Трубка вдоль точек. radius и rgb заданы для каждой точки. */
    public void tube(List<Vec3d> pts, double[] radius, int[] rgb, int sides, float gloss) {
        int n = pts.size();
        if (n < 2) return;
        Vec3d[][] ring = new Vec3d[n][sides], normal = new Vec3d[n][sides];
        Vec3d u = null;
        for (int i = 0; i < n; i++) {
            Vec3d t = (i == 0 ? pts.get(1).subtract(pts.get(0))
                    : i == n - 1 ? pts.get(i).subtract(pts.get(i - 1))
                    : pts.get(i + 1).subtract(pts.get(i - 1))).normalize();
            if (u == null) {
                u = t.crossProduct(Math.abs(t.y) > 0.9 ? new Vec3d(1, 0, 0) : new Vec3d(0, 1, 0)).normalize();
            } else {
                u = u.subtract(t.multiply(u.dotProduct(t))).normalize();
            }
            if (u.lengthSquared() < 1.0e-8) u = new Vec3d(1, 0, 0);
            Vec3d v = t.crossProduct(u);
            for (int s = 0; s < sides; s++) {
                double ang = Math.PI * 2 * s / sides;
                Vec3d dir = u.multiply(Math.cos(ang)).add(v.multiply(Math.sin(ang)));
                normal[i][s] = dir;
                ring[i][s] = pts.get(i).add(dir.multiply(radius[i]));
            }
        }
        for (int i = 0; i < n - 1; i++) {
            for (int s = 0; s < sides; s++) {
                int s2 = (s + 1) % sides;
                smooth(ring[i][s], ring[i][s2], ring[i + 1][s2], ring[i + 1][s],
                        normal[i][s], normal[i][s2], normal[i + 1][s2], normal[i + 1][s],
                        rgb[i], rgb[i], rgb[i + 1], rgb[i + 1], 1f, gloss);
            }
        }
        // закрываем кончик
        Vec3d last = pts.get(n - 1), prev = pts.get(n - 2);
        Vec3d tip = last.add(last.subtract(prev).normalize().multiply(radius[n - 1] * 0.9));
        for (int s = 0; s < sides; s++) {
            int s2 = (s + 1) % sides;
            Vec3d nn = normal[n - 1][s].add(normal[n - 1][s2]).add(last.subtract(prev).normalize()).normalize();
            int c0 = color(rgb[n - 1], nn, ring[n - 1][s], 1f, gloss);
            int c1 = color(rgb[n - 1], nn, tip, 1f, gloss);
            mesh.tri(ring[n - 1][s], ring[n - 1][s2], tip, c0, c0, c1);
        }
    }

    /** Шар (камни, застёжки). */
    public void sphere(Vec3d c, double r, int rgb, float gloss) {
        int lat = 5, lon = 8;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                Vec3d[] n = new Vec3d[4];
                Vec3d[] p = new Vec3d[4];
                int[][] corner = {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}};
                for (int k = 0; k < 4; k++) {
                    double phi = Math.PI * corner[k][0] / lat, theta = Math.PI * 2 * corner[k][1] / lon;
                    n[k] = new Vec3d(Math.sin(phi) * Math.cos(theta), Math.cos(phi), Math.sin(phi) * Math.sin(theta));
                    p[k] = c.add(n[k].multiply(r));
                }
                smooth(p[0], p[1], p[2], p[3], n[0], n[1], n[2], n[3], rgb, rgb, rgb, rgb, 1f, gloss);
            }
        }
    }
}
