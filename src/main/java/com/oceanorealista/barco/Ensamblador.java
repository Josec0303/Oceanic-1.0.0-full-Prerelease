package com.oceanorealista.barco;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public class Ensamblador extends Block implements EntityBlock {
    private static final int MAXIMO = 4000;

    public Ensamblador(Properties propiedades) { super(propiedades); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new BarcoEntidad(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> tipo) {
        if (!level.isClientSide) return null;
        return (l, p, s, be) -> { if (be instanceof BarcoEntidad barco) barco.tickCliente(); };
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity quien, ItemStack pila) {
        if (level instanceof ServerLevel servidor && Sable.HELPER.getContaining(level, pos) == null) {
            if (Colocados.de(servidor).contiene(pos.below())) {
                servidor.scheduleTick(pos, this, 2);
            } else if (quien instanceof Player jugador) {
                jugador.displayClientMessage(Component.literal("Ponlo sobre un bloque colocado por un jugador"), true);
            }
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos origen, RandomSource azar) {
        Colocados colocados = Colocados.de(level);
        Set<BlockPos> bloques = new HashSet<>();
        ArrayDeque<BlockPos> cola = new ArrayDeque<>();
        bloques.add(origen);
        cola.add(origen);
        while (!cola.isEmpty()) {
            BlockPos p = cola.poll();
            for (BlockPos v : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (!colocados.contiene(v) || level.getBlockState(v).isAir() || bloques.contains(v)) continue;
                BlockPos fijo = v.immutable();
                bloques.add(fijo);
                cola.add(fijo);
            }
            if (bloques.size() > MAXIMO) return;
        }

        int x0 = origen.getX(), y0 = origen.getY(), z0 = origen.getZ(), x1 = x0, y1 = y0, z1 = z0;
        for (BlockPos p : bloques) {
            x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX());
            y0 = Math.min(y0, p.getY()); y1 = Math.max(y1, p.getY());
            z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ());
        }
        if ((long) (x1 - x0 + 3) * (y1 - y0 + 3) * (z1 - z0 + 3) > 100_000) return;

        List<BlockPos> huecos = new ArrayList<>();
        for (Compartimentos.C c : Compartimentos.buscar(
                q -> {
                    BlockPos p = new BlockPos(q.x(), q.y(), q.z());
                    return bloques.contains(p) && !level.getBlockState(p).getCollisionShape(level, p).isEmpty();
                },
                new Compartimentos.C(x0, y0, z0), new Compartimentos.C(x1, y1, z1))) {
            huecos.add(new BlockPos(c.x() - origen.getX(), c.y() - origen.getY(), c.z() - origen.getZ()));
        }
        if (level.getBlockEntity(origen) instanceof BarcoEntidad barco) barco.definir(huecos);

        for (BlockPos p : bloques) colocados.bloques.remove(p.asLong());
        colocados.setDirty();
        SubLevelAssemblyHelper.assembleBlocks(level, origen, bloques, new BoundingBox3i(x0, y0, z0, x1, y1, z1));
    }
}
