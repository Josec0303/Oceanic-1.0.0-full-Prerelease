package com.oceanorealista.barco;

import com.oceanorealista.ModContenido;
import dev.ryanhcode.sable.api.block.BlockEntitySubLevelActor;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3d;

public class TurbinaEntidad extends BlockEntity implements BlockEntitySubLevelActor {
    private int senal;

    public TurbinaEntidad(BlockPos pos, BlockState state) {
        super(ModContenido.TURBINA_ENTIDAD.get(), pos, state);
    }

    private Vector3d enMundo(ServerSubLevel sub) {
        return sub.logicalPose().transformPosition(new Vector3d(
                worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5));
    }

    private boolean sumergida(Vector3d p) {
        return level.getFluidState(BlockPos.containing(p.x, p.y, p.z)).is(FluidTags.WATER);
    }

    @Override
    public void sable$tick(ServerSubLevel sub) {
        senal = level.getBestNeighborSignal(worldPosition);
        Vector3d p = enMundo(sub);
        if (senal > 0 && sumergida(p) && level instanceof ServerLevel servidor) {
            servidor.sendParticles(ParticleTypes.BUBBLE, p.x, p.y, p.z, 4, 0.4, 0.4, 0.4, 0.05);
        }
    }

    @Override
    public void sable$physicsTick(ServerSubLevel sub, RigidBodyHandle handle, double paso) {
        if (senal <= 0 || !sumergida(enMundo(sub))) return;
        if (handle.getLinearVelocity(new Vector3d()).length() > 8) return;
        Direction d = getBlockState().getValue(Turbina.FACING);
        double fuerza = 4.0 * senal * paso;
        handle.applyImpulseAtPoint(
                new Vector3d(worldPosition.getX() + 0.5, worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5),
                new Vector3d(d.getStepX() * fuerza, d.getStepY() * fuerza, d.getStepZ() * fuerza));
    }
}
