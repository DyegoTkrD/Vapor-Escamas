package io.github.dyegotkrd.vaporescama.montagem;

import io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBancadaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Montadora a vapor (PLAN-0009): cinco compartimentos de parte, de cima para baixo, e uma saída. Os itens postos de
 * cima, sem buraco, cada um com entrada no data map {@code parte_arma}, escolhem o tipo de arma ({@link ArmaMontadaTipo})
 * pelo golpe da cabeça e pela sequência de partes. O resto (vapor, pressão, progresso, funil) é da base
 * {@link MaquinaBancadaBE}: gasta uma unidade de cada parte e põe a arma na saída com o componente {@code partes}.
 */
public class MontadoraBE extends MaquinaBancadaBE<DadosMaquinas.Montadora> {
    public static final int PARTES = 5;
    public static final int SAIDA = PARTES;
    public static final BiPredicate<Level, ItemStack> PARTE_ACEITA = (nivel, item) -> ParteArma.de(item).isPresent();

    public MontadoraBE(BlockPos pos, BlockState estado) {
        super(Maquinas.MONTADORA_BE.get(), pos, estado, DadosMaquinas.Montadora.class, Collections.nCopies(PARTES, PARTE_ACEITA));
    }

    /** A arma que as partes postas montam agora (com o componente), ou vazio. */
    @Override
    protected Optional<ItemStack> calcularResultado() {
        int n = 0;
        while (n < PARTES && !interno.getStackInSlot(n).isEmpty()) {
            n++;
        }
        for (int i = n; i < PARTES; i++) {
            if (!interno.getStackInSlot(i).isEmpty()) {
                return Optional.empty(); // buraco na coluna
            }
        }
        List<ParteArma.Tipo> sequencia = new ArrayList<>();
        List<Holder<Item>> partes = new ArrayList<>();
        ArmaMontadaTipo.Golpe golpe = null;
        for (int i = 0; i < n; i++) {
            ItemStack pilha = interno.getStackInSlot(i);
            Optional<ParteArma> p = ParteArma.de(pilha);
            if (p.isEmpty()) {
                return Optional.empty();
            }
            sequencia.add(p.get().parte());
            partes.add(pilha.getItemHolder());
            if (p.get().golpe().isPresent()) {
                golpe = p.get().golpe().get();
            }
        }
        if (golpe == null) {
            return Optional.empty();
        }
        return ArmaMontadaTipo.para(golpe, sequencia).map(arma -> {
            ItemStack r = new ItemStack(arma);
            r.set(Componentes.PARTES.get(), List.copyOf(partes));
            return r;
        });
    }

    /**
     * Funil (revisão do PLAN-0009, rodada 1): só põe a parte no primeiro compartimento livre de cima e se ela mantém a
     * sequência como começo de algum tipo de arma; parte em ordem errada travaria a montadora sem ninguém ver.
     */
    @Override
    protected boolean aceitaPeloFunil(int slot, ItemStack item) {
        List<ParteArma> sequencia = new ArrayList<>();
        for (int i = 0; i < slot; i++) {
            Optional<ParteArma> p = ParteArma.de(interno.getStackInSlot(i));
            if (p.isEmpty()) {
                return false;
            }
            sequencia.add(p.get());
        }
        Optional<ParteArma> nova = ParteArma.de(item);
        if (nova.isEmpty()) {
            return false;
        }
        sequencia.add(nova.get());
        return ArmaMontadaTipo.comecoValido(sequencia);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.MONTADORA;
    }
}
