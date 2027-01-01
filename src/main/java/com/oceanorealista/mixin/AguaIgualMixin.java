package com.oceanorealista.mixin;

import com.oceanorealista.ModContenido;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.WaterFluid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WaterFluid.class)
public class AguaIgualMixin {
    @Inject(method = "isSame", at = @At("HEAD"), cancellable = true)
    private void oceanorealista$mismaAgua(Fluid otro, CallbackInfoReturnable<Boolean> cir) {
        if (otro == ModContenido.QUIETA.get() || otro == ModContenido.CORRIENTE.get()) cir.setReturnValue(true);
    }
}
