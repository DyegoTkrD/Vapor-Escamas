package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.covil.IscaItem;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.List;

/**
 * Tipo, ovo e peças da Toupeira-broca (PLAN-0036), num arquivo próprio como os {@link Mobs}: os chefões 3 a 6 correm em
 * paralelo e cada um acrescentaria as mesmas linhas em {@code VaporEscama}. Lá fica só a chamada de {@link #registrar}.
 */
public final class RegistroToupeira {
    private RegistroToupeira() {}

    /** Caixa de 3,5 × 3,0 (o corpo de 6 de comprimento passa da caixa, como o Caldrax). Imune a fogo: chama num chefão atrapalha a luta (PLAN-0024). */
    public static final DeferredHolder<EntityType<?>, EntityType<ToupeiraBroca>> TOUPEIRA_BROCA = VaporEscama.ENTIDADES.register(ToupeiraBroca.ID,
            () -> EntityType.Builder.of(ToupeiraBroca::new, MobCategory.MONSTER).sized(3.5f, 3.0f).fireImmune().build(ToupeiraBroca.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO = VaporEscama.ITENS.register(ToupeiraBroca.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(TOUPEIRA_BROCA, 0x4A3A30, 0x8C8F96, new Item.Properties()));

    /** A broca quebrada: cabeça de ferramenta de mineração quando o esquema de ferramenta do PLAN-0031 existir. */
    public static final DeferredItem<Item> BROCA_DE_TOUPEIRA = VaporEscama.ITENS.registerSimpleItem("broca_de_toupeira");
    /** As garras quebradas: cabeça de lâmina ou reforço, escolha do PLAN-0031. */
    public static final DeferredItem<Item> GARRA_ESCAVADORA = VaporEscama.ITENS.registerSimpleItem("garra_escavadora");
    public static final DeferredItem<Item> CARCACA = VaporEscama.ITENS.registerSimpleItem("carcaca_de_toupeira_broca");
    /** Peça de armadura alternativa (sem efeito definido: pergunta 5 do plano). */
    public static final DeferredItem<Item> COURO_BLINDADO = VaporEscama.ITENS.registerSimpleItem("couro_blindado");
    public static final DeferredItem<Item> SEBO = VaporEscama.ITENS.registerSimpleItem("sebo_de_toupeira");
    public static final DeferredItem<IscaItem> ISCA = VaporEscama.ITENS.register("isca_de_toupeira_broca",
            () -> new IscaItem(new Item.Properties(), ToupeiraBroca.ID));

    /** Os itens na ordem da aba do mod. */
    public static final List<DeferredItem<? extends Item>> ITENS = List.of(CARCACA, BROCA_DE_TOUPEIRA, GARRA_ESCAVADORA, COURO_BLINDADO, SEBO, ISCA);

    /** Do construtor do mod, antes de {@code ENTIDADES.register}. */
    public static void registrar(IEventBus modBus) {
        Chefes.cadastrar(ToupeiraBroca.ID, TOUPEIRA_BROCA);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(TOUPEIRA_BROCA.get(), ToupeiraBroca.atributos().build()));
        modBus.addListener(RegistroToupeira::abas);
    }

    private static void abas(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            e.accept(OVO);
        } else if (e.getTabKey() == Maquinas.ABA.getKey()) {
            ITENS.forEach(i -> e.accept(i.get()));
        }
    }
}
