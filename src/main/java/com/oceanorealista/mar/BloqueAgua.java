package com.oceanorealista.mar;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

public class BloqueAgua extends LiquidBlock {
    public BloqueAgua(FlowingFluid fluido, Properties propiedades) {
        super(fluido, propiedades);
    }

    @Override
    protected void onPlace(BlockState estado, Level level, BlockPos pos, BlockState anterior, boolean movido) {
        if (!ConversorMar.convirtiendo) super.onPlace(estado, level, pos, anterior, movido);
    }
}
