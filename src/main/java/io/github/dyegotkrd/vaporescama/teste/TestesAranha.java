package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira;
import io.github.dyegotkrd.vaporescama.jogador.Efeitos;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.LinkedHashMap;
import java.util.List;

/**
 * Luta da Aranha-caldeira (PLAN-0024). Arena 9×9; a aranha no centro olha para +Z (sul): a esquerda dela (perna_de,
 * perna_te) fica em +X. Os seis testes de base de chefão (alvo no alto, entocado, longe, vida por jogador, teto, drop por
 * jogador) estão aqui, como no Caldrax.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesAranha {
    private TestesAranha() {}

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(AranhaCaldeira.ID).orElseThrow();
    }

    /** Aranha sem IA, com a vida base do JSON (os jogadores simulados de outros testes inflariam a vida em grupo). */
    private static AranhaCaldeira aranha(GameTestHelper a) {
        AranhaCaldeira c = aranhaSemAjuste(a);
        var d = dados();
        c.ataqueEfetivo("estocada"); // aplica os dados, como o primeiro tick
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(d.vida());
        c.setHealth((float) d.vida());
        return c;
    }

    /**
     * O que outros testes deixaram acima do piso fica no lugar (armadilha do repositório): a aranha de 3,75 tropeçava na
     * obsidiana e na torre de testes do Caldrax. Limpa o 9×9 até 7 de altura antes de criar.
     */
    private static AranhaCaldeira aranhaSemAjuste(GameTestHelper a) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 7, 8))) {
            a.setBlock(pos, Blocks.AIR);
        }
        AranhaCaldeira c = a.spawn(VaporEscama.ARANHA_CALDEIRA.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true); // o teste conduz a luta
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

    private static ServerPlayer comArma(GameTestHelper a, ItemStack arma) {
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    /** Golpes de {@code dano} na parte, em ticks diferentes, até quebrar ou {@code max}; devolve quantos deu. */
    private static int golpes(AranhaCaldeira c, String parte, DamageSource fonte, float dano, int max) {
        int n = 0;
        while (!c.quebrada(parte) && n < max) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(parte), fonte, dano);
            n++;
        }
        return n;
    }

    private static boolean caida(AranhaCaldeira c) {
        return c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO;
    }

    // ---------------------------------------------------------------- partes (Fase 3)

    /** Perna exige lâmina: a lâmina montada (corte 2) quebra; o martelo montado (corte 2) não, por mais que bata. */
    @GameTest(template = "piso_9x9")
    public static void pernaSoQuebraComLamina(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = comArma(a, TestesMontagem.marteloMontado());
        golpes(c, "perna_de", deJogador(a, p), 100, 40);
        a.assertFalse(c.quebrada("perna_de"), "o martelo cortou a perna");
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        golpes(c, "perna_de", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("perna_de"), "a lâmina montada não cortou a perna");
        a.succeed();
    }

    /** Espada de ferro (corte 1) contra perna de dureza 2: ricocheteia, a perna não perde vida e o corpo leva a fração. */
    @GameTest(template = "piso_9x9")
    public static void espadaDeFerroRicocheteiaNaPerna(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = comArma(a, new ItemStack(Items.IRON_SWORD));
        double perna = c.parte("perna_dd").vida();
        float corpo = c.getHealth();
        c.hurtParte(c.parteEntidade("perna_dd"), deJogador(a, p), 10);
        a.assertValueEqual(c.parte("perna_dd").vida(), perna, "vida da perna depois do ricochete");
        float esperado = corpo - (float) Regras.ricochete(10, dados().numero("fracao_ricochete"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "corpo " + c.getHealth() + ", esperado " + esperado);
        a.succeed();
    }

    /** Só golpe de jogador quebra parte (invariante 5). */
    @GameTest(template = "piso_9x9")
    public static void golpeDeMobNaoQuebraPerna(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        golpes(c, "perna_te", a.getLevel().damageSources().generic(), 100, 10);
        a.assertFalse(c.quebrada("perna_te"), "a perna quebrou sem golpe de jogador");
        a.succeed();
    }

    /** Primeira caixa que um raio do olho até {@code alvo} atravessa, entre o corpo e as partes, e a que distância. */
    private static String primeiraAtingida(AranhaCaldeira c, Vec3 olho, Vec3 alvo, double[] distancia) {
        var caixas = new LinkedHashMap<String, AABB>();
        caixas.put("corpo", c.getBoundingBox());
        AranhaCaldeira.PARTES.forEach(n -> caixas.put(n, c.parteEntidade(n).getBoundingBox()));
        String melhor = null;
        double menor = Double.MAX_VALUE;
        for (var e : caixas.entrySet()) {
            // como o jogo (ProjectileUtil.getEntityHitResult): caixa que contém o olho é atingida a distância 0
            double dist = e.getValue().contains(olho) ? 0 : e.getValue().clip(olho, alvo).map(h -> h.distanceTo(olho)).orElse(Double.MAX_VALUE);
            if (dist < menor) {
                menor = dist;
                melhor = e.getKey();
            }
        }
        distancia[0] = menor;
        return melhor;
    }

    /** O jogador alcança a válvula do chão ({@code entity_interaction_range} 3 do jogo), de algum lado, a {@code dists} do centro? */
    private static boolean valvulaAlcancavel(AranhaCaldeira c, double... dists) {
        return deOndeAlcanca(c, dists) != null;
    }

    /** De onde (graus e distância) o jogador no chão alcança a válvula; nulo se de nenhum lugar. */
    private static String deOndeAlcanca(AranhaCaldeira c, double... dists) {
        Vec3 v = c.parteEntidade("valvula").getBoundingBox().getCenter();
        double[] dist = new double[1];
        for (double r : dists) {
            for (int graus = 0; graus < 360; graus += 30) {
                double ang = Math.toRadians(graus);
                Vec3 olho = c.position().add(Math.sin(ang) * r, 1.62, Math.cos(ang) * r);
                if ("valvula".equals(primeiraAtingida(c, olho, v, dist)) && dist[0] <= 3.0) {
                    return graus + "° a " + r + " (válvula em " + c.parteEntidade("valvula").getBoundingBox() + ", corpo " + c.getBoundingBox() + ")";
                }
            }
        }
        return null;
    }

    /** De pé, a válvula no alto do abdômen não se alcança do chão (o corpo fica na frente); no tombo, por trás, sim. */
    @GameTest(template = "piso_9x9")
    public static void valvulaForaDeAlcanceDePe(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        c.aiStep(); // posiciona as caixas
        String onde = deOndeAlcanca(c, 2.0, 2.5, 3.0, 3.5);
        a.assertTrue(onde == null, "a válvula se alcança do chão com a aranha de pé: " + onde);
        c.maquina().tombar(60);
        c.aiStep();
        a.assertTrue(valvulaAlcancavel(c, 3.0, 3.5), "no tombo a válvula não se alcança por trás");
        a.succeed();
    }

    /** Golpe nas pernas acumula tombo (tombo_dano_pernas), mesmo no ricochete da espada de ferro. */
    @GameTest(template = "piso_9x9")
    public static void danoNasPernasDerruba(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = comArma(a, new ItemStack(Items.IRON_SWORD));
        int max = (int) Math.ceil(dados().numero("tombo_dano_pernas") / 10) + 1;
        for (int i = 0; i < max && !caida(c); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("perna_td"), deJogador(a, p), 10);
        }
        a.assertTrue(caida(c), "dano acumulado nas pernas não derrubou");
        a.assertFalse(c.quebrada("perna_td"), "a espada de ferro quebrou a perna: o teste não prova o acúmulo");
        a.succeed();
    }

    /** Quebrar uma perna derruba na hora, mesmo na imunidade de tombo que vem logo depois de outro tombo. */
    @GameTest(template = "piso_9x9")
    public static void quebrarPernaDerrubaMesmoImune(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        var d = dados();
        ServerPlayer p = comArma(a, new ItemStack(Items.IRON_SWORD));
        for (int i = 0; i < 10 && !caida(c); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("perna_de"), deJogador(a, p), 10);
        }
        a.assertTrue(caida(c), "o primeiro tombo não veio");
        for (int i = 0; i < d.numero("tombo_duracao"); i++) {
            c.maquina().tick(); // a IA está desligada: o teste acaba o tombo
        }
        a.assertFalse(caida(c), "o tombo não acabou");
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        golpes(c, "perna_dd", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("perna_dd"), "a perna não quebrou");
        a.assertTrue(caida(c), "quebrar a perna na imunidade não derrubou");
        a.succeed();
    }

    /** Uma dianteira a menos: a estocada perde alcance (estocada_sem_perna); e ela anda mais devagar (perna_lentidao). */
    @GameTest(template = "piso_9x9")
    public static void pernaDianteiraEncurtaEstocada(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        var d = dados();
        double antes = ((Forma.Cone) c.ataqueEfetivo("estocada").forma()).alcance();
        double velAntes = c.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        golpes(c, "perna_de", deJogador(a, comArma(a, TestesMontagem.laminaMontada())), 100, 40);
        a.assertTrue(c.quebrada("perna_de"), "a perna não quebrou");
        double depois = ((Forma.Cone) c.ataqueEfetivo("estocada").forma()).alcance();
        a.assertTrue(depois < antes, "a estocada sem dianteira não encurtou: " + antes + " → " + depois);
        double esperado = antes * d.numero("estocada_sem_perna");
        a.assertTrue(Math.abs(depois - esperado) < 1e-9, "estocada sem dianteira: " + antes + " → " + depois + ", esperado " + esperado);
        double velDepois = c.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        a.assertTrue(Math.abs(velDepois - velAntes * (1 - d.numero("perna_lentidao"))) < 1e-9, "velocidade " + velAntes + " → " + velDepois);
        a.succeed();
    }

    /** Uma traseira a menos: o bote alcança menos (bote_sem_perna) e a recuperação cresce bote_recuperacao_sem_perna. */
    @GameTest(template = "piso_9x9")
    public static void pernaTraseiraEncurtaBote(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        var d = dados();
        double antes = c.alcanceBote(d);
        int recAntes = c.ataqueEfetivo("bote").recuperacao();
        golpes(c, "perna_te", deJogador(a, comArma(a, TestesMontagem.laminaMontada())), 100, 40);
        a.assertTrue(c.quebrada("perna_te"), "a perna não quebrou");
        a.assertTrue(c.alcanceBote(d) < antes, "o bote sem traseira não encurtou: " + antes + " → " + c.alcanceBote(d));
        double esperado = antes * d.numero("bote_sem_perna");
        a.assertTrue(Math.abs(c.alcanceBote(d) - esperado) < 1e-9, "bote " + antes + " → " + c.alcanceBote(d) + ", esperado " + esperado);
        a.assertValueEqual(c.ataqueEfetivo("bote").recuperacao(), recAntes + (int) d.numero("bote_recuperacao_sem_perna"), "recuperação do bote");
        a.assertTrue(c.ataqueEfetivo("bote").recuperacao() > recAntes, "bote_recuperacao_sem_perna 0: o teste não prova nada");
        a.succeed();
    }

    /** Salvar e carregar com duas pernas quebradas: as partes, a contribuição e o covil voltam. */
    @GameTest(template = "piso_9x9")
    public static void pernasQuebradasSobrevivemAoSalvar(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        golpes(c, "perna_de", deJogador(a, p), 100, 40);
        golpes(c, "perna_td", deJogador(a, p), 100, 40);
        BlockPos covil = a.absolutePos(new BlockPos(4, 1, 4));
        c.definirCovil(covil);
        CompoundTag tag = new CompoundTag();
        c.saveWithoutId(tag);
        AranhaCaldeira lida = a.spawn(VaporEscama.ARANHA_CALDEIRA.get(), new Vec3(1.5, 1, 1.5));
        lida.setNoAi(true);
        lida.load(tag);
        lida.ataqueEfetivo("estocada"); // aplica os dados com as partes salvas
        a.assertTrue(lida.quebrada("perna_de") && lida.quebrada("perna_td"), "as pernas quebradas voltaram inteiras");
        a.assertFalse(lida.quebrada("perna_dd") || lida.quebrada("valvula"), "parte inteira voltou quebrada");
        a.assertValueEqual(lida.estagio("perna_de"), AranhaCaldeira.QUEBRADA, "estágio sincronizado da perna");
        a.assertTrue(lida.danoTotal(p.getUUID()) == c.danoTotal(p.getUUID()), "a contribuição não voltou");
        a.assertTrue(covil.equals(lida.covil()), "o covil não voltou");
        c.discard();
        lida.discard();
        a.succeed();
    }

    // ---------------------------------------------------------------- ataques (Fase 4)

    /** Estocada: cone curto para a frente; quem está ao lado não leva. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void estocadaAcertaNaFrenteENaoAoLado(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer frente = jogador(a, 4.5, 8.5), lado = jogador(a, 8.5, 4.5);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("estocada"), dados());
            a.assertTrue(frente.getHealth() < frente.getMaxHealth(), "quem estava na frente não levou a estocada");
            a.assertTrue(lado.getHealth() == lado.getMaxHealth(), "quem estava ao lado levou a estocada");
            a.succeed();
        });
    }

    /**
     * Imune a fogo, porque é uma caldeira (Dyego, 2026-11-20): a lâmina de chifre ({@code incendiar}) não a acende, fogo
     * aplicado não tira vida nem desenha chama, e o golpe dela não acende quem leva.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void imuneAFogoENaoAcendeQuemLeva(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        p.attack(c);
        a.assertTrue(c.getHealth() < c.getMaxHealth(), "a lâmina não acertou a aranha");
        a.assertFalse(c.isOnFire(), "a lâmina de chifre acendeu a aranha");
        c.igniteForSeconds(8);
        float vida = c.getHealth();
        a.runAfterDelay(60, () -> {
            a.assertFalse(c.isOnFire(), "a aranha ficou em chamas");
            a.assertFalse(c.displayFireAnimation(), "a aranha desenha chama");
            a.assertTrue(c.getHealth() == vida, "o fogo tirou vida: " + vida + " -> " + c.getHealth());
            c.igniteForSeconds(8); // mesmo com fogo recém-aplicado, o golpe não acende o jogador
            c.aplicarGolpe(c.ataqueEfetivo("estocada"), dados());
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a estocada não acertou o jogador");
            // o jogador nasce com -20 (o colchão de imunidade do jogo); chama só existe acima de zero
            a.assertTrue(p.getRemainingFireTicks() <= 0, "fogo no jogador depois do golpe da aranha: " + p.getRemainingFireTicks());
            a.assertFalse(p.isOnFire(), "o golpe da aranha acendeu o jogador");
            a.succeed();
        });
    }

    /** Varrida em volta, com a fresta atrás (no abdômen): frente e lado levam, quem está atrás não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void varridaPoupaQuemEstaAtras(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer frente = jogador(a, 4.5, 8.5), lado = jogador(a, 8.5, 4.5), atras = jogador(a, 4.5, 0.5);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("varrida"), dados());
            a.assertTrue(frente.getHealth() < frente.getMaxHealth(), "quem estava na frente não levou a varrida");
            a.assertTrue(lado.getHealth() < lado.getMaxHealth(), "quem estava ao lado não levou a varrida");
            a.assertTrue(atras.getHealth() == atras.getMaxHealth(), "quem estava atrás levou a varrida");
            a.succeed();
        });
    }

    /** Nos últimos varrida_travar_aviso ticks a mira congela: quem vai para trás dela depois da trava escapa. */
    @GameTest(template = "piso_9x9", timeoutTicks = 160)
    public static void varridaTravadaDeixaEscapar(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        var d = dados();
        RegistroAtaque varrida = d.ataques().get("varrida");
        int trava = (int) d.numero("varrida_travar_aviso");
        a.assertTrue(trava > 0 && trava < varrida.aviso(), "varrida_travar_aviso fora do aviso: o teste não prova nada");
        a.runAfterDelay(70, () -> {
            c.hurt(deJogador(a, p), 1); // o maior dano recente: é o alvo
            c.invulnerableTime = 0;
            c.setNoAi(false);
            c.iniciar(varrida);
        });
        a.runAfterDelay(70 + varrida.aviso() - trava + 1, () -> {
            float r = c.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD; // para onde ela olha, já travada
            p.moveTo(c.getX() + net.minecraft.util.Mth.sin(r) * 4, p.getY(), c.getZ() - net.minecraft.util.Mth.cos(r) * 4);
        });
        a.runAfterDelay(70 + varrida.aviso() + varrida.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "quem foi para trás dela depois da trava levou a varrida");
            a.succeed();
        });
    }

    /** A teia pega quem está na linha (dano e preso por teia_preso ticks, sem andar); quem está fora não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void teiaPrendeQuemEstaNaLinha(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer linha = jogador(a, 4.5, 8.5), fora = jogador(a, 8.5, 7.5);
        var d = dados();
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("teia"), d);
            var preso = linha.getEffect(Efeitos.PRESO);
            a.assertTrue(preso != null && preso.getDuration() > 0 && preso.getDuration() == (int) d.numero("teia_preso"),
                    "quem estava na linha não ficou preso por teia_preso: " + preso);
            a.assertTrue(linha.getHealth() < linha.getMaxHealth(), "quem estava na linha não levou dano");
            a.assertValueEqual(linha.getAttributeValue(Attributes.MOVEMENT_SPEED), 0.0, "velocidade de quem está preso");
            a.assertValueEqual(linha.getAttributeValue(Attributes.JUMP_STRENGTH), 0.0, "pulo de quem está preso");
            a.assertFalse(fora.hasEffect(Efeitos.PRESO), "quem estava fora da linha ficou preso");
            a.succeed();
        });
    }

    /** Preso, a esquiva solta (e ainda impulsiona). */
    @GameTest(template = "piso_9x9")
    public static void esquivaSoltaDaTeia(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, 4.5);
        p.addEffect(new net.minecraft.world.effect.MobEffectInstance(Efeitos.PRESO, 40));
        a.assertTrue(Esquiva.tentar(p, 0, 0), "esquiva recusada");
        a.assertFalse(p.hasEffect(Efeitos.PRESO), "a esquiva não soltou da teia");
        a.succeed();
    }

    /** O preso acaba sozinho em teia_preso ticks e devolve a velocidade. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void presoAcabaSozinho(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        var d = dados();
        double velocidade = p.getAttributeValue(Attributes.MOVEMENT_SPEED);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("teia"), d);
            a.assertTrue(p.hasEffect(Efeitos.PRESO), "a teia não prendeu");
            for (int i = 0; i <= d.numero("teia_preso"); i++) {
                p.doTick(); // o servidor não avança o jogador simulado
            }
            a.assertFalse(p.hasEffect(Efeitos.PRESO), "o preso não acabou em teia_preso ticks");
            a.assertValueEqual(p.getAttributeValue(Attributes.MOVEMENT_SPEED), velocidade, "velocidade depois de soltar");
            a.succeed();
        });
    }

    /**
     * O bote cai onde o alvo estava quando a mira travou (bote_travar_aviso antes do fim do aviso), não onde ele foi
     * depois: quem sai do ponto marcado escapa. Com a IA, que salta pela física do jogo ({@code Salto}).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void boteCaiOndeOAlvoEstavaNaTrava(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 7.5); // 3 blocos à frente: o salto fica no piso do teste
        var d = dados();
        RegistroAtaque bote = d.ataques().get("bote");
        int trava = (int) d.numero("bote_travar_aviso");
        a.assertTrue(trava > 0 && trava < bote.aviso(), "bote_travar_aviso fora do aviso: o teste não prova nada");
        Vec3[] travado = new Vec3[1];
        a.runAfterDelay(70, () -> {
            c.hurt(deJogador(a, p), 1);
            c.invulnerableTime = 0;
            c.setNoAi(false);
            c.iniciar(bote);
        });
        a.runAfterDelay(70 + bote.aviso() - trava + 1, () -> {
            travado[0] = p.position();
            p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 0.5))); // foge para trás dela
        });
        a.runAfterDelay(70 + bote.aviso() + bote.golpe() + 1, () -> {
            a.assertTrue(c.alvoBote() != null && c.alvoBote().distanceTo(travado[0]) < 0.01, "a mira não travou: " + c.alvoBote());
            double erro = Math.hypot(c.getX() - travado[0].x, c.getZ() - travado[0].z);
            a.assertTrue(erro < 1.0, "caiu a " + erro + " blocos do ponto travado");
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "quem saiu do ponto levou o bote");
            a.succeed();
        });
    }

    /** O bote é pesado: desativa o escudo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void boteDesativaEscudo(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 6.5);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        a.runAfterDelay(70, () -> {
            p.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) {
                p.doTick(); // o escudo só bloqueia depois de 5 ticks
            }
            p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 6.5)));
            a.assertTrue(p.isBlocking(), "o jogador simulado não está bloqueando: o teste não prova nada");
            c.aplicarGolpe(c.ataqueEfetivo("bote"), dados());
            a.assertTrue(p.getCooldowns().isOnCooldown(Items.SHIELD), "o bote não desativou o escudo");
            a.succeed();
        });
    }

    /** Golpe na válvula no aviso da sobrepressão interrompe e derruba. */
    @GameTest(template = "piso_9x9")
    public static void golpeNaValvulaInterrompeSobrepressao(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 0.5);
        c.iniciar(dados().ataques().get("sobrepressao"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "a sobrepressão não começou");
        a.assertTrue(c.valvulaBaixa(), "no aviso da sobrepressão a válvula devia baixar");
        c.hurtParte(c.parteEntidade("valvula"), deJogador(a, p), 1);
        a.assertTrue(caida(c), "o golpe na válvula não interrompeu");
        a.succeed();
    }

    /** Sobrepressão que chega ao fim: tombo curto (com a IA, que avança a máquina). */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void sobrepressaoSemInterrupcaoCaiEmTombo(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        c.setNoAi(false);
        RegistroAtaque s = dados().ataques().get("sobrepressao");
        c.iniciar(s);
        a.runAfterDelay(s.aviso() + s.golpe() + 3, () -> {
            a.assertTrue(caida(c), "estado " + c.maquina().estado() + ", esperado tombo");
            a.succeed();
        });
    }

    /** Com pouca vida (abaixo de sobrepressao_vida) e a válvula inteira, ela entra na sobrepressão sozinha. */
    @GameTest(template = "piso_9x9", timeoutTicks = 160)
    public static void sobrepressaoComPoucaVida(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        boolean[] entrou = {false};
        a.runAfterDelay(70, () -> {
            c.setHealth((float) (c.getMaxHealth() * dados().numero("sobrepressao_vida") * 0.5));
            c.hurt(deJogador(a, p), 1);
            c.setNoAi(false);
        });
        for (int t = 71; t < 120; t++) {
            a.runAfterDelay(t, () -> entrou[0] |= c.maquina().ataque() != null && c.maquina().ataque().nome().equals("sobrepressao"));
        }
        a.runAfterDelay(121, () -> {
            a.assertTrue(entrou[0], "com pouca vida e a válvula inteira, a sobrepressão não veio");
            a.succeed();
        });
    }

    /** Válvula quebrada: a caldeira não segura pressão, e a sobrepressão não vem mais, nem com pouca vida. */
    @GameTest(template = "piso_9x9", timeoutTicks = 160)
    public static void valvulaQuebradaNaoTemSobrepressao(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        golpes(c, "valvula", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("valvula"), "a válvula não quebrou");
        boolean[] entrou = {false};
        a.runAfterDelay(70, () -> {
            c.setHealth((float) (c.getMaxHealth() * dados().numero("sobrepressao_vida") * 0.5));
            c.hurt(deJogador(a, p), 1);
            c.setNoAi(false);
        });
        for (int t = 71; t < 120; t++) {
            a.runAfterDelay(t, () -> entrou[0] |= c.maquina().ataque() != null && c.maquina().ataque().nome().equals("sobrepressao"));
        }
        a.runAfterDelay(121, () -> {
            a.assertFalse(entrou[0], "com a válvula quebrada, a sobrepressão veio");
            a.succeed();
        });
    }

    /** A descarga pega quem está na área e é dano de vapor (a proteção térmica reduz). */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void descargaEDanoDeVapor(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 1.5, 7.5);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("sobrepressao"), dados());
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "quem estava na área não levou a descarga");
            DamageSource fonte = p.getLastDamageSource();
            a.assertTrue(fonte != null && fonte.is(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR),
                    "a descarga não foi dano de vapor: " + (fonte == null ? "nenhum" : fonte.typeHolder()));
            a.succeed();
        });
    }

    // ---------------------------------------------------------------- respostas e base de chefão (Fase 4, passo 5)

    /**
     * Jogador numa torre de 6 blocos: a resposta "no alto" é a teia erguida, que prende e puxa para o chão (com a IA;
     * o jogador simulado só cai quando o teste o avança).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void alvoNoAltoEPuxadoPelaTeia(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        for (int y = 1; y <= 6; y++) {
            a.setBlock(new BlockPos(4, y, 8), Blocks.STONE);
        }
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.moveTo(a.absoluteVec(new Vec3(4.5, 7, 8.5)));
        var d = dados();
        RegistroAtaque teia = d.ataques().get("teia");
        a.runAfterDelay(70, () -> {
            RegistroAtaque resposta = c.respostaPara(p, d);
            a.assertTrue(resposta != null && resposta.nome().equals("teia"), "no alto devia vir a teia: " + resposta);
            c.hurt(deJogador(a, p), 1); // o alvo
            c.invulnerableTime = 0;
            c.setNoAi(false); // o ocioso escolhe a resposta
        });
        a.runAfterDelay(70 + teia.aviso() + teia.golpe() + 3, () -> {
            a.assertTrue(p.hasEffect(Efeitos.PRESO), "a teia erguida não prendeu quem está no alto");
            double topo = p.getY();
            for (int i = 0; i < 40; i++) {
                p.doTick();
            }
            double chao = a.absoluteVec(new Vec3(0, 1, 0)).y;
            a.assertTrue(p.getY() < chao + 0.5, "não desceu da torre: y " + p.getY() + " (topo " + topo + ", chão " + chao + ")");
            for (int y = 1; y <= 6; y++) {
                a.setBlock(new BlockPos(4, y, 8), Blocks.AIR); // o próximo teste no lugar não herda a torre
            }
            a.succeed();
        });
    }

    /** A estocada contra alvo entocado abre pedra (até entocado_dureza_max) e obsidiana segura. */
    @GameTest(template = "piso_9x9")
    public static void estocadaQuebraPedraENaoObsidiana(GameTestHelper a) {
        AranhaCaldeira c = aranha(a); // olha para +Z; a caixa vai de z 2,6 a 6,4, a frente até 7,4
        BlockPos pedra = new BlockPos(4, 1, 7), obsidiana = new BlockPos(4, 2, 7);
        a.setBlock(pedra, Blocks.STONE);
        a.setBlock(obsidiana, Blocks.OBSIDIAN);
        c.quebrarAFrente(dados());
        a.assertBlockPresent(Blocks.AIR, pedra);
        a.assertBlockPresent(Blocks.OBSIDIAN, obsidiana);
        a.setBlock(obsidiana, Blocks.AIR);
        a.succeed();
    }

    /** Ninguém perto por longe_ticks: cura longe_cura da vida e volta ao centro. */
    @GameTest(template = "piso_9x9")
    public static void alvoLongeCuraEVoltaAoCentro(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        var d = dados();
        BlockPos centro = c.centro();
        c.setHealth(c.getMaxHealth() / 2);
        c.teleportTo(c.getX() + 2, c.getY(), c.getZ() + 2);
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("longe_ticks") - 1; i++) {
            c.respostaLonge(d, 30);
        }
        a.assertTrue(c.getHealth() == antes, "curou antes da hora");
        c.respostaLonge(d, 30);
        a.assertTrue(c.getHealth() > antes, "longe por longe_ticks e não curou");
        float esperado = antes + (float) (c.getMaxHealth() * d.numero("longe_cura"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "vida " + c.getHealth() + ", esperada " + esperado);
        a.assertTrue(c.blockPosition().equals(centro), "não voltou ao centro: " + c.blockPosition() + " ≠ " + centro);
        a.succeed();
    }

    private static final String LOTE_ESCALA = "vaporescama_aranha_escala";

    @net.minecraft.gametest.framework.BeforeBatch(batch = LOTE_ESCALA)
    public static void antesEscala(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }
    @net.minecraft.gametest.framework.AfterBatch(batch = LOTE_ESCALA)
    public static void depoisEscala(net.minecraft.server.level.ServerLevel n) { Jogadores.nenhum(n); }

    /**
     * Seis jogadores: a vida escala pelo grupo e passa de 1024, o teto do jogo (resposta do Dyego, 2026-11-19); as partes
     * escalam pelo mesmo fator.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_ESCALA)
    public static void vidaEscalaComJogadores(GameTestHelper a) {
        for (int i = 0; i < 6; i++) {
            Jogadores.sobrevivencia(a, 0.5 + i * 1.5, 0.5);
        }
        AranhaCaldeira c = aranhaSemAjuste(a);
        var d = dados();
        c.ataqueEfetivo("estocada"); // aplica os dados, como o primeiro tick
        double esperada = Regras.vidaParaJogadores(d.vida(), 6, d.numero("fator_por_jogador"));
        a.assertTrue(esperada > 1024, "a vida de 6 jogadores não passa de 1024: o teste não prova o teto");
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        double fator = c.getMaxHealth() / d.vida();
        a.assertTrue(Math.abs(c.parte("valvula").vidaMaxima() - d.partes().get("valvula").vida() * fator) < 1e-3,
                "a válvula não escalou pelo fator " + fator + ": " + c.parte("valvula").vidaMaxima());
        a.succeed();
    }

    /** O teto de vida sobe até VIDA_MAXIMA e não baixa o de outro mod que já o subiu mais (revisão do PLAN-0024). */
    @GameTest(template = "piso_9x9")
    public static void tetoDeVidaNaoBaixaODeOutroMod(GameTestHelper a) {
        var doJogo = new net.minecraft.world.entity.ai.attributes.RangedAttribute("teste.vida", 20, 1, 1024);
        var deOutroMod = new net.minecraft.world.entity.ai.attributes.RangedAttribute("teste.vida", 20, 1, 1e9);
        io.github.dyegotkrd.vaporescama.entidade.Chefe.subirTetoDeVida(doJogo);
        io.github.dyegotkrd.vaporescama.entidade.Chefe.subirTetoDeVida(deOutroMod);
        a.assertTrue(doJogo.getMaxValue() == io.github.dyegotkrd.vaporescama.entidade.Chefe.VIDA_MAXIMA, "o teto do jogo não subiu: " + doJogo.getMaxValue());
        a.assertTrue(deOutroMod.getMaxValue() == 1e9, "baixou o teto de outro mod: " + deOutroMod.getMaxValue());
        a.succeed();
    }

    /** Teto por golpe: 1000 de dano tiram só tetoDanoChefe da vida máxima. */
    @GameTest(template = "piso_9x9")
    public static void tetoLimitaOGolpe(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        float antes = c.getHealth();
        c.hurt(deJogador(a, p), 1000);
        double esperado = c.getMaxHealth() * ConfigServidor.TETO_DANO_CHEFE.get();
        a.assertTrue(Math.abs(antes - c.getHealth() - esperado) < 1e-3, "tirou " + (antes - c.getHealth()) + ", teto " + esperado);
        a.succeed();
    }

    /** Cada jogador que contribuiu tem a própria rolagem (com a tabela do Caldrax como loot de teste: a da aranha é do PLAN-0025). */
    @GameTest(template = "piso_9x9")
    public static void cadaJogadorTemARolagem(GameTestHelper a) {
        AranhaCaldeira c = aranha(a);
        CompoundTag tag = new CompoundTag();
        c.saveWithoutId(tag);
        tag.putString("DeathLootTable", VaporEscama.MODID + ":entities/caldrax");
        c.load(tag);
        ServerPlayer p1 = jogador(a, 1.5, 1.5), p2 = jogador(a, 7.5, 7.5);
        for (ServerPlayer p : List.of(p1, p2)) {
            for (int i = 0; i < 2; i++) { // 2 golpes no teto: passa da contribuição mínima
                c.invulnerableTime = 0;
                c.hurt(deJogador(a, p), 1000);
            }
        }
        c.die(a.getLevel().damageSources().generic());
        a.runAfterDelay(2, () -> {
            for (ServerPlayer p : List.of(p1, p2)) {
                a.assertTrue(p.getInventory().contains(new ItemStack(VaporEscama.ESCAMA_TERMICA.get())), "um dos jogadores não recebeu a rolagem");
            }
            a.succeed();
        });
    }

    /** A arena por chefão: /vaporescama arena aranha_caldeira faz nascer a aranha, e o covil é dela. */
    @GameTest(template = "piso_9x9")
    public static void arenaNasceAAranha(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 0, 4));
        var c = ArenaTeste.construir(a.getLevel(), centro, 3, AranhaCaldeira.ID);
        var registro = io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(a.getLevel());
        try {
            a.assertTrue(c instanceof AranhaCaldeira, "nasceu " + c.getType() + " na arena da aranha");
            a.assertTrue(centro.above().equals(c.centro()), "centro " + c.centro());
            a.assertValueEqual(registro.de(centro.above()).orElseThrow().chefe, AranhaCaldeira.ID, "chefão do covil");
        } finally {
            registro.remover(centro.above());
            c.discard();
        }
        a.succeed();
    }

    // ---------------------------------------------------------------- sons (Fase 5)

    /** Entrar no aviso de cada ataque toca o som daquele ataque, uma vez. */
    @GameTest(template = "piso_9x9")
    public static void avisoTocaOSomDoAtaque(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            AranhaCaldeira c = aranha(a);
            int desde = TestesMonstros.SONS.size();
            c.iniciar(c.ataqueEfetivo(ataque));
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, ataque + ": não entrou no aviso");
            var ouvidos = TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .filter(o -> o.onde().distanceTo(c.position()) < 0.5).map(TestesMonstros.Ouvido::som)
                    .filter(s -> s.getLocation().getPath().startsWith(AranhaCaldeira.ID + ".aviso.")).toList();
            a.assertTrue(ouvidos.size() == 1 && ouvidos.get(0).getLocation().getPath().equals(AranhaCaldeira.ID + ".aviso." + ataque),
                    ataque + ": ouvido " + ouvidos.stream().map(s -> s.getLocation().getPath()).toList());
            c.discard();
        }
        a.succeed();
    }

    /** O servidor manda o aviso a até {@code Sons.ALCANCE_AVISO}: o evento é de alcance fixo. */
    @GameTest(template = "piso_9x9")
    public static void avisoTemOAlcanceFixo(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.aviso(AranhaCaldeira.ID, ataque).getRange(1f),
                    io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, ataque + ": alcance do aviso");
        }
        a.succeed();
    }

    /** Aranha ferida e morta toca o dela, em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        TestesMonstros.danoEMorte(a, aranha(a));
        a.succeed();
    }
}
