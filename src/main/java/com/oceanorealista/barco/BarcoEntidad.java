package com.oceanorealista.barco;

import com.oceanorealista.ModContenido;
import com.oceanorealista.agua.Resortes;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionContainer;
import dev.ryanhcode.sable.sublevel.water_occlusion.WaterOcclusionRegion;
import dev.ryanhcode.sable.util.BoundedBitVolume3i;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

/** Aire, brechas e inundacion de un barco. Las posiciones son relativas al ensamblador. */
public class BarcoEntidad extends BlockEntity implements BlockEntitySubLevelActor {
    /** Huecos ordenados de abajo hacia arriba; los primeros "mojados" estan llenos. */
    public final List<BlockPos> huecos = new ArrayList<>();
    public int mojados;
    public final Resortes olas = new Resortes();
    private float agua;
    private int reloj, enviado = -1;
    private WaterOcclusionRegion seco;
    private boolean cambio = true;

    public BarcoEntidad(BlockPos pos, BlockState state) {
        super(ModContenido.BARCO.get(), pos, state);
    }

    public void definir(List<BlockPos> lista) {
        huecos.clear();
        huecos.addAll(lista);
        huecos.sort(Comparator.comparingInt(BlockPos::getY));
        setChanged();
    }

    private Vector3d enMundo(ServerSubLevel sub, BlockPos plot) {
        return sub.logicalPose().transformPosition(new Vector3d(plot.getX() + 0.5, plot.getY() + 0.5, plot.getZ() + 0.5));
    }

    private boolean libre(BlockPos plot) {
        return level.getBlockState(plot).getCollisionShape(level, plot).isEmpty();
    }

    /** Superficie del mar en un punto del mundo, o muy abajo si ahi no hay agua. */
    private double mar(Vector3d p) {
        double superficie = level.getSeaLevel() - 0.11;
        BlockPos bajo = BlockPos.containing(p.x, Math.min(p.y, superficie - 0.5), p.z);
        return level.getFluidState(bajo).is(FluidTags.WATER) ? superficie : -10000;
    }

    @Override
    public void sable$tick(ServerSubLevel sub) {
        if (huecos.isEmpty()) return;
        if (reloj++ % 5 == 0) {
            huecos.sort(Comparator.comparingDouble(h -> enMundo(sub, worldPosition.offset(h)).y));
        }
        Set<BlockPos> dentro = new HashSet<>();
        for (BlockPos h : huecos) dentro.add(worldPosition.offset(h));
        Set<BlockPos> vistas = new HashSet<>();
        double nivelInterior = mojados > 0
                ? enMundo(sub, worldPosition.offset(huecos.get(Math.min(mojados, huecos.size()) - 1))).y + 0.5 : -10000;

        for (BlockPos celda : dentro) {
            for (Direction d : Direction.values()) {
                BlockPos boca = celda.relative(d);
                if (dentro.contains(boca) || !libre(boca) || !vistas.add(boca) || !daAfuera(boca, dentro)) continue;
                Vector3d p = enMundo(sub, boca);
                double superficie = mar(p);
                double presion = superficie - Math.max(p.y, nivelInterior);
                if (presion > 0) agua += (float) (0.05 * Math.sqrt(presion));
            }
        }
        agua = Math.min(agua, huecos.size());
        mojados = (int) agua;
        if (mojados != enviado && reloj % 4 == 0) {
            enviado = mojados;
            cambio = true;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (cambio && reloj % 4 == 0) ocultarMar();
    }

    /** Un hueco abierto solo cuenta si comunica con algo que no sea este mismo compartimento. */
    private boolean daAfuera(BlockPos boca, Set<BlockPos> dentro) {
        for (Direction d : Direction.values()) {
            BlockPos n = boca.relative(d);
            if (!dentro.contains(n) && libre(n)) return true;
        }
        return false;
    }

    @Override
    public void sable$physicsTick(ServerSubLevel sub, RigidBodyHandle handle, double paso) {
        double total = 0, x = 0, y = 0, z = 0;
        for (int i = mojados; i < huecos.size(); i++) {
            BlockPos plot = worldPosition.offset(huecos.get(i));
            Vector3d p = enMundo(sub, plot);
            double sumergido = Math.max(0, Math.min(1, mar(p) - p.y + 0.5));
            if (sumergido <= 0 || !libre(plot)) continue;
            total += sumergido;
            x += (plot.getX() + 0.5) * sumergido;
            y += (plot.getY() + 0.5) * sumergido;
            z += (plot.getZ() + 0.5) * sumergido;
        }
        if (total <= 0) return;
        Vector3d arriba = sub.logicalPose().transformNormalInverse(new Vector3d(0, 10.5 * total * paso, 0), new Vector3d());
        handle.applyImpulseAtPoint(new Vector3d(x / total, y / total, z / total), arriba);
    }

    /** Evita que el mar normal se vea dentro de los compartimentos secos. */
    private void ocultarMar() {
        cambio = false;
        WaterOcclusionContainer<?> contenedor = WaterOcclusionContainer.getContainer(level);
        if (contenedor == null) return;
        quitarOclusion();
        List<BlockPos> secos = new ArrayList<>();
        for (int i = mojados; i < huecos.size(); i++) secos.add(worldPosition.offset(huecos.get(i)));
        if (!secos.isEmpty()) seco = contenedor.addRegion(BoundedBitVolume3i.fromBlocks(secos));
    }

    private void quitarOclusion() {
        if (seco == null || level == null) return;
        WaterOcclusionContainer<?> contenedor = WaterOcclusionContainer.getContainer(level);
        if (contenedor != null) contenedor.removeRegion(seco);
        seco = null;
    }

    public void tickCliente() {
        if (cambio) ocultarMar();
        if (mojados > 0 && mojados < huecos.size() && level.random.nextInt(3) == 0) {
            BlockPos h = huecos.get(mojados - 1);
            olas.salpicar(h.getX(), h.getZ(), 0.04F);
        }
        olas.actualizar();
    }

    @Override
    public void setRemoved() {
        quitarOclusion();
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putLongArray("huecos", huecos.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putFloat("agua", agua);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        huecos.clear();
        for (long p : tag.getLongArray("huecos")) huecos.add(BlockPos.of(p));
        agua = Math.min(tag.getFloat("agua"), huecos.size());
        mojados = (int) agua;
        cambio = true;
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registros) {
        return saveWithoutMetadata(registros);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
