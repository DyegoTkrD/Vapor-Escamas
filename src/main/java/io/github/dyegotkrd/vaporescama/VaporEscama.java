package io.github.dyegotkrd.vaporescama;

import io.github.dyegotkrd.vaporescama.dados.Dados;
import io.github.dyegotkrd.vaporescama.entidade.BonecoTeste;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(VaporEscama.MODID)
public class VaporEscama {
    public static final String MODID = "vaporescama";

    public static final DeferredRegister<EntityType<?>> ENTIDADES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    public static final DeferredRegister.Items ITENS = DeferredRegister.createItems(MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<BonecoTeste>> BONECO_TESTE = ENTIDADES.register(BonecoTeste.ID,
            () -> EntityType.Builder.of(BonecoTeste::new, MobCategory.MISC).sized(1.0f, 1.0f).build(BonecoTeste.ID));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_BONECO_TESTE = ITENS.register(BonecoTeste.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(BONECO_TESTE, 0xB5832F, 0x3A2A1C, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<Caldrax>> CALDRAX = ENTIDADES.register(Caldrax.ID,
            () -> EntityType.Builder.of(Caldrax::new, MobCategory.MONSTER).sized(3.0f, 2.5f).build(Caldrax.ID));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_CALDRAX = ITENS.register(Caldrax.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(CALDRAX, 0x4A3F3C, 0xFF7A1A, new Item.Properties()));

    /** Chefão-chave do tier 2 (PLAN-0024): corpo abaixo de 4 blocos, as pernas são partes fora da caixa. Imune a fogo: é uma caldeira (Dyego, 2026-11-20). */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira>> ARANHA_CALDEIRA =
            ENTIDADES.register(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID, () -> EntityType.Builder
                    .of(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira::new, MobCategory.MONSTER).sized(3.75f, 3.0f).fireImmune()
                    .build(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_ARANHA_CALDEIRA = ITENS.register(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(ARANHA_CALDEIRA, 0x3A2E2A, 0xB5613C, new Item.Properties()));

    /**
     * Chefão opcional do tier 2 (PLAN-0033): 4 × 7, o primeiro monstro alto. Imune a fogo (é uma fornalha, como a aranha é
     * uma caldeira); rastreio de 8 chunks, para os 7 blocos não sumirem de longe.
     */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.dyegotkrd.vaporescama.entidade.Colosso>> COLOSSO =
            ENTIDADES.register(io.github.dyegotkrd.vaporescama.entidade.Colosso.ID, () -> EntityType.Builder
                    .of(io.github.dyegotkrd.vaporescama.entidade.Colosso::new, MobCategory.MONSTER).sized(4.0f, 7.0f).fireImmune()
                    .clientTrackingRange(8).build(io.github.dyegotkrd.vaporescama.entidade.Colosso.ID));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_COLOSSO = ITENS.register(io.github.dyegotkrd.vaporescama.entidade.Colosso.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(COLOSSO, 0x2E2A28, 0xE0662A, new Item.Properties()));

    /**
     * Peças do Colosso (PLAN-0033): braço e porta só da parte quebrada; a carcaça cai por jogador e vai à bancada, que tira
     * o núcleo e a escória; a escória vira isca no triturador.
     */
    public static final DeferredItem<Item> BRACO_PISTAO = ITENS.registerSimpleItem("braco_pistao");
    public static final DeferredItem<Item> PORTA_DA_FORNALHA = ITENS.registerSimpleItem("porta_da_fornalha");
    public static final DeferredItem<Item> CARCACA_DE_COLOSSO = ITENS.registerSimpleItem("carcaca_de_colosso");
    public static final DeferredItem<Item> NUCLEO_DA_FORNALHA = ITENS.registerSimpleItem("nucleo_da_fornalha");
    public static final DeferredItem<Item> ESCORIA_DE_FORNALHA = ITENS.registerSimpleItem("escoria_de_fornalha");
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.IscaItem> ISCA_DE_COLOSSO = ITENS.register("isca_de_colosso",
            () -> new io.github.dyegotkrd.vaporescama.covil.IscaItem(new Item.Properties(), io.github.dyegotkrd.vaporescama.entidade.Colosso.ID));

    /** Chefão 5, opcional do tier 2 (PLAN-0035): voa; corpo do tamanho do Caldrax, envergadura 7. Imune a fogo, como a aranha: é latão. */
    public static final DeferredHolder<EntityType<?>, EntityType<io.github.dyegotkrd.vaporescama.entidade.VespaRainha>> VESPA_RAINHA =
            ENTIDADES.register(io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID, () -> EntityType.Builder
                    .of(io.github.dyegotkrd.vaporescama.entidade.VespaRainha::new, MobCategory.MONSTER).sized(3.0f, 2.5f).fireImmune()
                    .build(io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID));

    public static final DeferredItem<DeferredSpawnEggItem> OVO_VESPA_RAINHA = ITENS.register(io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(VESPA_RAINHA, 0x6B4A1E, 0xD9A441, new Item.Properties()));

    /**
     * Peças da Vespa-rainha (PLAN-0035): asa e ferrão só da parte quebrada; a carcaça cai por jogador e vai à bancada,
     * de onde saem o giroscópio (um garantido na primeira morte) e a cera, que vira isca no triturador.
     */
    public static final DeferredItem<Item> ASA_DE_LATAO = ITENS.registerSimpleItem("asa_de_latao");
    public static final DeferredItem<Item> FERRAO_DE_LATAO = ITENS.registerSimpleItem("ferrao_de_latao");
    public static final DeferredItem<Item> CARCACA_DE_VESPA_RAINHA = ITENS.registerSimpleItem("carcaca_de_vespa_rainha");
    public static final DeferredItem<Item> GIROSCOPIO_DA_RAINHA = ITENS.registerSimpleItem("giroscopio_da_rainha");
    public static final DeferredItem<Item> CERA_DE_LATAO = ITENS.registerSimpleItem("cera_de_latao");
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.IscaItem> ISCA_DE_VESPA_RAINHA = ITENS.register("isca_de_vespa_rainha",
            () -> new io.github.dyegotkrd.vaporescama.covil.IscaItem(new Item.Properties(), io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID));

    /** Drops do Caldrax (GDD, seção 7). A glândula de pressão é registrada em Maquinas. */
    public static final DeferredItem<Item> ESCAMA_TERMICA = ITENS.registerSimpleItem("escama_termica");
    public static final DeferredItem<Item> CHIFRE_INCANDESCENTE = ITENS.registerSimpleItem("chifre_incandescente");
    public static final DeferredItem<Item> OLEO_DE_CALDRAX = ITENS.registerSimpleItem("oleo_de_caldrax");
    /** Cai ao quebrar a cauda (PLAN-0009): a cabeça do martelo. */
    public static final DeferredItem<Item> PONTA_DE_CAUDA = ITENS.registerSimpleItem("ponta_de_cauda");
    /** Cai do Caldrax; a Bancada de Dissecação tira dela a glândula, escamas e óleo (PLAN-0007). */
    public static final DeferredItem<Item> CARCACA_DE_CALDRAX = ITENS.registerSimpleItem("carcaca_de_caldrax");
    /** Chama o Caldrax de volta ao covil (PLAN-0007). */
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.IscaItem> ISCA_DE_CALDRAX = ITENS.register("isca_de_caldrax",
            () -> new io.github.dyegotkrd.vaporescama.covil.IscaItem(new Item.Properties(), Caldrax.ID));

    /** Aponta para o covil ainda não visitado mais perto (PLAN-0014). */
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.BussolaItem> BUSSOLA_DE_VAPOR = ITENS.register("bussola_de_vapor",
            () -> new io.github.dyegotkrd.vaporescama.covil.BussolaItem(new Item.Properties().stacksTo(1),
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.TAG_VAPOR, Caldrax.ID));

    /**
     * Peças da Aranha-caldeira (PLAN-0025). A carcaça cai por jogador e vai à bancada; o coração de pressão (do PLAN-0022,
     * em Maquinas) sai dela; garra e válvula só da parte quebrada; a fiandeira vira isca no triturador.
     */
    public static final DeferredItem<Item> CARCACA_DE_ARANHA_CALDEIRA = ITENS.registerSimpleItem("carcaca_de_aranha_caldeira");
    public static final DeferredItem<Item> CABO_DE_ARANHA = ITENS.registerSimpleItem("cabo_de_aranha");
    public static final DeferredItem<Item> FIANDEIRA = ITENS.registerSimpleItem("fiandeira");
    public static final DeferredItem<Item> GARRA_DE_ARANHA = ITENS.registerSimpleItem("garra_de_aranha");
    public static final DeferredItem<Item> VALVULA_DE_SOBREPRESSAO = ITENS.registerSimpleItem("valvula_de_sobrepressao");
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.IscaItem> ISCA_DE_ARANHA_CALDEIRA = ITENS.register("isca_de_aranha_caldeira",
            () -> new io.github.dyegotkrd.vaporescama.covil.IscaItem(new Item.Properties(), io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID));
    /** Aponta para a mina da aranha ainda não visitada mais perto (PLAN-0025). */
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.covil.BussolaItem> BUSSOLA_DE_PRESSAO = ITENS.register("bussola_de_pressao",
            () -> new io.github.dyegotkrd.vaporescama.covil.BussolaItem(new Item.Properties().stacksTo(1),
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.TAG_PRESSAO, io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID));

    /** Guia da primeira hora e escolha de classe (PLAN-0011). */
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.rpg.DiarioItem> DIARIO_DE_CAMPO = ITENS.register(
            io.github.dyegotkrd.vaporescama.rpg.DiarioItem.ID, () -> new io.github.dyegotkrd.vaporescama.rpg.DiarioItem(new Item.Properties().stacksTo(1)));

    public VaporEscama(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, ConfigServidor.SPEC);
        // Vida de chefão em grupo passa de 1024, o teto do jogo (PLAN-0024); o accesstransformer.cfg abre o campo.
        io.github.dyegotkrd.vaporescama.entidade.Chefe.subirTetoDeVida(
                (net.minecraft.world.entity.ai.attributes.RangedAttribute) net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH.value());
        io.github.dyegotkrd.vaporescama.entidade.Chefes.cadastrar(Caldrax.ID, CALDRAX);
        io.github.dyegotkrd.vaporescama.entidade.Chefes.cadastrar(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID, ARANHA_CALDEIRA);
        io.github.dyegotkrd.vaporescama.entidade.Chefes.cadastrar(io.github.dyegotkrd.vaporescama.entidade.Colosso.ID, COLOSSO);
        io.github.dyegotkrd.vaporescama.entidade.Chefes.cadastrar(io.github.dyegotkrd.vaporescama.entidade.VespaRainha.ID, VESPA_RAINHA);
        io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.registrar(modBus); // antes: põe blocos nos registros de Maquinas
        Maquinas.registrar(modBus);
        io.github.dyegotkrd.vaporescama.fluido.Gases.registrar(modBus);
        io.github.dyegotkrd.vaporescama.mundo.Minerios.registrar(modBus);
        io.github.dyegotkrd.vaporescama.entidade.Mobs.registrar(modBus); // antes de ENTIDADES.register: põe os tipos no registro
        io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.registrar(modBus); // PLAN-0036: idem
        io.github.dyegotkrd.vaporescama.entidade.Leviatas.registrar(modBus); // PLAN-0034; idem
        io.github.dyegotkrd.vaporescama.entidade.Montarias.registrar(modBus); // PLAN-0037; idem
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(new DadosMaquinas());
            e.addListener(new io.github.dyegotkrd.vaporescama.combate.DadosMonstro());
            e.addListener(new io.github.dyegotkrd.vaporescama.jogador.Esquiva.Dados());
            e.addListener(new io.github.dyegotkrd.vaporescama.equipamento.Habilidades.Dados());
            e.addListener(new io.github.dyegotkrd.vaporescama.rpg.DadosRpg());
        });
        io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.iniciar();
        ENTIDADES.register(modBus);
        io.github.dyegotkrd.vaporescama.rpg.EventosRpg.registrar(modBus); // antes de TIPOS.register: põe o attachment do progresso
        io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.TIPOS.register(modBus);
        ITENS.register(modBus);
        io.github.dyegotkrd.vaporescama.som.Sons.REGISTRO.register(modBus);
        io.github.dyegotkrd.vaporescama.jogador.Efeitos.REGISTRO.register(modBus);
        modBus.addListener(io.github.dyegotkrd.vaporescama.equipamento.Equipamento::registrar);
        io.github.dyegotkrd.vaporescama.equipamento.Componentes.REGISTRO.register(modBus);
        io.github.dyegotkrd.vaporescama.equipamento.MateriaisArmadura.REGISTRO.register(modBus);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.Habilidades::aoReceberDano);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo::aoAtualizar);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.registries.datamaps.DataMapsUpdatedEvent e) -> io.github.dyegotkrd.vaporescama.maquina.MaquinaBancadaBE.aoAtualizarDados(e));
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.Habilidades::aoCausarDano);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.Habilidades::aoTickJogador);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.Equipamento::aoCalcularAtributos);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo::aoReceberDano);
        modBus.addListener(VaporEscama::atributos);
        modBus.addListener(VaporEscama::abaCriativa);
        modBus.addListener(Dados::gerar);
        if (io.github.dyegotkrd.vaporescama.teste.ReceptorFeTeste.ligado()) {
            modBus.addListener(io.github.dyegotkrd.vaporescama.teste.ReceptorFeTeste::registrar);
        }
        NeoForge.EVENT_BUS.addListener(Comandos::registrar);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.covil.Covis::aoTick);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.maquina.TuboBlock::aoTickNivel);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.maquina.TorretaBE::aoDropar);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            DadosMaquinas.limpar();
            io.github.dyegotkrd.vaporescama.combate.DadosMonstro.limpar();
            io.github.dyegotkrd.vaporescama.jogador.Esquiva.limpar();
            io.github.dyegotkrd.vaporescama.equipamento.Habilidades.limpar();
            io.github.dyegotkrd.vaporescama.rpg.DadosRpg.limpar();
            io.github.dyegotkrd.vaporescama.teste.ReceptorFeTeste.RECEBIDO.clear();
        });
        modBus.addListener(io.github.dyegotkrd.vaporescama.jogador.Esquiva::registrar);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.jogador.Esquiva::aoReceberDano);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.jogador.Esquiva::aoTrocarEquipamento);
        NeoForge.EVENT_BUS.addListener(io.github.dyegotkrd.vaporescama.equipamento.Habilidades::aoTrocarEquipamento);
    }

    private static void atributos(EntityAttributeCreationEvent event) {
        event.put(BONECO_TESTE.get(), BonecoTeste.atributos().build());
        event.put(CALDRAX.get(), Caldrax.atributos().build());
        event.put(ARANHA_CALDEIRA.get(), io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.atributos().build());
        event.put(COLOSSO.get(), io.github.dyegotkrd.vaporescama.entidade.Colosso.atributos().build());
        event.put(VESPA_RAINHA.get(), io.github.dyegotkrd.vaporescama.entidade.VespaRainha.atributos().build());
    }

    private static void abaCriativa(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(OVO_BONECO_TESTE);
            event.accept(OVO_CALDRAX);
            event.accept(OVO_ARANHA_CALDEIRA);
            event.accept(OVO_COLOSSO);
            event.accept(OVO_VESPA_RAINHA);
        }
    }
}
