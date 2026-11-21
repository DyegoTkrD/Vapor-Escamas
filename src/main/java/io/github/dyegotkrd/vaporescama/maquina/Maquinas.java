package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBlock;
import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;
import java.util.function.Function;

/** Registro do tier 1 de vapor (PLAN-0004): blocos, blocos-entidade, receita do triturador, glândula e aba criativa. */
public final class Maquinas {
    private Maquinas() {}

    public static final DeferredRegister.Blocks BLOCOS = DeferredRegister.createBlocks(VaporEscama.MODID);
    public static final DeferredRegister.Items ITENS = DeferredRegister.createItems(VaporEscama.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, VaporEscama.MODID);
    public static final DeferredRegister<RecipeType<?>> TIPOS = DeferredRegister.create(Registries.RECIPE_TYPE, VaporEscama.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZADORES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, VaporEscama.MODID);
    public static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, VaporEscama.MODID);
    public static final DeferredRegister<CreativeModeTab> ABAS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, VaporEscama.MODID);

    private static BlockBehaviour.Properties metal(MapColor cor) {
        return BlockBehaviour.Properties.of().mapColor(cor).strength(3.5f, 6f).requiresCorrectToolForDrops().sound(SoundType.COPPER);
    }

    private static <B extends Block> DeferredBlock<B> bloco(String nome, Function<BlockBehaviour.Properties, B> fabrica, BlockBehaviour.Properties props) {
        DeferredBlock<B> b = BLOCOS.register(nome, () -> fabrica.apply(props));
        ITENS.register(nome, () -> new BlockItem(b.get(), new Item.Properties()));
        return b;
    }

    public static final DeferredBlock<TuboBlock> TUBO = bloco("tubo", p -> new TuboBlock("tubo", p), metal(MapColor.COLOR_ORANGE).strength(1.5f, 6f).noOcclusion());
    /** Média pressão (PLAN-0022): o mesmo tubo, com o teto do {@code tubo_reforcado.json}. */
    public static final DeferredBlock<TuboBlock> TUBO_REFORCADO = bloco("tubo_reforcado", p -> new TuboBlock("tubo_reforcado", p),
            metal(MapColor.COLOR_RED).strength(2.5f, 6f).noOcclusion());
    public static final DeferredBlock<ManometroBlock> MANOMETRO = bloco("manometro", p -> new ManometroBlock("manometro", p), metal(MapColor.GOLD));
    public static final DeferredBlock<ValvulaBlock> VALVULA = bloco("valvula", p -> new ValvulaBlock("valvula", p), metal(MapColor.GOLD));
    /** Liga a rede de média pressão à de baixa (PLAN-0022); fora das redes. */
    public static final DeferredBlock<RedutorBlock> REDUTOR = bloco("redutor", RedutorBlock::new, metal(MapColor.COLOR_RED));
    /** Aparato de média pressão (PLAN-0022): mesmos blocos, outro JSON. */
    public static final DeferredBlock<ManometroBlock> MANOMETRO_REFORCADO = bloco("manometro_reforcado",
            p -> new ManometroBlock("manometro_reforcado", p), metal(MapColor.COLOR_RED));
    public static final DeferredBlock<ValvulaBlock> VALVULA_REFORCADA = bloco("valvula_reforcada",
            p -> new ValvulaBlock("valvula_reforcada", p), metal(MapColor.COLOR_RED));
    public static final DeferredBlock<CaldeiraBlock> CALDEIRA = bloco("caldeira", p -> new CaldeiraBlock("caldeira", Maquinas.GLANDULA_DE_PRESSAO, p),
            metal(MapColor.COLOR_ORANGE).lightLevel(e -> e.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.PARADA ? 0 : 10));
    /** Caldeira de média pressão (PLAN-0022): o núcleo é o coração de pressão. */
    public static final DeferredBlock<CaldeiraBlock> CALDEIRA_MEDIA = bloco("caldeira_media",
            p -> new CaldeiraBlock("caldeira_media", Maquinas.CORACAO_DE_PRESSAO, p),
            metal(MapColor.COLOR_RED).lightLevel(e -> e.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.PARADA ? 0 : 10));
    public static final DeferredBlock<TrituradorBlock> TRITURADOR = bloco("triturador", p -> new TrituradorBlock("triturador", p), metal(MapColor.METAL));
    /** Máquinas de média pressão (PLAN-0022): faixa 16 a 24, mais rápidas e mais baratas em vapor por item. */
    public static final DeferredBlock<TrituradorBlock> TRITURADOR_MEDIO = bloco("triturador_medio", p -> new TrituradorBlock("triturador_medio", p),
            metal(MapColor.COLOR_RED));
    public static final DeferredBlock<ConversorBlock> CONVERSOR = bloco("conversor", ConversorBlock::new, metal(MapColor.GOLD));
    public static final DeferredBlock<FornalhaBlock> FORNALHA = bloco("fornalha_vapor", p -> new FornalhaBlock("fornalha_vapor", p),
            metal(MapColor.METAL).lightLevel(e -> e.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.PARADA ? 0 : 13));
    public static final DeferredBlock<FornalhaBlock> FORNALHA_MEDIA = bloco("fornalha_media", p -> new FornalhaBlock("fornalha_media", p),
            metal(MapColor.COLOR_RED).lightLevel(e -> e.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.PARADA ? 0 : 13));
    /** Torreta de rebites (PLAN-0040): máquina de média pressão que atira em mob hostil. */
    public static final DeferredBlock<TorretaBlock> TORRETA = bloco("torreta_de_rebites", p -> new TorretaBlock("torreta_de_rebites", p),
            metal(MapColor.COLOR_RED).noOcclusion());
    public static final DeferredBlock<TanqueBlock> TANQUE = bloco("tanque_vapor", TanqueBlock::new, metal(MapColor.COLOR_ORANGE));
    public static final DeferredBlock<BancadaBlock> BANCADA = bloco("bancada_de_dissecacao", p -> new BancadaBlock("bancada", p), metal(MapColor.METAL));
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.montagem.MontadoraBlock> MONTADORA = bloco("montadora",
            io.github.dyegotkrd.vaporescama.montagem.MontadoraBlock::new, metal(MapColor.METAL));
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBlock> AJUSTE = bloco("bancada_ajuste",
            io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBlock::new, metal(MapColor.METAL));
    /** Forja a vapor (PLAN-0041): molde + lingotes → parte de arma, na faixa média. */
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.forja.ForjaBlock> FORJA = bloco("forja_a_vapor",
            io.github.dyegotkrd.vaporescama.forja.ForjaBlock::new,
            metal(MapColor.COLOR_RED).lightLevel(e -> e.getValue(EstadoMaquina.PROPRIEDADE) == EstadoMaquina.PARADA ? 0 : 13));

    /** Fluido (PLAN-0026): tanque, tubo e bomba de fluido, e a lavadora de minério de média pressão. */
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBlock> TANQUE_FLUIDO = bloco("tanque_fluido",
            io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBlock::new, metal(MapColor.COLOR_LIGHT_BLUE).noOcclusion());
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.fluido.TuboFluidoBlock> TUBO_FLUIDO = bloco("tubo_fluido",
            io.github.dyegotkrd.vaporescama.fluido.TuboFluidoBlock::new, metal(MapColor.COLOR_LIGHT_BLUE).strength(1.5f, 6f).noOcclusion());
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.fluido.BombaBlock> BOMBA = bloco("bomba",
            io.github.dyegotkrd.vaporescama.fluido.BombaBlock::new, metal(MapColor.COLOR_RED));
    public static final DeferredBlock<LavadoraBlock> LAVADORA = bloco("lavadora", LavadoraBlock::new, metal(MapColor.COLOR_RED));
    /** Bancada do tier 2 (PLAN-0030): média pressão, faz as receitas de tier 2 e tem tanque de saída para o fluido da receita. */
    public static final DeferredBlock<BancadaBlock> BANCADA_MEDIA = bloco("bancada_de_dissecacao_media",
            p -> new BancadaBlock("bancada_de_dissecacao_media", p), metal(MapColor.COLOR_RED));
    /** Logística do tier 2 (PLAN-0027): tubo de item, tubo de filtro e extrator a vapor. */
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.logistica.TuboItemBlock> TUBO_ITEM = bloco("tubo_item",
            io.github.dyegotkrd.vaporescama.logistica.TuboItemBlock::new, metal(MapColor.GOLD).strength(1.5f, 6f).noOcclusion());
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBlock> TUBO_FILTRO = bloco("tubo_filtro",
            io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBlock::new, metal(MapColor.GOLD).strength(1.5f, 6f).noOcclusion());
    public static final DeferredBlock<io.github.dyegotkrd.vaporescama.logistica.ExtratorBlock> EXTRATOR = bloco("extrator",
            io.github.dyegotkrd.vaporescama.logistica.ExtratorBlock::new, metal(MapColor.COLOR_RED));

    /** Núcleo da caldeira. Sai da dissecação da carcaça do Caldrax; a primeira de cada jogador vem na primeira morte (PLAN-0007, MarcaGlandula). */
    public static final DeferredItem<Item> GLANDULA_DE_PRESSAO = ITENS.registerSimpleItem("glandula_de_pressao");
    /** Núcleo da caldeira de média pressão (PLAN-0022). A fonte é a Aranha-caldeira (PLAN-0025); até lá, só pelo criativo. */
    public static final DeferredItem<Item> CORACAO_DE_PRESSAO = ITENS.registerSimpleItem("coracao_de_pressao");
    /** Reagente do minério 4x (PLAN-0030): sai da carcaça do sapo-alambique e vira gás na bancada do tier 2. */
    public static final DeferredItem<Item> REAGENTE = ITENS.registerSimpleItem("reagente");

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CaldeiraBE>> CALDEIRA_BE = BES.register("caldeira",
            () -> BlockEntityType.Builder.of(CaldeiraBE::new, CALDEIRA.get(), CALDEIRA_MEDIA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrituradorBE>> TRITURADOR_BE = BES.register("triturador",
            () -> BlockEntityType.Builder.of(TrituradorBE::new, TRITURADOR.get(), TRITURADOR_MEDIO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FornalhaBE>> FORNALHA_BE = BES.register("fornalha_vapor",
            () -> BlockEntityType.Builder.of(FornalhaBE::new, FORNALHA.get(), FORNALHA_MEDIA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BancadaBE>> BANCADA_BE = BES.register("bancada_de_dissecacao",
            () -> BlockEntityType.Builder.of(BancadaBE::new, BANCADA.get(), BANCADA_MEDIA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.montagem.MontadoraBE>> MONTADORA_BE =
            BES.register("montadora", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.montagem.MontadoraBE::new, MONTADORA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE>> AJUSTE_BE =
            BES.register("bancada_ajuste", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE::new, AJUSTE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.forja.ForjaBE>> FORJA_BE =
            BES.register("forja_a_vapor", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.forja.ForjaBE::new, FORJA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ManometroBE>> MANOMETRO_BE = BES.register("manometro",
            () -> BlockEntityType.Builder.of(ManometroBE::new, MANOMETRO.get(), MANOMETRO_REFORCADO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConversorBE>> CONVERSOR_BE = BES.register("conversor",
            () -> BlockEntityType.Builder.of(ConversorBE::new, CONVERSOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBE>> TANQUE_FLUIDO_BE =
            BES.register("tanque_fluido", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.fluido.TanqueFluidoBE::new, TANQUE_FLUIDO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.fluido.BombaBE>> BOMBA_BE =
            BES.register("bomba", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.fluido.BombaBE::new, BOMBA.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<LavadoraBE>> LAVADORA_BE = BES.register("lavadora",
            () -> BlockEntityType.Builder.of(LavadoraBE::new, LAVADORA.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.logistica.ExtratorBE>> EXTRATOR_BE =
            BES.register("extrator", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.logistica.ExtratorBE::new, EXTRATOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBE>> TUBO_FILTRO_BE =
            BES.register("tubo_filtro", () -> BlockEntityType.Builder.of(io.github.dyegotkrd.vaporescama.logistica.TuboFiltroBE::new, TUBO_FILTRO.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TorretaBE>> TORRETA_BE = BES.register("torreta_de_rebites",
            () -> BlockEntityType.Builder.of(TorretaBE::new, TORRETA.get()).build(null));

    public static final DeferredHolder<RecipeType<?>, RecipeType<ReceitaTriturador>> TIPO_TRITURADOR = TIPOS.register("triturador",
            () -> RecipeType.simple(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "triturador")));
    public static final DeferredHolder<RecipeSerializer<?>, ReceitaTriturador.Serializador> SERIALIZADOR_TRITURADOR =
            SERIALIZADORES.register("triturador", ReceitaTriturador.Serializador::new);
    public static final DeferredHolder<RecipeType<?>, RecipeType<ReceitaLavadora>> TIPO_LAVADORA = TIPOS.register("lavadora",
            () -> RecipeType.simple(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "lavadora")));
    public static final DeferredHolder<RecipeSerializer<?>, ReceitaLavadora.Serializador> SERIALIZADOR_LAVADORA =
            SERIALIZADORES.register("lavadora", ReceitaLavadora.Serializador::new);
    public static final DeferredHolder<RecipeType<?>, RecipeType<ReceitaDissecacao>> TIPO_DISSECACAO = TIPOS.register("dissecacao",
            () -> RecipeType.simple(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "dissecacao")));
    public static final DeferredHolder<RecipeSerializer<?>, ReceitaDissecacao.Serializador> SERIALIZADOR_DISSECACAO =
            SERIALIZADORES.register("dissecacao", ReceitaDissecacao.Serializador::new);

    public static final DeferredHolder<RecipeType<?>, RecipeType<io.github.dyegotkrd.vaporescama.forja.ReceitaForja>> TIPO_FORJA = TIPOS.register("forja",
            () -> RecipeType.simple(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "forja")));
    public static final DeferredHolder<RecipeSerializer<?>, io.github.dyegotkrd.vaporescama.forja.ReceitaForja.Serializador> SERIALIZADOR_FORJA =
            SERIALIZADORES.register("forja", io.github.dyegotkrd.vaporescama.forja.ReceitaForja.Serializador::new);

    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<MenuMaquina>> MENU =
            MENUS.register("maquina", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(MenuMaquina::doCliente));
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<io.github.dyegotkrd.vaporescama.logistica.MenuFiltro>> MENU_FILTRO =
            MENUS.register("filtro", () -> new net.minecraft.world.inventory.MenuType<>(io.github.dyegotkrd.vaporescama.logistica.MenuFiltro::new,
                    net.minecraft.world.flag.FeatureFlags.VANILLA_SET));

    /** As máquinas que contam como descoberta ao colocar (PLAN-0011); gerada de {@link #TODOS}: máquina nova entra sozinha. */
    public static final net.minecraft.tags.TagKey<Block> TAG = net.minecraft.tags.BlockTags.create(
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "maquinas"));
    public static final List<DeferredBlock<? extends Block>> TODOS = List.of(TUBO, MANOMETRO, VALVULA, CALDEIRA, TRITURADOR, CONVERSOR, FORNALHA, TANQUE, BANCADA, MONTADORA, AJUSTE,
            TUBO_REFORCADO, VALVULA_REFORCADA, MANOMETRO_REFORCADO, REDUTOR, CALDEIRA_MEDIA, TRITURADOR_MEDIO, FORNALHA_MEDIA,
            TANQUE_FLUIDO, TUBO_FLUIDO, BOMBA, LAVADORA, BANCADA_MEDIA,
            TUBO_ITEM, TUBO_FILTRO, EXTRATOR, TORRETA, FORJA);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> ABA = ABAS.register("vapor", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.vaporescama"))
            .icon(() -> CALDEIRA.get().asItem().getDefaultInstance())
            .displayItems((p, saida) -> {
                TODOS.forEach(b -> saida.accept(b.get()));
                saida.accept(GLANDULA_DE_PRESSAO.get());
                saida.accept(CORACAO_DE_PRESSAO.get());
                saida.accept(REAGENTE.get());
                saida.accept(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE_CHAMARIZ.get());
                saida.accept(VaporEscama.ESCAMA_TERMICA.get());
                saida.accept(VaporEscama.CHIFRE_INCANDESCENTE.get());
                saida.accept(VaporEscama.OLEO_DE_CALDRAX.get());
                saida.accept(VaporEscama.ISCA_DE_CALDRAX.get());
                saida.accept(VaporEscama.BUSSOLA_DE_VAPOR.get());
                saida.accept(VaporEscama.DIARIO_DE_CAMPO.get());
                saida.accept(VaporEscama.CARCACA_DE_CALDRAX.get());
                saida.accept(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.MARTELO.get());
                saida.accept(VaporEscama.PONTA_DE_CAUDA.get());
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.ARMADURA_DE_ADAMANTINO.forEach(peca -> saida.accept(peca.get()));
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI_ENGRENADO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_MOLA.get());
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.ARMAS_DE_FOGO_E_MUNICAO.forEach(i -> saida.accept(i.get()));
                io.github.dyegotkrd.vaporescama.entidade.Mobs.DROPS.forEach(d -> saida.accept(d.get()));
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PICARETA_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.MACHADO_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PA_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.ENXADA_DE_ORICALCO.get());
                saida.accept(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA_DE_CHIFRE.get());
                io.github.dyegotkrd.vaporescama.mundo.Minerios.ITENS.getEntries().forEach(i -> saida.accept(i.get()));
                // Aranha-caldeira (PLAN-0025)
                java.util.stream.Stream.of(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA, VaporEscama.CABO_DE_ARANHA, VaporEscama.FIANDEIRA,
                        VaporEscama.GARRA_DE_ARANHA, VaporEscama.VALVULA_DE_SOBREPRESSAO, VaporEscama.ISCA_DE_ARANHA_CALDEIRA,
                        VaporEscama.BUSSOLA_DE_PRESSAO).forEach(i -> saida.accept(i.get()));
                java.util.stream.Stream.of(VaporEscama.BRACO_PISTAO, VaporEscama.PORTA_DA_FORNALHA, VaporEscama.CARCACA_DE_COLOSSO,
                        VaporEscama.NUCLEO_DA_FORNALHA, VaporEscama.ESCORIA_DE_FORNALHA, VaporEscama.ISCA_DE_COLOSSO).forEach(i -> saida.accept(i.get())); // PLAN-0033
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.TIER2.forEach(i -> saida.accept(i.get())); // PLAN-0031
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.MOLDES.forEach(i -> saida.accept(i.get())); // PLAN-0041
                io.github.dyegotkrd.vaporescama.entidade.Leviatas.ITENS.forEach(i -> saida.accept(i.get())); // Leviatã de rio (PLAN-0034)
                java.util.stream.Stream.of(VaporEscama.ASA_DE_LATAO, VaporEscama.FERRAO_DE_LATAO, VaporEscama.CARCACA_DE_VESPA_RAINHA,
                        VaporEscama.GIROSCOPIO_DA_RAINHA, VaporEscama.CERA_DE_LATAO, VaporEscama.ISCA_DE_VESPA_RAINHA).forEach(i -> saida.accept(i.get())); // PLAN-0035
            }).build());

    public static void registrar(IEventBus modBus) {
        BLOCOS.register(modBus);
        ITENS.register(modBus);
        BES.register(modBus);
        TIPOS.register(modBus);
        SERIALIZADORES.register(modBus);
        ABAS.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Maquinas::capacidades);
    }

    private static void capacidades(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, CALDEIRA_BE.get(), (be, lado) -> be.externo()); // só recebe (PLAN-0027)
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TRITURADOR_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FORNALHA_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, BANCADA_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MONTADORA_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, AJUSTE_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, FORJA_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, CONVERSOR_BE.get(), (be, lado) -> be.energia());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, LAVADORA_BE.get(), (be, lado) -> be.itens());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, LAVADORA_BE.get(), (be, lado) -> be.fluido());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TANQUE_FLUIDO_BE.get(), (be, lado) -> be.fluido());
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BANCADA_BE.get(), (be, lado) -> be.fluido());
    }
}
