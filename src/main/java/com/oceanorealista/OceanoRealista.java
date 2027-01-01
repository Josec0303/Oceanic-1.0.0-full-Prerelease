package com.oceanorealista;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod(OceanoRealista.ID)
public class OceanoRealista {
    public static final String ID = "oceanorealista";

    public OceanoRealista(IEventBus bus) {
        ModContenido.TIPOS.register(bus);
        ModContenido.FLUIDOS.register(bus);
        ModContenido.BLOQUES.register(bus);
        ModContenido.ITEMS.register(bus);
        ModContenido.ENTIDADES.register(bus);
        ModContenido.PESTANAS.register(bus);
    }
}
