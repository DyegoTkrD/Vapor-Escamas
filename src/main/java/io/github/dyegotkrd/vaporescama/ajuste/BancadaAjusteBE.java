package io.github.dyegotkrd.vaporescama.ajuste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.equipamento.Reforco;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaBancadaBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Containers;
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
 * <p>
 * PLAN-0031: o material decide o modo. Reforço: põe (acima). Item de {@link #REMOVEDORES}: tira o último reforço. Parte
 * de arma: troca a parte do mesmo tipo da arma montada, mantendo reforços e desgaste; recusa se o desgaste não cabe na
 * durabilidade nova, se a arma deixaria de formar o tipo dela (cabeça de outro golpe, tipo de parte que ela não tem) ou se os
 * encaixes ficariam abaixo dos reforços postos. O que sai (o reforço tirado, a parte velha) volta no compartimento do
 * material, que acabou de esvaziar: por isso tirar e trocar só começam com um item ali.
 */
public class BancadaAjusteBE extends MaquinaBancadaBE<DadosMaquinas.Ajuste> {
    public static final int EQUIPAMENTO = 0, MATERIAL = 1, SAIDA = 2;
    /** Itens que tiram o último reforço na bancada (PLAN-0031; a tesoura, gasta no uso). */
    public static final TagKey<Item> REMOVEDORES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "removedores_de_reforco"));
    /** Com encaixe livre (pôr), com reforço (tirar) ou arma montada (trocar parte). */
    public static final BiPredicate<Level, ItemStack> EQUIPAMENTO_ACEITO = (nivel, item) ->
            encaixeLivre(item) || !reforcos(item).isEmpty() || item.has(Componentes.PARTES.get());
    public static final BiPredicate<Level, ItemStack> MATERIAL_ACEITO = (nivel, item) ->
            Reforco.de(item).isPresent() || item.is(REMOVEDORES) || ParteArma.de(item).isPresent();

    /** O que volta ao material quando o resultado guardado se concluir; refeito junto com ele. */
    private ItemStack volta = ItemStack.EMPTY;

    public BancadaAjusteBE(BlockPos pos, BlockState estado) {
        super(Maquinas.AJUSTE_BE.get(), pos, estado, DadosMaquinas.Ajuste.class, List.of(EQUIPAMENTO_ACEITO, MATERIAL_ACEITO));
    }

    static List<Holder<Item>> reforcos(ItemStack item) {
        return item.getOrDefault(Componentes.REFORCOS.get(), List.of());
    }

    private static boolean encaixeLivre(ItemStack item) {
        return Equipamento.de(item).flatMap(Equipamento::encaixes).orElse(0) > reforcos(item).size();
    }

    @Override
    protected Optional<ItemStack> calcularResultado() {
        volta = ItemStack.EMPTY;
        ItemStack equipamento = interno.getStackInSlot(EQUIPAMENTO), material = interno.getStackInSlot(MATERIAL);
        if (equipamento.isEmpty() || material.isEmpty()) {
            return Optional.empty();
        }
        List<Holder<Item>> atuais = reforcos(equipamento);
        Optional<Reforco> reforco = Reforco.de(material);
        if (reforco.isPresent()) {
            int encaixes = Equipamento.de(equipamento).flatMap(Equipamento::encaixes).orElse(0);
            if (!Reforco.podeAjustar(encaixes, atuais, material.getItemHolder(), reforco.get().lado(equipamento))) {
                return Optional.empty();
            }
            List<Holder<Item>> novos = new ArrayList<>(atuais);
            novos.add(material.getItemHolder());
            ItemStack r = equipamento.copyWithCount(1);
            r.set(Componentes.REFORCOS.get(), List.copyOf(novos));
            return Optional.of(r);
        }
        if (material.getCount() != 1) {
            return Optional.empty(); // o que volta precisa do compartimento do material vazio
        }
        if (material.is(REMOVEDORES)) {
            if (atuais.isEmpty()) {
                return Optional.empty();
            }
            ItemStack r = equipamento.copyWithCount(1);
            List<Holder<Item>> ficam = atuais.subList(0, atuais.size() - 1);
            if (ficam.isEmpty()) {
                r.remove(Componentes.REFORCOS.get());
            } else {
                r.set(Componentes.REFORCOS.get(), List.copyOf(ficam));
            }
            volta = new ItemStack(atuais.get(atuais.size() - 1));
            return Optional.of(r);
        }
        return trocar(equipamento, material, atuais);
    }

    private Optional<ItemStack> trocar(ItemStack arma, ItemStack material, List<Holder<Item>> reforcos) {
        Optional<ParteArma> nova = ParteArma.de(material);
        List<Holder<Item>> partes = arma.get(Componentes.PARTES.get());
        ArmaMontadaTipo tipo = arma.getItemHolder().getData(ArmaMontadaTipo.TIPO);
        if (nova.isEmpty() || partes == null || tipo == null || ParteArma.daArma(arma).isEmpty()) {
            return Optional.empty();
        }
        int i = tipo.partes().indexOf(nova.get().parte());
        if (i < 0 || partes.get(i).value() == material.getItem()) {
            return Optional.empty();
        }
        List<Holder<Item>> novas = new ArrayList<>(partes);
        novas.set(i, material.getItemHolder());
        ItemStack r = arma.copyWithCount(1);
        r.set(Componentes.PARTES.get(), List.copyOf(novas));
        // Cabeça de outro golpe muda o tipo da arma: as partes deixam de formá-la (o item mudaria) e a troca é recusada.
        if (ParteArma.daArma(r).isEmpty() || Equipamento.de(r).flatMap(Equipamento::encaixes).orElse(0) < reforcos.size()) {
            return Optional.empty();
        }
        // Desgaste que não cabe na durabilidade nova recusa a troca: limitá-lo faria trocar e destrocar virar reparo grátis.
        if (arma.getDamageValue() >= r.getMaxDamage()) {
            return Optional.empty();
        }
        r.setDamageValue(arma.getDamageValue());
        volta = new ItemStack(partes.get(i));
        return Optional.of(r);
    }

    @Override
    protected void aoConcluir() {
        if (volta.isEmpty()) {
            return;
        }
        ItemStack v = volta.copy();
        if (interno.getStackInSlot(MATERIAL).isEmpty()) {
            interno.setStackInSlot(MATERIAL, v);
        } else if (level != null) { // não acontece (material com um item só); sem perder o item, se acontecer
            Containers.dropItemStack(level, worldPosition.getX() + 0.5, worldPosition.getY() + 1, worldPosition.getZ() + 0.5, v);
        }
    }

    /**
     * Funil (PLAN-0031): como antes, só reforço no material e só equipamento com encaixe livre, e este só com o material
     * vazio ou de reforço. Tirar e trocar são à mão: o que volta parado no material faria o próximo equipamento do funil
     * trocar de parte sozinho.
     */
    @Override
    protected boolean aceitaPeloFunil(int slot, ItemStack item) {
        if (slot == MATERIAL) {
            return Reforco.de(item).isPresent();
        }
        ItemStack material = interno.getStackInSlot(MATERIAL);
        return encaixeLivre(item) && (material.isEmpty() || Reforco.de(material).isPresent());
    }

    @Override
    public MenuMaquina.Tipo tipoTela() {
        return MenuMaquina.Tipo.AJUSTE;
    }
}
