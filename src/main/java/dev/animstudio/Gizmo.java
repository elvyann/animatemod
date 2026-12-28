package dev.animstudio;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Red/green/blue arrows and rings drawn over the selected part, like in 3D software. */
public class Gizmo {
    public static final int[] COLORS = {0xFFFF4040, 0xFF40FF40, 0xFF4080FF};
    private static final double SIZE = 0.45;

    private final Minecraft mc = Minecraft.getInstance();
    private int width, height;
    private Vec3 centre;
    private double scale, yaw;
    private final Vec3[] axes = new Vec3[3];

    /** World position of a part's pivot, or null if that entity is not loaded. */
    public Vec3 locate(Scene.Actor actor, String path, float[] values, float[] rootValues) {
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!entity.getUUID().equals(actor.uuid()) || !(entity instanceof LivingEntity living)) continue;
            float[] pivot = Poser.PIVOTS.getOrDefault(actor.uuid(), java.util.Map.of()).getOrDefault(path, new float[3]);
            yaw = Math.toRadians(180 - living.yBodyRot);
            scale = entity.getType().toString().contains("mannequin") ? 0.9375 : 1;
            double x = pivot[0] + values[3], y = pivot[1] - values[4], z = pivot[2] + values[5];
            if (!path.equals(Poser.ROOT)) {
                x += rootValues[3];
                y -= rootValues[4];
                z += rootValues[5];
            }
            Vec3 offset = new Vec3(-x / 16, 1.501 - y / 16, z / 16).scale(scale);
            return entity.position().add(turn(offset));
        }
        return null;
    }

    private Vec3 turn(Vec3 v) {
        double c = Math.cos(yaw), s = Math.sin(yaw);
        return new Vec3(v.x * c + v.z * s, v.y, -v.x * s + v.z * c);
    }

    /** Screen position of a world point, or null if it is behind the camera. */
    public double[] project(Vec3 point, int screenWidth, int screenHeight) {
        var player = mc.player;
        double yr = Math.toRadians(player.getYRot()), pr = Math.toRadians(player.getXRot());
        Vec3 forward = new Vec3(-Math.sin(yr) * Math.cos(pr), -Math.sin(pr), Math.cos(yr) * Math.cos(pr));
        Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
        Vec3 up = right.cross(forward);
        Vec3 d = point.subtract(player.getEyePosition());
        double depth = d.dot(forward);
        if (depth < 0.1) return null;
        double fov = mc.options.fov().get();
        if (player.getAbilities().flying) fov *= 1 + 0.1 * mc.options.fovEffectScale().get();
        double focal = screenHeight / 2.0 / Math.tan(Math.toRadians(fov) / 2);
        return new double[]{screenWidth / 2.0 + d.dot(right) / depth * focal, screenHeight / 2.0 - d.dot(up) / depth * focal};
    }

    /** Call every frame before drawing or clicking. */
    public boolean update(Scene.Actor actor, String part, int screenWidth, int screenHeight) {
        width = screenWidth;
        height = screenHeight;
        float[] v = values(actor, part);
        centre = locate(actor, part, v, values(actor, Poser.ROOT));
        if (centre == null) return false;
        double ry = Math.toRadians(v[1]), rz = Math.toRadians(v[2]);
        axes[2] = new Vec3(0, 0, 1);
        axes[1] = new Vec3(-Math.sin(rz), Math.cos(rz), 0);
        axes[0] = new Vec3(Math.cos(rz) * Math.cos(ry), Math.sin(rz) * Math.cos(ry), -Math.sin(ry));
        return true;
    }

    public static float[] values(Scene.Actor actor, String part) {
        Scene.Track track = actor.tracks.get(part);
        return track == null || track.keys.isEmpty() ? new float[6] : track.sample(Scene.time());
    }

    private Vec3 toWorld(Vec3 model) {
        return turn(new Vec3(-model.x, -model.y, model.z));
    }

    private List<double[]> line(int axis, boolean rotate) {
        List<double[]> points = new ArrayList<>();
        if (rotate) {
            Vec3 a = toWorld(axes[axis]).normalize();
            Vec3 b = a.cross(Math.abs(a.y) < 0.9 ? new Vec3(0, 1, 0) : new Vec3(1, 0, 0)).normalize();
            Vec3 c = a.cross(b);
            for (int i = 0; i <= 64; i++) {
                double t = Math.PI * 2 * i / 64;
                points.add(project(centre.add(b.scale(Math.cos(t) * SIZE)).add(c.scale(Math.sin(t) * SIZE)), width, height));
            }
        } else {
            Vec3 end = arrow(axis);
            for (int i = 0; i <= 24; i++) points.add(project(centre.add(end.scale(i / 24.0)), width, height));
        }
        return points;
    }

    /** Move arrows follow the channels: X, up, Z. */
    private Vec3 arrow(int axis) {
        Vec3 model = axis == 0 ? new Vec3(1, 0, 0) : axis == 1 ? new Vec3(0, -1, 0) : new Vec3(0, 0, 1);
        return toWorld(model).scale(SIZE * 1.3);
    }

    public void draw(GuiGraphicsExtractor g, boolean rotate, int highlight) {
        for (int axis = 0; axis < 3; axis++) {
            int color = axis == highlight ? 0xFFFFFF00 : COLORS[axis];
            List<double[]> points = line(axis, rotate);
            for (int i = 1; i < points.size(); i++) {
                double[] a = points.get(i - 1), b = points.get(i);
                if (a == null || b == null) continue;
                int steps = (int) Math.min(200, Math.max(1, Math.hypot(b[0] - a[0], b[1] - a[1])));
                for (int s = 0; s <= steps; s++) {
                    int x = (int) (a[0] + (b[0] - a[0]) * s / steps), y = (int) (a[1] + (b[1] - a[1]) * s / steps);
                    g.fill(x - 1, y - 1, x + 1, y + 1, color);
                }
            }
            double[] tip = points.get(points.size() - 1);
            if (!rotate && tip != null) g.fill((int) tip[0] - 3, (int) tip[1] - 3, (int) tip[0] + 4, (int) tip[1] + 4, color);
        }
    }

    /** The axis under the mouse, or -1. */
    public int pick(double mouseX, double mouseY, boolean rotate) {
        int best = -1;
        double distance = 6;
        for (int axis = 0; axis < 3; axis++) {
            List<double[]> points = line(axis, rotate);
            for (int i = rotate ? 0 : 6; i < points.size(); i++) {
                double[] p = points.get(i);
                if (p != null && Math.hypot(p[0] - mouseX, p[1] - mouseY) < distance) {
                    distance = Math.hypot(p[0] - mouseX, p[1] - mouseY);
                    best = axis;
                }
            }
        }
        return best;
    }

    /** How much the channel changes when the mouse moves: degrees for rings, model pixels for arrows. */
    public float drag(int axis, boolean rotate, double mouseX, double mouseY, double dx, double dy) {
        double[] c = project(centre, width, height);
        if (c == null) return 0;
        if (rotate) {
            double now = Math.atan2(mouseY - c[1], mouseX - c[0]);
            double before = Math.atan2(mouseY - dy - c[1], mouseX - dx - c[0]);
            double turned = Math.toDegrees(Math.atan2(Math.sin(now - before), Math.cos(now - before)));
            boolean facing = toWorld(axes[axis]).dot(mc.player.getEyePosition().subtract(centre)) > 0;
            return (float) (facing ? -turned : turned);
        }
        Vec3 end = arrow(axis);
        double[] e = project(centre.add(end), width, height);
        if (e == null) return 0;
        double sx = e[0] - c[0], sy = e[1] - c[1], squared = Math.max(100, sx * sx + sy * sy);
        return (float) ((dx * sx + dy * sy) / squared * end.length() * 16 / scale);
    }
}
