package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.fluido.Fluidos;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Lavadora de minério (PLAN-0026): máquina de processo com tanque. A receita sai do item da entrada e do fluido do
 * tanque; não anda sem a quantidade de fluido da receita e gasta o fluido ao terminar. Trocar o fluido esquece a receita.
 */
public class LavadoraBE extends MaquinaProcessoBE<DadosMaquinas.Lavadora> {
    /** A entrada aceita item que tem receita na lavadora, com qualquer fluido (o bruto entra antes da água). */
    public static final BiPredicate<Level, ItemStack> ENTRADA_ACEITA = (nivel, item) -> nivel != null && !item.isEmpty()
            && nivel.getRecipeManager().getAllRecipesFor(Maquinas.TIPO_LAVADORA.get()).stream().anyMatch(h -> h.value().entrada().test(item));

    private final Fluidos.Tanque tanque = new Fluidos.Tanque(
            () -> dados().map(DadosMaquinas.Lavadora::tanque).orElse(0), this::fluidoMudou);
    /** O fluido de antes da última mudança: só a troca de fluido (não a de quantidade) esquece a receita. */
    private FluidStack fluidoVisto = FluidStack.EMPTY;

    public LavadoraBE(BlockPos pos, BlockState estado) {
        super(Maquinas.LAVADORA_BE.get(), pos, estado, DadosMaquinas.Lavadora.class, ENTRADA_ACEITA);
    }

    public Fluidos.Tanque fluido() {
        return tanque;
    }

    private void fluidoMudou() {
        if (!FluidStack.isSameFluidSameComponents(tanque.getFluid(), fluidoVisto)) {
            fluidoVisto = tanque.getFluid().copyWithAmount(1);
            esquecerReceita();
        }
        setChanged();
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.LAVADORA;
    }

    @Override
    protected Optional<Receita> receita(Level nivel, ItemStack entrada, DadosMaquinas.Lavadora d) {
        return nivel.getRecipeManager().getRecipeFor(Maquinas.TIPO_LAVADORA.get(), new ReceitaLavadora.Entrada(entrada, tanque.getFluid()), nivel)
                .map(h -> new Receita(h.id(), List.of(h.value().resultado()), d.duracao(), h.value().chanceExtra(), 0));
    }

    /** O fluido que a receita gasta, lido da receita pelo id. */
    private FluidStack fluidoDa(Receita r) {
        return level == null ? FluidStack.EMPTY : level.getRecipeManager().byKey(r.id())
                .map(h -> h.value() instanceof ReceitaLavadora l ? l.fluido() : FluidStack.EMPTY).orElse(FluidStack.EMPTY);
    }

    /**
     * O que a receita gasta nesta lavadora: com o {@code economia_fluido} do dono (PLAN-0038), essa fração a menos,
     * arredondada para cima. O gás reagente do 4x não tem desconto: seria rendimento de minério.
     */
    private FluidStack gasto(Receita r) {
        FluidStack pede = fluidoDa(r);
        double perk = pede.is(io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get()) ? 0 : perk("economia_fluido");
        return perk > 0 ? pede.copyWithAmount((int) Math.ceil(pede.getAmount() * (1 - perk))) : pede;
    }

    @Override
    protected boolean podeComecar(Receita r) {
        FluidStack pede = gasto(r);
        return !pede.isEmpty() && tanque.drain(pede, IFluidHandler.FluidAction.SIMULATE).getAmount() >= pede.getAmount();
    }

    @Override
    protected void aoTerminar(Level nivel, BlockPos pos, Receita r) {
        tanque.drain(gasto(r), IFluidHandler.FluidAction.EXECUTE);
    }

    @Override
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.FLUIDO -> tanque.getFluidAmount();
            case MenuMaquina.FLUIDO_MAX -> tanque.getCapacity();
            case MenuMaquina.FLUIDO_ID -> BuiltInRegistries.FLUID.getId(tanque.getFluid().getFluid());
            default -> super.numeroProprio(i);
        };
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
        fluidoVisto = tanque.getFluid().copyWithAmount(1);
    }
}
