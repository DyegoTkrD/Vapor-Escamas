package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.covil.RegistroCovis;
import io.github.dyegotkrd.vaporescama.covil.RegraCovil;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Covil, retorno e isca (PLAN-0007, Fase 4a). Cada teste tira o seu covil do registro e o Caldrax que nasceu do mundo
 * ao terminar: um Caldrax com IA perto de outro teste atacaria os jogadores simulados dele.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesCovil {
    private TestesCovil() {}

    private static BlockPos centro(GameTestHelper a) {
        return a.absolutePos(new BlockPos(4, 1, 4));
    }

    private static RegistroCovis registro(GameTestHelper a) {
        return RegistroCovis.de(a.getLevel());
    }

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(Caldrax.ID).orElseThrow();
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /** Caldrax de covil, sem IA (o teste conduz). */
    private static Caldrax caldraxDeCovil(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).nasceu(centro(a), c.getUUID());
        c.definirCovil(centro(a));
        return c;
    }

    private static List<Caldrax> caldraxNoCentro(GameTestHelper a) {
        return a.getLevel().getEntitiesOfClass(Caldrax.class, new AABB(centro(a)).inflate(2), Caldrax::isAlive);
    }

    /** Fim de teste: sem covil no registro e sem Caldrax nascido dele no mundo. */
    private static void limpar(GameTestHelper a) {
        registro(a).remover(centro(a));
        caldraxNoCentro(a).forEach(Caldrax::discard);
    }

    @GameTest(template = "piso_9x9")
    public static void caldraxComCovilMorreERegistroFicaMorto(GameTestHelper a) {
        Caldrax c = caldraxDeCovil(a);
        c.die(a.getLevel().damageSources().generic());
        var covil = registro(a).de(centro(a)).orElseThrow();
        a.assertTrue(covil.estado() == RegraCovil.Estado.MORTO, "estado " + covil.estado());
        a.assertValueEqual(covil.tickMorte(), a.getLevel().getGameTime(), "tick da morte");
        limpar(a);
        a.succeed();
    }

    /**
     * A vida conta quem está no raio do covil, não a caixa de 32 blocos de quem não tem covil. Lote próprio, sem os
     * jogadores simulados de outros testes; o jogador de fora fica fora da área do teste, num chunk forçado e já com as
     * entidades carregadas (sem isso ele não entrava na busca da caixa de 32, e o teste falhava conforme a posição na grade).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE_VIDA_RAIO)
    public static void vidaContaJogadoresNoRaioDoCovil(GameTestHelper a) {
        var d = dados();
        double raio = d.numero("raio_covil");
        BlockPos longePos = a.absolutePos(new BlockPos(4, 1, 4 + (int) raio + 2));
        forcar(a.getLevel(), new net.minecraft.world.level.ChunkPos(longePos));
        a.startSequence()
                // carregado com as entidades basta para a busca por caixa (rodar entidade não é preciso e às vezes passava de 100 ticks)
                .thenWaitUntil(() -> a.assertTrue(a.getLevel().hasChunk(longePos.getX() >> 4, longePos.getZ() >> 4)
                        && a.getLevel().areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(longePos)), "chunk do jogador de fora sem entidades carregadas"))
                .thenExecute(() -> {
                    Jogadores.sobrevivencia(a, 5.5, 5.5); // só sobrevivência conta na vida (PLAN-0014)
                    ServerPlayer longe = Jogadores.sobrevivencia(a, 4.5, 4.5 + raio + 2);
                    Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
                    c.setNoAi(true);
                    a.assertTrue(a.getLevel().getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(32)).contains(longe),
                            "o jogador de fora não estaria na caixa de 32: o teste não prova nada");
                    c.definirCovil(centro(a));
                    c.ataqueEfetivo("investida"); // aplica os dados, como o primeiro tick
                    Vec3 meio = Vec3.atBottomCenterOf(centro(a));
                    int dentro = a.getLevel().getEntitiesOfClass(Player.class, new AABB(centro(a)).inflate(raio),
                            p -> p.isAlive() && p.distanceToSqr(meio) <= raio * raio).size();
                    a.assertValueEqual(dentro, 1, "jogadores no raio do covil");
                    double esperada = Regras.vidaParaJogadores(d.vida(), dentro, d.numero("fator_por_jogador"));
                    a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
                    c.discard();
                })
                .thenSucceed();
    }

    /** Arrastado além do raio por fora_ticks: volta ao centro do covil e cura fora_cura; dentro do raio, a conta zera. */
    @GameTest(template = "piso_9x9")
    public static void caldraxForaDoCovilVoltaECura(GameTestHelper a) {
        Caldrax c = caldraxDeCovil(a);
        var d = dados();
        c.ataqueEfetivo("investida");
        c.setHealth(c.getMaxHealth() / 2);
        c.teleportTo(c.getX() + 2, c.getY(), c.getZ() + 2);
        double fora = d.numero("raio_covil") + 1;
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("fora_ticks") - 1; i++) {
            c.respostaFora(d, fora);
        }
        a.assertTrue(c.getHealth() == antes, "curou antes da hora");
        c.respostaFora(d, d.numero("raio_covil") - 1); // voltou para dentro: a conta zera
        for (int i = 0; i < d.numero("fora_ticks") - 1; i++) {
            c.respostaFora(d, fora);
        }
        a.assertTrue(c.getHealth() == antes, "a conta não zerou dentro do raio");
        c.respostaFora(d, fora);
        float esperado = antes + (float) (c.getMaxHealth() * d.numero("fora_cura"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "vida " + c.getHealth() + ", esperada " + esperado);
        a.assertTrue(c.blockPosition().equals(centro(a)), "não voltou ao centro do covil: " + c.blockPosition());
        limpar(a);
        a.succeed();
    }

    /** Morto há mais de dias_retorno (o tick da morte recuado, no lugar de acelerar o relógio), com jogador no covil: nasce. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void retornoSozinhoComJogadorPerto(GameTestHelper a) {
        jogador(a, 6.5, 6.5);
        long prazo = (long) (dados().numero("dias_retorno") * RegraCovil.TICKS_POR_DIA);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime() - prazo - 1);
        a.succeedWhen(() -> {
            var covil = registro(a).de(centro(a)).orElseThrow();
            a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO, "ainda " + covil.estado());
            List<Caldrax> nascidos = caldraxNoCentro(a);
            a.assertValueEqual(nascidos.size(), 1, "Caldrax no centro");
            a.assertTrue(nascidos.get(0).getUUID().equals(covil.vivo()), "o registro não aponta para o Caldrax nascido");
            a.assertTrue(centro(a).equals(nascidos.get(0).covil()), "o Caldrax nascido não sabe o covil");
            limpar(a);
        });
    }

    /** Prazo ainda não vencido: mesmo com jogador perto, não nasce. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void retornoEsperaOPrazo(GameTestHelper a) {
        jogador(a, 6.5, 6.5);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        a.runAfterDelay(45, () -> {
            a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.MORTO, "nasceu antes do prazo");
            a.assertTrue(caldraxNoCentro(a).isEmpty(), "Caldrax no centro antes do prazo");
            limpar(a);
            a.succeed();
        });
    }

    private static ServerPlayer comIsca(GameTestHelper a) {
        ServerPlayer p = jogador(a, 6.5, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VaporEscama.ISCA_DE_CALDRAX.get()));
        return p;
    }

    /** Sons do covil tocados no centro, a partir do índice {@code desde} (PLAN-0016). */
    private static List<String> noCentro(GameTestHelper a, int desde) {
        var sons = TestesMonstros.SONS;
        return sons.subList(desde, sons.size()).stream().filter(o -> o.onde().distanceTo(Vec3.atCenterOf(centro(a))) < 1)
                .filter(o -> o.som().getLocation().getPath().startsWith("covil.")).map(TestesMonstros.Ouvido::toString).toList();
    }

    private static void usar(GameTestHelper a, ServerPlayer p) {
        VaporEscama.ISCA_DE_CALDRAX.get().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
    }

    /** Isca no covil morto: consumida; o Caldrax nasce no centro depois de isca_aviso, não antes. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void iscaNoCovilMortoChamaOCaldrax(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        int desde = TestesMonstros.SONS.size();
        usar(a, p);
        a.assertTrue(p.getMainHandItem().isEmpty(), "a isca não foi consumida");
        a.assertValueEqual(noCentro(a, desde), List.of("covil.isca/HOSTILE"), "sons no centro ao usar a isca");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.CHAMADO, "o covil não foi chamado");
        int aviso = (int) dados().numero("isca_aviso");
        a.runAfterDelay(aviso - 5, () -> a.assertTrue(caldraxNoCentro(a).isEmpty(), "nasceu antes do aviso"));
        a.runAfterDelay(aviso + 5, () -> {
            a.assertValueEqual(caldraxNoCentro(a).size(), 1, "Caldrax no centro depois do aviso");
            a.assertTrue(noCentro(a, desde).contains("covil.nascer/HOSTILE"), "o nascer não tocou no centro em HOSTILE: " + noCentro(a, desde));
            a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.VIVO, "o covil não ficou vivo");
            limpar(a);
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void iscaComChefaoVivoNaoConsome(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        Caldrax c = caldraxDeCovil(a);
        usar(a, p);
        a.assertValueEqual(p.getMainHandItem().getCount(), 1, "isca com o chefão vivo");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.VIVO, "o covil mudou");
        c.discard();
        limpar(a);
        a.succeed();
    }

    /** Longe de qualquer covil (bem longe: os covis dos outros testes estão perto). */
    @GameTest(template = "piso_9x9")
    public static void iscaForaDeCovilNaoConsome(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        p.moveTo(p.getX() + 5000, p.getY(), p.getZ());
        usar(a, p);
        a.assertValueEqual(p.getMainHandItem().getCount(), 1, "isca fora de covil");
        a.succeed();
    }

    /** A arena de teste é um covil, com o Caldrax como o vivo dele. */
    @GameTest(template = "piso_9x9")
    public static void arenaRegistraCovil(GameTestHelper a) {
        BlockPos piso = a.absolutePos(new BlockPos(4, 0, 4));
        Caldrax c = ArenaTeste.construir(a.getLevel(), piso, 3);
        c.setNoAi(true);
        var covil = registro(a).de(piso.above()).orElseThrow();
        a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO && c.getUUID().equals(covil.vivo()), "covil da arena sem o Caldrax");
        a.assertTrue(piso.above().equals(c.covil()), "o Caldrax da arena não sabe o covil");
        c.discard();
        limpar(a);
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 6: covil gerado

    /** A estrutura, o conjunto (espaçamento) e a conquista carregaram do JSON. */
    @GameTest(template = "piso_9x9")
    public static void estruturaDoCovilRegistrada(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_caldrax");
        a.assertTrue(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).containsKey(id), "estrutura covil_caldrax");
        a.assertTrue(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).containsKey(id), "structure_set covil_caldrax");
        a.assertTrue(a.getLevel().getServer().getAdvancements().get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil/respiradouros")) != null,
                "conquista dos respiradouros");
        a.succeed();
    }

    /**
     * O núcleo registra o covil (centro acima dele) e faz nascer o Caldrax. O registro é a única guarda: com o Caldrax
     * tirado do mundo (o covil fica morto), um núcleo novo no lugar não faz nascer outro.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void nucleoRegistraENaoRepete(GameTestHelper a) {
        BlockPos nucleo = new BlockPos(4, 0, 4);
        a.setBlock(nucleo, io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get());
        a.startSequence()
                .thenWaitUntil(() -> a.assertValueEqual(caldraxNoCentro(a).size(), 1, "Caldrax no centro"))
                .thenExecute(() -> {
                    Caldrax c = caldraxNoCentro(a).get(0);
                    var covil = registro(a).de(centro(a)).orElseThrow();
                    a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO && c.getUUID().equals(covil.vivo()), "covil sem o Caldrax");
                    a.assertTrue(centro(a).equals(c.covil()), "o Caldrax não sabe o covil");
                    c.discard();
                    a.setBlock(nucleo, net.minecraft.world.level.block.Blocks.AIR);
                    a.setBlock(nucleo, io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    a.assertTrue(caldraxNoCentro(a).isEmpty(), "o núcleo novo fez nascer outro Caldrax");
                    a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.MORTO, "o covil não ficou morto");
                    limpar(a);
                })
                .thenSucceed();
    }

    /** Revisão, rodada 1: o Caldrax que sai do mundo sem morrer (discard) libera o covil para a isca e o retorno. */
    @GameTest(template = "piso_9x9")
    public static void discardLiberaOCovil(GameTestHelper a) {
        Caldrax c = caldraxDeCovil(a);
        c.discard();
        var covil = registro(a).de(centro(a)).orElseThrow();
        a.assertTrue(covil.estado() == RegraCovil.Estado.MORTO, "estado " + covil.estado());
        a.assertValueEqual(covil.tickMorte(), a.getLevel().getGameTime(), "tick da saída");
        limpar(a);
        a.succeed();
    }

    // ------------------------------------------------------------ revisão, rodada 1: fiação, cada um no seu lote
    // Os jogadores simulados de todos os testes anteriores ficam no mundo, inclusive perto desta área, e a vida e o
    // retorno contam jogador no raio. Lote próprio e, antes dele, nenhum jogador no servidor (os outros lotes já
    // terminaram; o servidor de GameTest não tem jogador de verdade).

    private static final String LOTE_IA = "vaporescama_covil_ia", LOTE_VAZIO = "vaporescama_covil_vazio", LOTE_VIDA = "vaporescama_covil_vida",
            LOTE_VIDA_RAIO = "vaporescama_covil_vida_raio";

    /** O que um teste deixou no mundo, para o {@code @AfterBatch} limpar mesmo com o teste falho (que não chega ao fim). */
    private static final List<net.minecraft.world.level.ChunkPos> FORCADOS = new java.util.ArrayList<>();
    private static final List<BlockPos> COVIS = new java.util.ArrayList<>();

    private static void forcar(net.minecraft.server.level.ServerLevel nivel, net.minecraft.world.level.ChunkPos chunk) {
        nivel.setChunkForced(chunk.x, chunk.z, true);
        FORCADOS.add(chunk);
    }

    /** Desforça os chunks, tira os covis do registro e os Caldrax nascidos deles, e os jogadores simulados. */
    private static void limparLote(net.minecraft.server.level.ServerLevel nivel) {
        FORCADOS.forEach(c -> nivel.setChunkForced(c.x, c.z, false));
        FORCADOS.clear();
        for (BlockPos centro : COVIS) {
            RegistroCovis.de(nivel).remover(centro);
            nivel.getEntitiesOfClass(Caldrax.class, new AABB(centro).inflate(64)).forEach(Caldrax::discard);
        }
        COVIS.clear();
        semJogadores(nivel);
    }

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_VIDA_RAIO)
    public static void antesVidaRaio(net.minecraft.server.level.ServerLevel nivel) {
        semJogadores(nivel);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_VIDA_RAIO)
    public static void depoisVidaRaio(net.minecraft.server.level.ServerLevel nivel) {
        limparLote(nivel);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_IA)
    public static void depoisIa(net.minecraft.server.level.ServerLevel nivel) {
        limparLote(nivel);
    }

    private static void semJogadores(net.minecraft.server.level.ServerLevel nivel) {
        var lista = nivel.getServer().getPlayerList();
        List.copyOf(lista.getPlayers()).forEach(lista::remove);
    }

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_IA)
    public static void antesIa(net.minecraft.server.level.ServerLevel nivel) {
        semJogadores(nivel);
    }

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_VAZIO)
    public static void antesVazio(net.minecraft.server.level.ServerLevel nivel) {
        semJogadores(nivel);
    }

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_VIDA)
    public static void antesVida(net.minecraft.server.level.ServerLevel nivel) {
        semJogadores(nivel);
    }

    /**
     * Fora do raio, com a IA rodando (o tick de verdade): volta ao centro e cura em fora_ticks, antes da resposta "longe"
     * (longe_ticks), que também cura e volta. O Caldrax fica na área do teste e o covil é posto a raio_covil + 3 blocos
     * dela: o GameTest só começa com os chunks da estrutura rodando entidade, e nenhum chunk de fora entra na conta
     * (PLAN-0014, rodada 1: o chunk forçado fora da área chegava a rodar entidade dezenas de ticks depois, ou não chegava).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 400, batch = LOTE_IA)
    public static void foraDoCovilComIAVoltaECura(GameTestHelper a) {
        var d = dados();
        a.assertTrue(d.numero("fora_ticks") + 30 < d.numero("longe_ticks"), "fora_ticks perto de longe_ticks: o teste não separa as duas");
        BlockPos covil = centro(a).offset(-(int) d.numero("raio_covil") - 3, 0, 0);
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        registro(a).registrar(covil, Caldrax.ID);
        registro(a).nasceu(covil, c.getUUID());
        c.definirCovil(covil);
        COVIS.add(covil); // o @AfterBatch tira o covil do registro e o Caldrax, que voltou para fora da área
        c.setHealth(c.getMaxHealth() / 2);
        c.setNoGravity(true);
        long saiu = a.getLevel().getGameTime();
        a.startSequence()
                .thenWaitUntil(() -> {
                    a.assertTrue(c.blockPosition().equals(covil), "ainda fora: " + c.blockPosition());
                    a.assertTrue(c.getHealth() > c.getMaxHealth() / 2 + 1e-3, "voltou sem curar: " + c.getHealth());
                })
                .thenExecute(() -> {
                    long levou = a.getLevel().getGameTime() - saiu;
                    a.assertTrue(levou < d.numero("longe_ticks"), "voltou em " + levou + " ticks: foi a resposta \"longe\", não a do covil");
                    c.discard();
                    registro(a).remover(covil);
                })
                .thenSucceed();
    }

    /** Prazo vencido e o único jogador fora do raio: nada nasce; ele entra no raio, nasce. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120, batch = LOTE_VAZIO)
    public static void retornoSemJogadorNoRaioNaoNasce(GameTestHelper a) {
        double raio = dados().numero("raio_covil");
        ServerPlayer p = jogador(a, 4.5, 4.5 + raio + 4);
        long prazo = (long) (dados().numero("dias_retorno") * RegraCovil.TICKS_POR_DIA);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime() - prazo - 1); // prazo vencido
        a.startSequence()
                .thenExecute(() -> a.assertFalse(io.github.dyegotkrd.vaporescama.covil.Covis.jogadorPerto(a.getLevel(), centro(a), raio),
                        "há jogador no raio: o teste não prova nada"))
                .thenIdle(45)
                .thenExecute(() -> {
                    a.assertTrue(caldraxNoCentro(a).isEmpty(), "nasceu sem jogador no raio");
                    Vec3 dentro = a.absoluteVec(new Vec3(6.5, 1, 6.5));
                    p.moveTo(dentro.x, dentro.y, dentro.z);
                })
                .thenWaitUntil(() -> a.assertValueEqual(caldraxNoCentro(a).size(), 1, "Caldrax depois de o jogador entrar"))
                .thenExecute(() -> limpar(a))
                .thenSucceed();
    }

    /**
     * Nasce com o covil vazio (vida de um, provisória), dois jogadores chegam: na contagem seguinte a vida passa a ser a
     * de dois, mantendo o dano levado. A recontagem durante a luta está em
     * {@code TestesCaldrax.vidaRecontaDuranteALutaSoParaCima} (PLAN-0014: antes fixava na primeira contagem com alguém).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE_VIDA)
    public static void vidaDoCovilVazioSobeQuandoJogadoresChegam(GameTestHelper a) {
        var d = dados();
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.definirCovil(centro(a));
        c.ataqueEfetivo("investida"); // aplica os dados com o covil vazio
        double um = Regras.vidaParaJogadores(d.vida(), 1, d.numero("fator_por_jogador"));
        double dois = Regras.vidaParaJogadores(d.vida(), 2, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - um) < 1e-3, "vida provisória " + c.getMaxHealth() + ", esperada " + um);
        c.setHealth(c.getMaxHealth() / 2);
        Jogadores.sobrevivencia(a, 3.5, 3.5);
        Jogadores.sobrevivencia(a, 5.5, 5.5);
        a.startSequence()
                .thenIdle((int) d.numero("vida_recontagem") + 1)
                .thenExecute(() -> {
                    c.ataqueEfetivo("investida");
                    a.assertTrue(Math.abs(c.getMaxHealth() - dois) < 1e-3, "vida com dois jogadores " + c.getMaxHealth() + ", esperada " + dois);
                    a.assertTrue(Math.abs(c.getHealth() - dois / 2) < 1e-2, "o dano levado antes não ficou: " + c.getHealth());
                    c.discard();
                })
                .thenSucceed();
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_VIDA)
    public static void depoisVida(net.minecraft.server.level.ServerLevel nivel) {
        semJogadores(nivel); // os jogadores em sobrevivência contariam na vida dos testes seguintes
    }

    /** Bússola de vapor (PLAN-0014): quem entra no raio de um covil registrado passa a tê-lo como visitado; quem fica fora, não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void entrarNoCovilMarcaVisitado(GameTestHelper a) {
        double raio = dados().numero("raio_covil");
        ServerPlayer dentro = jogador(a, 5.5, 5.5), fora = jogador(a, 4.5, 4.5 + raio + 4);
        registro(a).registrar(centro(a), Caldrax.ID);
        a.assertFalse(io.github.dyegotkrd.vaporescama.covil.BussolaItem.visitou(dentro, centro(a)), "visitado antes de entrar");
        int xpCovil = io.github.dyegotkrd.vaporescama.rpg.DadosRpg.regras().xpPorTipo().get("covil");
        a.startSequence()
                .thenWaitUntil(() -> {
                    a.assertTrue(io.github.dyegotkrd.vaporescama.covil.BussolaItem.visitou(dentro, centro(a)), "quem entrou não ficou com o covil visitado");
                    a.assertFalse(io.github.dyegotkrd.vaporescama.covil.BussolaItem.visitou(fora, centro(a)), "quem ficou fora ficou com o covil visitado");
                })
                .thenIdle(45) // mais duas marcas (a cada 20 ticks): o XP do covil (PLAN-0011) vale só a primeira
                .thenExecute(() -> {
                    var dentroPr = io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.de(dentro);
                    a.assertTrue(dentroPr.chaves().contains("covil:covil_caldrax"), "quem entrou não ganhou a descoberta do covil: " + dentroPr.chaves());
                    a.assertValueEqual(dentroPr.xp(), xpCovil, "XP de quem ficou no covil por três marcas");
                    registro(a).remover(centro(a));
                })
                .thenSucceed();
    }

    /**
     * Sem covil possível no raio (o mundo de GameTest é plano, sem o conjunto de estruturas; e fora do Overworld nunca há):
     * a bússola fica sem alvo e gira à toa, mesmo com um alvo antigo no item.
     */
    @GameTest(template = "piso_3x3")
    public static void bussolaSemCovilGira(GameTestHelper a) {
        ServerPlayer p = jogador(a, 1.5, 1.5);
        var item = new net.minecraft.world.item.ItemStack(VaporEscama.BUSSOLA_DE_VAPOR.get());
        item.set(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER, new net.minecraft.world.item.component.LodestoneTracker(
                java.util.Optional.of(net.minecraft.core.GlobalPos.of(a.getLevel().dimension(), centro(a))), false));
        io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), item, p, dados().numero("bussola_raio"), true);
        a.assertTrue(item.get(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER) == null, "a bússola ficou com alvo sem covil possível");
        a.succeed();
    }

    /**
     * PLAN-0014, rodada 1: duas bússolas no mesmo tick fazem uma busca só; no tick seguinte, sem andar, vale a guardada;
     * andar mais de 64 blocos refaz; o uso refaz na hora e põe a recarga.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 40)
    public static void bussolaBuscaUmaVezPorTickEGuarda(GameTestHelper a) {
        ServerPlayer p = jogador(a, 1.5, 1.5);
        double raio = dados().numero("bussola_raio");
        var b1 = new ItemStack(VaporEscama.BUSSOLA_DE_VAPOR.get());
        var b2 = new ItemStack(VaporEscama.BUSSOLA_DE_VAPOR.get());
        long[] antes = {io.github.dyegotkrd.vaporescama.covil.BussolaItem.buscasFeitas};
        java.util.function.LongSupplier feitas = () -> io.github.dyegotkrd.vaporescama.covil.BussolaItem.buscasFeitas - antes[0];
        a.startSequence()
                .thenExecute(() -> {
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), b1, p, raio, false);
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), b2, p, raio, false);
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), b1, p, raio, true);
                    a.assertValueEqual(feitas.getAsLong(), 1L, "buscas no mesmo tick");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), b1, p, raio, false);
                    a.assertValueEqual(feitas.getAsLong(), 1L, "buscas no tick seguinte, parado");
                    p.moveTo(p.getX() + 65, p.getY(), p.getZ());
                    io.github.dyegotkrd.vaporescama.covil.BussolaItem.atualizar(a.getLevel(), b1, p, raio, false);
                    a.assertValueEqual(feitas.getAsLong(), 2L, "buscas depois de andar 65 blocos");
                })
                .thenIdle(1)
                .thenExecute(() -> {
                    p.setItemInHand(InteractionHand.MAIN_HAND, b1);
                    b1.use(a.getLevel(), p, InteractionHand.MAIN_HAND);
                    a.assertValueEqual(feitas.getAsLong(), 3L, "buscas depois do uso");
                    a.assertTrue(p.getCooldowns().isOnCooldown(VaporEscama.BUSSOLA_DE_VAPOR.get()), "o uso não pôs a recarga");
                })
                .thenSucceed();
    }

    /** PLAN-0014 (opção b): a isca sai do triturador com 2 óleos; com um só, ele espera. */
    @GameTest(template = "piso_3x3", timeoutTicks = 400)
    public static void iscaPedeDoisOleos(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, io.github.dyegotkrd.vaporescama.maquina.Maquinas.TRITURADOR.get());
        io.github.dyegotkrd.vaporescama.maquina.TrituradorBE be = a.getBlockEntity(pos);
        int entrada = io.github.dyegotkrd.vaporescama.maquina.TrituradorBE.ENTRADA, saida = io.github.dyegotkrd.vaporescama.maquina.TrituradorBE.SAIDA;
        be.itens().insertItem(entrada, new net.minecraft.world.item.ItemStack(VaporEscama.OLEO_DE_CALDRAX.get()), false);
        var rede = io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor())); // pressão 5, na faixa, sem estourar
        int duracao = io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de("triturador", io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Triturador.class)
                .orElseThrow().duracao();
        a.startSequence()
                .thenIdle(duracao * 2 + 5)
                .thenExecute(() -> {
                    a.assertTrue(be.itens().getStackInSlot(saida).isEmpty(), "um óleo só virou " + be.itens().getStackInSlot(saida));
                    a.assertValueEqual(be.itens().getStackInSlot(entrada).getCount(), 1, "óleos na entrada");
                    be.itens().insertItem(entrada, new net.minecraft.world.item.ItemStack(VaporEscama.OLEO_DE_CALDRAX.get()), false);
                })
                .thenWaitUntil(() -> {
                    a.assertTrue(be.itens().getStackInSlot(saida).is(VaporEscama.ISCA_DE_CALDRAX.get()), "sem isca na saída");
                    a.assertValueEqual(be.itens().getStackInSlot(saida).getCount(), 1, "iscas");
                    a.assertTrue(be.itens().getStackInSlot(entrada).isEmpty(), "sobrou óleo na entrada");
                })
                .thenSucceed();
    }

    /** A peça montada numa arena pequena (raio 4, altura 3): núcleo no centro, ar em cima, escada e coluna do poço, casca. */
    @GameTest(template = "piso_9x9")
    public static void pecaMontaAArena(GameTestHelper a) {
        BlockPos c = a.absolutePos(new BlockPos(4, 1, 4));
        var peca = new io.github.dyegotkrd.vaporescama.covil.PecaCovil(c, 4, 3, c.getY() + 8, 0, 1, 0);
        var arena = new net.minecraft.world.level.levelgen.structure.BoundingBox(c.getX() - 5, c.getY() - 1, c.getZ() - 5,
                c.getX() + 5, c.getY() + 4, c.getZ() + 5);
        peca.postProcess(a.getLevel(), a.getLevel().structureManager(), a.getLevel().getChunkSource().getGenerator(),
                a.getLevel().getRandom(), arena, new net.minecraft.world.level.ChunkPos(c), c);
        a.assertBlockPresent(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get(), new BlockPos(4, 1, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.CAVE_AIR, new BlockPos(4, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS, new BlockPos(5, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.LADDER, new BlockPos(6, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.LADDER, new BlockPos(6, 5, 4)); // boca do poço no teto
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.CAVE_AIR, new BlockPos(7, 5, 4));
        var parede = a.getBlockState(new BlockPos(-1, 2, 2));
        a.assertTrue(parede.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES) || parede.is(io.github.dyegotkrd.vaporescama.mundo.Minerios.FERRO_ESTELAR.ardosia())
                || parede.is(net.minecraft.tags.BlockTags.COPPER_ORES) || parede.is(net.minecraft.tags.BlockTags.GOLD_ORES)
                || parede.is(net.minecraft.tags.BlockTags.COAL_ORES), "parede: " + parede);
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES, new BlockPos(2, 5, 2)); // teto
        a.succeed();
    }

    // ------------------------------------------------------------ entrada do covil (relato do Dyego, 2026-11-15)
    // A peça montada só do teto da arena para cima (o núcleo fica fora da caixa e não faz nascer Caldrax): arena de raio
    // 3 e altura 4 com o teto em y 0, chão de pedra, parapeito de 2 e 4 respiradouros a 3 blocos. O centro fica em x 3,
    // z 4; o poço em x 3..6 (escada em 4, ar em 5, tijolo em volta), z 3..5; a boca no meio das colunas 4 e 5. Montada
    // longe da grade dos testes (em cima do molde há blocos do próprio teste que o mapa de altura lê como chão); o mapa
    // WORLD_SURFACE_WG de um chunk pronto não acompanha o setBlock, então é refeito depois de pôr o chão.

    /**
     * Lote próprio (revisão do PLAN-0010, rodada 1): montar a entrada a 10.000 blocos gera chunks novos no meio do lote,
     * e nas rodadas em que as máquinas de uma fileira inteira ficaram sem trabalhar este teste estava no mesmo lote.
     */
    private static final String LOTE_ENTRADA = "vaporescama_covil_entrada";

    private static final int RAIO_ENTRADA = 3, ALTURA_ENTRADA = 4, RESPIRADOUROS_ENTRADA = 4, DISTANCIA_ENTRADA = 3, PARAPEITO = 2;

    /** Monta o chão (pedra até {@code chao(x)} inclusive) e a peça; devolve a origem da área. */
    private static BlockPos montarEntrada(GameTestHelper a, java.util.function.IntUnaryOperator chao) {
        var nivel = a.getLevel();
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 0, 10_000);
        for (int x = -2; x < 11; x++) for (int z = -2; z < 11; z++) for (int y = -1; y <= 12; y++) {
            nivel.setBlock(o.offset(x, y, z), (y <= chao.applyAsInt(x) ? net.minecraft.world.level.block.Blocks.STONE
                    : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
        for (int dx = -2; dx <= 10; dx += 12) for (int dz = -2; dz <= 10; dz += 12) {
            net.minecraft.world.level.levelgen.Heightmap.primeHeightmaps(nivel.getChunk(o.offset(dx, 0, dz)),
                    java.util.EnumSet.of(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE_WG));
        }
        int maisAlto = 0;
        for (int x = 0; x < 9; x++) maisAlto = Math.max(maisAlto, chao.applyAsInt(x));
        BlockPos c = o.offset(3, -(ALTURA_ENTRADA + 1), 4);
        var peca = new io.github.dyegotkrd.vaporescama.covil.PecaCovil(c, RAIO_ENTRADA, ALTURA_ENTRADA, o.getY() + maisAlto + 1,
                RESPIRADOUROS_ENTRADA, DISTANCIA_ENTRADA, PARAPEITO);
        var caixa = new net.minecraft.world.level.levelgen.structure.BoundingBox(o.getX(), o.getY(), o.getZ(), o.getX() + 8, o.getY() + 10, o.getZ() + 8);
        peca.postProcess(nivel, nivel.structureManager(), nivel.getChunkSource().getGenerator(), nivel.getRandom(), caixa,
                new net.minecraft.world.level.ChunkPos(c), c);
        return o;
    }

    /** Fim do teste: a área de montagem volta a ar (fica fora do molde, e o GameTest não a limpa). */
    private static void desmontarEntrada(GameTestHelper a, BlockPos o) {
        for (int x = -2; x < 11; x++) for (int z = -2; z < 11; z++) for (int y = -1; y <= 12; y++) {
            a.getLevel().setBlock(o.offset(x, y, z), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(),
                    net.minecraft.world.level.block.Block.UPDATE_CLIENTS);
        }
    }

    /**
     * Escada do teto da arena (y 0) ao topo do parapeito ({@code topo}), com tijolo atrás (x 3) em toda a altura, ar no
     * interior (x 5) e acima da escada; tijolo nos quatro lados da boca nas {@code PARAPEITO} alturas acima de {@code chao}.
     */
    private static void confereEntrada(GameTestHelper a, BlockPos o, int topo) {
        var nivel = a.getLevel();
        java.util.function.BiConsumer<net.minecraft.world.level.block.Block, BlockPos> tem = (b, p) ->
                a.assertTrue(nivel.getBlockState(p).is(b), "esperado " + b + " em " + p.subtract(o) + ", achou " + nivel.getBlockState(p));
        for (int y = 0; y <= topo; y++) {
            tem.accept(net.minecraft.world.level.block.Blocks.LADDER, o.offset(4, y, 4));
            if (y > 0) {
                tem.accept(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS, o.offset(3, y, 4)); // o que segura a escada
                a.assertTrue(nivel.getBlockState(o.offset(5, y, 4)).isAir(), "interior do poço fechado em " + o.offset(5, y, 4).subtract(o));
            }
        }
        a.assertTrue(nivel.getBlockState(o.offset(4, topo + 1, 4)).isAir(), "escada acima do parapeito");
        for (int y = topo - PARAPEITO + 1; y <= topo; y++) {
            for (int[] xz : new int[][]{{3, 4}, {6, 4}, {4, 3}, {5, 5}}) {
                tem.accept(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS, o.offset(xz[0], y, xz[1]));
            }
        }
    }

    /**
     * Relato do Dyego (2026-11-15): achou os respiradouros mas não a entrada. Chão plano até y 2: escada e parapeito até
     * y 4; os respiradouros, no chão, a 3 ± 0,75 do centro da boca (x 5, z 4,5 em coordenada de bloco: o meio entre as
     * colunas 4 e 5) e simétricos em volta dela (soma das distâncias com sinal nula). Centrados na arena, como antes,
     * ficariam de 1,5 a 4,5 da boca.
     */
    @GameTest(template = "piso_3x3", batch = LOTE_ENTRADA)
    public static void entradaDoCovilVisivel(GameTestHelper a) {
        BlockPos o = montarEntrada(a, x -> 2);
        confereEntrada(a, o, 2 + PARAPEITO);
        int n = 0;
        double somaX = 0, somaZ = 0;
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) {
            if (a.getLevel().getBlockState(o.offset(x, 2, z)).is(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get())) {
                n++;
                double ox = x + 0.5 - 5, oz = z + 0.5 - 4.5; // do centro do bloco ao centro da boca
                somaX += ox;
                somaZ += oz;
                double d = Math.hypot(ox, oz);
                a.assertTrue(Math.abs(d - DISTANCIA_ENTRADA) <= 0.75, "respiradouro em " + x + ", " + z + " a " + d + " da boca do poço");
            }
        }
        a.assertValueEqual(n, RESPIRADOUROS_ENTRADA, "respiradouros no chão");
        a.assertTrue(Math.abs(somaX) < 1e-9 && Math.abs(somaZ) < 1e-9, "respiradouros fora de simetria: " + somaX + ", " + somaZ);
        desmontarEntrada(a, o);
        a.succeed();
    }

    /**
     * Revisão, rodada 1: em encosta (chão em y 2 até x 3, onde fica o tijolo que segura a escada, e em y 3 dali para
     * leste), cada coluna subia até o próprio chão e a escada passava um bloco do tijolo atrás dela. Com um topo só, a
     * escada e o tijolo vão juntos até 3 + parapeito.
     */
    @GameTest(template = "piso_3x3", batch = LOTE_ENTRADA)
    public static void pocoEmEncostaTemEscadaPresa(GameTestHelper a) {
        BlockPos o = montarEntrada(a, x -> x <= 3 ? 2 : 3);
        confereEntrada(a, o, 3 + PARAPEITO);
        desmontarEntrada(a, o);
        a.succeed();
    }

    /**
     * Relato do Dyego (2026-11-15): covil em cima de uma cidade antiga. Consulta o estado de estruturas do gerador deste
     * mundo, não o JSON: para cada ponto possível do covil numa área grande, ele só é ponto de covil se nenhum ponto
     * possível de cidade antiga estiver a 8 chunks ou menos (conta independente da do jogo). Exige casos dos dois lados.
     */
    @GameTest(template = "piso_3x3")
    public static void covilLongeDasCidadesAntigas(GameTestHelper a) {
        var nivel = a.getLevel();
        var estado = nivel.getChunkSource().getGeneratorState();
        var sets = nivel.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET);
        var covil = sets.getHolderOrThrow(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.STRUCTURE_SET,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_caldrax")));
        var cidades = sets.getHolderOrThrow(net.minecraft.world.level.levelgen.structure.BuiltinStructureSets.ANCIENT_CITIES);
        var pc = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) covil.value().placement();
        var pcid = (net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement) cidades.value().placement();
        long semente = estado.getLevelSeed();
        int perto = 0, longe = 0;
        for (int rx = -25; rx <= 25; rx++) for (int rz = -25; rz <= 25; rz++) {
            var p = pc.getPotentialStructureChunk(semente, rx * pc.spacing(), rz * pc.spacing());
            boolean cidade = false;
            for (int cx = Math.floorDiv(p.x - 8, pcid.spacing()); cx <= Math.floorDiv(p.x + 8, pcid.spacing()) && !cidade; cx++) {
                for (int cz = Math.floorDiv(p.z - 8, pcid.spacing()); cz <= Math.floorDiv(p.z + 8, pcid.spacing()) && !cidade; cz++) {
                    var q = pcid.getPotentialStructureChunk(semente, cx * pcid.spacing(), cz * pcid.spacing());
                    cidade = Math.abs(q.x - p.x) <= 8 && Math.abs(q.z - p.z) <= 8;
                }
            }
            boolean pode = pc.isStructureChunk(estado, p.x, p.z);
            a.assertTrue(pode != cidade, "covil em " + p + (cidade ? " a 8 chunks ou menos de uma cidade antiga" : " longe de cidade e recusado"));
            if (cidade) perto++; else longe++;
        }
        a.assertTrue(perto > 0 && longe > 0, "área sem os dois casos: perto " + perto + ", longe " + longe);
        a.succeed();
    }

    /** A tag de biomas do covil, resolvida no registro: tem as planícies e não tem o deep dark. */
    @GameTest(template = "piso_3x3")
    public static void covilForaDoDeepDark(GameTestHelper a) {
        var biomas = a.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        var tag = biomas.getTag(net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BIOME,
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "has_structure/covil_caldrax"))).orElseThrow();
        a.assertTrue(tag.contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)), "a tag do covil não tem as planícies");
        a.assertFalse(tag.contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.DEEP_DARK)), "a tag do covil tem o deep dark");
        a.succeed();
    }

    /**
     * PLAN-0024: covil cujo chefão não está em {@code Chefes} (datapack, chefão removido) não derruba o tick: nada nasce,
     * o covil volta a morto e o próximo covil segue.
     */
    @GameTest(template = "piso_9x9")
    public static void covilDeChefeDesconhecidoNaoDerruba(GameTestHelper a) {
        var c = registro(a).registrar(centro(a), "chefe_que_nao_existe");
        registro(a).chamar(centro(a), a.getLevel().getGameTime());
        try {
            var nasceu = io.github.dyegotkrd.vaporescama.covil.Covis.nascer(a.getLevel(), registro(a), c);
            a.assertTrue(nasceu == null, "nasceu " + nasceu + " para um chefão sem cadastro");
            a.assertTrue(c.estado() == RegraCovil.Estado.MORTO, "estado " + c.estado() + ": o covil ficou esperando um chefão que não vem");
            a.assertTrue(a.getLevel().getEntitiesOfClass(io.github.dyegotkrd.vaporescama.entidade.Chefe.class, new AABB(centro(a)).inflate(4)).isEmpty(),
                    "algum chefão nasceu no covil");
        } finally {
            limpar(a);
        }
        a.succeed();
    }
}
