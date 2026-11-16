package io.github.dyegotkrd.vaporescama.ajuste;

import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Reforco;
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
import java.util.List;
import java.util.Optional;
import java.util.function.BiPredicate;

/**
 * Bancada de ajuste (PLAN-0009): máquina a vapor que põe um reforço num encaixe do equipamento. Compartimentos
 * equipamento, material e saída; ao terminar, gasta um material e move o equipamento para a saída com o material
 * acrescentado em {@code vaporescama:reforcos}. Não começa sem encaixe livre, com material sem o lado do item, com o
 * mesmo reforço já no item ou com a saída ocupada ({@link Reforco#podeAjustar}).
 */
public class BancadaAjusteBE extends MaquinaBancadaBE<DadosMaquinas.Ajuste> {
    public static final int EQUIPAMENTO = 0, MATERIAL = 1, SAIDA = 2;
    /** O compartimento do equipamento recusa item sem encaixe livre. */
    public static final BiPredicate<Level, ItemStack> EQUIPAMENTO_ACEITO = (nivel, item) ->
            Equipamento.de(item).flatMap(Equipamento::encaixes).orElse(0) > reforcos(item).size();
    public static final BiPredicate<Level, ItemStack> MATERIAL_ACEITO = (nivel, item) -> Reforco.de(item).isPresent();

    public BancadaAjusteBE(BlockPos pos, BlockState estado) {
        super(Maquinas.AJUSTE_BE.get(), pos, estado, DadosMaquinas.Ajuste.class, List.of(EQUIPAMENTO_ACEITO, MATERIAL_ACEITO));
    }

    static List<Holder<Item>> reforcos(ItemStack item) {
        return item.getOrDefault(Componentes.REFORCOS.get(), List.of());
    }

    @Override
    protected Optional<ItemStack> calcularResultado() {
        ItemStack equipamento = interno.getStackInSlot(EQUIPAMENTO), material = interno.getStackInSlot(MATERIAL);
        Optional<Reforco> reforco = Reforco.de(material);
        if (equipamento.isEmpty() || reforco.isEmpty()) {
            return Optional.empty();
        }
        int encaixes = Equipamento.de(equipamento).flatMap(Equipamento::encaixes).orElse(0);
        List<Holder<Item>> atuais = reforcos(equipamento);
        if (!Reforco.podeAjustar(encaixes, atuais, material.getItemHolder(), reforco.get().lado(equipamento))) {
            return Optional.empty();
        }
        List<Holder<Item>> novos = new ArrayList<>(atuais);
        novos.add(material.getItemHolder());
        ItemStack r = equipamento.copyWithCount(1);
        r.set(Componentes.REFORCOS.get(), List.copyOf(novos));
        return Optional.of(r);
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.AJUSTE;
    }
}
