package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Os mobs do Overworld tier 1 (PLAN-0010): tipos, ovos, drops, atributos e a regra de posicionamento do spawn natural.
 * O peso e o tamanho do grupo ficam no biome modifier ({@code neoforge/biome_modifier/spawn_<mob>.json}); a regra de luz,
 * chão e lugar é mecânica, aqui.
 */
public final class Mobs {
    private Mobs() {}

    public static final DeferredHolder<EntityType<?>, EntityType<SoldadoAutomato>> SOLDADO_AUTOMATO = VaporEscama.ENTIDADES.register(
            SoldadoAutomato.ID, () -> EntityType.Builder.of(SoldadoAutomato::new, MobCategory.MONSTER).sized(0.8f, 2.0f)
                    .clientTrackingRange(8).build(SoldadoAutomato.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_SOLDADO_AUTOMATO = VaporEscama.ITENS.register(SoldadoAutomato.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(SOLDADO_AUTOMATO, 0x3A3D42, 0xB5613C, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<BesouroCouracado>> BESOURO_COURACADO = VaporEscama.ENTIDADES.register(
            BesouroCouracado.ID, () -> EntityType.Builder.of(BesouroCouracado::new, MobCategory.MONSTER).sized(0.9f, 0.6f)
                    .clientTrackingRange(8).build(BesouroCouracado.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_BESOURO_COURACADO = VaporEscama.ITENS.register(BesouroCouracado.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(BESOURO_COURACADO, 0x45412F, 0x7E7860, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<LagartoDeFuligem>> LAGARTO_DE_FULIGEM = VaporEscama.ENTIDADES.register(
            LagartoDeFuligem.ID, () -> EntityType.Builder.of(LagartoDeFuligem::new, MobCategory.MONSTER).sized(0.6f, 0.4f)
                    .fireImmune().clientTrackingRange(8).build(LagartoDeFuligem.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_LAGARTO_DE_FULIGEM = VaporEscama.ITENS.register(LagartoDeFuligem.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(LAGARTO_DE_FULIGEM, 0x332C29, 0xFF7A1A, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<CaoMecanico>> CAO_MECANICO = VaporEscama.ENTIDADES.register(
            CaoMecanico.ID, () -> EntityType.Builder.of(CaoMecanico::new, MobCategory.MONSTER).sized(0.7f, 0.85f)
                    .clientTrackingRange(8).build(CaoMecanico.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_CAO_MECANICO = VaporEscama.ITENS.register(CaoMecanico.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(CAO_MECANICO, 0x3A3D42, 0xB8893A, new Item.Properties()));
    public static final DeferredHolder<EntityType<?>, EntityType<AveDeFole>> AVE_DE_FOLE = VaporEscama.ENTIDADES.register(
            AveDeFole.ID, () -> EntityType.Builder.of(AveDeFole::new, MobCategory.MONSTER).sized(0.8f, 0.7f)
                    .clientTrackingRange(8).build(AveDeFole.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_AVE_DE_FOLE = VaporEscama.ITENS.register(AveDeFole.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(AVE_DE_FOLE, 0x6B4630, 0xB8893A, new Item.Properties()));

    // Tier 2 (PLAN-0028): sem trava de tier (decisão do Dyego, 2026-11-19); o que segura é o lugar e o peso de spawn.
    public static final DeferredHolder<EntityType<?>, EntityType<TecelaoDeCabos>> TECELAO_DE_CABOS = VaporEscama.ENTIDADES.register(
            TecelaoDeCabos.ID, () -> EntityType.Builder.of(TecelaoDeCabos::new, MobCategory.MONSTER).sized(1.0f, 0.6f)
                    .clientTrackingRange(8).build(TecelaoDeCabos.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_TECELAO_DE_CABOS = VaporEscama.ITENS.register(TecelaoDeCabos.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(TECELAO_DE_CABOS, 0x7A5524, 0xE0B860, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<OperarioDeForja>> OPERARIO_DE_FORJA = VaporEscama.ENTIDADES.register(
            OperarioDeForja.ID, () -> EntityType.Builder.of(OperarioDeForja::new, MobCategory.MONSTER).sized(1.0f, 2.2f)
                    .clientTrackingRange(8).build(OperarioDeForja.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_OPERARIO_DE_FORJA = VaporEscama.ITENS.register(OperarioDeForja.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(OPERARIO_DE_FORJA, 0x3A3D42, 0xFF7A1A, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<AtiradorDeRebites>> ATIRADOR_DE_REBITES = VaporEscama.ENTIDADES.register(
            AtiradorDeRebites.ID, () -> EntityType.Builder.of(AtiradorDeRebites::new, MobCategory.MONSTER).sized(0.7f, 1.9f)
                    .clientTrackingRange(8).build(AtiradorDeRebites.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_ATIRADOR_DE_REBITES = VaporEscama.ITENS.register(AtiradorDeRebites.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(ATIRADOR_DE_REBITES, 0x5C6068, 0xB5613C, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<ZangaoDeLatao>> ZANGAO_DE_LATAO = VaporEscama.ENTIDADES.register(
            ZangaoDeLatao.ID, () -> EntityType.Builder.of(ZangaoDeLatao::new, MobCategory.MONSTER).sized(0.7f, 0.6f)
                    .clientTrackingRange(8).build(ZangaoDeLatao.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_ZANGAO_DE_LATAO = VaporEscama.ITENS.register(ZangaoDeLatao.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(ZANGAO_DE_LATAO, 0xB8893A, 0x3A3D42, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<VermeBroca>> VERME_BROCA = VaporEscama.ENTIDADES.register(
            VermeBroca.ID, () -> EntityType.Builder.of(VermeBroca::new, MobCategory.MONSTER).sized(1.2f, 0.9f)
                    .clientTrackingRange(8).build(VermeBroca.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_VERME_BROCA = VaporEscama.ITENS.register(VermeBroca.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(VERME_BROCA, 0x4A403A, 0xBDB8AC, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<SapoAlambique>> SAPO_ALAMBIQUE = VaporEscama.ENTIDADES.register(
            SapoAlambique.ID, () -> EntityType.Builder.of(SapoAlambique::new, MobCategory.MONSTER).sized(1.0f, 0.9f)
                    .clientTrackingRange(8).build(SapoAlambique.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_SAPO_ALAMBIQUE = VaporEscama.ITENS.register(SapoAlambique.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(SAPO_ALAMBIQUE, 0xB5613C, 0x9AAAC2, new Item.Properties()));

    // Tier 2 aquático (PLAN-0029): os nadadores estendem MonstroAquatico; nascem na água (IN_WATER), sem trava de tier.
    public static final DeferredHolder<EntityType<?>, EntityType<PiranhaDeRebite>> PIRANHA_DE_REBITE = VaporEscama.ENTIDADES.register(
            PiranhaDeRebite.ID, () -> EntityType.Builder.of(PiranhaDeRebite::new, MobCategory.MONSTER).sized(0.5f, 0.4f)
                    .clientTrackingRange(8).build(PiranhaDeRebite.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_PIRANHA_DE_REBITE = VaporEscama.ITENS.register(PiranhaDeRebite.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(PIRANHA_DE_REBITE, 0x5C6068, 0xB8893A, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<EnguiaDeBobina>> ENGUIA_DE_BOBINA = VaporEscama.ENTIDADES.register(
            EnguiaDeBobina.ID, () -> EntityType.Builder.of(EnguiaDeBobina::new, MobCategory.MONSTER).sized(0.8f, 0.5f)
                    .clientTrackingRange(8).build(EnguiaDeBobina.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_ENGUIA_DE_BOBINA = VaporEscama.ITENS.register(EnguiaDeBobina.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(ENGUIA_DE_BOBINA, 0x3A3D42, 0xD98A5F, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<SanguessugaDeFole>> SANGUESSUGA_DE_FOLE = VaporEscama.ENTIDADES.register(
            SanguessugaDeFole.ID, () -> EntityType.Builder.of(SanguessugaDeFole::new, MobCategory.MONSTER).sized(0.6f, 0.4f)
                    .clientTrackingRange(8).build(SanguessugaDeFole.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_SANGUESSUGA_DE_FOLE = VaporEscama.ITENS.register(SanguessugaDeFole.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(SANGUESSUGA_DE_FOLE, 0x452C20, 0x8C5F3F, new Item.Properties()));

    public static final DeferredHolder<EntityType<?>, EntityType<CaranguejoEscafandro>> CARANGUEJO_ESCAFANDRO = VaporEscama.ENTIDADES.register(
            CaranguejoEscafandro.ID, () -> EntityType.Builder.of(CaranguejoEscafandro::new, MobCategory.MONSTER).sized(1.2f, 0.8f)
                    .clientTrackingRange(8).build(CaranguejoEscafandro.ID));
    public static final DeferredItem<DeferredSpawnEggItem> OVO_CARANGUEJO_ESCAFANDRO = VaporEscama.ITENS.register(CaranguejoEscafandro.ID + "_spawn_egg",
            () -> new DeferredSpawnEggItem(CARANGUEJO_ESCAFANDRO, 0x3A3D42, 0xE0B860, new Item.Properties()));

    /** Drops do soldado: a engrenagem vai ao chassi (PLAN-0009, Fase 8) e ao triturador; a placa, ao reforço de armadura. */
    public static final DeferredItem<Item> ENGRENAGEM = VaporEscama.ITENS.registerSimpleItem("engrenagem");
    public static final DeferredItem<Item> PLACA_REBITADA = VaporEscama.ITENS.registerSimpleItem("placa_rebitada");
    /** Besouro: reforço de armadura e triturador (farinha de osso). */
    public static final DeferredItem<Item> CARAPACA_DE_BESOURO = VaporEscama.ITENS.registerSimpleItem("carapaca_de_besouro");
    /** Lagarto: reforço (lubrifica, como o óleo de Caldrax) e combustível da caldeira. */
    public static final DeferredItem<Item> GLANDULA_DE_OLEO = VaporEscama.ITENS.registerSimpleItem("glandula_de_oleo");
    /** Cão: a mola vai à empunhadura (PLAN-0009, Fase 8); mola e mandíbula, ao triturador. */
    public static final DeferredItem<Item> MOLA = VaporEscama.ITENS.registerSimpleItem("mola");
    public static final DeferredItem<Item> MANDIBULA_MECANICA = VaporEscama.ITENS.registerSimpleItem("mandibula_mecanica");
    /** Ave: reforço de armadura (fôlego) e triturador (couro). */
    public static final DeferredItem<Item> MEMBRANA_DE_FOLE = VaporEscama.ITENS.registerSimpleItem("membrana_de_fole");

    /** Tecelão: empunhadura de arma (parte) e triturador (linha). */
    public static final DeferredItem<Item> CABO_TRANCADO = VaporEscama.ITENS.registerSimpleItem("cabo_trancado");

    /** Operário: reforço de armadura (proteção térmica) e triturador (pepitas de ferro). */
    public static final DeferredItem<Item> PLACA_DE_FORNALHA = VaporEscama.ITENS.registerSimpleItem("placa_de_fornalha");

    /** Atirador: munição (PLAN-0032 faz a bala) e triturador (pepita de ferro). */
    public static final DeferredItem<Item> REBITE = VaporEscama.ITENS.registerSimpleItem("rebite");

    /** Zangão: combustível (o dobro da glândula de óleo). */
    public static final DeferredItem<Item> FAVO_DE_OLEO = VaporEscama.ITENS.registerSimpleItem("favo_de_oleo");

    /** Verme: reforço de arma (brocada) e triturador (pederneira). */
    public static final DeferredItem<Item> PONTA_DE_BROCA = VaporEscama.ITENS.registerSimpleItem("ponta_de_broca");

    /** Sapo: a carcaça limpa vai à dissecação de tier 2 (receita e reagente no PLAN-0030). */
    public static final DeferredItem<Item> CARCACA_DE_SAPO_ALAMBIQUE = VaporEscama.ITENS.registerSimpleItem("carcaca_de_sapo_alambique");

    /** Piranha: reforço de armadura (nado) e triturador (pó de cobre). */
    public static final DeferredItem<Item> NADADEIRA_DE_LATAO = VaporEscama.ITENS.registerSimpleItem("nadadeira_de_latao");

    /** Enguia: chassi de arma (parte) e triturador (pó de cobre). */
    public static final DeferredItem<Item> BOBINA_DE_ENGUIA = VaporEscama.ITENS.registerSimpleItem("bobina_de_enguia");

    /** Sanguessuga: reforço de armadura (fôlego na água) e triturador (bola de slime). */
    public static final DeferredItem<Item> BEXIGA_DE_AR = VaporEscama.ITENS.registerSimpleItem("bexiga_de_ar");

    /** Caranguejo: reforço de armadura (escafandrada) e triturador (pepitas de ferro). */
    public static final DeferredItem<Item> PLACA_DE_ESCAFANDRO = VaporEscama.ITENS.registerSimpleItem("placa_de_escafandro");

    /** Drone-chamariz do Engenheiro (PLAN-0040): o item e a entidade que ele lança. */
    public static final DeferredItem<io.github.dyegotkrd.vaporescama.equipamento.DroneItem> DRONE_CHAMARIZ = VaporEscama.ITENS.register("drone_chamariz",
            () -> new io.github.dyegotkrd.vaporescama.equipamento.DroneItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<EntityType<?>, EntityType<Drone>> DRONE = VaporEscama.ENTIDADES.register("drone_chamariz",
            () -> EntityType.Builder.<Drone>of(Drone::new, MobCategory.MISC).sized(0.5f, 0.5f).clientTrackingRange(8).updateInterval(10)
                    .build("drone_chamariz"));

    /** Os drops dos mobs, na ordem da aba do mod. */
    public static final java.util.List<DeferredItem<Item>> DROPS = java.util.List.of(ENGRENAGEM, PLACA_REBITADA, CARAPACA_DE_BESOURO,
            GLANDULA_DE_OLEO, MOLA, MANDIBULA_MECANICA, MEMBRANA_DE_FOLE, CABO_TRANCADO, PLACA_DE_FORNALHA, REBITE, FAVO_DE_OLEO, PONTA_DE_BROCA, CARCACA_DE_SAPO_ALAMBIQUE, NADADEIRA_DE_LATAO, BOBINA_DE_ENGUIA, BEXIGA_DE_AR, PLACA_DE_ESCAFANDRO);
    /** Drops de monstro (PLAN-0015): {@link #DROPS} e os do Caldrax, gerada no runData. A dica "Usado em:" vale para esta tag. */
    public static final net.minecraft.tags.TagKey<Item> TAG_DROPS = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "drops_de_monstro"));

    public static void registrar(IEventBus modBus) {
        modBus.addListener(Mobs::atributos);
        modBus.addListener(Mobs::posicionamento);
        modBus.addListener(Mobs::abaCriativa);
    }

    private static void atributos(EntityAttributeCreationEvent event) {
        event.put(SOLDADO_AUTOMATO.get(), Mob.createMobAttributes().build());
        event.put(BESOURO_COURACADO.get(), Mob.createMobAttributes().build());
        event.put(LAGARTO_DE_FULIGEM.get(), Mob.createMobAttributes().build());
        event.put(CAO_MECANICO.get(), Mob.createMobAttributes().build());
        event.put(AVE_DE_FOLE.get(), AveDeFole.atributos().build());
        event.put(TECELAO_DE_CABOS.get(), Mob.createMobAttributes().build());
        event.put(OPERARIO_DE_FORJA.get(), Mob.createMobAttributes().build());
        event.put(ATIRADOR_DE_REBITES.get(), Mob.createMobAttributes().build());
        event.put(ZANGAO_DE_LATAO.get(), AveDeFole.atributos().build()); // o voo exige o atributo, como a ave
        event.put(VERME_BROCA.get(), Mob.createMobAttributes().build());
        event.put(SAPO_ALAMBIQUE.get(), Mob.createMobAttributes().build());
        event.put(PIRANHA_DE_REBITE.get(), Mob.createMobAttributes().build());
        event.put(ENGUIA_DE_BOBINA.get(), Mob.createMobAttributes().build());
        event.put(SANGUESSUGA_DE_FOLE.get(), Mob.createMobAttributes().build());
        event.put(CARANGUEJO_ESCAFANDRO.get(), Mob.createMobAttributes().build());
    }

    private static void posicionamento(RegisterSpawnPlacementsEvent event) {
        var chao = SpawnPlacementTypes.ON_GROUND;
        var altura = Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        var substitui = RegisterSpawnPlacementsEvent.Operation.REPLACE;
        event.register(SOLDADO_AUTOMATO.get(), chao, altura, Mobs::noEscuro, substitui);
        event.register(CAO_MECANICO.get(), chao, altura, Mobs::noEscuro, substitui);
        event.register(BESOURO_COURACADO.get(), chao, altura, Mobs::besouro, substitui);
        event.register(LAGARTO_DE_FULIGEM.get(), chao, altura, Mobs::lagarto, substitui);
        event.register(AVE_DE_FOLE.get(), chao, altura, Mobs::ave, substitui);
        event.register(TECELAO_DE_CABOS.get(), chao, altura, Mobs::tecelao, substitui);
        event.register(OPERARIO_DE_FORJA.get(), chao, altura, Mobs::ave, substitui); // a regra da ave: na superfície, de noite
        event.register(ATIRADOR_DE_REBITES.get(), chao, altura, Mobs::noEscuro, substitui); // sem spawn próprio: vem com o operário
        event.register(ZANGAO_DE_LATAO.get(), chao, altura, Mobs::zangao, substitui);
        event.register(VERME_BROCA.get(), chao, altura, Mobs::verme, substitui);
        event.register(SAPO_ALAMBIQUE.get(), chao, altura, Mobs::sapo, substitui);
        event.register(PIRANHA_DE_REBITE.get(), SpawnPlacementTypes.IN_WATER, altura, agua(PiranhaDeRebite.ID), substitui);
        event.register(ENGUIA_DE_BOBINA.get(), SpawnPlacementTypes.IN_WATER, altura, agua(EnguiaDeBobina.ID), substitui);
        event.register(SANGUESSUGA_DE_FOLE.get(), SpawnPlacementTypes.IN_WATER, altura, agua(SanguessugaDeFole.ID), substitui);
        event.register(CARANGUEJO_ESCAFANDRO.get(), SpawnPlacementTypes.IN_WATER, altura, agua(CaranguejoEscafandro.ID), substitui);
    }

    private static void abaCriativa(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) {
            event.accept(OVO_SOLDADO_AUTOMATO);
            event.accept(OVO_BESOURO_COURACADO);
            event.accept(OVO_LAGARTO_DE_FULIGEM);
            event.accept(OVO_CAO_MECANICO);
            event.accept(OVO_AVE_DE_FOLE);
            event.accept(OVO_TECELAO_DE_CABOS);
            event.accept(OVO_OPERARIO_DE_FORJA);
            event.accept(OVO_ATIRADOR_DE_REBITES);
            event.accept(OVO_ZANGAO_DE_LATAO);
            event.accept(OVO_VERME_BROCA);
            event.accept(OVO_SAPO_ALAMBIQUE);
            event.accept(OVO_PIRANHA_DE_REBITE);
            event.accept(OVO_ENGUIA_DE_BOBINA);
            event.accept(OVO_SANGUESSUGA_DE_FOLE);
            event.accept(OVO_CARANGUEJO_ESCAFANDRO);
        }
    }

    /**
     * Como monstro do jogo base: fora do pacífico, no escuro (a mesma conta de luz do zumbi) e em chão onde mob nasce. O
     * {@code Monster.checkMonsterSpawnRules} exige tipo {@code Monster}; os mobs do mod estendem {@link Monstro}.
     */
    public static boolean noEscuro(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        return nivel.getDifficulty() != Difficulty.PEACEFUL && Monster.isDarkEnoughToSpawn(nivel, pos, acaso)
                && Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso);
    }

    /** Besouro: no escuro e abaixo de {@code altura_max_spawn} (caverna, perto dos minérios). Sem os dados, não nasce. */
    public static boolean besouro(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        return abaixoDoLimite(pos.getY()) && noEscuro(tipo, nivel, motivo, pos, acaso);
    }

    public static boolean abaixoDoLimite(int y) {
        return DadosMonstro.de(BesouroCouracado.ID).map(d -> y <= d.numero("altura_max_spawn")).orElse(false);
    }

    /**
     * Lagarto: de dia ou de noite (resposta do Dyego à pergunta 4), num ponto com luz de bloco até {@code luz_max_spawn}
     * e lava a até {@code raio_lava} blocos (decisão do Dyego, 2026-11-16: a lava ilumina, ele nasce na penumbra em volta).
     * A conta em {@link RegraSpawn#lagarto}.
     */
    public static boolean lagarto(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        var dados = DadosMonstro.de(LagartoDeFuligem.ID);
        if (dados.isEmpty()) {
            return false;
        }
        var d = dados.get();
        return RegraSpawn.lagarto(nivel.getDifficulty() == Difficulty.PEACEFUL, Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso),
                nivel.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos), (int) d.numero("luz_max_spawn"),
                () -> lavaPerto(nivel, pos, (int) d.numero("raio_lava"), motivo == MobSpawnType.CHUNK_GENERATION));
    }

    /** Sapo: qualquer luz, fora do pacífico, em chão de mob, com água a até {@code raio_agua} blocos. A conta em {@link RegraSpawn#sapo}. */
    public static boolean sapo(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        var dados = DadosMonstro.de(SapoAlambique.ID);
        return dados.isPresent() && RegraSpawn.sapo(nivel.getDifficulty() == Difficulty.PEACEFUL, Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso),
                () -> fluidoPerto(nivel, pos, (int) dados.get().numero("raio_agua"), motivo == MobSpawnType.CHUNK_GENERATION, net.minecraft.tags.FluidTags.WATER));
    }

    /** Lava perto, para o lagarto: {@link #fluidoPerto} com a lava. */
    public static boolean lavaPerto(net.minecraft.world.level.LevelReader nivel, BlockPos pos, int raio, boolean soNoChunk) {
        return fluidoPerto(nivel, pos, raio, soNoChunk, net.minecraft.tags.FluidTags.LAVA);
    }

    /**
     * O fluido a até {@code raio} blocos na horizontal, de 2 em 2 (poça tem mais de um bloco), e 2 na vertical. Na
     * geração de mundo, só dentro do chunk do ponto ({@link RegraSpawn#faixa}). O lagarto procura lava; o sapo, água.
     */
    public static boolean fluidoPerto(net.minecraft.world.level.LevelReader nivel, BlockPos pos, int raio, boolean soNoChunk,
                                      net.minecraft.tags.TagKey<net.minecraft.world.level.material.Fluid> fluido) {
        int[] fx = RegraSpawn.faixa(pos.getX(), raio, soNoChunk), fz = RegraSpawn.faixa(pos.getZ(), raio, soNoChunk);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = fx[0]; x <= fx[1]; x += 2) {
            for (int z = fz[0]; z <= fz[1]; z += 2) {
                for (int y = pos.getY() - 2; y <= pos.getY() + 2; y++) {
                    if (nivel.getFluidState(p.set(x, y, z)).is(fluido)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** Tecelão: no escuro, sem céu e abaixo de {@code altura_max_spawn} (caverna). A conta em {@link RegraSpawn#tecelao}. Sem os dados, não nasce. */
    public static boolean tecelao(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        var dados = DadosMonstro.de(TecelaoDeCabos.ID);
        return dados.isPresent() && RegraSpawn.tecelao(pos.getY(), (int) dados.get().numero("altura_max_spawn"), nivel.canSeeSky(pos),
                () -> noEscuro(tipo, nivel, motivo, pos, acaso));
    }

    /** Zangão: ao ar livre e de dia. A conta em {@link RegraSpawn#zangao}. */
    public static boolean zangao(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        return RegraSpawn.zangao(nivel.getDifficulty() == Difficulty.PEACEFUL, nivel.canSeeSky(pos), !deDia(nivel),
                Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso));
    }

    /**
     * Dia pelo relógio do mundo. Não serve {@code !Monster.isDarkEnoughToSpawn}: a luz do céu na superfície é 15 também
     * de noite, e aquela conta dá "claro" em quase metade das tentativas noturnas e perto de tocha (revisão do PLAN-0028).
     */
    public static boolean deDia(ServerLevelAccessor nivel) {
        return nivel.getLevel().isDay();
    }

    /** Verme: no escuro, abaixo de {@code altura_max_spawn}, sobre chão que ele cava. A conta em {@link RegraSpawn#verme}. Sem os dados, não nasce. */
    public static boolean verme(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        var dados = DadosMonstro.de(VermeBroca.ID);
        return dados.isPresent() && RegraSpawn.verme(pos.getY(), (int) dados.get().numero("altura_max_spawn"),
                nivel.getBlockState(pos.below()).is(VermeBroca.CAVA), () -> noEscuro(tipo, nivel, motivo, pos, acaso));
    }

    /**
     * Mobs da água (PLAN-0029): fora do pacífico, numa coluna de água com pelo menos {@code profundidade_min} blocos (o
     * lugar na água é o {@code IN_WATER} do registro). A conta em {@link RegraSpawn#agua}. Sem os dados, não nasce.
     */
    public static <T extends Mob> net.minecraft.world.entity.SpawnPlacements.SpawnPredicate<T> agua(String id) {
        return (tipo, nivel, motivo, pos, acaso) -> {
            var dados = DadosMonstro.de(id);
            if (dados.isEmpty()) {
                return false;
            }
            int minimo = (int) dados.get().numero("profundidade_min");
            return RegraSpawn.agua(nivel.getDifficulty() == Difficulty.PEACEFUL, profundidade(nivel, pos, minimo), minimo);
        };
    }

    /** Blocos de água seguidos na coluna de {@code pos}, para baixo e para cima, contados até {@code limite}. */
    public static int profundidade(net.minecraft.world.level.LevelReader nivel, BlockPos pos, int limite) {
        int n = 0;
        for (BlockPos.MutableBlockPos p = pos.mutable(); n < limite && nivel.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER); p.move(0, -1, 0)) {
            n++;
        }
        for (BlockPos.MutableBlockPos p = pos.above().mutable(); n < limite && nivel.getFluidState(p).is(net.minecraft.tags.FluidTags.WATER); p.move(0, 1, 0)) {
            n++;
        }
        return n;
    }

    /** Ave: ao ar livre e no escuro (de noite). A conta em {@link RegraSpawn#ave}. */
    public static boolean ave(EntityType<? extends Mob> tipo, ServerLevelAccessor nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso) {
        return RegraSpawn.ave(nivel.getDifficulty() == Difficulty.PEACEFUL, nivel.canSeeSky(pos), Monster.isDarkEnoughToSpawn(nivel, pos, acaso),
                Mob.checkMobSpawnRules(tipo, nivel, motivo, pos, acaso));
    }
}
