package dev.qtiers.mixin;

import dev.qtiers.QTiersConfig;
import dev.qtiers.TierDisplay;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 1.21.1 has no render states: tiers and the nametag lift are applied where the player's label is drawn. */
@Mixin(PlayerEntityRenderer.class)
public abstract class PlayerEntityRendererMixin {
    private static final String LABEL = "renderLabelIfPresent(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/text/Text;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;IF)V";

    @ModifyVariable(method = LABEL, at = @At("HEAD"), argsOnly = true)
    private Text qtiers$addTiers(Text text, AbstractClientPlayerEntity player) {
        return QTiersConfig.get().showInNametags ? TierDisplay.decorate(player.getUuid(), text) : text;
    }

    /** Lifts player nametags a little so the tiers sit clear of the head; undone at the end. */
    @Inject(method = LABEL, at = @At("HEAD"))
    private void qtiers$raise(AbstractClientPlayerEntity player, Text text, MatrixStack matrices, VertexConsumerProvider vertices, int light, float tickDelta, CallbackInfo ci) {
        QTiersConfig config = QTiersConfig.get();
        if (config.enabled && config.nametagHeight > 0) matrices.translate(0, config.nametagHeight, 0);
    }

    @Inject(method = LABEL, at = @At("RETURN"))
    private void qtiers$lower(AbstractClientPlayerEntity player, Text text, MatrixStack matrices, VertexConsumerProvider vertices, int light, float tickDelta, CallbackInfo ci) {
        QTiersConfig config = QTiersConfig.get();
        if (config.enabled && config.nametagHeight > 0) matrices.translate(0, -config.nametagHeight, 0);
    }
}
