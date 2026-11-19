package io.github.dyegotkrd.vaporescama.fluido;

import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Tanque de fluido (PLAN-0026): um fluido por vez, sem tick; quem move é a bomba. */
public class TanqueFluidoBE extends BlockEntity {
    private final Fluidos.Tanque tanque = new Fluidos.Tanque(
            () -> DadosMaquinas.de("tanque_fluido", DadosMaquinas.TanqueFluido.class).map(DadosMaquinas.TanqueFluido::capacidade).orElse(0),
            this::setChanged);

    public TanqueFluidoBE(BlockPos pos, BlockState estado) {
        super(Maquinas.TANQUE_FLUIDO_BE.get(), pos, estado);
    }

    public Fluidos.Tanque fluido() {
        return tanque;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("fluido", tanque.writeToNBT(registros, new CompoundTag()));
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        tanque.readFromNBT(registros, tag.getCompound("fluido"));
    }
}
