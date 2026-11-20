package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.world.item.ItemStack;
import java.util.List;
import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Luta do Caldrax no servidor (PLAN-0003, Fase 3). Arena 9×9; o Caldrax no centro olha para +Z (sul). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesCaldrax {
    private TestesCaldrax() {}

    /**
     * Caldrax com a vida base do JSON. Os jogadores simulados de outros testes ficam no mundo e entrariam na escala
     * por jogadores, inflando a vida (e o teto de dano, que é fração dela) conforme a ordem dos testes.
     */
    private static Caldrax caldrax(GameTestHelper a) {
        Caldrax c = caldraxSemAjuste(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida"); // aplica os dados, como o primeiro tick
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(d.vida());
        c.setHealth((float) d.vida());
        return c;
    }

    private static Caldrax caldraxSemAjuste(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true); // o teste conduz a luta; a IA não mexe no meio
        c.mirar(0);
        return c;
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    private static DamageSource deJogador(GameTestHelper a, Player p) {
        return a.getLevel().damageSources().playerAttack(p);
    }

    /** Espera os 3 s de invulnerabilidade que todo jogador tem ao entrar no mundo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void investidaAcertaQuemEstaNaLinhaENaoQuemEstaFora(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer dentro = jogador(a, 4.5, 6.5);  // 2 blocos à frente
        ServerPlayer fora = jogador(a, 7.5, 6.5);    // 3 blocos para o lado: a linha tem 3 de largura
        a.runAfterDelay(70, () -> {
            var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
            c.aplicarGolpe(c.ataqueEfetivo("investida"), d);
            a.assertTrue(dentro.getHealth() < dentro.getMaxHealth(), "quem estava na linha não levou dano");
            a.assertTrue(fora.getHealth() == fora.getMaxHealth(), "quem estava fora levou dano");
            a.succeed();
        });
    }

    /** Varrida de 270° (PLAN-0014): quem está atrás e dos lados leva; quem está na frente da cabeça, não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void varridaAcertaQuemEstaAtras(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer atras = jogador(a, 4.5, 2), lado = jogador(a, 7, 4.5), frente = jogador(a, 4.5, 7);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("cauda"), DadosMonstro.de(Caldrax.ID).orElseThrow());
            a.assertTrue(atras.getHealth() < atras.getMaxHealth(), "quem estava atrás não levou a varrida");
            a.assertTrue(lado.getHealth() < lado.getMaxHealth(), "quem estava do lado não levou a varrida");
            a.assertTrue(frente.getHealth() == frente.getMaxHealth(), "quem estava na frente da cabeça levou a varrida");
            a.succeed();
        });
    }

    /**
     * Com a IA (PLAN-0014, pergunta 1): o alvo parado na frente no começo do aviso leva a varrida, porque no aviso o
     * Caldrax vira o flanco para ele ({@code cauda_desvio_aviso}). Sem o desvio, o alvo ficaria na fresta.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 160)
    public static void varridaPegaQuemProvocou(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 7); // 2,5 blocos à frente da cabeça
        RegistroAtaque cauda = DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().get("cauda");
        a.runAfterDelay(70, () -> {
            c.hurt(deJogador(a, p), 1); // o maior dano recente: é o alvo, mesmo com jogadores de outros testes perto
            c.invulnerableTime = 0;
            c.setNoAi(false);
            c.iniciar(cauda);
        });
        a.runAfterDelay(70 + cauda.aviso() + cauda.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o alvo que provocou a varrida, parado na frente, não levou");
            a.succeed();
        });
    }

    /**
     * PLAN-0014, rodada 1: nos últimos {@code cauda_travar_aviso} ticks do aviso a mira congela. O alvo que, depois da
     * trava, vai para a frente da cabeça (a fresta) escapa; sem a trava, o Caldrax o seguiria e a varrida pegaria.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void varridaTravadaDeixaEscaparQuemSaiDoArco(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 7);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        RegistroAtaque cauda = d.ataques().get("cauda");
        int trava = (int) d.numero("cauda_travar_aviso");
        a.assertTrue(trava > 0 && trava < cauda.aviso(), "cauda_travar_aviso fora do aviso: o teste não prova nada");
        a.runAfterDelay(70, () -> {
            c.hurt(deJogador(a, p), 1); // o maior dano recente: é o alvo
            c.invulnerableTime = 0;
            c.setNoAi(false);
            c.iniciar(cauda);
        });
        a.runAfterDelay(70 + cauda.aviso() - trava + 1, () -> {
            float r = c.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD; // para onde a cabeça aponta, já travada
            p.moveTo(c.getX() - net.minecraft.util.Mth.sin(r) * 3, p.getY(), c.getZ() + net.minecraft.util.Mth.cos(r) * 3);
        });
        a.runAfterDelay(70 + cauda.aviso() + cauda.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "quem foi para a frente da cabeça depois da trava levou a varrida");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void golpeDeMobNaoQuebraChifre(GameTestHelper a) {
        Caldrax c = caldrax(a);
        for (int i = 0; i < 10; i++) {
            c.invulnerableTime = 0; // golpes em ticks diferentes
            c.hurtParte(c.parteEntidade("chifre"), a.getLevel().damageSources().generic(), 100);
        }
        a.assertFalse(c.quebrada("chifre"), "chifre quebrou sem golpe de jogador");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void chifreQuebradoReduzJatoESoltaOChifre(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        double antes = ((Forma.Cone) c.ataqueEfetivo("jato").forma()).alcance();
        a.assertItemEntityNotPresent(VaporEscama.CHIFRE_INCANDESCENTE.get());
        for (int i = 0; i < 10 && !c.quebrada("chifre"); i++) {
            c.invulnerableTime = 0; // golpes em ticks diferentes
            c.hurtParte(c.parteEntidade("chifre"), deJogador(a, p), 100); // o teto deixa passar 8% da vida por golpe
        }
        a.assertTrue(c.quebrada("chifre"), "o chifre não quebrou");
        double depois = ((Forma.Cone) c.ataqueEfetivo("jato").forma()).alcance();
        a.assertTrue(Math.abs(depois - antes * 0.5) < 1e-9, "jato sem chifre devia ter metade do alcance: " + antes + " → " + depois);
        // O jogador está perto e pode recolher o chifre antes da conferência: vale no chão ou no inventário.
        a.succeedWhen(() -> a.assertTrue(p.getInventory().contains(new net.minecraft.world.item.ItemStack(VaporEscama.CHIFRE_INCANDESCENTE.get()))
                || !a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, c.getBoundingBox().inflate(8),
                        e -> e.getItem().is(VaporEscama.CHIFRE_INCANDESCENTE.get())).isEmpty(), "o chifre não caiu"));
    }

    @GameTest(template = "piso_9x9")
    public static void tetoImpedeQuebrarOChifreNumGolpe(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        c.hurtParte(c.parteEntidade("chifre"), deJogador(a, p), 1000);
        a.assertFalse(c.quebrada("chifre"), "um golpe de 1000 quebrou o chifre");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void danoNaCabecaDerruba(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        for (int i = 0; i < 6 && c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO; i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cabeca"), deJogador(a, p), 10);
        }
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "dano acumulado na cabeça não derrubou");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void golpeNaCabecaInterrompeSuperaquecimento(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        c.iniciar(DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().get("superaquecimento"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "superaquecimento não começou");
        c.hurtParte(c.parteEntidade("cabeca"), deJogador(a, p), 1);
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "golpe na cabeça não interrompeu");
        a.succeed();
    }

    /** Sons de aviso tocados a até meio bloco de {@code onde}, em ordem, a partir do índice {@code desde} (lotes reaproveitam a posição). */
    private static List<net.minecraft.sounds.SoundEvent> avisosOuvidos(Vec3 onde, int desde) {
        var sons = TestesMonstros.SONS;
        return sons.subList(desde, sons.size()).stream().filter(o -> o.onde().distanceTo(onde) < 0.5)
                .map(TestesMonstros.Ouvido::som).filter(s -> s.getLocation().getPath().startsWith("caldrax.aviso.")).toList();
    }

    /**
     * PLAN-0012: entrar no aviso de cada ataque do JSON toca o som daquele ataque, uma vez, do Caldrax (o servidor toca;
     * {@code PlayLevelSoundEvent} é o que o teste ouve). Um Caldrax por ataque: a máquina de estados só começa do ocioso.
     */
    @GameTest(template = "piso_9x9")
    public static void avisoTocaOSomDoAtaque(GameTestHelper a) {
        for (String ataque : DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().keySet()) {
            Caldrax c = caldrax(a);
            int desde = TestesMonstros.SONS.size();
            c.iniciar(c.ataqueEfetivo(ataque));
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, ataque + ": não entrou no aviso");
            var ouvidos = avisosOuvidos(c.position(), desde);
            a.assertTrue(ouvidos.size() == 1 && ouvidos.get(0).getLocation().getPath().equals("caldrax.aviso." + ataque),
                    ataque + ": ouvido " + ouvidos.stream().map(s -> s.getLocation().getPath()).toList());
            c.discard();
        }
        a.succeed();
    }

    /**
     * O servidor só manda o aviso a quem está dentro do alcance do evento registrado (a 1f, o volume do {@code Monstro});
     * o evento de alcance variável cortaria em 16, e o {@code attenuation_distance} do {@code sounds.json} não muda isso.
     */
    @GameTest(template = "piso_9x9")
    public static void avisoTemOAlcanceFixo(GameTestHelper a) {
        for (String ataque : DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().keySet()) {
            a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.aviso(Caldrax.ID, ataque).getRange(1f),
                    io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, ataque + ": alcance do aviso");
        }
        // Isca e nascer tocam no centro do covil, com o jogador a até raio_covil dele (PLAN-0016).
        double raio = io.github.dyegotkrd.vaporescama.covil.Covis.raio(Caldrax.ID);
        for (var som : List.of(io.github.dyegotkrd.vaporescama.som.Sons.ISCA, io.github.dyegotkrd.vaporescama.som.Sons.NASCER)) {
            float alcance = som.get().getRange(1f);
            a.assertTrue(raio > 0 && alcance >= raio, som.getId() + ": alcance " + alcance + " < raio_covil " + raio);
        }
        a.succeed();
    }

    /** Caldrax ferido e morto toca o dele (PLAN-0016, pergunta 4), em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        TestesMonstros.danoEMorte(a, caldrax(a));
        a.succeed();
    }

    /** Superaquecimento interrompido na cabeça: o aviso tocou uma vez e o tombo não o repete. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void tomboNaoRepeteOAviso(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        int desde = TestesMonstros.SONS.size();
        Vec3 onde = c.position(); // com a IA ligada ele pode se mexer depois
        c.iniciar(DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().get("superaquecimento"));
        c.hurtParte(c.parteEntidade("cabeca"), deJogador(a, p), 1);
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "golpe na cabeça não interrompeu");
        c.setNoAi(false); // a máquina de estados anda durante o tombo
        a.runAfterDelay(40, () -> { // antes dos 50 de tombo_duracao: depois disso ele pode começar outro ataque
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "saiu do tombo antes da conferência");
            a.assertValueEqual(avisosOuvidos(onde, desde).size(), 1, "avisos ouvidos do superaquecimento interrompido");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void martelNaoCortaCauda(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        for (int i = 0; i < 10; i++) {
            c.invulnerableTime = 0; // golpes em ticks diferentes
            c.hurtParte(c.parteEntidade("cauda"), deJogador(a, p), 100); // mão vazia: nem lâmina nem martelo
        }
        a.assertFalse(c.quebrada("cauda"), "cauda cortada sem lâmina");
        a.succeed();
    }

    /** Fase 4: esquiva dentro da janela não leva dano; quando a invulnerabilidade acaba, o mesmo golpe pega. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void esquivaNaJanelaEvitaInvestidaEDepoisNao(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 6.5); // na linha da investida
        Vec3 pos = p.position();
        var golpe = c.ataqueEfetivo("investida");
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        a.runAfterDelay(70, () -> {
            a.assertTrue(Esquiva.tentar(p, 0, 0), "esquiva recusada");
            a.assertFalse(Esquiva.tentar(p, 0, 0), "a recarga não segurou a segunda esquiva");
            p.moveTo(pos.x, pos.y, pos.z); // o teste não deixa o impulso tirar o jogador da linha
            c.aplicarGolpe(golpe, d);
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "levou dano esquivando");
        });
        a.runAfterDelay(80, () -> {
            p.moveTo(pos.x, pos.y, pos.z);
            c.aplicarGolpe(golpe, d);
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a esquiva durou mais que a invulnerabilidade");
            a.succeed();
        });
    }

    /**
     * Fase 5: vida pelo número de jogadores perto. Desde o PLAN-0014 só conta sobrevivência e aventura: o jogador
     * simulado do jogo se declara criativo, então o teste usa {@link Jogadores#sobrevivencia}, num lote sem ninguém mais.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_ESCALA)
    public static void vidaEscalaComJogadores(GameTestHelper a) {
        Jogadores.sobrevivencia(a, 1.5, 1.5);
        Jogadores.sobrevivencia(a, 7.5, 7.5);
        Caldrax c = caldraxSemAjuste(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida"); // aplica os dados, como o primeiro tick
        double esperada = Regras.vidaParaJogadores(d.vida(), 2, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        a.succeed();
    }

    // ---------------------------------------------------------------- barra de vida (PLAN-0010, revisão rodada 1)

    private static final String LOTE_BARRA = "vaporescama_caldrax_barra";

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_BARRA)
    public static void depoisBarra(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }

    /**
     * Relato do Dyego (2026-11-16): a barra aparecia a muitos blocos (seguia o rastreio). Aparece a até
     * {@code barra_distancia}, some só depois da histerese, e quem chega de longe só a vê dentro da distância.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_BARRA)
    public static void barraSoParaQuemEstaPerto(GameTestHelper a) {
        Caldrax c = caldrax(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        double dist = d.numero("barra_distancia"), folga = d.numero("barra_histerese");
        a.assertTrue(folga > 1, "barra_histerese até 1: o teste não prova a histerese");
        ServerPlayer perto = a.makeMockServerPlayerInLevel(), longe = a.makeMockServerPlayerInLevel();
        Vec3 o = c.position();
        java.util.function.BiConsumer<ServerPlayer, Double> por = (p, x) -> p.moveTo(o.x + x, o.y, o.z, 0, 0);
        por.accept(perto, dist - 1);
        por.accept(longe, dist + folga + 4);
        c.atualizarBarra(d);
        a.assertTrue(c.barraVisivelPara(perto), "sem barra a " + (dist - 1));
        a.assertFalse(c.barraVisivelPara(longe), "barra a " + (dist + folga + 4));
        por.accept(perto, dist + folga - 1);
        c.atualizarBarra(d);
        a.assertTrue(c.barraVisivelPara(perto), "a barra sumiu dentro da histerese, a " + (dist + folga - 1));
        por.accept(perto, dist + folga + 1);
        c.atualizarBarra(d);
        a.assertFalse(c.barraVisivelPara(perto), "a barra não sumiu a " + (dist + folga + 1));
        por.accept(longe, dist + 1);
        c.atualizarBarra(d);
        a.assertFalse(c.barraVisivelPara(longe), "quem chega de longe viu a barra a " + (dist + 1));
        por.accept(longe, dist);
        c.atualizarBarra(d);
        a.assertTrue(c.barraVisivelPara(longe), "sem barra a " + dist + " para quem chegou de longe");
        a.succeed();
    }

    // ---------------------------------------------------------------- luta em grupo (PLAN-0014, Fase 4)
    // Cada teste que conta jogadores em sobrevivência num lote só dele: os lotes rodam um de cada vez, e os testes de
    // um lote rodam juntos, perto uns dos outros. Antes e depois, nenhum jogador no servidor.

    private static final String LOTE_ESCALA = "vaporescama_grupo_escala", LOTE_CRIATIVO = "vaporescama_grupo_criativo",
            LOTE_JANELA = "vaporescama_grupo_janela", LOTE_CHIFRE = "vaporescama_grupo_chifre", LOTE_SEM_MINIMO = "vaporescama_grupo_sem_minimo";
    private static double minimaAntes;

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_ESCALA)
    public static void antesEscala(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_ESCALA)
    public static void depoisEscala(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_CRIATIVO)
    public static void antesCriativo(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_CRIATIVO)
    public static void depoisCriativo(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_JANELA)
    public static void antesJanela(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_JANELA)
    public static void depoisJanela(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_CHIFRE)
    public static void antesChifre(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_CHIFRE)
    public static void depoisChifre(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_SEM_MINIMO)
    public static void antesSemMinimo(net.minecraft.server.level.ServerLevel n) {
        minimaAntes = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        ConfigServidor.CONTRIBUICAO_MINIMA.set(0.0);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_SEM_MINIMO)
    public static void depoisSemMinimo(net.minecraft.server.level.ServerLevel n) {
        ConfigServidor.CONTRIBUICAO_MINIMA.set(minimaAntes);
    }

    /** {@code vezes} golpes de {@code fonte} no corpo, em ticks diferentes (cada um no teto de dano). */
    private static void bater(Caldrax c, DamageSource fonte, int vezes) {
        for (int i = 0; i < vezes; i++) {
            c.invulnerableTime = 0;
            c.hurt(fonte, 1000);
        }
    }

    /** Dois em sobrevivência contam; um criativo (o simulado do jogo) e um espectador, não. */
    @GameTest(template = "piso_9x9", batch = LOTE_CRIATIVO)
    public static void criativoEEspectadorNaoContamNaVida(GameTestHelper a) {
        Jogadores.sobrevivencia(a, 1.5, 1.5);
        Jogadores.sobrevivencia(a, 7.5, 1.5);
        jogador(a, 1.5, 7.5); // makeMockServerPlayerInLevel: criativo
        Jogadores.sobrevivencia(a, 7.5, 7.5).setGameMode(GameType.SPECTATOR);
        Caldrax c = caldraxSemAjuste(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida");
        double esperada = Regras.vidaParaJogadores(d.vida(), 2, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada a de 2 jogadores, " + esperada);
        a.succeed();
    }

    /**
     * Um jogador: vida base. Chega o 2º: ×1,5 na contagem seguinte. Bate; o 2º sai do raio: não baixa. Volta; passam
     * os 10 s da antiga janela; chega o 3º: ×2, com a mesma fração de vida (PLAN-0014, rodada 1: reconta a luta toda).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 600, batch = LOTE_JANELA)
    public static void vidaRecontaDuranteALutaSoParaCima(GameTestHelper a) {
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        int recontagem = (int) d.numero("vida_recontagem") + 1;
        double um = d.vida(), dois = Regras.vidaParaJogadores(d.vida(), 2, d.numero("fator_por_jogador")),
                tres = Regras.vidaParaJogadores(d.vida(), 3, d.numero("fator_por_jogador"));
        ServerPlayer p1 = Jogadores.sobrevivencia(a, 1.5, 1.5);
        Caldrax c = caldraxSemAjuste(a);
        ServerPlayer[] p2 = new ServerPlayer[1];
        Vec3[] ondeP2 = new Vec3[1];
        float[] fracao = new float[1];
        java.util.function.DoubleConsumer vida = esperada -> {
            c.ataqueEfetivo("investida"); // aplica os dados, como o tick
            a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        };
        a.startSequence()
                .thenExecute(() -> vida.accept(um))
                .thenExecute(() -> {
                    p2[0] = Jogadores.sobrevivencia(a, 7.5, 7.5);
                    ondeP2[0] = p2[0].position();
                })
                .thenIdle(recontagem)
                .thenExecute(() -> vida.accept(dois))
                .thenExecute(() -> {
                    c.hurt(deJogador(a, p1), 1);
                    a.assertTrue(c.primeiroGolpe() >= 0, "o golpe não contou");
                    p2[0].moveTo(ondeP2[0].x + 60, ondeP2[0].y, ondeP2[0].z); // sai do raio
                })
                .thenIdle(recontagem)
                .thenExecute(() -> vida.accept(dois))
                .thenExecute(() -> p2[0].moveTo(ondeP2[0].x, ondeP2[0].y, ondeP2[0].z))
                .thenIdle(200 + recontagem) // os 10 s da janela que a rodada 1 tirou
                .thenExecute(() -> {
                    fracao[0] = c.getHealth() / c.getMaxHealth();
                    Jogadores.sobrevivencia(a, 1.5, 7.5);
                })
                .thenIdle(recontagem)
                .thenExecute(() -> {
                    vida.accept(tres);
                    a.assertTrue(Math.abs(c.getHealth() / c.getMaxHealth() - fracao[0]) < 1e-4, "a fração de vida mudou ao recontar");
                })
                .thenSucceed();
    }

    /** PLAN-0014, rodada 1: o primeiro golpe só conta se tirou vida; o clique na invulnerabilidade não fixa a vida. */
    @GameTest(template = "piso_9x9")
    public static void primeiroGolpeSoComDanoDeFato(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 1.5, 1.5);
        c.hurt(a.getLevel().damageSources().generic(), 10); // de outra fonte: abre a invulnerabilidade
        c.hurt(deJogador(a, p), 1); // menor que o último dano, dentro da invulnerabilidade: não tira vida
        a.assertValueEqual(c.danoTotal(p.getUUID()), 0.0, "dano do clique na invulnerabilidade");
        a.assertValueEqual(c.primeiroGolpe(), -1L, "primeiro golpe marcado sem dano");
        c.invulnerableTime = 0;
        c.hurt(deJogador(a, p), 1);
        a.assertValueEqual(c.primeiroGolpe(), a.getLevel().getGameTime(), "primeiro golpe com dano");
        a.succeed();
    }

    /** Quatro jogadores (×2,5): um golpe no teto (8% da vida em grupo) não quebra o chifre, como no solo. */
    @GameTest(template = "piso_9x9", batch = LOTE_CHIFRE)
    public static void chifreComQuatroNaoQuebraNumGolpe(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        Jogadores.sobrevivencia(a, 7.5, 1.5);
        Jogadores.sobrevivencia(a, 1.5, 7.5);
        Jogadores.sobrevivencia(a, 7.5, 7.5);
        Caldrax c = caldraxSemAjuste(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida");
        a.assertTrue(Math.abs(c.vidaFator() - 2.5) < 1e-9, "fator " + c.vidaFator() + ", esperado 2,5");
        a.assertTrue(Math.abs(c.parte("chifre").vidaMaxima() - d.partes().get("chifre").vida() * 2.5) < 1e-9,
                "vida do chifre " + c.parte("chifre").vidaMaxima());
        c.hurtParte(c.parteEntidade("chifre"), deJogador(a, p), 1000);
        a.assertFalse(c.quebrada("chifre"), "um golpe no teto quebrou o chifre com quatro jogadores");
        a.succeed();
    }

    /** p1 dá um tapa (1 de dano); p2 bate 16% da vida. Só p2 recebe escamas e a glândula; a marca de p1 fica intacta. */
    @GameTest(template = "piso_9x9")
    public static void dropExigeContribuicaoMinima(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p1 = jogador(a, 1.5, 1.5), p2 = jogador(a, 7.5, 7.5);
        c.hurt(deJogador(a, p1), 1);
        bater(c, deJogador(a, p2), 2);
        a.assertTrue(c.danoTotal(p1.getUUID()) <= 1 + 1e-6, "dano de p1: " + c.danoTotal(p1.getUUID()));
        c.die(a.getLevel().damageSources().generic());
        a.runAfterDelay(2, () -> {
            a.assertTrue(p2.getInventory().contains(new ItemStack(VaporEscama.ESCAMA_TERMICA.get())), "quem contribuiu não recebeu escamas");
            a.assertFalse(p1.getInventory().contains(new ItemStack(VaporEscama.ESCAMA_TERMICA.get())), "o tapa recebeu escamas");
            a.assertFalse(io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.recebeu(p1), "o tapa gastou a marca da glândula");
            a.assertTrue(io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.recebeu(p2), "quem contribuiu não recebeu a glândula");
            a.assertItemEntityNotPresent(VaporEscama.ESCAMA_TERMICA.get());
            a.succeed();
        });
    }

    /** Com {@code contribuicaoMinima} 0, o tapa também recebe. */
    @GameTest(template = "piso_9x9", batch = LOTE_SEM_MINIMO)
    public static void semContribuicaoMinimaQuemBateuRecebe(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p1 = jogador(a, 1.5, 1.5), p2 = jogador(a, 7.5, 7.5);
        c.hurt(deJogador(a, p1), 1);
        bater(c, deJogador(a, p2), 2);
        c.die(a.getLevel().damageSources().generic());
        a.runAfterDelay(2, () -> {
            for (ServerPlayer p : List.of(p1, p2)) {
                a.assertTrue(p.getInventory().contains(new ItemStack(VaporEscama.ESCAMA_TERMICA.get())), "um dos jogadores não recebeu escamas");
            }
            a.succeed();
        });
    }

    /** Salvar e carregar mantém o total por jogador, o primeiro golpe e o fator; save antigo (sem o total) entrega a quem bateu. */
    @GameTest(template = "piso_9x9")
    public static void contribuicaoSobreviveAoSalvar(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 1.5, 1.5);
        bater(c, deJogador(a, p), 1);
        double total = c.danoTotal(p.getUUID());
        a.assertTrue(total > 0, "o golpe não contou");
        var tag = new net.minecraft.nbt.CompoundTag();
        c.addAdditionalSaveData(tag);
        Caldrax lido = caldraxSemAjuste(a);
        lido.readAdditionalSaveData(tag);
        a.assertValueEqual(lido.danoTotal(p.getUUID()), total, "total depois de carregar");
        a.assertValueEqual(lido.primeiroGolpe(), c.primeiroGolpe(), "primeiro golpe depois de carregar");
        a.assertValueEqual(lido.vidaFator(), c.vidaFator(), "fator depois de carregar");
        tag.remove("danoTotal");
        tag.remove("primeiroGolpe");
        Caldrax antigo = caldraxSemAjuste(a);
        antigo.readAdditionalSaveData(tag);
        a.assertTrue(Regras.contribuiu(antigo.danoTotal(p.getUUID()), antigo.getMaxHealth(), ConfigServidor.CONTRIBUICAO_MINIMA.get()),
                "save antigo: quem estava em bateram não ficou elegível");
        c.discard();
        lido.discard();
        antigo.discard();
        a.succeed();
    }

    /** Fase 5: cada jogador que bateu recebe a própria rolagem, no inventário. */
    @GameTest(template = "piso_9x9")
    public static void cadaJogadorRecebeOProprioDrop(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p1 = jogador(a, 1.5, 1.5), p2 = jogador(a, 7.5, 7.5);
        bater(c, deJogador(a, p1), 2); // 2 golpes no teto (16% da vida): passa da contribuição mínima (PLAN-0014)
        bater(c, deJogador(a, p2), 2);
        c.die(a.getLevel().damageSources().generic()); // kill() passaria pelo teto de dano
        a.runAfterDelay(2, () -> {
            for (ServerPlayer p : List.of(p1, p2)) {
                a.assertTrue(p.getInventory().contains(new ItemStack(VaporEscama.ESCAMA_TERMICA.get())),
                        "um dos jogadores não recebeu escamas");
            }
            a.assertItemEntityNotPresent(VaporEscama.ESCAMA_TERMICA.get());
            a.succeed();
        });
    }

    /** Fase 6: a arena tem piso, mureta e ar, e o Caldrax nasce no centro, que fica salvo como casa dele. */
    @GameTest(template = "piso_9x9")
    public static void arenaConstroiENasceOCaldraxNoCentro(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 0, 4));
        Caldrax c = ArenaTeste.construir(a.getLevel(), centro, 3);
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.POLISHED_DEEPSLATE, new BlockPos(1, 0, 1));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS, new BlockPos(1, 1, 1));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, new BlockPos(4, 3, 4));
        a.assertTrue(centro.above().equals(c.centro()), "centro " + c.centro() + ", esperado " + centro.above());
        io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(a.getLevel()).remover(centro.above()); // a arena virou covil (PLAN-0007)
        a.succeed();
    }

    /** Fase 7: jogador numa torre de 5 blocos. O jato normal (até 4 de altura) não pega; a resposta "no alto" pega. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void alvoNoAltoLevaJatoErguido(GameTestHelper a) {
        Caldrax c = caldrax(a);
        for (int y = 1; y <= 5; y++) {
            a.setBlock(new BlockPos(4, y, 7), net.minecraft.world.level.block.Blocks.STONE);
        }
        ServerPlayer p = jogador(a, 4.5, 7.5);
        Vec3 alto = a.absoluteVec(new Vec3(4.5, 6, 7.5));
        p.moveTo(alto.x, alto.y, alto.z);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("jato"), d);
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "o jato normal já alcançava: o teste não prova a resposta");
            RegistroAtaque resposta = c.respostaPara(p, d);
            a.assertTrue(resposta != null && resposta.nome().equals("jato"), "no alto devia vir o jato");
            c.aplicarGolpe(resposta, d);
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o jato erguido não pegou quem está no alto");
            a.succeed();
        });
    }

    /** Fase 7: a investida contra alvo entocado abre terra, e obsidiana segura. */
    @GameTest(template = "piso_9x9")
    public static void investidaQuebraTerraENaoObsidiana(GameTestHelper a) {
        Caldrax c = caldrax(a); // olha para +Z; a caixa dele vai de z 3 a 6, a frente vai até 7
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        BlockPos terra = new BlockPos(4, 1, 6), obsidiana = new BlockPos(4, 2, 6);
        a.setBlock(terra, net.minecraft.world.level.block.Blocks.DIRT);
        a.setBlock(obsidiana, net.minecraft.world.level.block.Blocks.OBSIDIAN);
        c.quebrarAFrente(d);
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.AIR, terra);
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.OBSIDIAN, obsidiana);
        a.succeed();
    }

    /** Fase 7: ninguém perto por longe_ticks: cura longe_cura da vida e volta ao centro. */
    @GameTest(template = "piso_9x9")
    public static void alvoLongeCuraEVoltaAoCentro(GameTestHelper a) {
        Caldrax c = caldrax(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida"); // aplica os dados e fixa o centro onde nasceu
        BlockPos centro = c.centro();
        c.setHealth(c.getMaxHealth() / 2);
        c.teleportTo(c.getX() + 2, c.getY(), c.getZ() + 2);
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("longe_ticks") - 1; i++) {
            c.respostaLonge(d, 30);
        }
        a.assertTrue(c.getHealth() == antes, "curou antes da hora");
        c.respostaLonge(d, 30);
        float esperado = antes + (float) (c.getMaxHealth() * d.numero("longe_cura"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "vida " + c.getHealth() + ", esperada " + esperado);
        a.assertTrue(c.blockPosition().equals(centro), "não voltou ao centro: " + c.blockPosition() + " ≠ " + centro);
        c.respostaLonge(d, 5); // alguém perto zera a contagem
        for (int i = 0; i < d.numero("longe_ticks") - 1; i++) {
            c.respostaLonge(d, 30);
        }
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "a contagem não zerou com alguém perto");
        a.succeed();
    }

    /** Fase 7: a explosão do superaquecimento pega quem está na área, menos quem esquiva no tick. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void superaquecimentoPegaNaAreaEEsquivaEvita(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer parado = jogador(a, 2.5, 4.5), esquivando = jogador(a, 6.5, 4.5);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        a.runAfterDelay(70, () -> {
            Esquiva.tentar(esquivando, 0, 0);
            esquivando.moveTo(a.absoluteVec(new Vec3(6.5, 1, 4.5)));
            c.aplicarGolpe(c.ataqueEfetivo("superaquecimento"), d);
            a.assertTrue(parado.getHealth() < parado.getMaxHealth(), "quem estava na área não levou dano");
            DamageSource fonte = parado.getLastDamageSource();
            a.assertTrue(fonte != null && fonte.is(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR),
                    "o superaquecimento não foi dano de vapor: " + (fonte == null ? "nenhum" : fonte.typeHolder()));
            a.assertTrue(esquivando.getHealth() == esquivando.getMaxHealth(), "quem esquivou levou dano");
            a.succeed();
        });
    }

    /** Fase 7: superaquecimento que chega ao fim cai num tombo curto (com a IA ligada, que avança a máquina). */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void superaquecimentoSemInterrupcaoCaiEmTombo(GameTestHelper a) {
        Caldrax c = caldrax(a);
        c.setNoAi(false);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        RegistroAtaque s = d.ataques().get("superaquecimento");
        c.iniciar(s);
        a.runAfterDelay(s.aviso() + s.golpe() + 3, () -> {
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "estado " + c.maquina().estado() + ", esperado tombo");
            a.succeed();
        });
    }

    private static void ate(Caldrax c, String parte, DamageSource fonte, int golpes) {
        for (int i = 0; i < golpes && !c.quebrada(parte); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(parte), fonte, 100);
        }
    }

    /** Revisão rodada 1: espada corta a cauda; maça não. */
    @GameTest(template = "piso_9x9")
    public static void laminaCortaCaudaEMacaNao(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.MACE));
        ate(c, "cauda", deJogador(a, p), 20);
        a.assertFalse(c.quebrada("cauda"), "maça cortou a cauda");
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        ate(c, "cauda", deJogador(a, p), 20);
        a.assertTrue(c.quebrada("cauda"), "espada de ferro não cortou a cauda");
        a.succeed();
    }

    /** Revisão rodada 1: o teto vale no corpo, e /kill passa por cima dele. */
    @GameTest(template = "piso_9x9")
    public static void tetoNoCorpoEKillMata(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        float antes = c.getHealth();
        c.hurt(deJogador(a, p), 1000);
        a.assertTrue(antes - c.getHealth() <= c.getMaxHealth() * ConfigServidor.TETO_DANO_CHEFE.get() + 1e-3,
                "golpe de 1000 tirou " + (antes - c.getHealth()));
        c.kill();
        a.assertFalse(c.isAlive(), "/kill não matou o Caldrax");
        a.succeed();
    }

    /** Revisão rodada 1: cliques dentro da invulnerabilidade do corpo não contam para a parte. */
    @GameTest(template = "piso_9x9")
    public static void cliquesNaInvulnerabilidadeNaoContamNaParte(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        for (int i = 0; i < 50; i++) {
            c.hurtParte(c.parteEntidade("chifre"), deJogador(a, p), 100); // mesmo tick: só o primeiro conta
        }
        a.assertFalse(c.quebrada("chifre"), "50 cliques no mesmo tick quebraram o chifre");
        a.succeed();
    }

    /** Revisão rodada 1: golpe pesado desativa o escudo pelo tempo do JSON. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void golpePesadoDesativaEscudo(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 6.5);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        a.runAfterDelay(70, () -> {
            p.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) {
                p.doTick(); // o jogador simulado não é avançado pelo servidor; o escudo só bloqueia depois de 5 ticks
            }
            p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 6.5))); // o doTick aplica gravidade e o tira da linha
            a.assertTrue(p.isBlocking(), "o jogador simulado não está bloqueando: o teste não prova nada");
            c.aplicarGolpe(c.ataqueEfetivo("investida"), d);
            a.assertTrue(p.getCooldowns().isOnCooldown(net.minecraft.world.item.Items.SHIELD), "escudo não foi desativado");
            a.succeed();
        });
    }

    /** Relato do Dyego: cai de lado e não morre. Morto por jogador, toca a animação de morte (2 s) e some do mundo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void mortoPorJogadorSomeDoMundo(GameTestHelper a) {
        Caldrax c = caldrax(a);
        c.setNoAi(false);
        ServerPlayer p = jogador(a, 4.5, 8);
        c.setHealth(1);
        c.hurt(deJogador(a, p), 5);
        a.assertTrue(c.isDeadOrDying(), "o golpe final não matou");
        a.runAfterDelay(60, () -> {
            a.assertTrue(c.isRemoved(), "morto há 3 s e ainda no mundo; vida " + c.getHealth() + ", deathTime " + c.deathTime);
            a.succeed();
        });
    }

    /** Fôlego (pedido do Dyego): duas esquivas cabem, a terceira seguida não; depois de descansar, volta. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void folegoLimitaEsquivasSeguidas(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, 4.5);
        var n = Esquiva.numeros();
        int passo = n.recarga() + 1;
        a.assertTrue(n.folegoMax() >= 2 * n.custo() && n.folegoMax() < 3 * n.custo() && passo * 2 < n.esperaRegen() + passo,
                "os números do JSON mudaram: refazer as contas deste teste");
        a.runAfterDelay(10, () -> a.assertTrue(Esquiva.tentar(p, 0, 0), "primeira esquiva recusada"));
        a.runAfterDelay(10 + passo, () -> a.assertTrue(Esquiva.tentar(p, 0, 0), "segunda esquiva recusada"));
        a.runAfterDelay(10 + 2 * passo, () -> a.assertFalse(Esquiva.tentar(p, 0, 0), "terceira esquiva seguida passou sem fôlego"));
        a.runAfterDelay(10 + passo + n.esperaRegen() + (int) Math.ceil(n.custo() / n.regen()) + 2,
                () -> {
                    a.assertTrue(Esquiva.tentar(p, 0, 0), "o fôlego não voltou depois de descansar");
                    a.succeed();
                });
    }

    /**
     * Relato do Dyego: em jogo, chifre e cauda não quebravam. O golpe do jogador chega à parte pelo ID dela; sem
     * reserva, o ID era o da próxima entidade criada. Golpe de verdade (attack), com outra entidade nascendo depois.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void golpeDoJogadorChegaAoChifrePeloId(GameTestHelper a) {
        Caldrax c = caldrax(a);
        a.spawn(net.minecraft.world.entity.EntityType.PIG, new Vec3(1.5, 1, 1.5)); // pegaria o ID do chifre
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.IRON_SWORD));
        int id = c.parteEntidade("chifre").getId();
        a.assertTrue(a.getLevel().getEntityOrPart(id) == c.parteEntidade("chifre"), "o ID do chifre aponta para outra entidade");
        double antes = c.parte("chifre").vida();
        p.attack(a.getLevel().getEntityOrPart(id));
        a.assertTrue(c.parte("chifre").vida() < antes, "o golpe do jogador não chegou ao chifre");
        a.succeed();
    }

    /** Primeira caixa que um raio do olho até {@code alvo} atravessa, entre corpo, cabeça, chifre e cauda. */
    private static String primeiraAtingida(Caldrax c, Vec3 olho, Vec3 alvo) {
        String melhor = null;
        double menor = Double.MAX_VALUE;
        var caixas = new java.util.LinkedHashMap<String, net.minecraft.world.phys.AABB>();
        caixas.put("corpo", c.getBoundingBox());
        for (String n : List.of("cabeca", "chifre", "cauda")) {
            caixas.put(n, c.parteEntidade(n).getBoundingBox());
        }
        for (var e : caixas.entrySet()) {
            var hit = e.getValue().clip(olho, alvo);
            if (hit.isPresent() && hit.get().distanceToSqr(olho) < menor) {
                menor = hit.get().distanceToSqr(olho);
                melhor = e.getKey();
            }
        }
        return melhor;
    }

    /** Relato do Dyego: em jogo, chifre e cauda não quebravam. Do chão, mirando a parte, o raio chega nela primeiro. */
    @GameTest(template = "piso_9x9")
    public static void doChaoSeAlcancaChifreECauda(GameTestHelper a) {
        Caldrax c = caldrax(a); // olha para +Z
        c.aiStep(); // posiciona as caixas das partes
        Vec3 base = c.position();
        for (double dist : new double[] {3.5, 4.5}) {
            Vec3 frente = base.add(0, 1.62, dist), atras = base.add(0, 1.62, -dist);
            a.assertTrue("chifre".equals(primeiraAtingida(c, frente, c.parteEntidade("chifre").getBoundingBox().getCenter())),
                    "de frente a " + dist + ", o raio até o chifre acerta " + primeiraAtingida(c, frente, c.parteEntidade("chifre").getBoundingBox().getCenter()));
            a.assertTrue("cauda".equals(primeiraAtingida(c, atras, c.parteEntidade("cauda").getBoundingBox().getCenter())),
                    "por trás a " + dist + ", o raio até a cauda acerta " + primeiraAtingida(c, atras, c.parteEntidade("cauda").getBoundingBox().getCenter()));
        }
        a.succeed();
    }

    // ------------------------------------------------------------ PLAN-0009, Fase 3: ponta da cauda e martelo

    private static boolean caiuOuPegou(GameTestHelper a, Caldrax c, ServerPlayer p, net.minecraft.world.item.Item item, int qtd) {
        int noChao = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, c.getBoundingBox().inflate(8),
                e -> e.getItem().is(item)).stream().mapToInt(e -> e.getItem().getCount()).sum();
        return noChao + p.getInventory().countItem(item) >= qtd;
    }

    /** Quebrar a cauda solta a ponta (pontas_quebra_cauda) além das escamas. */
    @GameTest(template = "piso_9x9")
    public static void quebrarACaudaSoltaPontaEEscamas(GameTestHelper a) {
        Caldrax c = caldrax(a);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        int pontas = (int) d.numero("pontas_quebra_cauda"), escamas = (int) d.numero("escamas_quebra_cauda");
        a.assertTrue(pontas > 0, "pontas_quebra_cauda 0 no JSON: o teste não prova nada");
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        ate(c, "cauda", deJogador(a, p), 20);
        a.assertTrue(c.quebrada("cauda"), "a cauda não quebrou");
        a.succeedWhen(() -> {
            a.assertTrue(caiuOuPegou(a, c, p, VaporEscama.PONTA_DE_CAUDA.get(), pontas), "a ponta da cauda não caiu");
            a.assertTrue(caiuOuPegou(a, c, p, VaporEscama.ESCAMA_TERMICA.get(), escamas), "as escamas não caíram");
        });
    }

    /** O martelo montado (ponta da cauda) derruba pela cabeça e não corta a cauda, que exige lâmina. */
    @GameTest(template = "piso_9x9")
    public static void marteloMontadoAcumulaTomboENaoCortaACauda(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        ate(c, "cauda", deJogador(a, p), 20);
        a.assertFalse(c.quebrada("cauda"), "o martelo cortou a cauda");
        a.assertTrue(golpesAteTombo(a, p) < 99, "o martelo não derrubou pela cabeça");
        a.succeed();
    }

    /** Golpes de 10 na cabeça de um Caldrax novo até o tombo. */
    private static int golpesAteTombo(GameTestHelper a, ServerPlayer p) {
        return golpesAteTombo(a, deJogador(a, p));
    }

    private static int golpesAteTombo(GameTestHelper a, DamageSource fonte) {
        Caldrax c = caldrax(a);
        int n = golpesNaCabeca(c, fonte, 99);
        c.discard();
        return n;
    }

    /** Golpes de 10 na cabeça até o tombo, no máximo {@code max}; devolve quantos deu. */
    private static int golpesNaCabeca(Caldrax c, DamageSource fonte, int max) {
        int n = 0;
        while (c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO && n < max) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cabeca"), fonte, 10);
            n++;
        }
        return n;
    }

    /**
     * Revisão rodada 1: depois de um tombo, a cabeça não acumula outro antes de {@code tombo_imunidade} ticks do fim
     * (o martelo engraxado derrubava de novo antes do próximo ataque). Passada a imunidade, derruba de novo.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 400)
    public static void marteloNaoEncadeiaTombos(GameTestHelper a) {
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        a.assertTrue(golpesNaCabeca(c, deJogador(a, p), 99) < 99, "o martelo não derrubou");
        for (int i = 0; i < d.numero("tombo_duracao"); i++) {
            c.maquina().tick(); // a IA está desligada: o teste acaba o tombo
        }
        a.assertTrue(c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO, "o tombo não acabou");
        a.assertValueEqual(golpesNaCabeca(c, deJogador(a, p), 10), 10, "golpes sem tombar logo depois do tombo (10 = não tombou)");
        a.runAfterDelay((long) (d.numero("tombo_duracao") + d.numero("tombo_imunidade")) + 1, () -> {
            a.assertTrue(golpesNaCabeca(c, deJogador(a, p), 99) < 99, "passada a imunidade, o martelo não derrubou de novo");
            a.succeed();
        });
    }

    /**
     * Revisão rodada 1: {@code atordoar} só vale no golpe direto; flecha de quem segura o martelo acumula como sem ele.
     * PLAN-0032: a flecha (bala) não derruba mais; a prova passou de "flechas até o tombo" para o acúmulo de três flechas.
     */
    @GameTest(template = "piso_9x9")
    public static void atordoarNaoValeComFlecha(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, 8);
        var flecha = new net.minecraft.world.entity.projectile.Arrow(a.getLevel(), p, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
        DamageSource fonte = a.getLevel().damageSources().arrow(flecha, p);
        double semMartelo = acumuloNaCabeca(a, fonte, 3);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        double comMartelo = acumuloNaCabeca(a, fonte, 3);
        a.assertValueEqual(comMartelo, semMartelo, "acúmulo de três flechas segurando o martelo (sem ele: " + semMartelo + ")");
        a.assertTrue(acumuloNaCabeca(a, deJogador(a, p), 1) > semMartelo / 3, "o golpe direto do martelo não atordoa mais que a flecha: o teste não prova nada");
        a.succeed();
    }

    /** Acúmulo de tombo na cabeça de um Caldrax novo depois de {@code golpes} golpes de 10. */
    private static double acumuloNaCabeca(GameTestHelper a, DamageSource fonte, int golpes) {
        Caldrax c = caldrax(a);
        for (int i = 0; i < golpes; i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cabeca"), fonte, 10);
        }
        double acumulo = c.acumuloCabeca();
        c.discard();
        return acumulo;
    }

    /** {@code atordoar}: com o mesmo dano, o martelo de cauda derruba em menos golpes que a maça (na tag martelos, sem a habilidade). */
    @GameTest(template = "piso_9x9")
    public static void atordoarDerrubaEmMenosGolpes(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, 8);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(net.minecraft.world.item.Items.MACE));
        int maca = golpesAteTombo(a, p);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        int martelo = golpesAteTombo(a, p);
        a.assertTrue(martelo < maca, "martelo de cauda " + martelo + " golpes, maça " + maca);
        a.succeed();
    }

    /** A barra do Caldrax pede música ao cliente desde que ele nasce (PLAN-0019): é o gatilho da {@code MusicaLuta}. */
    @GameTest(template = "piso_9x9")
    public static void barraPedeMusica(GameTestHelper a) {
        a.assertTrue(caldrax(a).barraTocaMusica(), "a barra do Caldrax recém-criado não pede música");
        a.succeed();
    }

    /** Na morte a música sai, ainda com a barra na animação de morte (o golpe letal passaria pelo teto: {@code die}, como no drop). */
    @GameTest(template = "piso_9x9")
    public static void musicaSaiNaMorte(GameTestHelper a) {
        Caldrax c = caldrax(a);
        c.die(a.getLevel().damageSources().generic());
        a.assertFalse(c.isRemoved(), "removido na hora: o teste não prova a animação de morte");
        a.assertFalse(c.barraTocaMusica(), "a barra ainda pede música com o Caldrax morto");
        a.succeed();
    }
}
