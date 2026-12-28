package dev.animstudio;

import com.google.gson.Gson;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import net.fabricmc.loader.api.FabricLoader;

/** All actors share one timeline, so they always play together. Times are in ticks (20 per second). */
public class Scene {
    public static Scene current = new Scene();
    public static float playhead = 0;
    private static boolean playing = false;
    private static long startNanos;

    public int length = 100;
    public boolean loop = true;
    public List<Actor> actors = new ArrayList<>();

    public static class Actor {
        public String id;
        public String name;
        public boolean grouped;
        public Map<String, Track> tracks = new LinkedHashMap<>();

        public UUID uuid() { return UUID.fromString(id); }
    }

    public static class Track {
        /** tick -> {rotX, rotY, rotZ, moveX, moveY, moveZ} */
        public TreeMap<Integer, float[]> keys = new TreeMap<>();

        public float[] sample(float time) {
            if (keys.isEmpty()) return new float[6];
            Map.Entry<Integer, float[]> a = keys.floorEntry((int) Math.floor(time));
            Map.Entry<Integer, float[]> b = keys.higherEntry((int) Math.floor(time));
            if (a == null) return b.getValue().clone();
            if (b == null) return a.getValue().clone();
            float t = (time - a.getKey()) / (b.getKey() - a.getKey());
            float[] out = new float[6];
            for (int i = 0; i < 6; i++) out[i] = a.getValue()[i] + (b.getValue()[i] - a.getValue()[i]) * t;
            return out;
        }
    }

    public Actor find(UUID uuid) {
        String id = uuid.toString();
        for (Actor actor : actors) if (actor.id.equals(id)) return actor;
        return null;
    }

    public static boolean isPlaying() {
        time();
        return playing;
    }

    public static void togglePlay() {
        if (playing) {
            playhead = Math.round(time());
            playing = false;
        } else {
            if (playhead >= current.length) playhead = 0;
            startNanos = System.nanoTime() - (long) (playhead * 50_000_000L);
            playing = true;
        }
    }

    public static void seek(int tick) {
        playing = false;
        playhead = Math.max(0, Math.min(current.length, tick));
    }

    public static float time() {
        if (!playing) return playhead;
        float t = (System.nanoTime() - startNanos) / 50_000_000f;
        if (t <= current.length) return t;
        if (current.loop) return t % current.length;
        playing = false;
        playhead = current.length;
        return playhead;
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("animstudio").resolve("scene.json");
    }

    public static boolean save() {
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), new Gson().toJson(current));
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean load() {
        try {
            Scene loaded = new Gson().fromJson(Files.readString(file()), Scene.class);
            if (loaded == null) return false;
            current = loaded;
            seek(0);
            return true;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
