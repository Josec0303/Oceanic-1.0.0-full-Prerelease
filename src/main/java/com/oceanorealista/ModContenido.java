package com.oceanorealista;

import com.oceanorealista.barco.BarcoEntidad;
import com.oceanorealista.barco.Ensamblador;
import com.oceanorealista.barco.Turbina;
import com.oceanorealista.barco.TurbinaEntidad;
import com.oceanorealista.mar.BloqueAgua;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.NeoForgeMod;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public class ModContenido {
    public static final DeferredRegister<FluidType> TIPOS =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, OceanoRealista.ID);
    public static final DeferredRegister<Fluid> FLUIDOS =
            DeferredRegister.create(Registries.FLUID, OceanoRealista.ID);
    public static final DeferredRegister.Blocks BLOQUES = DeferredRegister.createBlocks(OceanoRealista.ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(OceanoRealista.ID);

    public static final DeferredHolder<FluidType, FluidType> TIPO = TIPOS.register("agua_realista",
            () -> new FluidType(FluidType.Properties.create()
                    .descriptionId("block.oceanorealista.agua_realista")
                    .density(1025)
                    .viscosity(1000)
                    .canSwim(true)
                    .canDrown(true)
                    .canExtinguish(true)
                    .canHydrate(true)
                    .supportsBoating(true)
                    .fallDistanceModifier(0.0F)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> QUIETA =
            FLUIDOS.register("agua_realista", () -> new AguaQuieta(ModContenido.propiedades()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> CORRIENTE =
            FLUIDOS.register("agua_realista_corriente", () -> new AguaCorriente(ModContenido.propiedades()));

    public static final DeferredBlock<LiquidBlock> BLOQUE = BLOQUES.register("agua_realista",
            () -> new BloqueAgua(QUIETA.get(), BlockBehaviour.Properties.ofFullCopy(Blocks.WATER)));

    public static final DeferredItem<CubetaAgua> CUBETA = ITEMS.register("cubeta_agua_realista",
            () -> new CubetaAgua(new Item.Properties().stacksTo(1)));

    public static final DeferredBlock<Ensamblador> ENSAMBLADOR = BLOQUES.register("ensamblador_de_barcos",
            () -> new Ensamblador(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
    public static final DeferredBlock<Turbina> TURBINA = BLOQUES.register("turbina_marina",
            () -> new Turbina(BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS)));
    public static final DeferredItem<BlockItem> ENSAMBLADOR_ITEM = ITEMS.registerSimpleBlockItem(ENSAMBLADOR);
    public static final DeferredItem<BlockItem> TURBINA_ITEM = ITEMS.registerSimpleBlockItem(TURBINA);

    public static final DeferredRegister<BlockEntityType<?>> ENTIDADES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, OceanoRealista.ID);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BarcoEntidad>> BARCO =
            ENTIDADES.register("barco", () -> BlockEntityType.Builder.of(BarcoEntidad::new, ENSAMBLADOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TurbinaEntidad>> TURBINA_ENTIDAD =
            ENTIDADES.register("turbina", () -> BlockEntityType.Builder.of(TurbinaEntidad::new, TURBINA.get()).build(null));

    public static final DeferredRegister<CreativeModeTab> PESTANAS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, OceanoRealista.ID);

    static {
        PESTANAS.register("oceano", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.oceanorealista"))
                .icon(() -> new ItemStack(CUBETA.get()))
                .displayItems((parametros, salida) -> {
                    salida.accept(CUBETA.get());
                    salida.accept(ENSAMBLADOR_ITEM.get());
                    salida.accept(TURBINA_ITEM.get());
                })
                .build());
    }

    private static BaseFlowingFluid.Properties propiedades() {
        return new BaseFlowingFluid.Properties(() -> NeoForgeMod.WATER_TYPE.value(), QUIETA, CORRIENTE)
                .bucket(() -> Items.WATER_BUCKET)
                .block(BLOQUE)
                .slopeFindDistance(5)
                .levelDecreasePerBlock(1)
                .tickRate(5)
                .explosionResistance(100.0F);
    }
}
