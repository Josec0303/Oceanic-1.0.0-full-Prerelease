package com.oceanorealista;

import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;

/** Agua Realista en reposo: se une con el agua normal sin paredes entre ellas. */
public class AguaQuieta extends BaseFlowingFluid.Source {
    public AguaQuieta(Properties propiedades) {
        super(propiedades);
    }

    @Override
    public boolean isSame(Fluid otro) {
        return super.isSame(otro) || otro == Fluids.WATER || otro == Fluids.FLOWING_WATER;
    }
}
