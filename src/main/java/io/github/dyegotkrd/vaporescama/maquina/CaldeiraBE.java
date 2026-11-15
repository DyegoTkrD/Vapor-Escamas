package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import io.github.dyegotkrd.vaporescama.vapor.SimCaldeira;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Queima combustível do jogo base, esquenta e põe vapor na rede. Pressão no estouro: explode. */
public class CaldeiraBE extends BlockEntity implements BlocoMaquina.ComItens, MenuMaquina.ComTela {
    private final ItemStackHandler combustivel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return ehCombustivel(item);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    private SimCaldeira sim;
    /** Os dados com que {@link #sim} foi montada: outro objeto (um /reload) refaz a conta, levando calor e combustível. */
    private DadosMaquinas.Caldeira dadosSim;
    private double calorSalvo;
    private int combustivelSalvo;

    public CaldeiraBE(BlockPos pos, BlockState estado) {
        super(Maquinas.CALDEIRA_BE.get(), pos, estado);
    }

    public static boolean ehCombustivel(ItemStack item) {
        return item.getBurnTime(RecipeType.SMELTING) > 0;
    }

    @Override
    public ItemStackHandler itens() {
        return combustivel;
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.CALDEIRA;
    }

    @Override
    public ItemStackHandler itensDaTela() {
        return combustivel;
    }

    @Override
    public int numero(int i) {
        return switch (i) {
            case MenuMaquina.CALOR -> (int) Math.round(sim == null ? calorSalvo : sim.calor());
            case MenuMaquina.CALOR_MAX -> DadosMaquinas.de("caldeira", DadosMaquinas.Caldeira.class).map(d -> (int) d.calorMaximo()).orElse(0);
            case MenuMaquina.COMBUSTIVEL -> Math.min(Short.MAX_VALUE, sim == null ? combustivelSalvo : sim.combustivel());
            default -> MenuMaquina.comum(level, worldPosition, "caldeira", i);
        };
    }

    public SimCaldeira sim() {
        return sim;
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, CaldeiraBE be) {
        var dados = DadosMaquinas.de("caldeira", DadosMaquinas.Caldeira.class);
        RedeVapor rede = BlocoVapor.ler(nivel, pos);
        if (dados.isEmpty() || rede == null) {
            return;
        }
        var d = dados.get();
        if (be.sim == null || be.dadosSim != d) {
            double calor = be.sim == null ? be.calorSalvo : be.sim.calor();
            int queimando = be.sim == null ? be.combustivelSalvo : be.sim.combustivel();
            be.sim = new SimCaldeira(d.aquecimento(), d.resfriamento(), d.calorMaximo(), d.producao());
            be.sim.carregar(calor, queimando);
            be.dadosSim = d;
        }
        if (!be.sim.acesa()) {
            ItemStack item = be.combustivel.getStackInSlot(0);
            if (!item.isEmpty()) {
                be.sim.abastecer(item.getBurnTime(RecipeType.SMELTING));
                ItemStack resto = item.getCraftingRemainingItem();
                be.combustivel.extractItem(0, 1, false);
                if (!resto.isEmpty()) {
                    // Balde de lava devolve o balde, em cima da caldeira: no compartimento ele travaria o carvão.
                    net.minecraft.world.Containers.dropItemStack(nivel, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, resto);
                }
            }
        }
        double produzido = be.sim.tick();
        if (produzido > 0) {
            BlocoVapor.mexer(nivel, pos).adicionar(produzido);
        }
        be.setChanged();

        FaixaTrabalho faixa = d.faixa();
        FaixaTrabalho.Estado situacao = faixa.estado(rede.pressao());
        if (situacao == FaixaTrabalho.Estado.ESTOURO) {
            nivel.removeBlock(pos, false);
            nivel.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (float) d.potenciaExplosao(),
                    ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.get() ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
            return;
        }
        EstadoMaquina novo = situacao == FaixaTrabalho.Estado.VAZANDO ? EstadoMaquina.PERIGO
                : (be.sim.calor() > 0 ? EstadoMaquina.FUNCIONANDO : EstadoMaquina.PARADA);
        if (novo != estado.getValue(EstadoMaquina.PROPRIEDADE)) {
            nivel.setBlock(pos, estado.setValue(EstadoMaquina.PROPRIEDADE, novo), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        tag.put("combustivel", combustivel.serializeNBT(registros));
        tag.putDouble("calor", sim != null ? sim.calor() : calorSalvo);
        tag.putInt("queimando", sim != null ? sim.combustivel() : combustivelSalvo);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        combustivel.deserializeNBT(registros, tag.getCompound("combustivel"));
        calorSalvo = tag.getDouble("calor");
        combustivelSalvo = tag.getInt("queimando");
    }
}
