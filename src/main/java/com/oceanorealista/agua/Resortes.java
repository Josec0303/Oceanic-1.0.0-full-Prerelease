package com.oceanorealista.agua;

/** El modelo de nodos con resorte, llevado a 2D (cuadricula que se repite). */
public class Resortes {
    static final float TENSION = 0.025F, AMORTIGUACION = 0.025F, DISPERSION = 0.25F;
    static final int N = 64;
    private final float[] altura = new float[N * N], velocidad = new float[N * N], delta = new float[N * N];

    private static int i(int x, int z) { return (x & (N - 1)) * N + (z & (N - 1)); }

    public void salpicar(int x, int z, float fuerza) { velocidad[i(x, z)] = fuerza; }

    public float altura(int x, int z) { return altura[i(x, z)]; }

    public void actualizar() {
        for (int k = 0; k < N * N; k++) {
            velocidad[k] += -TENSION * altura[k] - AMORTIGUACION * velocidad[k];
            altura[k] += velocidad[k];
        }
        // En 2D hay 4 vecinos: la dispersion se reparte para que no se descontrole
        float d = DISPERSION / 4;
        for (int paso = 0; paso < 4; paso++) {
            for (int x = 0; x < N; x++)
                for (int z = 0; z < N; z++) {
                    delta[i(x, z)] = d * (altura[i(x - 1, z)] + altura[i(x + 1, z)]
                            + altura[i(x, z - 1)] + altura[i(x, z + 1)] - 4 * altura[i(x, z)]);
                }
            for (int k = 0; k < N * N; k++) {
                velocidad[k] += delta[k];
                altura[k] = Math.max(-0.5F, Math.min(0.5F, altura[k] + delta[k] * 0.5F));
            }
        }
    }
}
