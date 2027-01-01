package com.oceanorealista.barco;

import com.oceanorealista.OceanoRealista;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Recuerda que bloques puso un jugador (desde que el mod esta instalado). */
@EventBusSubscriber(modid = OceanoRealista.ID)
public class Colocados extends SavedData {
    public final LongOpenHashSet bloques = new LongOpenHashSet();

    public static Colocados de(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Colocados::new, Colocados::cargar), "oceanorealista_colocados");
    }

    private static Colocados cargar(CompoundTag tag, HolderLookup.Provider registros) {
        Colocados c = new Colocados();
        for (long p : tag.getLongArray("bloques")) c.bloques.add(p);
        return c;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
        tag.putLongArray("bloques", bloques.toLongArray());
        return tag;
    }

    @SubscribeEvent
    public static void colocar(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player && event.getLevel() instanceof ServerLevel level) {
            Colocados c = de(level);
            c.bloques.add(event.getPos().asLong());
            c.setDirty();
        }
    }

    @SubscribeEvent
    public static void romper(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            Colocados c = de(level);
            if (c.bloques.remove(event.getPos().asLong())) c.setDirty();
        }
    }

    public boolean contiene(BlockPos pos) { return bloques.contains(pos.asLong()); }
}
