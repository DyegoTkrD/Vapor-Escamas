package io.github.dyegotkrd.vaporescama.dissecacao;

import io.github.dyegotkrd.vaporescama.fluido.Fluidos;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.util.Comparator;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Bancada de Dissecação (PLAN-0007): máquina de vapor de uma entrada e três saídas. Disseca a peça pela receita de
 * maior {@code tier_minimo} que o {@code tier} dela alcança (data/vaporescama/maquina/bancada.json). A do tier 2
 * (PLAN-0030) tem um tanque de saída para o {@code fluido} da receita: não começa se ele não cabe, e só se tira dele.
 */
public class BancadaBE extends MaquinaProcessoBE<DadosMaquinas.Bancada> {
    public static final int SAIDAS = 3;
    /** A entrada aceita peça com alguma receita de dissecação, de qualquer tier (servidor e previsão do cliente). */
    public static final BiPredicate<Level, ItemStack> ENTRADA_ACEITA = (nivel, item) -> nivel != null && !item.isEmpty()
            && !nivel.getRecipeManager().getRecipesFor(Maquinas.TIPO_DISSECACAO.get(), new SingleRecipeInput(item), nivel).isEmpty();

    private final Fluidos.Tanque tanque = new Fluidos.Tanque(() -> dados().map(DadosMaquinas.Bancada::tanque).orElse(0), this::setChanged);
    /** O que os outros blocos veem: só tiram (a bomba); ninguém põe fluido na bancada. */
    private final IFluidHandler saida = new IFluidHandler() {
        public int getTanks() { return 1; }
        public FluidStack getFluidInTank(int i) { return tanque.getFluid(); }
        public int getTankCapacity(int i) { return tanque.getCapacity(); }
        public boolean isFluidValid(int i, FluidStack f) { return false; }
        public int fill(FluidStack f, FluidAction acao) { return 0; }
        public FluidStack drain(FluidStack f, FluidAction acao) { return tanque.drain(f, acao); }
        public FluidStack drain(int mb, FluidAction acao) { return tanque.drain(mb, acao); }
    };

    public BancadaBE(BlockPos pos, BlockState estado) {
        super(Maquinas.BANCADA_BE.get(), pos, estado, DadosMaquinas.Bancada.class, ENTRADA_ACEITA, SAIDAS);
    }

    /** O tanque por dentro (testes e a tela); por fora, {@link #fluido()}. */
    public Fluidos.Tanque tanque() {
        return tanque;
    }

    /** Capacidade de fluido do bloco: só saída; nula na bancada sem tanque (a do tier 1). */
    public IFluidHandler fluido() {
        return tanque.getCapacity() > 0 ? saida : null;
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.BANCADA;
    }

    @Override
    protected Optional<Receita> receita(Level nivel, ItemStack entrada, DadosMaquinas.Bancada d) {
        return nivel.getRecipeManager().getRecipesFor(Maquinas.TIPO_DISSECACAO.get(), new SingleRecipeInput(entrada), nivel).stream()
                .filter(h -> h.value().tierMinimo() <= d.tier())
                .max(Comparator.comparingInt(h -> h.value().tierMinimo()))
                .map(h -> new Receita(h.id(), h.value().resultados(), d.duracao(), 0, 0));
    }

    /** O fluido da receita, lido pelo id (como a lavadora, PLAN-0026). */
    private FluidStack fluidoDa(Receita r) {
        return level == null ? FluidStack.EMPTY : level.getRecipeManager().byKey(r.id())
                .map(h -> h.value() instanceof ReceitaDissecacao d ? d.fluido() : FluidStack.EMPTY).orElse(FluidStack.EMPTY);
    }

    /** O fluido da receita cabe inteiro no tanque (vazio, ou com o mesmo fluido e espaço). */
    @Override
    protected boolean podeComecar(Receita r) {
        FluidStack f = fluidoDa(r);
        return f.isEmpty() || tanque.fill(f.copy(), IFluidHandler.FluidAction.SIMULATE) == f.getAmount();
    }

    @Override
    protected void aoTerminar(Level nivel, BlockPos pos, Receita r) {
        FluidStack f = fluidoDa(r);
        if (!f.isEmpty()) {
            tanque.fill(f.copy(), IFluidHandler.FluidAction.EXECUTE);
        }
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
    }
}
