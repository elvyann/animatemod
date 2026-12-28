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

    /** Where each part rotates, in model pixels. Used to place the 3D handles. */
    public static final Map<UUID, Map<String, float[]>> PIVOTS = new HashMap<>();

    public static void remember(Model<?> model, Object state) {
        UUID id = idOf(state);
        if (id == null || PARTS.containsKey(id)) return;
        List<String> names = new ArrayList<>();
        Map<String, float[]> pivots = new HashMap<>();
        names.add(ROOT);
        pivots.put(ROOT, new float[3]);
        collect(model.root(), "", new float[3], names, pivots);
        PARTS.put(id, names);
        PIVOTS.put(id, pivots);
    }

    private static void collect(ModelPart part, String prefix, float[] at, List<String> out, Map<String, float[]> pivots) {
        ((ModelPartAccessor) (Object) part).animstudio$children().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(e -> {
                    String path = prefix + e.getKey();
                    var pose = e.getValue().getInitialPose();
                    float[] here = {at[0] + pose.x(), at[1] + pose.y(), at[2] + pose.z()};
                    out.add(path);
                    pivots.put(path, here);
                    collect(e.getValue(), path + "/", here, out, pivots);
                });
    }

    public static void apply(Model<?> model, Object state) {
        UUID id = idOf(state);
        if (id == null) return;
        clear(model.root()); // models are shared between entities
        Scene.Actor actor = Scene.current.find(id);
        if (actor == null) return;
        useVanillaModel(id, true);
        float time = Scene.time();
        for (Map.Entry<String, Scene.Track> entry : actor.tracks.entrySet()) {
            if (entry.getValue().keys.isEmpty()) continue;
            ModelPart part = resolve(model.root(), entry.getKey());
            if (part != null) ((PosedPart) (Object) part).animstudio$pose(entry.getValue().sample(time));
        }
    }

    public static void clear(ModelPart part) {
        ((PosedPart) (Object) part).animstudio$pose(null);
        ((ModelPartAccessor) (Object) part).animstudio$children().values().forEach(Poser::clear);
    }

    /**
     * Entity Model Features can replace the player model with its own pieces, which do not follow our pose.
     * Actors use the vanilla model instead. Reflection, so EMF stays optional.
     */
    @SuppressWarnings("unchecked")
    public static void useVanillaModel(UUID id, boolean vanilla) {
        try {
            Set<UUID> set = (Set<UUID>) Class.forName("traben.entity_model_features.models.animation.state.EMFState")
                    .getField("entitiesToForceVanillaModel").get(null);
            if (vanilla) set.add(id);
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
