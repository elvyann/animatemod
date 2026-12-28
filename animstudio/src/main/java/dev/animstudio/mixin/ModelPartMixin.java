package dev.animstudio.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.animstudio.PosedPart;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies our pose at the last moment, after vanilla and other mods have animated the part. */
@Mixin(value = ModelPart.class, priority = 1500)
public class ModelPartMixin implements PosedPart {
    @Unique
    private float[] animstudio$values;

    @Override
    public void animstudio$pose(float[] values) {
        animstudio$values = values;
    }

    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V", at = @At("HEAD"))
    private void animstudio$beforeRender(PoseStack poseStack, VertexConsumer vertices, int light, int overlay, int color, CallbackInfo ci) {
        animstudio$apply();
    }

    @Inject(method = "translateAndRotate", at = @At("HEAD"))
    private void animstudio$beforeTransform(PoseStack poseStack, CallbackInfo ci) {
        animstudio$apply();
    }

    @Unique
    private void animstudio$apply() {
        float[] v = animstudio$values;
        if (v == null) return;
        ModelPart part = (ModelPart) (Object) this;
        part.resetPose();
        part.xRot += (float) Math.toRadians(v[0]);
        part.yRot += (float) Math.toRadians(v[1]);
        part.zRot += (float) Math.toRadians(v[2]);
        part.x += v[3];
        part.y -= v[4]; // model space points down, the editor points up
        part.z += v[5];
    }
}
