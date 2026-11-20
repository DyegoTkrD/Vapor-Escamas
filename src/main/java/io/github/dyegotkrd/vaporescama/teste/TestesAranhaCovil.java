package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.covil.BussolaItem;
import io.github.dyegotkrd.vaporescama.covil.EstruturaCovil;
import io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE;
import io.github.dyegotkrd.vaporescama.covil.RegistroCovis;
import io.github.dyegotkrd.vaporescama.covil.RegraCovil;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Aranha-caldeira no mundo (PLAN-0025): covil de qualquer chefão, a mina, isca por chefão, peças, primeira morte,
 * dissecação, bússola de pressão, conquistas e descobertas. Classe própria, em vez de três arquivos de teste
 * compartilhados, para o merge com os planos que mexem neles.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesAranhaCovil {
    private TestesAranhaCovil() {}

    /**
     * Lote dos testes que registram covil da aranha ou a fazem nascer com IA: o raio do covil da aranha (26) marca como
     * visitado e dá descoberta a jogador simulado de teste vizinho, e a aranha nascida ataca quem estiver perto.
     */
    private static final String LOTE_COVIL = "vaporescama_aranha_covil";
    /** Lote da mina montada longe da grade: gera chunks novos no meio do lote (como a entrada do covil do Caldrax). */
    private static final String LOTE_MINA = "vaporescama_aranha_mina";

    private static final List<BlockPos> COVIS = new ArrayList<>();

    @BeforeBatch(batch = LOTE_COVIL)
    public static void antesCovil(ServerLevel nivel) {
        Jogadores.nenhum(nivel);
    }

    /** Roda também com teste falho: tira os covis do registro e as aranhas nascidas deles. */
    @AfterBatch(batch = LOTE_COVIL)
    public static void depoisCovil(ServerLevel nivel) {
        for (BlockPos c : COVIS) {
            RegistroCovis.de(nivel).remover(c);
            nivel.getEntitiesOfClass(AranhaCaldeira.class, new AABB(c).inflate(64)).forEach(Entity::discard);
            nivel.getEntitiesOfClass(Caldrax.class, new AABB(c).inflate(64)).forEach(Entity::discard);
        }
        COVIS.clear();
        Jogadores.nenhum(nivel);
    }

    private static BlockPos centro(GameTestHelper a) {
        return a.absolutePos(new BlockPos(4, 1, 4));
    }

    private static RegistroCovis registro(GameTestHelper a) {
        return RegistroCovis.de(a.getLevel());
    }

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(AranhaCaldeira.ID).orElseThrow();
    }

    private static List<AranhaCaldeira> aranhasNoCentro(GameTestHelper a) {
        return a.getLevel().getEntitiesOfClass(AranhaCaldeira.class, new AABB(centro(a)).inflate(3), AranhaCaldeira::isAlive);
    }

    private static <T extends Entity> void tirar(List<T> l) {
        l.forEach(Entity::discard);
    }

    // ------------------------------------------------------------ Fase 1: covil de qualquer chefão

    /**
     * O núcleo lê o chefão do NBT (como a peça o deixa ao gerar): o covil é registrado com a aranha e é ela que nasce.
     * O núcleo sem o NBT é do Caldrax ({@code TestesCovil.nucleoRegistraENaoRepete}, sem edição).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 60, batch = LOTE_COVIL)
    public static void nucleoDaAranhaFazNascerAAranha(GameTestHelper a) {
        BlockPos nucleo = new BlockPos(4, 0, 4);
        COVIS.add(centro(a));
        a.setBlock(nucleo, EstruturaCovil.NUCLEO.get());
        NucleoCovilBE be = a.getBlockEntity(nucleo);
        CompoundTag tag = new CompoundTag();
        tag.putString("chefe", AranhaCaldeira.ID);
        be.loadWithComponents(tag, a.getLevel().registryAccess());
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(registro(a).de(centro(a)).isPresent(), "o núcleo não registrou o covil"))
                .thenExecute(() -> {
                    var covil = registro(a).de(centro(a)).orElseThrow();
                    a.assertValueEqual(covil.chefe, AranhaCaldeira.ID, "chefão do covil");
                    var aranhas = aranhasNoCentro(a);
                    a.assertValueEqual(aranhas.size(), 1, "aranhas no centro");
                    a.assertTrue(aranhas.get(0).getUUID().equals(covil.vivo()) && centro(a).equals(aranhas.get(0).covil()), "a aranha não é a do covil");
                    a.assertTrue(a.getLevel().getEntitiesOfClass(Caldrax.class, new AABB(centro(a)).inflate(4)).isEmpty(), "nasceu um Caldrax");
                    tirar(aranhas);
                    registro(a).remover(centro(a));
                })
                .thenSucceed();
    }

    /** O NBT do núcleo vai e volta: salvo com o chefão, carregado com ele; sem o campo (mundo de antes), Caldrax. */
    @GameTest(template = "piso_3x3")
    public static void nucleoSalvaOChefe(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var be = new NucleoCovilBE(a.absolutePos(BlockPos.ZERO), EstruturaCovil.NUCLEO.get().defaultBlockState());
        a.assertValueEqual(be.chefe(), Caldrax.ID, "núcleo novo");
        be.definirChefe(AranhaCaldeira.ID);
        var outro = new NucleoCovilBE(a.absolutePos(BlockPos.ZERO), EstruturaCovil.NUCLEO.get().defaultBlockState());
        outro.loadWithComponents(be.saveWithoutMetadata(reg), reg);
        a.assertValueEqual(outro.chefe(), AranhaCaldeira.ID, "núcleo carregado");
        var antigo = new NucleoCovilBE(a.absolutePos(BlockPos.ZERO), EstruturaCovil.NUCLEO.get().defaultBlockState());
        antigo.loadWithComponents(new CompoundTag(), reg);
        a.assertValueEqual(antigo.chefe(), Caldrax.ID, "núcleo sem o campo");
        a.succeed();
    }

    /** {@code peca} desconhecida no JSON da estrutura é erro de carga, com o campo; o JSON do Caldrax segue carregando. */
    @GameTest(template = "piso_3x3")
    public static void pecaDesconhecidaEErroDeCarga(GameTestHelper a) throws Exception {
        var ops = net.minecraft.resources.RegistryOps.create(com.mojang.serialization.JsonOps.INSTANCE, a.getLevel().registryAccess());
        com.google.gson.JsonObject json;
        try (var r = new java.io.InputStreamReader(TestesAranhaCovil.class.getResourceAsStream(
                "/data/vaporescama/worldgen/structure/covil_aranha_caldeira.json"), java.nio.charset.StandardCharsets.UTF_8)) {
            json = com.google.gson.JsonParser.parseReader(r).getAsJsonObject();
        }
        a.assertTrue(EstruturaCovil.CODEC.codec().parse(ops, json).isSuccess(), "o JSON da mina não carrega");
        json.addProperty("peca", "x");
        var erro = EstruturaCovil.CODEC.codec().parse(ops, json).error();
        a.assertTrue(erro.isPresent() && erro.get().message().contains("'peca'") && erro.get().message().contains("'x'"),
                "peça desconhecida aceita: " + erro.map(e -> e.message()).orElse("sem erro"));
        a.succeed();
    }

    private static ServerPlayer comItem(GameTestHelper a, Item item) {
        ServerPlayer p = TestesAranha.jogador(a, 6.5, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item));
        return p;
    }

    /** Covil da aranha morto, isca de Caldrax: nada nasce, a isca não é gasta, o covil segue morto. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_COVIL)
    public static void iscaDeCaldraxNaoChamaAAranha(GameTestHelper a) {
        COVIS.add(centro(a));
        registro(a).registrar(centro(a), AranhaCaldeira.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        ServerPlayer p = comItem(a, VaporEscama.ISCA_DE_CALDRAX.get());
        VaporEscama.ISCA_DE_CALDRAX.get().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
        a.assertValueEqual(p.getMainHandItem().getCount(), 1, "iscas de Caldrax depois de usar na mina");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.MORTO, "o covil da aranha foi chamado pela isca de Caldrax");
        a.runAfterDelay((int) dados().numero("isca_aviso") + 5, () -> {
            a.assertTrue(aranhasNoCentro(a).isEmpty(), "nasceu uma aranha");
            registro(a).remover(centro(a));
            a.succeed();
        });
    }

    /** Isca da aranha no covil dela, morto: consumida, a aranha nasce depois de {@code isca_aviso}, não antes. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE_COVIL)
    public static void iscaChamaAAranhaNoCovilMorto(GameTestHelper a) {
        COVIS.add(centro(a));
        registro(a).registrar(centro(a), AranhaCaldeira.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        ServerPlayer p = comItem(a, VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get());
        VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
        a.assertTrue(p.getMainHandItem().isEmpty(), "a isca da aranha não foi consumida");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.CHAMADO, "o covil não foi chamado");
        int aviso = (int) dados().numero("isca_aviso");
        a.runAfterDelay(aviso - 5, () -> a.assertTrue(aranhasNoCentro(a).isEmpty(), "nasceu antes do aviso"));
        a.runAfterDelay(aviso + 5, () -> {
            var aranhas = aranhasNoCentro(a);
            a.assertValueEqual(aranhas.size(), 1, "aranhas no centro depois do aviso");
            tirar(aranhas);
            registro(a).remover(centro(a));
            a.succeed();
        });
    }

    /** Quem entra no raio da mina registrada ganha a descoberta {@code covil:covil_aranha_caldeira}. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE_COVIL)
    public static void entrarNaMinaDaADescobertaDoCovil(GameTestHelper a) {
        COVIS.add(centro(a));
        registro(a).registrar(centro(a), AranhaCaldeira.ID);
        ServerPlayer p = TestesAranha.jogador(a, 5.5, 5.5);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(ProgressoJogador.de(p).chaves().contains("covil:covil_aranha_caldeira"),
                        "sem a descoberta da mina: " + ProgressoJogador.de(p).chaves()))
                .thenExecute(() -> registro(a).remover(centro(a)))
                .thenSucceed();
    }

    // ------------------------------------------------------------ Fase 2: a mina

    /** A mina do JSON montada chunk a chunk, como a geração: a peça e a área de montagem (fora da grade dos testes). */
    private record Mina(EstruturaCovil estrutura, StructurePiece peca, BlockPos centro, int topo) {}

    private static final int TOPO_MINA = 18; // chão de pedra posto acima do poço, relativo ao piso da arena

    private static Mina montarMina(GameTestHelper a) {
        var nivel = a.getLevel();
        var e = (EstruturaCovil) nivel.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_aranha_caldeira"));
        a.assertTrue(e != null, "estrutura covil_aranha_caldeira não carregou");
        // Meio de chunk, como na geração; longe da grade e acima do chão plano.
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 20, 20_000);
        BlockPos c = new BlockPos((o.getX() >> 4 << 4) + 8, o.getY(), (o.getZ() >> 4 << 4) + 8);
        int px = c.getX() + e.distanciaPoco;
        for (int x = px - 7; x <= px + 7; x++) for (int z = c.getZ() - 7; z <= c.getZ() + 7; z++) for (int y = TOPO_MINA - 2; y < TOPO_MINA; y++) {
            nivel.setBlock(new BlockPos(x, c.getY() + y, z), Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        Heightmap.primeHeightmaps(nivel.getChunk(new BlockPos(px, 0, c.getZ())), java.util.EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG));
        StructurePiece peca = e.peca(c, c.getY() + TOPO_MINA, (x, z) -> c.getY() + TOPO_MINA);
        BoundingBox caixa = peca.getBoundingBox();
        for (int cx = caixa.minX() >> 4; cx <= caixa.maxX() >> 4; cx++) {
            for (int cz = caixa.minZ() >> 4; cz <= caixa.maxZ() >> 4; cz++) {
                var chunk = new ChunkPos(cx, cz);
                var doChunk = new BoundingBox(Math.max(caixa.minX(), chunk.getMinBlockX()), caixa.minY(), Math.max(caixa.minZ(), chunk.getMinBlockZ()),
                        Math.min(caixa.maxX(), chunk.getMaxBlockX()), caixa.maxY(), Math.min(caixa.maxZ(), chunk.getMaxBlockZ()));
                peca.postProcess(nivel, nivel.structureManager(), nivel.getChunkSource().getGenerator(), nivel.getRandom(), doChunk, chunk, c);
            }
        }
        return new Mina(e, peca, c, c.getY() + TOPO_MINA);
    }

    private static void desmontarMina(GameTestHelper a, Mina m) {
        BoundingBox b = m.peca().getBoundingBox();
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            if (!a.getLevel().getBlockState(p).isAir()) {
                a.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        a.getLevel().getEntitiesOfClass(ItemEntity.class, AABB.of(b)).forEach(Entity::discard); // escada e trilho que caíram
    }

    /** Livre para a aranha passar: sem colisão (trilho, ar), ou corrente e escada, que não seguram ninguém. */
    private static boolean livre(ServerLevel nivel, BlockPos p) {
        BlockState s = nivel.getBlockState(p);
        return s.getCollisionShape(nivel, p).isEmpty();
    }

    /**
     * A mina do JSON: ar na arena (33×33×12; até a altura da aranha nada que segure, acima só corrente pendendo), galeria
     * de 5×4 livre da parede leste ao poço, escada contínua do fundo da galeria até acima do chão, castelete com lanterna,
     * casca fechada e o núcleo no centro com o chefão {@code aranha_caldeira}.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_MINA)
    public static void minaGeraArenaGaleriaEPoco(GameTestHelper a) {
        Mina m = montarMina(a);
        try {
            var nivel = a.getLevel();
            var e = m.estrutura();
            int cx = m.centro().getX(), cy = m.centro().getY(), cz = m.centro().getZ(), r = e.raio, alt = e.altura;
            List<String> erros = new ArrayList<>();
            for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) {
                for (int y = cy + 1; y <= cy + alt; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    BlockState s = nivel.getBlockState(p);
                    boolean ok = y <= cy + 4 ? livre(nivel, p) : s.isAir() || s.is(Blocks.CHAIN);
                    if (!ok && erros.size() < 5) erros.add("arena " + p.subtract(m.centro()) + ": " + s);
                }
                if (nivel.getBlockState(new BlockPos(x, cy + alt + 1, z)).isAir() && erros.size() < 5) erros.add("teto aberto em " + x + "," + z);
            }
            int px = cx + e.distanciaPoco, z0 = cz - (e.larguraGaleria - 1) / 2;
            a.assertValueEqual(e.larguraGaleria * 10 + e.alturaGaleria, 54, "galeria do JSON (largura×10 + altura)");
            for (int x = cx + r + 1; x <= px; x++) for (int z = z0; z < z0 + e.larguraGaleria; z++) for (int y = cy + 1; y <= cy + e.alturaGaleria; y++) {
                BlockPos p = new BlockPos(x, y, z);
                boolean ok = livre(nivel, p) || x == px && z == cz && nivel.getBlockState(p).is(Blocks.LADDER);
                if (!ok && erros.size() < 10) erros.add("galeria " + p.subtract(m.centro()) + ": " + nivel.getBlockState(p));
            }
            for (int y = cy + 1; y < m.topo() + e.parapeito; y++) {
                BlockPos p = new BlockPos(px, y, cz);
                if (!nivel.getBlockState(p).is(Blocks.LADDER) && erros.size() < 15) erros.add("escada falta em " + p.subtract(m.centro()));
                if (nivel.getBlockState(p.east()).isAir() && erros.size() < 15) erros.add("escada solta em " + p.subtract(m.centro()));
            }
            a.assertTrue(erros.isEmpty(), "mina: " + erros);
            a.assertTrue(nivel.getBlockState(new BlockPos(px, m.topo() + e.parapeito, cz)).isAir(), "a escada passa do parapeito");
            boolean lanterna = BlockPos.betweenClosedStream(px - 2, m.topo(), cz - 2, px + 2, m.topo() + 10, cz + 2)
                    .anyMatch(p -> nivel.getBlockState(p).is(Blocks.LANTERN));
            a.assertTrue(lanterna, "castelete sem lanterna");
            a.assertTrue(nivel.getBlockState(new BlockPos(px + 2, m.topo() + 4, cz + 2)).is(Blocks.SPRUCE_LOG), "castelete sem poste");
            a.assertTrue(nivel.getBlockEntity(m.centro()) instanceof NucleoCovilBE n && n.chefe().equals(AranhaCaldeira.ID),
                    "núcleo sem a aranha: " + nivel.getBlockState(m.centro()));
        } finally {
            desmontarMina(a, m);
        }
        a.succeed();
    }

    /**
     * A aranha (3,75 × 3) tem caminho pela galeria: a peça montada só na área do teste, com a arena a oeste, fora dela.
     * Com a galeria de 3 de altura (do teste), não tem: a altura de 4 é o que deixa passar.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_MINA)
    public static void aranhaTemCaminhoPelaGaleria(GameTestHelper a) {
        var e = (EstruturaCovil) a.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_aranha_caldeira"));
        boolean json = galeria(a, e.larguraGaleria, e.alturaGaleria), baixa = galeria(a, e.larguraGaleria, 3);
        a.assertTrue(json, "a aranha não tem caminho pela galeria do JSON");
        a.assertFalse(baixa, "com 3 de altura também passa: o teste não prova a altura");
        a.succeed();
    }

    /**
     * Revisão do PLAN-0025: na mina do JSON, a aranha no centro da arena tem caminho até quem recuou para a galeria, dos
     * dois lados dela, e a resposta não é a de alvo entocado (a tabela vale). Pega o trilho que trancava a galeria e o
     * {@code canReach} de mob largo, que dava falso com o alvo do lado de +z.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_MINA)
    public static void aranhaSegueQuemRecuaParaAGaleria(GameTestHelper a) {
        Mina m = montarMina(a);
        var nivel = a.getLevel();
        BlockPos c = m.centro();
        AranhaCaldeira aranha = VaporEscama.ARANHA_CALDEIRA.get().create(nivel);
        List<ServerPlayer> jogadores = new ArrayList<>();
        try {
            aranha.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5);
            nivel.addFreshEntity(aranha);
            aranha.setNoAi(true);
            aranha.setOnGround(true);
            var d = dados();
            int borda = c.getX() + m.estrutura().raio + 1, meia = (m.estrutura().larguraGaleria - 1) / 2;
            for (int dz : new int[]{-meia, 0, meia}) {
                ServerPlayer p = a.makeMockServerPlayerInLevel();
                jogadores.add(p);
                p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
                p.moveTo(borda + 5.5, c.getY() + 1, c.getZ() + dz + 0.5, 0, 0);
                p.setOnGround(true);
                var caminho = aranha.getNavigation().createPath(p, 1);
                a.assertTrue(caminho != null && caminho.getEndNode().x >= borda, "a aranha não entra na galeria (z " + dz + "): fim "
                        + (caminho == null ? "nenhum" : caminho.getEndNode().asBlockPos().subtract(c)));
                var resposta = aranha.respostaPara(p, d);
                a.assertTrue(resposta == null, "jogador na galeria (z " + dz + ") lido como entocado: " + (resposta == null ? "" : resposta.nome()));
            }
        } finally {
            jogadores.forEach(Entity::discard);
            aranha.discard();
            desmontarMina(a, m);
        }
        a.succeed();
    }

    /** Monta a galeria (a peça da mina, só a área do teste) e diz se a aranha acha caminho de uma ponta à outra. */
    private static boolean galeria(GameTestHelper a, int largura, int altura) {
        var nivel = a.getLevel();
        for (BlockPos p : BlockPos.betweenClosed(a.absolutePos(new BlockPos(0, 1, 0)), a.absolutePos(new BlockPos(8, 7, 8)))) {
            nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        int raio = 16;
        BlockPos o = a.absolutePos(BlockPos.ZERO);
        BlockPos c = o.offset(-raio - 1, 0, 4); // a parede leste da arena cai em x 0 do teste; a galeria vai até o x 8
        var peca = new io.github.dyegotkrd.vaporescama.covil.PecaMina(c, raio, 12, o.getY() + 30, 0, 3, 0, largura, altura, 40, AranhaCaldeira.ID);
        peca.postProcess(nivel, nivel.structureManager(), nivel.getChunkSource().getGenerator(), nivel.getRandom(),
                new BoundingBox(o.getX(), o.getY() + 1, o.getZ(), o.getX() + 8, o.getY() + 7, o.getZ() + 8), new ChunkPos(o), c);
        // Nasce no bloco do meio da galeria; quem nasce em cima de trilho passa por trilho, então o trilho que trancava a
        // galeria só aparece em aranhaSegueQuemRecuaParaAGaleria, que parte da arena (revisão do PLAN-0025).
        AranhaCaldeira aranha = a.spawn(VaporEscama.ARANHA_CALDEIRA.get(), new Vec3(2.0, 1, 4.5));
        aranha.setNoAi(true);
        aranha.setOnGround(true); // a navegação de chão só traça caminho para quem está no chão
        try {
            // O nó do caminho de mob largo é o canto de menor x e z da pegada de 4×4 (o centro fica 2 blocos adiante): o
            // nó (5, 1, 2) põe a aranha centrada na galeria, em x 7.
            BlockPos alvo = a.absolutePos(new BlockPos(5, 1, 2));
            var caminho = aranha.getNavigation().createPath(alvo, 0);
            // O fim do caminho no alvo; canReach() vem falso mesmo assim (o nó alvo não chega a ser fechado na busca).
            // Sem o trilho (revisão), o fim pode sair um bloco ao lado em z: vale chegar ao x do alvo.
            return caminho != null && caminho.getEndNode().x >= alvo.getX();
        } finally {
            aranha.discard();
            for (BlockPos p : BlockPos.betweenClosed(a.absolutePos(new BlockPos(0, 1, 0)), a.absolutePos(new BlockPos(8, 7, 8)))) {
                nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    /**
     * Pela consulta ao gerador (molde: {@code TestesCovil.covilLongeDasCidadesAntigas}): um ponto possível da mina só é
     * ponto da mina se nenhum covil do Caldrax (ponto possível que o gerador aceita) estiver a 4 chunks ou menos.
     */
    @GameTest(template = "piso_3x3")
    public static void covilDaAranhaLongeDoCovilDoCaldrax(GameTestHelper a) {
        var estado = a.getLevel().getChunkSource().getGeneratorState();
        var sets = a.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        var mina = (RandomSpreadStructurePlacement) sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,
                ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_aranha_caldeira"))).placement();
        var caldrax = (RandomSpreadStructurePlacement) sets.getOrThrow(ResourceKey.create(Registries.STRUCTURE_SET,
                ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_caldrax"))).placement();
        long semente = estado.getLevelSeed();
        int perto = 0, longe = 0;
        for (int rx = -25; rx <= 25; rx++) for (int rz = -25; rz <= 25; rz++) {
            var p = mina.getPotentialStructureChunk(semente, rx * mina.spacing(), rz * mina.spacing());
            boolean covil = false;
            for (int cx = Math.floorDiv(p.x - 4, caldrax.spacing()); cx <= Math.floorDiv(p.x + 4, caldrax.spacing()) && !covil; cx++) {
                for (int cz = Math.floorDiv(p.z - 4, caldrax.spacing()); cz <= Math.floorDiv(p.z + 4, caldrax.spacing()) && !covil; cz++) {
                    var q = caldrax.getPotentialStructureChunk(semente, cx * caldrax.spacing(), cz * caldrax.spacing());
                    covil = Math.abs(q.x - p.x) <= 4 && Math.abs(q.z - p.z) <= 4 && caldrax.isStructureChunk(estado, q.x, q.z);
                }
            }
            a.assertTrue(mina.isStructureChunk(estado, p.x, p.z) != covil, "mina em " + p + (covil ? " a 4 chunks ou menos de um covil do Caldrax" : " longe e recusada"));
            if (covil) perto++; else longe++;
        }
        a.assertTrue(perto > 0 && longe > 0, "área sem os dois casos: perto " + perto + ", longe " + longe);
        a.succeed();
    }

    /** Estrutura, conjunto, tag de biomas (sem pântano nem deserto, sem deep dark) e as duas conquistas carregaram. */
    @GameTest(template = "piso_3x3")
    public static void minaEConquistasRegistradas(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_aranha_caldeira");
        a.assertTrue(reg.registryOrThrow(Registries.STRUCTURE).containsKey(id), "estrutura covil_aranha_caldeira");
        a.assertTrue(reg.registryOrThrow(Registries.STRUCTURE_SET).containsKey(id), "structure_set covil_aranha_caldeira");
        var biomas = reg.registryOrThrow(Registries.BIOME);
        var tag = biomas.getTag(net.minecraft.tags.TagKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "has_structure/covil_aranha_caldeira"))).orElseThrow();
        a.assertTrue(tag.contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)), "sem planícies");
        for (var fora : List.of(net.minecraft.world.level.biome.Biomes.SWAMP, net.minecraft.world.level.biome.Biomes.DESERT,
                net.minecraft.world.level.biome.Biomes.DEEP_DARK)) {
            a.assertFalse(tag.contains(biomas.getHolderOrThrow(fora)), "a tag da mina tem " + fora.location());
        }
        for (String c : List.of("covil/mina", "covil/aranha")) {
            a.assertTrue(a.getLevel().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, c)) != null, "conquista " + c);
        }
        a.succeed();
    }

    /** Quem mata o Caldrax recebe a conquista que manda procurar o castelete. */
    @GameTest(template = "piso_9x9", batch = LOTE_COVIL)
    public static void matarOCaldraxDaAConquistaDaMina(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8);
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.hurt(a.getLevel().damageSources().playerAttack(p), 1);
        c.die(a.getLevel().damageSources().playerAttack(p));
        var conquista = a.getLevel().getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil/mina"));
        a.assertTrue(p.getAdvancements().getOrStartProgress(conquista).isDone(), "matar o Caldrax não deu a conquista da mina");
        c.discard();
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 3: peças

    /** A aranha de teste com as caixas das partes no lugar (o aiStep as põe; sem ele a parte solta o drop na origem do mundo). */
    private static AranhaCaldeira aranhaComPartes(GameTestHelper a) {
        AranhaCaldeira c = TestesAranha.aranha(a);
        c.aiStep();
        return c;
    }

    private static int noChao(GameTestHelper a, Entity perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, perto.getBoundingBox().inflate(6), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Lâmina corta a perna: cai {@code garras_quebra_perna} garra; a perna seguinte, outra. */
    @GameTest(template = "piso_9x9")
    public static void pernaCortadaSoltaAGarra(GameTestHelper a) {
        AranhaCaldeira c = aranhaComPartes(a);
        int garras = (int) dados().numero("garras_quebra_perna");
        a.assertTrue(garras > 0, "garras_quebra_perna 0 no JSON: o teste não prova nada");
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        TestesAranha.golpes(c, "perna_de", TestesAranha.deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("perna_de"), "a lâmina não cortou a perna");
        a.assertValueEqual(noChao(a, c, VaporEscama.GARRA_DE_ARANHA.get()), garras, "garras depois da primeira perna");
        TestesAranha.golpes(c, "perna_td", TestesAranha.deJogador(a, p), 100, 40);
        a.assertValueEqual(noChao(a, c, VaporEscama.GARRA_DE_ARANHA.get()), 2 * garras, "garras depois da segunda perna");
        a.assertValueEqual(noChao(a, c, VaporEscama.VALVULA_DE_SOBREPRESSAO.get()), 0, "válvula sem quebrar a válvula");
        c.discard();
        a.succeed();
    }

    /** O martelo quebra a válvula: cai {@code valvulas_quebra_valvula} válvula, e nenhuma garra. */
    @GameTest(template = "piso_9x9")
    public static void valvulaQuebradaSoltaAValvula(GameTestHelper a) {
        a.assertTrue(dados().numero("valvulas_quebra_valvula") > 0, "valvulas_quebra_valvula 0 no JSON: o teste não prova nada");
        AranhaCaldeira c = aranhaComPartes(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        TestesAranha.golpes(c, "valvula", TestesAranha.deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("valvula"), "o martelo não quebrou a válvula");
        a.assertValueEqual(noChao(a, c, VaporEscama.VALVULA_DE_SOBREPRESSAO.get()), (int) dados().numero("valvulas_quebra_valvula"), "válvulas no chão");
        a.assertValueEqual(noChao(a, c, VaporEscama.GARRA_DE_ARANHA.get()), 0, "garras sem cortar perna");
        c.discard();
        a.succeed();
    }

    /** Golpe de 1,5 × a contribuição mínima (abaixo do teto de chefão): quem bateu fica elegível. */
    private static void contribuir(GameTestHelper a, AranhaCaldeira c, ServerPlayer p) {
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        c.invulnerableTime = 0;
        c.hurt(a.getLevel().damageSources().playerAttack(p), (float) (c.getMaxHealth() * minima * 1.5));
        a.assertTrue(Regras.contribuiu(c.danoTotal(p.getUUID()), c.getMaxHealth(), minima), "o golpe não passou da contribuição mínima");
    }

    private static void matar(GameTestHelper a, ServerPlayer... quem) {
        AranhaCaldeira c = TestesAranha.aranha(a);
        for (ServerPlayer p : quem) {
            contribuir(a, c, p);
        }
        c.die(a.getLevel().damageSources().generic());
    }

    /** Com a tabela da aranha: cada jogador que contribuiu recebe a própria carcaça e os cabos. */
    @GameTest(template = "piso_9x9")
    public static void cadaJogadorRecebeACarcaca(GameTestHelper a) {
        ServerPlayer p1 = TestesAranha.jogador(a, 1.5, 8), p2 = TestesAranha.jogador(a, 7.5, 8);
        matar(a, p1, p2);
        for (ServerPlayer p : List.of(p1, p2)) {
            a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), 1, "carcaças de " + p.getUUID());
            int cabos = p.getInventory().countItem(VaporEscama.CABO_DE_ARANHA.get());
            a.assertTrue(cabos >= 2 && cabos <= 4, "cabos: " + cabos);
        }
        a.succeed();
    }

    /** Abaixo da contribuição mínima: nem carcaça nem a primeira morte, e a marca fica livre. */
    @GameTest(template = "piso_9x9")
    public static void dropExigeContribuicaoMinima(GameTestHelper a) {
        ServerPlayer tapa = TestesAranha.jogador(a, 1.5, 8), bateu = TestesAranha.jogador(a, 7.5, 8);
        AranhaCaldeira c = TestesAranha.aranha(a);
        a.assertTrue(ConfigServidor.CONTRIBUICAO_MINIMA.get() * c.getMaxHealth() > 1, "contribuição mínima abaixo de 1: o teste não prova nada");
        c.hurt(a.getLevel().damageSources().playerAttack(tapa), 1);
        contribuir(a, c, bateu);
        c.die(a.getLevel().damageSources().generic());
        a.assertTrue(tapa.getInventory().isEmpty(), "o tapa recebeu " + tapa.getInventory().items.stream().filter(i -> !i.isEmpty()).toList());
        a.assertFalse(MarcaGlandula.recebeu(tapa, AranhaCaldeira.MARCA_CORACAO), "o tapa gastou a marca do coração");
        a.assertValueEqual(bateu.getInventory().countItem(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), 1, "carcaça de quem bateu");
        a.succeed();
    }

    /** Primeira morte: além da carcaça, {@code coracao_primeira_morte} coração e {@code isca_primeira_morte} isca; as marcas ficam. */
    @GameTest(template = "piso_9x9")
    public static void primeiraMorteDaOCoracaoEAIsca(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        int coracoes = (int) dados().numero("coracao_primeira_morte"), iscas = (int) dados().numero("isca_primeira_morte");
        a.assertTrue(coracoes > 0 && iscas > 0, "primeira morte desligada no JSON: o teste não prova nada");
        matar(a, p);
        a.assertValueEqual(p.getInventory().countItem(Maquinas.CORACAO_DE_PRESSAO.get()), coracoes, "corações na primeira morte");
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get()), iscas, "iscas na primeira morte");
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), 1, "carcaça na primeira morte");
        a.assertTrue(MarcaGlandula.recebeu(p, AranhaCaldeira.MARCA_CORACAO) && MarcaGlandula.recebeu(p, AranhaCaldeira.MARCA_ISCA), "as marcas não ficaram");
        a.assertFalse(MarcaGlandula.recebeu(p), "a marca da glândula do Caldrax foi gasta");
        a.succeed();
    }

    /** A segunda morte, para o mesmo jogador: só a carcaça (e os cabos); coração e isca, não. */
    @GameTest(template = "piso_9x9")
    public static void segundaMorteNaoDa(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        matar(a, p);
        matar(a, p);
        a.assertValueEqual(p.getInventory().countItem(Maquinas.CORACAO_DE_PRESSAO.get()), (int) dados().numero("coracao_primeira_morte"), "corações depois da segunda morte");
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get()), (int) dados().numero("isca_primeira_morte"), "iscas depois da segunda morte");
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), 2, "carcaças depois da segunda morte");
        a.succeed();
    }

    /** No mesmo abate, A (já marcado) e B (novo) contribuíram, C só olhou: só B recebe o coração; C nada e sem marca. */
    @GameTest(template = "piso_9x9")
    public static void quemNaoContribuiuNaoRecebe(GameTestHelper a) {
        ServerPlayer pa = TestesAranha.jogador(a, 1.5, 8), pb = TestesAranha.jogador(a, 7.5, 8), pc = TestesAranha.jogador(a, 4.5, 8);
        pa.setData(MarcaGlandula.PRIMEIRAS_MORTES, List.of(AranhaCaldeira.MARCA_CORACAO));
        matar(a, pa, pb);
        var coracao = Maquinas.CORACAO_DE_PRESSAO.get();
        a.assertValueEqual(pa.getInventory().countItem(coracao), 0, "corações de A (já marcado)");
        a.assertValueEqual(pb.getInventory().countItem(coracao), 1, "corações de B (novo)");
        a.assertTrue(pc.getInventory().isEmpty(), "C, que não bateu, recebeu algo");
        a.assertFalse(MarcaGlandula.recebeu(pc, AranhaCaldeira.MARCA_CORACAO), "C ficou marcado");
        a.succeed();
    }

    /** Morto na hora do abate: a carcaça e o coração caem no chão (ele volta para pegar); a isca, não; as marcas ficam livres. */
    @GameTest(template = "piso_9x9")
    public static void jogadorMortoNaHoraDoAbate(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        AranhaCaldeira c = TestesAranha.aranha(a);
        contribuir(a, c, p);
        p.setHealth(0);
        p.die(a.getLevel().damageSources().generic());
        a.assertFalse(p.isAlive(), "o jogador não morreu");
        c.die(a.getLevel().damageSources().generic());
        a.assertValueEqual(noChao(a, c, VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), 1, "carcaça no chão");
        a.assertValueEqual(noChao(a, c, Maquinas.CORACAO_DE_PRESSAO.get()), (int) dados().numero("coracao_primeira_morte"), "coração no chão");
        a.assertValueEqual(noChao(a, c, VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get()), 0, "iscas no chão para o morto");
        a.assertFalse(MarcaGlandula.recebeu(p, AranhaCaldeira.MARCA_CORACAO) || MarcaGlandula.recebeu(p, AranhaCaldeira.MARCA_ISCA),
                "a marca foi gasta com o jogador morto");
        a.succeed();
    }

    /** A marca de primeira morte sobrevive à morte do jogador (copyOnDeath): renascido, segue marcado. */
    @GameTest(template = "piso_9x9")
    public static void marcaDePrimeiraMorteSobreviveAMorteDoJogador(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        MarcaGlandula.entregarUmaVez(p, AranhaCaldeira.MARCA_CORACAO, new ItemStack(Maquinas.CORACAO_DE_PRESSAO.get()));
        ServerPlayer renascido = a.getLevel().getServer().getPlayerList().respawn(p, false, Entity.RemovalReason.KILLED);
        a.assertTrue(renascido != p, "o respawn devolveu o mesmo jogador: o teste não prova a cópia");
        a.assertTrue(MarcaGlandula.recebeu(renascido, AranhaCaldeira.MARCA_CORACAO), "a marca se perdeu na morte");
        a.succeed();
    }

    private static final BlockPos MAQUINA = new BlockPos(1, 1, 1);

    /** A carcaça na bancada com vapor rende 1 coração, 3 cabos e 3 fiandeiras; o coração serve à caldeira média (PLAN-0022). */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaDaAranhaRendeCoracaoCabosEFiandeiras(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get()), false);
        a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a bancada recusou a carcaça");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(MaquinaProcessoBE.ENTRADA).isEmpty(), "a carcaça ainda está na entrada");
            List<ItemStack> saidas = new ArrayList<>();
            for (int i = 0; i < BancadaBE.SAIDAS; i++) {
                saidas.add(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA + i));
            }
            java.util.function.ToIntFunction<Item> conta = it -> saidas.stream().filter(s -> s.is(it)).mapToInt(ItemStack::getCount).sum();
            a.assertValueEqual(conta.applyAsInt(Maquinas.CORACAO_DE_PRESSAO.get()), 1, "corações");
            a.assertValueEqual(conta.applyAsInt(VaporEscama.CABO_DE_ARANHA.get()), 3, "cabos");
            a.assertValueEqual(conta.applyAsInt(VaporEscama.FIANDEIRA.get()), 3, "fiandeiras");
            ItemStack coracao = saidas.stream().filter(s -> s.is(Maquinas.CORACAO_DE_PRESSAO.get())).findFirst().orElseThrow();
            var receita = a.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "caldeira_media")).orElseThrow().value();
            a.assertTrue(receita.getIngredients().stream().anyMatch(i -> i.test(coracao)), "a caldeira média não aceita o coração da bancada");
        });
    }

    /** Duas fiandeiras no triturador viram a isca da aranha (molde: {@code TestesVapor.trituradorFazAIscaDoOleo}). */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDaAranha(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(VaporEscama.FIANDEIRA.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou a fiandeira");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get()), "sem isca na saída");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "sobrou fiandeira");
        });
    }

    // ------------------------------------------------------------ Fase 4: bússola de pressão

    private static boolean naTag(GameTestHelper a, BussolaItem b, String estrutura) {
        var reg = a.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE);
        return reg.getTagOrEmpty(b.alvos()).iterator().hasNext()
                && java.util.stream.StreamSupport.stream(reg.getTagOrEmpty(b.alvos()).spliterator(), false)
                .anyMatch(h -> h.is(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, estrutura)));
    }

    /**
     * A bússola de pressão procura a mina da aranha (a tag resolvida no registro). O caminho real da busca não tem teste:
     * o mundo de GameTest é plano, sem os conjuntos de estrutura do mod (ver {@code TestesCovil.bussolaSemCovilGira}).
     */
    @GameTest(template = "piso_3x3")
    public static void bussolaDePressaoApontaParaAMina(GameTestHelper a) {
        a.assertTrue(naTag(a, VaporEscama.BUSSOLA_DE_PRESSAO.get(), "covil_aranha_caldeira"), "a bússola de pressão não procura a mina");
        a.assertFalse(naTag(a, VaporEscama.BUSSOLA_DE_PRESSAO.get(), "covil_caldrax"), "a bússola de pressão procura o covil do Caldrax");
        a.succeed();
    }

    /** A bússola de vapor continua só com o covil do Caldrax: o jogador do tier 1 não é levado à aranha. */
    @GameTest(template = "piso_3x3")
    public static void bussolaDeVaporIgnoraAMina(GameTestHelper a) {
        a.assertTrue(naTag(a, VaporEscama.BUSSOLA_DE_VAPOR.get(), "covil_caldrax"), "a bússola de vapor perdeu o covil do Caldrax");
        a.assertFalse(naTag(a, VaporEscama.BUSSOLA_DE_VAPOR.get(), "covil_aranha_caldeira"), "a bússola de vapor aponta para a mina");
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 5: descobertas

    /** As quatro pernas cortadas dão uma descoberta só, {@code parte:aranha_caldeira/perna}. */
    @GameTest(template = "piso_9x9")
    public static void quatroPernasUmaDescoberta(GameTestHelper a) {
        AranhaCaldeira c = aranhaComPartes(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        for (String perna : AranhaCaldeira.PERNAS) {
            TestesAranha.golpes(c, perna, TestesAranha.deJogador(a, p), 100, 40);
            a.assertTrue(c.quebrada(perna), "não cortou " + perna);
        }
        var partes = ProgressoJogador.de(p).chaves().stream().filter(k -> k.startsWith("parte:aranha_caldeira/")).toList();
        a.assertValueEqual(partes, List.of("parte:aranha_caldeira/perna"), "descobertas de parte");
        a.assertValueEqual(noChao(a, c, VaporEscama.GARRA_DE_ARANHA.get()), 4 * (int) dados().numero("garras_quebra_perna"), "garras das quatro pernas");
        c.discard();
        a.succeed();
    }

    /** Quem contribuiu para matar a aranha ganha {@code chefe:aranha_caldeira}; a válvula, a própria descoberta de parte. */
    @GameTest(template = "piso_9x9")
    public static void matarAAranhaDaADescobertaDoChefe(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        AranhaCaldeira c = TestesAranha.aranha(a);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        TestesAranha.golpes(c, "valvula", TestesAranha.deJogador(a, p), 100, 40);
        contribuir(a, c, p);
        c.die(a.getLevel().damageSources().generic());
        var chaves = ProgressoJogador.de(p).chaves();
        a.assertTrue(chaves.contains("chefe:aranha_caldeira"), "sem a descoberta do chefão: " + chaves);
        a.assertTrue(chaves.contains("parte:aranha_caldeira/valvula"), "sem a descoberta da válvula: " + chaves);
        a.succeed();
    }
}
