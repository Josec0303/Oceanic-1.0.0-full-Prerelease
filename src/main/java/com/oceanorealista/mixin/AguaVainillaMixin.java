package com.oceanorealista.mixin;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oceanorealista.client.MarOculto;
import net.minecraft.client.renderer.block.LiquidBlockRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LiquidBlockRenderer.class)
public class AguaVainillaMixin {
    @Inject(method = "tesselate", at = @At("HEAD"), cancellable = true)
    private void oceanorealista$ocultar(BlockAndTintGetter nivel, BlockPos pos, VertexConsumer buffer,
            BlockState bloque, FluidState fluido, CallbackInfo ci) {
        if (fluido.is(FluidTags.WATER) && MarOculto.oculta(pos)) ci.cancel();
    }
}
