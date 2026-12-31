package com.oceanorealista.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.oceanorealista.barco.BarcoEntidad;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix4f;

/** Agua Realista dentro de los compartimentos inundados. */
public class AguaBarco implements BlockEntityRenderer<BarcoEntidad> {
    @Override
    public void render(BarcoEntidad barco, float parcial, PoseStack pila, MultiBufferSource buffers, int luz, int overlay) {
        int n = Math.min(barco.mojados, barco.huecos.size());
        if (n == 0) return;
        Set<BlockPos> llenos = new HashSet<>(barco.huecos.subList(0, n));
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pila.last().pose();
        for (BlockPos p : llenos) {
            boolean superficie = !llenos.contains(p.above());
            float x = p.getX(), y = p.getY(), z = p.getZ();
            float a = superficie ? alto(barco, p.getX(), p.getZ()) : 1;
            float b = superficie ? alto(barco, p.getX(), p.getZ() + 1) : 1;
            float c = superficie ? alto(barco, p.getX() + 1, p.getZ() + 1) : 1;
            float d = superficie ? alto(barco, p.getX() + 1, p.getZ()) : 1;
            if (superficie) {
                cara(v, m, x, y + a, z, x, y + b, z + 1, x + 1, y + c, z + 1, x + 1, y + d, z);
            }
            if (!llenos.contains(p.relative(Direction.NORTH))) cara(v, m, x, y, z, x, y + a, z, x + 1, y + d, z, x + 1, y, z);
            if (!llenos.contains(p.relative(Direction.SOUTH))) cara(v, m, x, y, z + 1, x + 1, y, z + 1, x + 1, y + c, z + 1, x, y + b, z + 1);
            if (!llenos.contains(p.relative(Direction.WEST))) cara(v, m, x, y, z, x, y, z + 1, x, y + b, z + 1, x, y + a, z);
            if (!llenos.contains(p.relative(Direction.EAST))) cara(v, m, x + 1, y, z, x + 1, y + d, z, x + 1, y + c, z + 1, x + 1, y, z + 1);
        }
    }

    private static float alto(BarcoEntidad barco, int x, int z) {
        return Math.max(0.5F, Math.min(1, 0.85F + barco.olas.altura(x, z)));
    }

    private static void cara(VertexConsumer v, Matrix4f m, float... p) {
        for (int i = 0; i < 12; i += 3) v.addVertex(m, p[i], p[i + 1], p[i + 2]).setColor(0.06F, 0.34F, 0.66F, 0.65F);
    }

    @Override
    public boolean shouldRenderOffScreen(BarcoEntidad barco) { return true; }

    @Override
    public AABB getRenderBoundingBox(BarcoEntidad barco) {
        return new AABB(barco.getBlockPos()).inflate(48);
    }
}
