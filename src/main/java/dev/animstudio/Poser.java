package dev.animstudio;

import dev.animstudio.mixin.ModelPartAccessor;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;

public final class Poser {
    public static final RenderStateDataKey<UUID> ENTITY_ID = RenderStateDataKey.create(() -> "animstudio entity id");

    /** Name of the track that moves the whole model. */
    public static final String ROOT = "whole_body";

    /** Part names seen on each rendered entity, used to fill the editor's part list. */
    public static final Map<UUID, List<String>> PARTS = new HashMap<>();

    public static void remember(Model<?> model, Object state) {
        UUID id = idOf(state);
        if (id == null || PARTS.containsKey(id)) return;
        List<String> names = new ArrayList<>();
        names.add(ROOT);
        collect(model.root(), "", names);
        PARTS.put(id, names);
    }

    private static void collect(ModelPart part, String prefix, List<String> out) {
        ((ModelPartAccessor) (Object) part).animstudio$children().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    String path = prefix + e.getKey();
                    out.add(path);
                    collect(e.getValue(), path + "/", out);
                });
    }

    public static void apply(Model<?> model, Object state) {
        UUID id = idOf(state);
        if (id == null) return;
        Scene.Actor actor = Scene.current.find(id);
        if (actor == null) return;
        if (actor.tracks.values().stream().anyMatch(t -> !t.keys.isEmpty())) setEmfPaused(id, true);
        float time = Scene.time();
        for (Map.Entry<String, Scene.Track> entry : actor.tracks.entrySet()) {
            if (entry.getValue().keys.isEmpty()) continue;
            ModelPart part = resolve(model.root(), entry.getKey());
            if (part == null) continue;
            float[] v = entry.getValue().sample(time);
            part.resetPose();
            part.xRot += (float) Math.toRadians(v[0]);
            part.yRot += (float) Math.toRadians(v[1]);
            part.zRot += (float) Math.toRadians(v[2]);
            part.x += v[3];
            part.y -= v[4]; // model space points down, the editor points up
            part.z += v[5];
        }
    }

    /**
     * Entity Model Features animates models just before drawing, which would overwrite our pose.
     * Pause it for our actors only. Reflection, so EMF stays optional.
     */
    @SuppressWarnings("unchecked")
    public static void setEmfPaused(UUID id, boolean paused) {
        try {
            Set<UUID> set = (Set<UUID>) Class.forName("traben.entity_model_features.utils.EMFAnimationPauseHandler")
                    .getField("entitiesPaused").get(null);
            if (paused) set.add(id);
            else set.remove(id);
        } catch (ReflectiveOperationException ignored) {
            // EMF is not installed
        }
    }

    private static ModelPart resolve(ModelPart root, String path) {
        if (path.equals(ROOT)) return root;
        ModelPart part = root;
        for (String name : path.split("/")) {
            part = ((ModelPartAccessor) (Object) part).animstudio$children().get(name);
            if (part == null) return null;
        }
        return part;
    }

    private static UUID idOf(Object state) {
        return state instanceof FabricRenderState fabric ? fabric.getData(ENTITY_ID) : null;
    }
}
