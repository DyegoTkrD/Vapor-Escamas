package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import net.minecraft.world.item.ItemStack;
import java.util.List;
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

    private static Caldrax caldrax(GameTestHelper a) {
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
            var d = DadosChefe.de(Caldrax.ID).orElseThrow();
            c.aplicarGolpe(c.ataqueEfetivo("investida"), d);
            a.assertTrue(dentro.getHealth() < dentro.getMaxHealth(), "quem estava na linha não levou dano");
            a.assertTrue(fora.getHealth() == fora.getMaxHealth(), "quem estava fora levou dano");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void golpeDeMobNaoQuebraChifre(GameTestHelper a) {
        Caldrax c = caldrax(a);
        for (int i = 0; i < 10; i++) {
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
        c.iniciar(DadosChefe.de(Caldrax.ID).orElseThrow().ataques().get("superaquecimento"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "superaquecimento não começou");
        c.hurtParte(c.parteEntidade("cabeca"), deJogador(a, p), 1);
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "golpe na cabeça não interrompeu");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void martelNaoCortaCauda(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = jogador(a, 4.5, 8);
        for (int i = 0; i < 10; i++) {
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
        var d = DadosChefe.de(Caldrax.ID).orElseThrow();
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
     * Fase 5: vida pelo número de jogadores perto. Os jogadores simulados de outros testes ficam no mundo e entram
     * na conta, então o teste conta quantos há em volta, com pelo menos os dois dele.
     */
    @GameTest(template = "piso_9x9")
    public static void vidaEscalaComJogadores(GameTestHelper a) {
        jogador(a, 1.5, 1.5);
        jogador(a, 7.5, 7.5);
        Caldrax c = caldrax(a);
        var d = DadosChefe.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida"); // aplica os dados, como o primeiro tick
        int perto = a.getLevel().getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(32), Player::isAlive).size();
        a.assertTrue(perto >= 2, "os dois jogadores do teste não contaram");
        double esperada = Regras.vidaParaJogadores(d.vida(), perto, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        a.succeed();
    }

    /** Fase 5: cada jogador que bateu recebe a própria rolagem, no inventário. */
    @GameTest(template = "piso_9x9")
    public static void cadaJogadorRecebeOProprioDrop(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p1 = jogador(a, 1.5, 1.5), p2 = jogador(a, 7.5, 7.5);
        c.hurt(deJogador(a, p1), 1);
        c.hurt(deJogador(a, p2), 1);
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
        a.succeed();
    }
}
