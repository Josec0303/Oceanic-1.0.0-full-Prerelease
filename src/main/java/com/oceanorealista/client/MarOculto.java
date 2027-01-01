package com.oceanorealista.client;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;

/** Columnas donde el mar normal no se dibuja. Lo leen los hilos que construyen los chunks. */
public final class MarOculto {
    private static final Set<Long> COLUMNAS = ConcurrentHashMap.newKeySet();
    public static volatile int altura = Integer.MIN_VALUE;

    private MarOculto() {}

    private static long clave(int x, int z) { return ((long) x << 32) ^ (z & 0xFFFFFFFFL); }

    public static boolean oculta(BlockPos pos) {
        return pos.getY() == altura && COLUMNAS.contains(clave(pos.getX(), pos.getZ()));
    }

    /** Devuelve true si cambio algo (hay que reconstruir el chunk). */
    public static boolean poner(int x, int z, boolean ocultar) {
        return ocultar ? COLUMNAS.add(clave(x, z)) : COLUMNAS.remove(clave(x, z));
    }

    public static void limpiar() { COLUMNAS.clear(); }
}
