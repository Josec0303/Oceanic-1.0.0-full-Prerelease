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
    /** Solo en el cliente: barcos cargados, para no dibujar mar dentro de ellos. */
    public static final Set<BarcoEntidad> EN_CLIENTE = new HashSet<>();

    public final List<BlockPos> huecos = new ArrayList<>();
    public final Set<BlockPos> llenos = new HashSet<>();
    public final Resortes olas = new Resortes();
    private final List<List<BlockPos>> compartimentos = new ArrayList<>();
    private float[] agua = new float[0];
    private int reloj;
    private WaterOcclusionRegion seco;
    private boolean cambio = true;

    public BarcoEntidad(BlockPos pos, BlockState state) {
        super(ModContenido.BARCO.get(), pos, state);
    }

    public void definir(List<BlockPos> lista) {
        huecos.clear();
        huecos.addAll(lista);
        agrupar(new int[0]);
        setChanged();
    }

    /** Cada habitacion del casco guarda su propia agua. */
    private void agrupar(int[] guardada) {
        huecos.sort(Comparator.comparingLong(BlockPos::asLong));
        compartimentos.clear();
        Set<BlockPos> libres = new HashSet<>(huecos);
        for (BlockPos inicio : huecos) {
            if (!libres.remove(inicio)) continue;
            List<BlockPos> sala = new ArrayList<>();
            sala.add(inicio);
            for (int i = 0; i < sala.size(); i++) {
                for (Direction d : Direction.values()) {
                    BlockPos n = sala.get(i).relative(d);
                    if (libres.remove(n)) sala.add(n);
                }
            }
            compartimentos.add(sala);
        }
        agua = new float[compartimentos.size()];
        for (int i = 0; i < agua.length && i < guardada.length; i++) agua[i] = guardada[i] / 1000.0F;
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
        if (huecos.isEmpty() || ++reloj % 2 != 0) return;
        Set<BlockPos> dentro = new HashSet<>();
        for (BlockPos h : huecos) dentro.add(worldPosition.offset(h));
        Set<BlockPos> ahora = new HashSet<>();

        for (int c = 0; c < compartimentos.size(); c++) {
            List<BlockPos> sala = compartimentos.get(c);
            sala.sort(Comparator.comparingDouble(h -> enMundo(sub, worldPosition.offset(h)).y));
            int n = (int) agua[c];
            double nivel = n > 0 ? enMundo(sub, worldPosition.offset(sala.get(Math.min(n, sala.size()) - 1))).y + 0.5 : -10000;
            Set<BlockPos> vistas = new HashSet<>();
            float entra = 0;
            for (BlockPos h : sala) {
                BlockPos celda = worldPosition.offset(h);
                for (Direction d : Direction.values()) {
                    BlockPos boca = celda.relative(d);
                    if (dentro.contains(boca) || !libre(boca) || !vistas.add(boca) || !daAfuera(boca, dentro)) continue;
                    Vector3d p = enMundo(sub, boca);
                    double presion = mar(p) - Math.max(p.y, nivel);
                    if (presion > 0) {
                        entra += (float) (0.08 * Math.sqrt(presion));
                        if (level instanceof net.minecraft.server.level.ServerLevel servidor && level.random.nextInt(4) == 0) {
                            servidor.sendParticles(net.minecraft.core.particles.ParticleTypes.SPLASH,
                                    p.x, p.y, p.z, 8, 0.25, 0.25, 0.25, 0.1);
                        }
                    }
                }
            }
            // tope: una sala nunca se llena en menos de unos 5 segundos
            agua[c] = Math.min(sala.size(), agua[c] + Math.min(entra, Math.max(0.05F, sala.size() / 50.0F)));
            ahora.addAll(sala.subList(0, (int) agua[c]));
        }

        if (reloj % 4 == 0 && !ahora.equals(llenos)) {
            llenos.clear();
            llenos.addAll(ahora);
            cambio = true;
            setChanged();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        if (cambio) ocultarMar();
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
        double masa = sub.getMassTracker().getMass();
        var centro = sub.getMassTracker().getCenterOfMass();
        if (centro == null || masa <= 0) return;
        Vector3d velocidad = handle.getLinearVelocity(new Vector3d());
        Vector3d giro = handle.getAngularVelocity(new Vector3d());

        List<Vector3d> brazos = new ArrayList<>();
        List<Double> partes = new ArrayList<>();
        double total = 0;
        Vector3d lineal = new Vector3d(), torque = new Vector3d();
        for (BlockPos h : huecos) {
            BlockPos plot = worldPosition.offset(h);
            Vector3d p = enMundo(sub, plot);
            double sumergido = Math.max(0, Math.min(1, mar(p) - p.y + 0.5));
            if (!libre(plot)) continue;
            if (llenos.contains(h)) {
                // agua embarcada: la parte por encima del mar pesa (bajo el mar es neutra)
                if (sumergido < 1) {
                    Vector3d brazo = new Vector3d(plot.getX() + 0.5, plot.getY() + 0.5, plot.getZ() + 0.5).sub(centro);
                    double peso = Math.min(11.0, masa * 5 / huecos.size()) * (1 - sumergido) * paso;
                    Vector3d f = sub.logicalPose().transformNormalInverse(new Vector3d(0, -peso, 0), new Vector3d());
                    lineal.add(f);
                    torque.add(new Vector3d(brazo).cross(f));
                }
                continue;
            }
            if (sumergido <= 0) continue;
            brazos.add(new Vector3d(plot.getX() + 0.5, plot.getY() + 0.5, plot.getZ() + 0.5).sub(centro));
            partes.add(sumergido);
            total += sumergido;
        }
        if (total <= 0) {
            if (lineal.lengthSquared() > 0) handle.applyLinearAndAngularImpulse(lineal, torque);
            return;
        }

        // el empuje del aire nunca supera unas dos gravedades
        double porCelda = Math.min(10.5, masa * 22 / total);
        // freno vertical limitado, para que frene sin llegar a invertir el movimiento
        double freno = Math.min(2.0 * total * paso, masa * 0.15);
        for (int i = 0; i < brazos.size(); i++) {
            Vector3d brazo = brazos.get(i);
            Vector3d brazoMundo = sub.logicalPose().transformNormal(brazo, new Vector3d());
            double vy = velocidad.y + new Vector3d(giro).cross(brazoMundo).y;
            double peso = partes.get(i);
            double fy = porCelda * peso * paso - vy * freno * peso / total;
            Vector3d f = sub.logicalPose().transformNormalInverse(new Vector3d(0, fy, 0), new Vector3d());
            lineal.add(f);
            torque.add(new Vector3d(brazo).cross(f));
        }
        handle.applyLinearAndAngularImpulse(lineal, torque);
    }

    /** Evita que el mar normal se vea dentro de los compartimentos secos. */
    private void ocultarMar() {
        cambio = false;
        WaterOcclusionContainer<?> contenedor = WaterOcclusionContainer.getContainer(level);
        if (contenedor == null) return;
        quitarOclusion();
        List<BlockPos> secos = new ArrayList<>();
        for (BlockPos h : huecos) if (!llenos.contains(h)) secos.add(worldPosition.offset(h));
        if (!secos.isEmpty()) seco = contenedor.addRegion(BoundedBitVolume3i.fromBlocks(secos));
    }

    private void quitarOclusion() {
        if (seco == null || level == null) return;
        WaterOcclusionContainer<?> contenedor = WaterOcclusionContainer.getContainer(level);
        if (contenedor != null) contenedor.removeRegion(seco);
        seco = null;
    }

    public void tickCliente() {
        EN_CLIENTE.add(this);
        if (cambio) ocultarMar();
        if (!llenos.isEmpty() && llenos.size() < huecos.size() && level.random.nextInt(3) == 0) {
            BlockPos h = llenos.iterator().next();
            olas.salpicar(h.getX(), h.getZ(), 0.04F);
        }
        olas.actualizar();
    }

    @Override
    public void setRemoved() {
        EN_CLIENTE.remove(this);
        quitarOclusion();
        super.setRemoved();
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.putLongArray("huecos", huecos.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putLongArray("llenos", llenos.stream().mapToLong(BlockPos::asLong).toArray());
        int[] cantidades = new int[agua.length];
        for (int i = 0; i < agua.length; i++) cantidades[i] = Math.round(agua[i] * 1000);
        tag.putIntArray("agua", cantidades);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        huecos.clear();
        for (long p : tag.getLongArray("huecos")) huecos.add(BlockPos.of(p));
        llenos.clear();
        for (long p : tag.getLongArray("llenos")) llenos.add(BlockPos.of(p));
        agrupar(tag.getIntArray("agua"));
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
