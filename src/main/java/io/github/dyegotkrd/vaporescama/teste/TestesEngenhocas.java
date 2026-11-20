package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TorretaBE;
import io.github.dyegotkrd.vaporescama.rpg.DadosRpg;
import io.github.dyegotkrd.vaporescama.rpg.Perks;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Torreta de rebites e drone-chamariz do Engenheiro (PLAN-0040). Lote próprio: a classe de teste {@code engenhocas_teste}
 * (degraus no nível 1, porque os do {@code engenheiro.json} são do PLAN-0038) entra no {@code @BeforeBatch} e sai no
 * {@code @AfterBatch}, com o registro em memória das torretas limpo antes e depois.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesEngenhocas {
    private TestesEngenhocas() {}

    static final String LOTE = "vaporescama_engenhocas";
    /** Torreta com {@code intervalo} 1: os 60 tiros no chefão cabem em 60 ticks. */
    static final String LOTE_RAPIDA = "vaporescama_engenhocas_rapida";
    static final String CLASSE = "engenhocas_teste";
    /** Os degraus do plano (torretas 2, drone ligado), num nível que o teste alcança. */
    static final double TORRETAS = 2;
    private static DadosRpg.Regras regrasAntes;

    private static void comClasseDeTeste(ServerLevel nivel) {
        regrasAntes = DadosRpg.regras();
        Map<String, Perks.Classe> classes = new HashMap<>(regrasAntes.classes());
        classes.put(CLASSE, new Perks.Classe(Map.of("torretas", new TreeMap<>(Map.of(1, TORRETAS)), "drone_chamariz", new TreeMap<>(Map.of(1, 1.0)))));
        DadosRpg.definir(new DadosRpg.Regras(regrasAntes.progressao(), regrasAntes.xpPorTipo(), regrasAntes.tetoSecundaria(), classes,
                regrasAntes.parteFatorPorJogador(), regrasAntes.partePiso()));
        TorretaBE.registro(nivel).limpar();
    }

    private static void semClasseDeTeste(ServerLevel nivel) {
        DadosRpg.definir(regrasAntes);
        TorretaBE.registro(nivel).limpar();
    }

    @BeforeBatch(batch = LOTE)
    public static void antes(ServerLevel nivel) {
        comClasseDeTeste(nivel);
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel nivel) {
        semClasseDeTeste(nivel);
    }

    @BeforeBatch(batch = LOTE_RAPIDA)
    public static void antesRapida(ServerLevel nivel) {
        comClasseDeTeste(nivel);
        var arquivos = TestesVapor.arquivosDoMod(nivel);
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "torreta_de_rebites");
        var t = arquivos.get(id).getAsJsonObject().deepCopy();
        t.addProperty("intervalo", 1);
        arquivos.put(id, t);
        DadosMaquinas.carregar(arquivos);
    }

    @AfterBatch(batch = LOTE_RAPIDA)
    public static void depoisRapida(ServerLevel nivel) {
        DadosMaquinas.carregar(TestesVapor.arquivosDoMod(nivel));
        semClasseDeTeste(nivel);
    }

    // ------------------------------------------------------------------ ajudantes

    static DadosMaquinas.Torreta dados() {
        return DadosMaquinas.de("torreta_de_rebites", DadosMaquinas.Torreta.class).orElseThrow();
    }

    /** Jogador com a classe de teste (as duas engenhocas ligadas). */
    static ServerPlayer engenheiro(GameTestHelper a, double x, double z) {
        ServerPlayer p = Jogadores.sobrevivencia(a, x, z);
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(DadosRpg.regras().progressao().inicio(1), List.of(), CLASSE, "", true));
        return p;
    }

    /**
     * O que outros testes deixaram na área (armadilha do repositório: o GameTest não limpa acima do piso) tapa a linha da
     * torreta ou vira alvo mais perto: ar no 9×9 até 6 de altura e nenhum mob nele.
     */
    static void limpar(GameTestHelper a) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 6, 8))) {
            a.setBlock(p, Blocks.AIR);
        }
        AABB area = new AABB(a.absolutePos(new BlockPos(0, 1, 0)).getCenter(), a.absolutePos(new BlockPos(8, 6, 8)).getCenter()).inflate(0.5);
        a.getLevel().getEntitiesOfClass(Mob.class, area).forEach(m -> m.discard());
    }

    /** Torreta no lugar, com o dono (nulo: sem dono). */
    static TorretaBE torreta(GameTestHelper a, BlockPos pos, ServerPlayer dono) {
        a.setBlock(pos, Maquinas.TORRETA.get());
        TorretaBE be = a.getBlockEntity(pos);
        if (dono != null) {
            be.definirDono(dono);
        }
        return be;
    }

    static RedeVapor rede(GameTestHelper a, BlockPos pos) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(pos));
    }

    /** A rede da torreta mantida em {@code pressao} a cada tick. */
    static void manter(GameTestHelper a, BlockPos pos, double pressao) {
        a.onEachTick(() -> {
            RedeVapor r = rede(a, pos);
            if (r != null) {
                r.adicionar(pressao * r.volume() - r.vapor());
            }
        });
    }

    static <T extends Mob> T alvo(GameTestHelper a, EntityType<T> tipo, Vec3 onde) {
        BlockPos base = BlockPos.containing(onde);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 2, 1))) {
            a.setBlock(p, Blocks.AIR);
        }
        T m = a.spawn(tipo, onde);
        m.setNoAi(true);
        if (m instanceof io.github.dyegotkrd.vaporescama.entidade.Monstro mo) {
            mo.ataqueEfetivo(mo.disparaveis().get(0).substring("telegraph.".length())); // aplica os dados, como o primeiro tick
            mo.aiStep();
        }
        return m;
    }

    static float perdeu(LivingEntity e) {
        return e.getMaxHealth() - e.getHealth();
    }

    /** Pressão no meio da faixa da torreta. */
    static double meio() {
        var f = dados().faixa();
        return (f.minima() + f.maxima()) / 2;
    }

    // ------------------------------------------------------------------ Fase 2: torreta

    /** Torreta a 20, soldado a 3 blocos: um tiro de {@code dano} logo, e o seguinte só {@code intervalo} ticks depois. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE)
    public static void torretaAtiraNoMonstroNoAlcance(GameTestHelper a) {
        limpar(a);
        var d = dados();
        BlockPos pos = new BlockPos(4, 1, 2);
        SoldadoAutomato s = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 1, 5.5));
        torreta(a, pos, engenheiro(a, 0.5, 8.5));
        manter(a, pos, meio());
        a.assertTrue(s.getMaxHealth() > 2 * d.dano(), "o soldado morre em dois tiros: o teste não prova nada");
        long[] primeiro = new long[1];
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(perdeu(s) > 0, "a torreta não atirou no soldado a 3 blocos"))
                .thenExecute(() -> {
                    a.assertValueEqual(perdeu(s), (float) d.dano(), "dano do primeiro tiro");
                    primeiro[0] = a.getTick();
                })
                .thenWaitUntil(() -> a.assertTrue(perdeu(s) > d.dano(), "sem segundo tiro"))
                .thenExecute(() -> {
                    a.assertValueEqual(perdeu(s), (float) (2 * d.dano()), "dano depois de dois tiros");
                    long entre = a.getTick() - primeiro[0];
                    a.assertTrue(Math.abs(entre - d.intervalo()) <= 1, "entre os tiros " + entre + " ticks, intervalo " + d.intervalo());
                })
                .thenSucceed();
    }

    /**
     * Rede só da torreta a 20, sem reabastecer: o tiro gasta {@code consumo_tiro} (sobra 20 × volume − 30) e a pressão
     * cai abaixo da mínima: não atira mais e fica parada.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE)
    public static void torretaGastaVaporPorTiroEParaAbaixoDaMinima(GameTestHelper a) {
        limpar(a);
        var d = dados();
        BlockPos pos = new BlockPos(4, 1, 2);
        SoldadoAutomato s = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 1, 5.5));
        torreta(a, pos, engenheiro(a, 0.5, 8.5));
        RedeVapor r = rede(a, pos);
        double inicio = meio() * r.volume();
        r.adicionar(inicio);
        a.assertTrue((inicio - d.consumoTiro()) / r.volume() < d.faixa().minima(), "depois de um tiro a rede segue na faixa: o teste não prova a parada");
        a.runAfterDelay(2 * d.intervalo() + 20, () -> {
            a.assertValueEqual(perdeu(s), (float) d.dano(), "dano: atirou mais de uma vez, ou nenhuma");
            a.assertTrue(Math.abs(rede(a, pos).vapor() - (inicio - d.consumoTiro())) < 1e-6,
                    "vapor depois do tiro " + rede(a, pos).vapor() + ", esperado " + (inicio - d.consumoTiro()));
            a.assertBlockProperty(pos, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Dono sem o perk, ou torreta posta por comando (sem dono): parada, não atira nem gasta. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE)
    public static void torretaSemPerkOuSemDonoNaoAtira(GameTestHelper a) {
        limpar(a);
        BlockPos semPerk = new BlockPos(1, 1, 1), semDono = new BlockPos(7, 1, 7);
        SoldadoAutomato s1 = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(1.5, 1, 3.5));
        SoldadoAutomato s2 = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(7.5, 1, 5.5));
        torreta(a, semPerk, Jogadores.sobrevivencia(a, 0.5, 8.5));
        torreta(a, semDono, null);
        manter(a, semPerk, meio());
        manter(a, semDono, meio());
        a.runAfterDelay(dados().intervalo() + 20, () -> {
            a.assertValueEqual(perdeu(s1) + perdeu(s2), 0f, "dano nos soldados");
            a.assertBlockProperty(semPerk, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.assertBlockProperty(semDono, EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
            a.succeed();
        });
    }

    /** Parede de pedra entre a torreta e o soldado: não atira e não gasta vapor. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE)
    public static void torretaNaoAtiraAtrasDaParede(GameTestHelper a) {
        limpar(a);
        BlockPos pos = new BlockPos(4, 1, 1);
        SoldadoAutomato s = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 1, 6.5));
        for (int x = 0; x <= 8; x++) {
            for (int y = 1; y <= 4; y++) {
                a.setBlock(x, y, 3, Blocks.STONE);
            }
        }
        torreta(a, pos, engenheiro(a, 0.5, 0.5));
        RedeVapor r = rede(a, pos);
        r.adicionar(meio() * r.volume());
        double inicio = r.vapor();
        a.runAfterDelay(dados().intervalo() + 20, () -> {
            a.assertValueEqual(perdeu(s), 0f, "dano atrás da parede");
            a.assertValueEqual(rede(a, pos).vapor(), inicio, "vapor gasto sem tiro");
            for (int x = 0; x <= 8; x++) {
                for (int y = 1; y <= 4; y++) {
                    a.setBlock(x, y, 3, Blocks.AIR);
                }
            }
            a.succeed();
        });
    }

    /** Jogador e porco ao lado não levam tiro; o creeper (Enemy do jogo base) leva. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE)
    public static void torretaAtiraEmEnemyENaoEmJogadorNemAnimal(GameTestHelper a) {
        limpar(a);
        BlockPos pos = new BlockPos(4, 1, 4);
        ServerPlayer outro = Jogadores.sobrevivencia(a, 4.5, 6.5);
        var porco = alvo(a, EntityType.PIG, new Vec3(2.5, 1, 4.5));
        torreta(a, pos, engenheiro(a, 0.5, 0.5));
        manter(a, pos, meio());
        a.startSequence()
                .thenIdle(dados().intervalo() + 10)
                .thenExecute(() -> {
                    a.assertValueEqual(perdeu(outro) + perdeu(porco), 0f, "dano no jogador ou no porco");
                    alvo(a, EntityType.CREEPER, new Vec3(6.5, 1, 4.5));
                })
                .thenWaitUntil(() -> {
                    var creeper = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.monster.Creeper.class, new AABB(a.absolutePos(pos)).inflate(4));
                    a.assertTrue(!creeper.isEmpty() && perdeu(creeper.get(0)) > 0, "o creeper não levou tiro");
                })
                .thenSucceed();
    }

    /** O alcance do JSON: soldado a 8 blocos entra com alcance 8,5 e fica fora com 7,5. */
    @GameTest(template = "piso_9x9", timeoutTicks = 20, batch = LOTE)
    public static void torretaSoMiraDentroDoAlcance(GameTestHelper a) {
        limpar(a);
        BlockPos pos = new BlockPos(0, 1, 4);
        SoldadoAutomato s = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(8.5, 1, 4.5));
        BlockPos abs = a.absolutePos(pos);
        a.assertTrue(TorretaBE.alvo(a.getLevel(), abs, 7.5) == null, "mirou no soldado a 8 blocos com alcance 7,5");
        a.assertTrue(TorretaBE.alvo(a.getLevel(), abs, 8.5) == s, "não mirou no soldado a 8 blocos com alcance 8,5");
        a.succeed();
    }

    /**
     * Três torretas do mesmo dono com o perk 2, colocadas em ticks seguidos: a terceira (a mais nova) fica parada; tirar
     * a primeira faz a terceira trabalhar.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 100, batch = LOTE)
    public static void terceiraTorretaDoDonoFicaParada(GameTestHelper a) {
        limpar(a);
        ServerPlayer eng = engenheiro(a, 0.5, 8.5);
        BlockPos[] pos = {new BlockPos(1, 1, 1), new BlockPos(4, 1, 1), new BlockPos(7, 1, 1)};
        for (BlockPos p : pos) {
            manter(a, p, meio());
        }
        a.startSequence()
                .thenExecute(() -> torreta(a, pos[0], eng))
                .thenIdle(1)
                .thenExecute(() -> torreta(a, pos[1], eng))
                .thenIdle(1)
                .thenExecute(() -> torreta(a, pos[2], eng))
                .thenIdle(5)
                .thenExecute(() -> {
                    a.assertBlockProperty(pos[0], EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
                    a.assertBlockProperty(pos[1], EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO);
                    a.assertBlockProperty(pos[2], EstadoMaquina.PROPRIEDADE, EstadoMaquina.PARADA);
                    a.setBlock(pos[0], Blocks.AIR);
                })
                .thenIdle(5)
                .thenExecute(() -> a.assertBlockProperty(pos[2], EstadoMaquina.PROPRIEDADE, EstadoMaquina.FUNCIONANDO))
                .thenSucceed();
    }

    /**
     * Pilar 3, mob comum: soldado morto só pela torreta não deixa item nem orbe, a caldeira dele fica com a vida cheia
     * e o dono não ganha {@code parte:} nem {@code drop:}.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE)
    public static void torretaNaoDaDropNemQuebraParte(GameTestHelper a) {
        limpar(a);
        var d = dados();
        BlockPos pos = new BlockPos(4, 1, 2);
        SoldadoAutomato s = alvo(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 1, 5.5));
        s.setHealth((float) d.dano()); // morre no primeiro tiro: o teste é sobre quem matou, não sobre quanto demora
        double caldeira = s.parte("caldeira").vida();
        ServerPlayer eng = engenheiro(a, 0.5, 8.5);
        torreta(a, pos, eng);
        manter(a, pos, meio());
        AABB volta = new AABB(a.absolutePos(new BlockPos(4, 1, 5))).inflate(4);
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(s.isDeadOrDying(), "a torreta não matou o soldado"))
                .thenIdle(25) // a morte do monstro leva duracaoMorte ticks; o drop e o orbe saem na morte
                .thenExecute(() -> {
                    a.assertValueEqual(s.parte("caldeira").vida(), caldeira, "vida da caldeira depois da torreta");
                    a.assertTrue(a.getLevel().getEntitiesOfClass(ItemEntity.class, volta).isEmpty(), "o soldado morto pela torreta deixou item");
                    a.assertTrue(a.getLevel().getEntitiesOfClass(ExperienceOrb.class, volta).isEmpty(), "o soldado morto pela torreta deixou orbe");
                    for (String k : ProgressoJogador.de(eng).chaves()) {
                        a.assertFalse(k.startsWith("parte:") || k.startsWith("drop:"), "o dono ganhou " + k);
                    }
                })
                .thenSucceed();
    }

    // ------------------------------------------------------------------ Fase 2: chefão (intervalo 1)

    static Caldrax caldrax(GameTestHelper a) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(2, 1, 2), new BlockPos(6, 5, 6))) {
            a.setBlock(p, Blocks.AIR);
        }
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.mirar(0);
        var dc = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida");
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(dc.vida());
        c.setHealth((float) dc.vida());
        return c;
    }

    /**
     * Pilar 3, chefão: 60 tiros não tiram vida do corpo, do chifre nem da cauda, não derrubam e não entram em
     * {@code danoTotal}; o acúmulo passa do limiar e um golpe de 5 de jogador na cabeça derruba (sem a torreta, 5 não
     * derrubaria).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_RAPIDA)
    public static void torretaNaoTiraVidaDeChefeEPreparaOTombo(GameTestHelper a) {
        limpar(a);
        var d = dados();
        var dc = DadosMonstro.de(Caldrax.ID).orElseThrow();
        Caldrax c = caldrax(a);
        double limite = dc.numero("tombo_dano_cabeca");
        a.assertTrue(60 * d.dano() * d.tombo() >= limite && 5 < limite, "os números não cabem mais no teste (limite " + limite + ")");
        ServerPlayer eng = engenheiro(a, 0.5, 8.5);
        BlockPos pos = new BlockPos(0, 1, 0);
        torreta(a, pos, eng);
        manter(a, pos, meio());
        float vida = c.getHealth();
        double chifre = c.parte("chifre").vida(), cauda = c.parte("cauda").vida();
        a.startSequence()
                .thenIdle(62)
                .thenExecute(() -> {
                    a.assertTrue(c.acumuloTombo() >= limite, "60 tiros acumularam " + c.acumuloTombo() + " de tombo, limiar " + limite);
                    a.assertValueEqual(c.getHealth(), vida, "o corpo perdeu vida");
                    a.assertValueEqual(c.parte("chifre").vida(), chifre, "vida do chifre");
                    a.assertValueEqual(c.parte("cauda").vida(), cauda, "vida da cauda");
                    a.assertTrue(c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO, "tombou sem jogador");
                    a.assertValueEqual(c.danoTotal(eng.getUUID()), 0.0, "danoTotal do dono da torreta");
                    a.setBlock(pos, Blocks.AIR);
                    ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
                    c.invulnerableTime = 0;
                    c.hurtParte(c.parteEntidade("cabeca"), a.getLevel().damageSources().playerAttack(p), 5);
                    a.assertValueEqual(c.maquina().estado(), MaquinaEstadosChefe.Estado.TOMBO, "o golpe do jogador depois da torreta não derrubou");
                })
                .thenSucceed();
    }

    /** Dentro do {@code tombo_imunidade} (de pé, depois de um tombo), os tiros não acumulam. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_RAPIDA)
    public static void torretaNaoAcumulaNaImunidadeDoTombo(GameTestHelper a) {
        limpar(a);
        var dc = DadosMonstro.de(Caldrax.ID).orElseThrow();
        Caldrax c = caldrax(a);
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        for (int i = 0; i < 10 && c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO; i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cabeca"), a.getLevel().damageSources().playerAttack(p), 16);
        }
        a.assertValueEqual(c.maquina().estado(), MaquinaEstadosChefe.Estado.TOMBO, "os golpes na cabeça não derrubaram");
        for (int i = 0; i < dc.numero("tombo_duracao") + 1; i++) {
            c.maquina().tick(); // levanta sem o tempo de jogo passar: fica na imunidade
        }
        a.assertTrue(c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO, "não levantou");
        a.assertTrue(dc.numero("tombo_imunidade") > 30, "imunidade curta para o teste");
        BlockPos pos = new BlockPos(0, 1, 0);
        torreta(a, pos, engenheiro(a, 0.5, 8.5));
        manter(a, pos, meio());
        a.runAfterDelay(20, () -> {
            a.assertValueEqual(c.acumuloTombo(), 0.0, "a torreta acumulou tombo na imunidade");
            a.setBlock(pos, Blocks.AIR);
            a.succeed();
        });
    }
}
