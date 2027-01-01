package com.oceanorealista.mar;

import com.mojang.brigadier.context.CommandContext;
import com.oceanorealista.ModContenido;
import com.oceanorealista.OceanoRealista;
import java.util.LinkedHashSet;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Cambia los bloques de agua del oceano por Agua Realista (y al reves), poco a poco. */
@EventBusSubscriber(modid = OceanoRealista.ID)
public class ConversorMar {
    /** Mientras es true, los bloques nuevos no programan ticks de fluido. */
    public static boolean convirtiendo;
    private static final int POR_TICK = 3000;
    private static final LinkedHashSet<Long> PENDIENTES = new LinkedHashSet<>();
    private static int columna;

    /** 0 = nada, 1 = convertir, 2 = restaurar. Se guarda con el mundo. */
    private static class Estado extends SavedData {
        int modo;

        static Estado de(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Estado::new, (tag, reg) -> {
                Estado e = new Estado();
                e.modo = tag.getInt("modo");
                return e;
            }), "oceanorealista_mar");
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registros) {
            tag.putInt("modo", modo);
            return tag;
        }
    }

    @SubscribeEvent
    public static void comandos(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("mar")
                .requires(fuente -> fuente.hasPermission(2))
                .then(Commands.literal("convertir").executes(c -> cambiar(c, 1)))
                .then(Commands.literal("restaurar").executes(c -> cambiar(c, 2)))
                .then(Commands.literal("estado").executes(c -> {
                    c.getSource().sendSuccess(() -> Component.literal("Chunks pendientes: " + PENDIENTES.size()), false);
                    return 1;
                })));
    }

    private static int cambiar(CommandContext<CommandSourceStack> c, int modo) {
        ServerLevel level = c.getSource().getServer().overworld();
        Estado estado = Estado.de(level);
        estado.modo = modo;
        estado.setDirty();
        PENDIENTES.clear();
        columna = 0;
        int radio = c.getSource().getServer().getPlayerList().getViewDistance();
        for (int anillo = 0; anillo <= radio; anillo++) {
            for (ServerPlayer jugador : level.players()) {
                ChunkPos centro = jugador.chunkPosition();
                for (int x = -anillo; x <= anillo; x++)
                    for (int z = -anillo; z <= anillo; z++)
                        if (Math.max(Math.abs(x), Math.abs(z)) == anillo)
                            PENDIENTES.add(ChunkPos.asLong(centro.x + x, centro.z + z));
            }
        }
        c.getSource().sendSuccess(() -> Component.literal(
                modo == 1 ? "Convirtiendo el mar a Agua Realista..." : "Restaurando el agua normal..."), true);
        return 1;
    }

    @SubscribeEvent
    public static void cargar(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            PENDIENTES.add(event.getChunk().getPos().toLong());
        }
    }

    @SubscribeEvent
    public static void detener(ServerStoppedEvent event) {
        PENDIENTES.clear();
        columna = 0;
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) return;
        if (PENDIENTES.isEmpty()) return;
        int modo = Estado.de(level).modo;
        if (modo == 0) {
            PENDIENTES.clear();
            return;
        }
        int presupuesto = POR_TICK;
        int columnas = 1024;
        while (presupuesto > 0 && columnas > 0 && !PENDIENTES.isEmpty()) {
            long clave = PENDIENTES.iterator().next();
            int cx = ChunkPos.getX(clave), cz = ChunkPos.getZ(clave);
            if (level.getChunkSource().getChunkNow(cx, cz) == null) {
                PENDIENTES.remove(clave);
                columna = 0;
                continue;
            }
            presupuesto -= convertirColumna(level, (cx << 4) + (columna & 15), (cz << 4) + (columna >> 4), modo);
            columnas--;
            if (++columna >= 256) {
                columna = 0;
                PENDIENTES.remove(clave);
            }
        }
    }

    private static int convertirColumna(ServerLevel level, int x, int z, int modo) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, level.getSeaLevel() - 1, z);
        var bioma = level.getBiome(p);
        if (!bioma.is(BiomeTags.IS_OCEAN) && !bioma.is(BiomeTags.IS_BEACH)) return 0;
        Block realista = ModContenido.BLOQUE.get();
        Block origen = modo == 1 ? Blocks.WATER : realista;
        BlockState destino = (modo == 1 ? realista : Blocks.WATER).defaultBlockState();
        int cambiados = 0;
        for (int y = p.getY(); y > level.getMinBuildHeight(); y--) {
            p.setY(y);
            BlockState estado = level.getBlockState(p);
            if (estado.getFluidState().isEmpty()) break;
            if (estado.is(origen) && estado.getFluidState().isSource()) {
                convirtiendo = true;
                try {
                    level.setBlock(p, destino, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                } finally {
                    convirtiendo = false;
                }
                cambiados++;
            }
        }
        return cambiados;
    }
}
