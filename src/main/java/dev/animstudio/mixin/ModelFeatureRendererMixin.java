package dev.animstudio.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import dev.animstudio.Poser;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelFeatureRenderer.class)
public class ModelFeatureRendererMixin {
    /** Runs for the body and also for armor and other layers, right before drawing. */
    @Inject(method = "prepareModel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/Model;setupAnim(Ljava/lang/Object;)V", shift = At.Shift.AFTER))
    private <S> void animstudio$pose(CallbackInfo ci, @Local(argsOnly = true) ModelFeatureRenderer.Submit<S> submit) {
        Poser.apply(submit.model(), submit.state());
    }

    @Inject(method = "prepareModel", at = @At("TAIL"))
    private <S> void animstudio$done(CallbackInfo ci, @Local(argsOnly = true) ModelFeatureRenderer.Submit<S> submit) {
        Poser.clear(submit.model().root());
    }
}
