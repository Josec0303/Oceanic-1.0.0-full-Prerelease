package com.oceanorealista.barco;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Busca los huecos capaces de guardar aire. Java puro. */
public final class Compartimentos {
    public record C(int x, int y, int z) {
        C mas(int a, int b, int c) { return new C(x + a, y + b, z + c); }
    }

    private Compartimentos() {}

    /**
     * El "exterior" entra por los lados y por abajo, y solo avanza en horizontal o hacia arriba.
     * Lo que no alcanza es un hueco del casco (tambien en barcos sin techo).
     */
    public static List<C> buscar(Predicate<C> solido, C min, C max) {
        C a = min.mas(-1, -1, -1), b = max.mas(1, 0, 1);
        java.util.HashSet<C> fuera = new java.util.HashSet<>();
        ArrayDeque<C> cola = new ArrayDeque<>();
        for (int x = a.x; x <= b.x; x++)
            for (int y = a.y; y <= b.y; y++)
                for (int z = a.z; z <= b.z; z++) {
                    C c = new C(x, y, z);
                    if ((x == a.x || x == b.x || z == a.z || z == b.z || y == a.y) && !solido.test(c) && fuera.add(c)) cola.add(c);
                }
        int[][] pasos = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
        while (!cola.isEmpty()) {
            C c = cola.poll();
            for (int[] p : pasos) {
                C n = c.mas(p[0], p[1], p[2]);
                if (n.x < a.x || n.x > b.x || n.y < a.y || n.y > b.y || n.z < a.z || n.z > b.z) continue;
                if (!solido.test(n) && fuera.add(n)) cola.add(n);
            }
        }
        List<C> dentro = new ArrayList<>();
        for (int x = min.x; x <= max.x; x++)
            for (int y = min.y; y <= max.y; y++)
                for (int z = min.z; z <= max.z; z++) {
                    C c = new C(x, y, z);
                    if (!solido.test(c) && !fuera.contains(c)) dentro.add(c);
                }
        return dentro;
    }
}
