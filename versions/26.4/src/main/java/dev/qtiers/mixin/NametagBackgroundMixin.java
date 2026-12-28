package dev.qtiers.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.qtiers.QTiersConfig;
import net.minecraft.client.renderer.state.OptionsRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(OptionsRenderState.class)
public abstract class NametagBackgroundMixin {
    /** Nametags are what ask for this opacity with a 0.25 fallback. */
    @ModifyReturnValue(method = "getBackgroundOpacity", at = @At("RETURN"))
    private float qtiers$nametagBackground(float original, float fallback) {
        QTiersConfig config = QTiersConfig.get();
        if (!config.enabled || !config.customNametagBackground || fallback != 0.25F) return original;
        return config.nametagOpacity / 100F;
    }
}
