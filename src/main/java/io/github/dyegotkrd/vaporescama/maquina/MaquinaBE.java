package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Molde dos blocos-entidade de vapor (PLAN-0005; Arquitetura, invariante 8): o lado do bloco-entidade, como
 * {@link BlocoMaquina} é o do bloco. O tick busca o dado e a rede, sai sem os dois, calcula a situação na faixa,
 * trata o estouro, chama {@link #trabalhar}, troca o estado do bloco e só grava quando algo mudou.
 * Cada máquina fica só com a lógica própria. Também responde os números comuns da tela (pressão e faixa).
 */
public abstract class MaquinaBE<D extends DadosMaquinas.ComFaixa> extends BlockEntity implements MenuMaquina.ComTela, ComDono {
    /** De quanto em quanto os perks do dono online são relidos (desempenho, não balanceamento). */
    private static final int REFRESCO = 20;
    private final Class<D> tipoDados;
    /** Quem colocou (PLAN-0011); nulo sem jogador. */
    private UUID dono;
    /**
     * Perks do dono gravados no bloco: valem com ele offline (senão a caldeira dele estouraria quando ele saísse com a
     * rede na pressão do perk). Relidos a cada {@link #REFRESCO} ticks enquanto ele está online.
     */
    private Map<String, Double> perks = Map.of();
    /**
     * {@code aviso_vazamento}: um vazamento só é novo depois de tantos ticks sem PERIGO; a rede que oscila na máxima
     * (o vazamento gasta mais, a pressão cai, volta a subir) não repete o aviso (leitura, não balanceamento).
     */
    private static final int AVISO_CALMA = 1200;
    /** Último tick em PERIGO; não é gravado: mundo reaberto avisa de novo. */
    private long ultimoPerigo = Long.MIN_VALUE / 2;

    protected MaquinaBE(BlockEntityType<?> tipo, BlockPos pos, BlockState estado, Class<D> tipoDados) {
        super(tipo, pos, estado);
        this.tipoDados = tipoDados;
    }

    /** Dados atuais da máquina; o nome vem do bloco ({@link BlocoVapor#maquina()}). */
    protected Optional<D> dados() {
        return getBlockState().getBlock() instanceof BlocoVapor b ? DadosMaquinas.de(b.maquina(), tipoDados) : Optional.empty();
    }

    /**
     * Trabalho de um tick, fora do estouro: chamado também em PARADA (abaixo da mínima) e VAZANDO, e cada máquina
     * decide o que faz em cada uma. Mexe no vapor com {@link BlocoVapor#mexer}.
     * @return se trabalhou: decide entre os estados funcionando e parada, e grava o bloco-entidade
     */
    protected abstract boolean trabalhar(Level nivel, BlockPos pos, D dados, FaixaTrabalho.Estado situacao);

    /** Pressão no estouro: quebra o bloco e solta os itens. A caldeira sobrescreve. */
    protected void estourar(Level nivel, BlockPos pos, D dados) {
        nivel.destroyBlock(pos, true);
    }

    /**
     * Para quem mudou algo a salvar sem ter trabalhado (progresso zerado, FE entregue ou tirada). Grava na hora,
     * então vale também fora do tick: FE que outro mod tira pela capability precisa marcar, ou recarregar o chunk a
     * devolveria.
     */
    protected void alterou() {
        setChanged();
    }

    public static void tick(Level nivel, BlockPos pos, BlockState estado, MaquinaBE<?> be) {
        be.tickar(nivel, pos, estado);
    }

    @Override
    public UUID dono() {
        return dono;
    }

    @Override
    public void definirDono(ServerPlayer jogador) {
        dono = jogador.getUUID();
        atualizarPerks(jogador);
        setChanged();
    }

    /** Valor do perk gravado (0 sem ele). */
    public double perk(String nome) {
        return perks.getOrDefault(nome, 0.0);
    }

    private void atualizarPerks(ServerPlayer jogador) {
        var novos = Map.copyOf(io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perks(jogador));
        if (!novos.equals(perks)) {
            perks = novos;
            setChanged();
        }
    }

    /**
     * A faixa que vale nesta máquina: a do JSON com o {@code pressao_extra} do dono somado na máxima e no estouro
     * (PLAN-0017: toda máquina do Engenheiro, não só a caldeira). Usada no tick e na tela; a curva de velocidade das
     * estações segue a do JSON ({@link MaquinaBancadaBE}).
     */
    protected FaixaTrabalho faixa(D d) {
        return d.faixa().comExtra(perk("pressao_extra"));
    }

    /**
     * O número da pressão na tela só para o dono com {@code manometro_exato} (Dyego, pergunta 7). Sem dono (máquina de
     * antes do PLAN-0011, ou posta sem jogador), para todos, como era.
     */
    public boolean mostraNumero(Player jogador) {
        return dono == null || jogador.getUUID().equals(dono) && io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(jogador, "manometro_exato") >= 1;
    }

    /**
     * A quem não vê o número, o servidor não manda pressão nem limites: em {@link MenuMaquina#PRESSAO} vai só a faixa
     * ({@link ManometroBlock.Faixa#ordinal}), e os limites vão zerados.
     */
    @Override
    public int numeroPara(int indice, Player jogador) {
        if (indice == MenuMaquina.NUMERO) {
            return mostraNumero(jogador) ? 1 : 0;
        }
        if (indice > MenuMaquina.ESTOURO || mostraNumero(jogador)) {
            return numero(indice);
        }
        return indice == MenuMaquina.PRESSAO ? ManometroBlock.faixa(numero(MenuMaquina.PRESSAO), numero(MenuMaquina.MINIMA),
                numero(MenuMaquina.MAXIMA)).ordinal() : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        if (dono != null) {
            tag.putUUID("dono", dono);
            CompoundTag p = new CompoundTag();
            perks.forEach(p::putDouble);
            tag.put("perks", p);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        dono = tag.hasUUID("dono") ? tag.getUUID("dono") : null;
        Map<String, Double> p = new HashMap<>();
        CompoundTag salvos = tag.getCompound("perks");
        salvos.getAllKeys().forEach(k -> p.put(k, salvos.getDouble(k)));
        perks = Map.copyOf(p);
    }

    private void tickar(Level nivel, BlockPos pos, BlockState estado) {
        if (dono != null && nivel.getGameTime() % REFRESCO == 0 && nivel.getServer() != null
                && nivel.getServer().getPlayerList().getPlayer(dono) instanceof ServerPlayer p) {
            atualizarPerks(p);
        }
        Optional<D> dados = dados();
        RedeVapor.Leitura rede = BlocoVapor.ler(nivel, pos);
        if (dados.isEmpty() || rede == null) {
            // Sem dado (erro no log) ou sem rede: inerte, e o bloco mostra que está parado.
            trocarEstado(nivel, pos, estado, EstadoMaquina.PARADA);
            return;
        }
        D d = dados.get();
        FaixaTrabalho.Estado situacao = faixa(d).estado(rede.pressao());
        if (situacao == FaixaTrabalho.Estado.ESTOURO) {
            estourar(nivel, pos, d);
            return;
        }
        boolean trabalhou = trabalhar(nivel, pos, d, situacao);
        if (trabalhou) {
            setChanged();
        }
        EstadoMaquina novo = EstadoMaquina.de(situacao == FaixaTrabalho.Estado.VAZANDO ? situacao
                : trabalhou ? FaixaTrabalho.Estado.FUNCIONANDO : FaixaTrabalho.Estado.PARADA);
        if (novo == EstadoMaquina.PERIGO) {
            if (nivel.getGameTime() - ultimoPerigo > AVISO_CALMA) {
                avisarVazamento(nivel, pos);
            }
            ultimoPerigo = nivel.getGameTime();
        }
        trocarEstado(nivel, pos, estado, novo);
    }

    /** {@code aviso_vazamento} (PLAN-0038): a máquina começou a vazar; o dono com o perk, se online, lê onde no chat. */
    private void avisarVazamento(Level nivel, BlockPos pos) {
        if (dono != null && perk("aviso_vazamento") >= 1 && nivel.getServer() != null
                && nivel.getServer().getPlayerList().getPlayer(dono) instanceof ServerPlayer p) {
            p.sendSystemMessage(net.minecraft.network.chat.Component.translatable("vaporescama.perk.aviso_vazamento.msg",
                    getBlockState().getBlock().getName(), pos.getX(), pos.getY(), pos.getZ()));
        }
    }

    private static void trocarEstado(Level nivel, BlockPos pos, BlockState estado, EstadoMaquina novo) {
        if (novo != estado.getValue(EstadoMaquina.PROPRIEDADE)) {
            nivel.setBlock(pos, estado.setValue(EstadoMaquina.PROPRIEDADE, novo), Block.UPDATE_CLIENTS);
        }
    }

    /** Números próprios da tela; os comuns (pressão e faixa) o molde responde. */
    protected abstract int numeroProprio(int indice);

    @Override
    public final int numero(int indice) {
        return switch (indice) {
            case MenuMaquina.PRESSAO, MenuMaquina.MINIMA, MenuMaquina.MAXIMA, MenuMaquina.ESTOURO -> comum(indice);
            default -> numeroProprio(indice);
        };
    }

    /** Pressão e faixa vão multiplicadas por 100 (o jogo sincroniza inteiros). */
    private int comum(int indice) {
        RedeVapor.Leitura rede = BlocoVapor.ler(level, worldPosition);
        Optional<FaixaTrabalho> faixa = dados().map(this::faixa);
        return switch (indice) {
            case MenuMaquina.PRESSAO -> rede == null ? 0 : (int) Math.round(rede.pressao() * 100);
            case MenuMaquina.MINIMA -> faixa.map(f -> (int) Math.round(f.minima() * 100)).orElse(0);
            case MenuMaquina.MAXIMA -> faixa.map(f -> (int) Math.round(f.maxima() * 100)).orElse(0);
            default -> faixa.map(f -> (int) Math.round(f.estouro() * 100)).orElse(0);
        };
    }
}
