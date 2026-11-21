package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.SimCaldeira;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.function.BiPredicate;

/** Queima combustível do jogo base, esquenta e põe vapor na rede. Pressão no estouro: explode. */
public class CaldeiraBE extends MaquinaBE<DadosMaquinas.Caldeira> implements BlocoMaquina.ComItens {
    private final ItemStackHandler combustivel = new ItemStackHandler(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack item) {
            return COMBUSTIVEL_ACEITO.test(level, item);
        }

        @Override
        protected void onContentsChanged(int slot) {
            setChanged();
        }
    };
    /**
     * O que funis e extratores veem (PLAN-0027): põem combustível, não tiram. Com o compartimento cru, um funil embaixo
     * esvaziava a caldeira.
     */
    private final net.neoforged.neoforge.items.IItemHandler externo = new net.neoforged.neoforge.items.wrapper.RangedWrapper(combustivel, 0, 1) {
        @Override
        public ItemStack extractItem(int slot, int qtd, boolean simular) {
            return ItemStack.EMPTY;
        }
    };
    private SimCaldeira sim;
    /** Os dados com que {@link #sim} foi montada: outro objeto (um /reload) refaz a conta, levando calor e combustível. */
    private DadosMaquinas.Caldeira dadosSim;
    /** O aquecimento com que {@link #sim} foi montada: o {@code partida_rapida} do dono mudou, a conta se refaz (PLAN-0038). */
    private double aquecimentoSim;
    private double calorSalvo;
    private int combustivelSalvo;

    /** O compartimento só aceita o que queima numa fornalha (servidor e previsão do cliente, MenuMaquina). */
    public static final BiPredicate<Level, ItemStack> COMBUSTIVEL_ACEITO = (nivel, item) -> ehCombustivel(item);

    public CaldeiraBE(BlockPos pos, BlockState estado) {
        super(Maquinas.CALDEIRA_BE.get(), pos, estado, DadosMaquinas.Caldeira.class);
    }

    public static boolean ehCombustivel(ItemStack item) {
        return item.getBurnTime(RecipeType.SMELTING) > 0;
    }

    @Override
    public ItemStackHandler itens() {
        return combustivel;
    }

    public net.neoforged.neoforge.items.IItemHandler externo() {
        return externo;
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
    protected int numeroProprio(int i) {
        return switch (i) {
            case MenuMaquina.CALOR -> (int) Math.round(sim == null ? calorSalvo : sim.calor());
            case MenuMaquina.CALOR_MAX -> dados().map(d -> (int) d.calorMaximo()).orElse(0);
            case MenuMaquina.COMBUSTIVEL -> sim == null ? combustivelSalvo : sim.combustivel();
            default -> 0;
        };
    }

    public SimCaldeira sim() {
        return sim;
    }

    /** "Funcionando" da caldeira é ter calor, não consumir: ela é a fonte de pressão. */
    @Override
    protected boolean trabalhar(Level nivel, BlockPos pos, DadosMaquinas.Caldeira d, FaixaTrabalho.Estado situacao) {
        double aquecimento = d.aquecimento() * (1 + perk("partida_rapida")); // PLAN-0038: só esquenta mais rápido; o teto e a produção ficam
        if (sim == null || dadosSim != d || aquecimentoSim != aquecimento) {
            double calor = sim == null ? calorSalvo : sim.calor();
            int queimando = sim == null ? combustivelSalvo : sim.combustivel();
            sim = new SimCaldeira(aquecimento, d.resfriamento(), d.calorMaximo(), d.producao());
            sim.carregar(calor, queimando);
            dadosSim = d;
            aquecimentoSim = aquecimento;
        }
        if (!sim.acesa()) {
            ItemStack item = combustivel.getStackInSlot(0);
            if (!item.isEmpty()) {
                sim.abastecer(item.getBurnTime(RecipeType.SMELTING));
                ItemStack resto = item.getCraftingRemainingItem();
                combustivel.extractItem(0, 1, false);
                if (!resto.isEmpty()) {
                    // Balde de lava devolve o balde, em cima da caldeira: no compartimento ele travaria o carvão.
                    net.minecraft.world.Containers.dropItemStack(nivel, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, resto);
                }
            }
        }
        double calorAntes = sim.calor();
        int queimandoAntes = sim.combustivel();
        double produzido = sim.tick();
        if (produzido > 0) {
            BlocoVapor.mexer(nivel, pos).adicionar(produzido);
        }
        if (sim.calor() != calorAntes || sim.combustivel() != queimandoAntes) {
            alterou();
        }
        return sim.calor() > 0;
    }

    /**
     * A caldeira explode em vez de só quebrar: é a fonte de pressão (GDD, "Caldeira sobreaquecida pode explodir").
     * A config do servidor decide se a explosão quebra blocos. Devolve só o núcleo ({@code glandulas_estouro} dele):
     * sem ela não há outra caldeira, e a glândula garantida é uma por jogador. O combustível se perde.
     */
    @Override
    protected void estourar(Level nivel, BlockPos pos, DadosMaquinas.Caldeira d) {
        // O núcleo é do bloco (PLAN-0022): glândula na caldeira, coração na de média pressão. Lido antes de removê-lo.
        net.minecraft.world.item.Item nucleo = getBlockState().getBlock() instanceof CaldeiraBlock c ? c.nucleo() : Maquinas.GLANDULA_DE_PRESSAO.get();
        nivel.removeBlock(pos, false);
        if (perk("estouro_contido") >= 1) {
            // PLAN-0038: a caldeira do dono com o perk solta o vapor sem explodir; o combustível que o bloco solta ao sair fica
            if (nivel instanceof net.minecraft.server.level.ServerLevel s) {
                s.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.05);
            }
            nivel.playSound(null, pos, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.6f);
        } else {
            nivel.explode(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, (float) d.potenciaExplosao(),
                    ConfigServidor.EXPLOSAO_QUEBRA_BLOCOS.get() ? Level.ExplosionInteraction.BLOCK : Level.ExplosionInteraction.NONE);
        }
        // Depois da explosão: antes, ela mesma destruiria o item.
        if (d.glandulasEstouro() > 0) {
            net.minecraft.world.Containers.dropItemStack(nivel, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                    new ItemStack(nucleo, d.glandulasEstouro()));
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
