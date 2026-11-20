package io.github.dyegotkrd.vaporescama.fluido;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Gases do mod (PLAN-0030): fluido do NeoForge mais leve que o ar, sem bloco no mundo e sem balde. Anda só por bomba e
 * tubo, e o tanque, a lavadora e o JEI do PLAN-0026 o carregam como qualquer fluido. A textura e a cor são do cliente.
 */
public final class Gases {
    private Gases() {}

    public static final DeferredRegister<FluidType> TIPOS = DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, VaporEscama.MODID);
    public static final DeferredRegister<Fluid> FLUIDOS = DeferredRegister.create(Registries.FLUID, VaporEscama.MODID);

    /** Densidade negativa: mais leve que o ar (convenção do NeoForge para gás). */
    public static final DeferredHolder<FluidType, FluidType> TIPO_REAGENTE = TIPOS.register("gas_reagente",
            () -> new FluidType(FluidType.Properties.create().density(-1000).viscosity(200).canSwim(false).canDrown(false)
                    .canExtinguish(false).canConvertToSource(false).supportsBoating(false)));

    public static final DeferredHolder<Fluid, BaseFlowingFluid.Source> REAGENTE = FLUIDOS.register("gas_reagente",
            () -> new BaseFlowingFluid.Source(propriedades()));
    /** O NeoForge pede o par parado/corrente; sem bloco, nenhum dos dois chega ao mundo. */
    public static final DeferredHolder<Fluid, BaseFlowingFluid.Flowing> REAGENTE_CORRENTE = FLUIDOS.register("gas_reagente_corrente",
            () -> new BaseFlowingFluid.Flowing(propriedades()));

    // Sem .bucket(...) nem .block(...): o balde vazio recusa (FluidBucketWrapper.canFillFluidType) e não há bloco.
    private static BaseFlowingFluid.Properties propriedades() {
        return new BaseFlowingFluid.Properties(TIPO_REAGENTE, REAGENTE, REAGENTE_CORRENTE);
    }

    public static void registrar(IEventBus modBus) {
        TIPOS.register(modBus);
        FLUIDOS.register(modBus);
    }
}
