package dev.animstudio;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;

public class EditorScreen extends Screen {
    private static final String[] CHANNELS = {"Turn X", "Turn Y", "Turn Z", "Move X", "Move up", "Move Z"};
    private static final int ROW = 11, LIST_TOP = 48, LABEL_W = 90;
    private static int actorIndex = 0;
    private static String part = Poser.ROOT;

    private final Entity target;
    private EditBox skinName;
    private int partScroll = 0, trackScroll = 0;
    private int dragChannel = -1, dragKey = -1;
    private boolean scrubbing = false;
    private double dragRemainder = 0;
    private String message = "";

    public EditorScreen(Entity target) {
        super(Component.literal("Anim Studio"));
        this.target = target;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /** No blur, so you can see your actors while posing them. */
    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
    }

    @Override
    protected void init() {
        skinName = new EditBox(font, 4, 4, 90, 16, Component.literal("Skin name"));
        skinName.setMaxLength(16);
        skinName.setValue(minecraft.player.getGameProfile().name());
        addRenderableWidget(skinName);

        int x = 96;
        x = button("Summon", x, 4, 48, this::summon);
        x = button("Add aimed", x, 4, 60, () -> add(target));
        x = button("Add near", x, 4, 54, this::addNear);
        x = button("Remove", x, 4, 46, this::removeActor);

        x = 4;
        int y = height - 112;
        x = button("Play/Stop", x, y, 56, Scene::togglePlay);
        x = button("Loop", x, y, 34, () -> {
            Scene.current.loop = !Scene.current.loop;
            message = "Loop " + (Scene.current.loop ? "on" : "off");
        });
        x = button("Len -", x, y, 34, () -> resize(-20));
        x = button("Len +", x, y, 34, () -> resize(20));
        x = button("+Key", x, y, 32, this::addKey);
        x = button("-Key", x, y, 32, this::deleteKey);
        x = button("Save", x, y, 32, () -> message = Scene.save() ? "Saved" : "Save failed");
        x = button("Load", x, y, 32, () -> message = Scene.load() ? "Loaded" : "Nothing to load");
    }

    private int button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 16).build());
        return x + w + 2;
    }

    // ---- actions ----

    private void summon() {
        String name = skinName.getValue().trim();
        if (!name.matches("[A-Za-z0-9_]{1,16}")) {
            message = "Type a valid player name";
            return;
        }
        float yaw = minecraft.player.getYRot() + 180;
        minecraft.player.connection.sendCommand("execute at @s rotated ~ 0 run summon minecraft:mannequin ^ ^ ^3 "
                + "{profile:\"" + name + "\",immovable:1b,hide_description:1b,Rotation:[" + yaw + "f,0f]}");
        message = "Summoned. Close, aim at it, press K, then Add aimed";
    }

    private void add(Entity entity) {
        if (!(entity instanceof LivingEntity)) {
            message = "Aim at a mannequin or mob before pressing K";
            return;
        }
        if (Scene.current.find(entity.getUUID()) != null) return;
        Scene.Actor actor = new Scene.Actor();
        actor.id = entity.getUUID().toString();
        actor.name = entity.getName().getString();
        Scene.current.actors.add(actor);
        actorIndex = Scene.current.actors.size() - 1;
    }

    private void addNear() {
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity != minecraft.player && entity instanceof LivingEntity && entity.distanceTo(minecraft.player) < 12) {
                add(entity);
            }
        }
    }

    private void removeActor() {
        Scene.Actor actor = actor();
        if (actor != null) Scene.current.actors.remove(actor);
        actorIndex = 0;
    }

    private void resize(int by) {
        Scene.current.length = Math.max(20, Math.min(2400, Scene.current.length + by));
        Scene.seek((int) Scene.playhead);
    }

    /** The selected actor, plus every grouped actor if the selected one is grouped. */
    private List<Scene.Actor> edited() {
        Scene.Actor selected = actor();
        List<Scene.Actor> out = new ArrayList<>();
        if (selected == null) return out;
        out.add(selected);
        if (selected.grouped) {
            for (Scene.Actor other : Scene.current.actors) if (other.grouped && other != selected) out.add(other);
        }
        return out;
    }

    private float[] keyAtPlayhead(Scene.Actor actor) {
        int tick = Math.round(Scene.time());
        Scene.seek(tick);
        Scene.Track track = actor.tracks.computeIfAbsent(part, p -> new Scene.Track());
        return track.keys.computeIfAbsent(tick, t -> track.sample(t));
    }

    private void addKey() {
        edited().forEach(this::keyAtPlayhead);
    }

    private void deleteKey() {
        int tick = Math.round(Scene.time());
        for (Scene.Actor actor : edited()) {
            Scene.Track track = actor.tracks.get(part);
            if (track == null) continue;
            track.keys.remove(tick);
            if (track.keys.isEmpty()) actor.tracks.remove(part);
        }
    }

    private void change(int channel, float by) {
        for (Scene.Actor actor : edited()) keyAtPlayhead(actor)[channel] += by;
    }

    // ---- lookups ----

    private Scene.Actor actor() {
        List<Scene.Actor> actors = Scene.current.actors;
        if (actors.isEmpty()) return null;
        actorIndex = Math.min(actorIndex, actors.size() - 1);
        return actors.get(actorIndex);
    }

    private List<String> parts() {
        Scene.Actor actor = actor();
        if (actor == null) return List.of();
        return Poser.PARTS.getOrDefault(actor.uuid(), List.of(Poser.ROOT));
    }

    private int listRows() {
        return Math.max(1, (height - 116 - LIST_TOP) / ROW);
    }

    private int trackTop() {
        return height - 80;
    }

    private int trackRows() {
        return 6;
    }

    private List<String> trackNames() {
        List<String> names = new ArrayList<>();
        Scene.Actor actor = actor();
        if (actor == null) return names;
        names.addAll(actor.tracks.keySet());
        if (!names.contains(part)) names.add(part);
        return names;
    }

    private int xOfTick(float tick) {
        return LABEL_W + Math.round(tick / Scene.current.length * (width - LABEL_W - 8));
    }

    private int tickOfX(double x) {
        double t = (x - LABEL_W) / (width - LABEL_W - 8) * Scene.current.length;
        return (int) Math.max(0, Math.min(Scene.current.length, Math.round(t)));
    }

    // ---- drawing ----

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        g.fill(0, 24, 204, height - 116, 0x90000000);
        g.text(font, "Actors (* = group)", 4, 36, 0xFFFFFF55);
        g.text(font, "Parts", 108, 36, 0xFFFFFF55);
        g.text(font, message, 4, 26, 0xFFAAFFAA);

        List<Scene.Actor> actors = Scene.current.actors;
        actor();
        for (int i = 0; i < Math.min(actors.size(), listRows()); i++) {
            Scene.Actor a = actors.get(i);
            int y = LIST_TOP + i * ROW;
            g.text(font, a.grouped ? "*" : "o", 4, y, 0xFFFFAA00);
            g.text(font, font.plainSubstrByWidth((i + 1) + " " + a.name, 88), 14, y, i == actorIndex ? 0xFF55FFFF : 0xFFFFFFFF);
        }

        List<String> parts = parts();
        for (int i = 0; i < listRows() && i + partScroll < parts.size(); i++) {
            String p = parts.get(i + partScroll);
            g.text(font, font.plainSubstrByWidth(p, 94), 108, LIST_TOP + i * ROW, p.equals(part) ? 0xFF55FFFF : 0xFFFFFFFF);
        }

        int px = width - 130;
        g.fill(px - 4, 24, width, 130, 0x90000000);
        g.text(font, "Drag left/right", px, 30, 0xFFFFFF55);
        Scene.Actor selected = actor();
        Scene.Track track = selected == null ? null : selected.tracks.get(part);
        float[] v = track == null ? new float[6] : track.sample(Scene.time());
        for (int i = 0; i < 6; i++) {
            int y = 44 + i * 14;
            g.fill(px, y - 2, width - 4, y + 10, 0xA0333355);
            g.text(font, CHANNELS[i] + ": " + String.format("%.1f", v[i]), px + 4, y, 0xFFFFFFFF);
        }

        g.fill(0, height - 94, width, height, 0xB0000000);
        g.text(font, String.format("%.1fs / %.1fs", Scene.time() / 20, Scene.current.length / 20f), 4, height - 92, 0xFFFFFFFF);
        for (int t = 0; t <= Scene.current.length; t += 20) {
            g.fill(xOfTick(t), height - 92, xOfTick(t) + 1, height, 0x60FFFFFF);
        }
        List<String> names = trackNames();
        for (int i = 0; i < trackRows() && i + trackScroll < names.size(); i++) {
            String name = names.get(i + trackScroll);
            int y = trackTop() + i * 13;
            g.text(font, font.plainSubstrByWidth(name, LABEL_W - 6), 4, y, name.equals(part) ? 0xFF55FFFF : 0xFFCCCCCC);
            Scene.Track t = selected.tracks.get(name);
            if (t == null) continue;
            for (int tick : t.keys.keySet()) {
                int x = xOfTick(tick);
                g.fill(x - 2, y + 1, x + 3, y + 7, 0xFFFFAA00);
            }
        }
        g.fill(xOfTick(Scene.time()), height - 94, xOfTick(Scene.time()) + 1, height, 0xFFFF5555);

        super.extractRenderState(g, mouseX, mouseY, delta);
    }

    // ---- input ----

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        setFocused(null);
        double x = event.x(), y = event.y();

        if (y >= height - 94) {
            int row = (int) Math.floor((y - trackTop()) / 13);
            List<String> names = trackNames();
            if (row >= 0 && row < trackRows() && row + trackScroll < names.size()) {
                part = names.get(row + trackScroll);
            }
            if (x >= LABEL_W - 3) {
                int tick = tickOfX(x);
                dragKey = -1;
                Scene.Actor a = actor();
                Scene.Track t = a == null || row < 0 ? null : a.tracks.get(part);
                if (t != null) {
                    for (int k : t.keys.keySet()) if (Math.abs(xOfTick(k) - x) <= 3) dragKey = k;
                }
                Scene.seek(dragKey >= 0 ? dragKey : tick);
                scrubbing = true;
            }
            return true;
        }

        if (x >= width - 130 && y >= 42 && y < 126 && actor() != null) {
            dragChannel = Math.min(5, (int) ((y - 42) / 14));
            dragRemainder = 0;
            return true;
        }

        if (x < 204 && y >= LIST_TOP && y < LIST_TOP + listRows() * ROW) {
            int row = (int) ((y - LIST_TOP) / ROW);
            if (x < 104 && row < Scene.current.actors.size()) {
                if (x < 13) {
                    Scene.Actor a = Scene.current.actors.get(row);
                    a.grouped = !a.grouped;
                } else {
                    actorIndex = row;
                    partScroll = 0;
                    trackScroll = 0;
                }
            } else if (x >= 104 && row + partScroll < parts().size()) {
                part = parts().get(row + partScroll);
            }
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragChannel >= 0) {
            // turning: 1 degree per pixel, moving: 1 model pixel per 4 screen pixels
            dragRemainder += dx * (dragChannel < 3 ? 1 : 0.25);
            float step = (float) (long) dragRemainder;
            if (step != 0) {
                change(dragChannel, step);
                dragRemainder -= step;
            }
            return true;
        }
        if (scrubbing) {
            int tick = tickOfX(event.x());
            if (dragKey >= 0 && tick != dragKey) {
                for (Scene.Actor a : edited()) {
                    Scene.Track t = a.tracks.get(part);
                    // never overwrite another keyframe while dragging past it
                    if (t == null || !t.keys.containsKey(dragKey) || t.keys.containsKey(tick)) continue;
                    t.keys.put(tick, t.keys.remove(dragKey));
                }
                Scene.Track own = actor().tracks.get(part);
                if (own != null && own.keys.containsKey(tick)) dragKey = tick;
            }
            Scene.seek(tick);
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        dragChannel = -1;
        dragKey = -1;
        scrubbing = false;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int by = scrollY > 0 ? -1 : 1;
        if (y >= height - 94) {
            trackScroll = Math.max(0, Math.min(trackNames().size() - 1, trackScroll + by));
        } else {
            partScroll = Math.max(0, Math.min(parts().size() - 1, partScroll + by));
        }
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_SPACE && !skinName.isFocused()) {
            Scene.togglePlay();
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        Scene.save();
        super.onClose();
    }
}
