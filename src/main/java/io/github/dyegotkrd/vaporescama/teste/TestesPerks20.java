package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogoTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE;
import io.github.dyegotkrd.vaporescama.maquina.ComDono;
import io.github.dyegotkrd.vaporescama.maquina.LavadoraBE;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.rpg.DadosRpg;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Perks dos níveis 11 a 20 (PLAN-0038): um teste por perk, cada um com quem tem o perk e quem está um nível abaixo do
 * degrau (os níveis vêm do JSON da classe, não daqui), e a secundária parando no teto.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesPerks20 {
    private TestesPerks20() {}

    /** Explosão que quebra blocos: o lote do TestesVapor liga e devolve a config. */
    private static final String LOTE_EXPLOSAO_LIGADA = "vaporescama_explosao_ligada";

    static ServerPlayer comNivel(GameTestHelper a, double x, double z, String classe, int nivel, List<Component> barra, List<Component> chat) {
        ServerPlayer p = Jogadores.sobrevivencia(a, x, z, barra, chat);
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(DadosRpg.regras().progressao().inicio(nivel), List.of(), classe, "", true));
        return p;
    }

    static ServerPlayer comNivel(GameTestHelper a, double x, double z, String classe, int nivel) {
        return comNivel(a, x, z, classe, nivel, null, null);
    }

    /** O primeiro nível em que o perk vale na classe, lido do JSON. */
    static int nivelDe(String classe, String perk) {
        return DadosRpg.regras().classes().get(classe).perks().get(perk).firstKey();
    }

    static boolean chave(Component m, String chave) {
        return m.getContents() instanceof TranslatableContents t && t.getKey().equals(chave);
    }

    static Object[] args(Component m) {
        return ((TranslatableContents) m.getContents()).getArgs();
    }

    // ------------------------------------------------------------ Caçador

    /** ler_parte: o golpe no chifre mostra na barra quanto falta (o mesmo número da parte); um nível abaixo, nada. O Artilheiro também tem. */
    @GameTest(template = "piso_9x9")
    public static void lerParteMostraQuantoFaltaNaBarra(GameTestHelper a) {
        List<Component> barraCom = new ArrayList<>(), barraSem = new ArrayList<>(), barraArt = new ArrayList<>();
        int n = nivelDe("cacador", "ler_parte");
        ServerPlayer com = comNivel(a, 4.5, 8, "cacador", n, barraCom, null), sem = comNivel(a, 3.5, 8, "cacador", n - 1, barraSem, null),
                art = comNivel(a, 5.5, 8, "artilheiro", nivelDe("artilheiro", "ler_parte"), barraArt, null);
        Caldrax c1 = TestesRpg.caldrax(a), c2 = TestesRpg.caldrax(a), c3 = TestesRpg.caldrax(a);
        c1.hurtParte(c1.parteEntidade("chifre"), TestesRpg.de(a, com), 10);
        c2.hurtParte(c2.parteEntidade("chifre"), TestesRpg.de(a, sem), 10);
        c3.hurtParte(c3.parteEntidade("chifre"), TestesRpg.de(a, art), 10);
        var p = c1.parte("chifre");
        a.assertTrue(p.vida() < p.vidaMaxima() && !p.quebrada(), "o chifre não perdeu vida ou quebrou: o teste não prova nada");
        String falta = Math.round(100 * p.vida() / p.vidaMaxima()) + "%";
        a.assertTrue(barraCom.stream().anyMatch(m -> chave(m, "vaporescama.perk.ler_parte.barra") && args(m)[1].equals(falta)),
                "barra do Caçador com o perk (esperado " + falta + "): " + barraCom);
        a.assertTrue(barraArt.stream().anyMatch(m -> chave(m, "vaporescama.perk.ler_parte.barra")), "barra do Artilheiro com o perk: " + barraArt);
        a.assertFalse(barraSem.stream().anyMatch(m -> chave(m, "vaporescama.perk.ler_parte.barra")), "um nível abaixo leu a parte: " + barraSem);
        List.of(c1, c2, c3).forEach(Caldrax::discard);
        a.succeed();
    }

    /** folego_golpe: depois de uma esquiva, o golpe na parte devolve perk × fôlego máximo no mesmo tick; um nível abaixo, nada. */
    @GameTest(template = "piso_9x9")
    public static void folegoGolpeDevolveFolegoAoAcertarParte(GameTestHelper a) {
        int n = nivelDe("cacador", "folego_golpe");
        ServerPlayer com = comNivel(a, 2.5, 8, "cacador", Math.max(n, 20)), sem = comNivel(a, 6.5, 8, "cacador", n - 1);
        a.assertTrue(Esquiva.tentar(com, 1, 0) && Esquiva.tentar(sem, 1, 0), "esquiva recusada");
        long t = a.getLevel().getGameTime();
        var nc = Esquiva.numeros(com);
        double antesCom = Esquiva.folego(com, nc, t), antesSem = Esquiva.folego(sem, Esquiva.numeros(sem), t);
        double perk = ProgressoJogador.perk(com, "folego_golpe");
        a.assertTrue(perk > 0 && antesCom + perk * nc.folegoMax() < nc.folegoMax(), "o fôlego devolvido passa do máximo: o teste não prova nada");
        Caldrax c1 = TestesRpg.caldrax(a), c2 = TestesRpg.caldrax(a);
        c1.hurtParte(c1.parteEntidade("chifre"), TestesRpg.de(a, com), 10);
        c2.hurtParte(c2.parteEntidade("chifre"), TestesRpg.de(a, sem), 10);
        double depoisCom = Esquiva.folego(com, nc, t), depoisSem = Esquiva.folego(sem, Esquiva.numeros(sem), t);
        a.assertTrue(Math.abs(depoisCom - (antesCom + perk * nc.folegoMax())) < 1e-6, "fôlego com o perk: " + antesCom + " → " + depoisCom);
        a.assertTrue(Math.abs(depoisSem - antesSem) < 1e-6, "fôlego um nível abaixo mudou: " + antesSem + " → " + depoisSem);
        List.of(c1, c2).forEach(Caldrax::discard);
        a.succeed();
    }

    /** Um ataque do Caldrax que a esquiva de {@code p} atravessa (o evento que o jogo dispara antes do dano). */
    private static void atravessar(GameTestHelper a, ServerPlayer p, Caldrax c) {
        a.assertTrue(Esquiva.tentar(p, 1, 0), "esquiva recusada");
        var evento = new LivingIncomingDamageEvent(p, new DamageContainer(a.getLevel().damageSources().mobAttack(c), 4));
        Esquiva.aoReceberDano(evento);
        a.assertTrue(evento.isCanceled(), "a esquiva não atravessou o ataque");
    }

    /**
     * contra_golpe: depois de atravessar um ataque na esquiva, o próximo golpe na cabeça soma (1 + perk) ao tombo; o
     * seguinte, não (a janela se gasta). Um nível abaixo, sem o fator.
     */
    @GameTest(template = "piso_9x9")
    public static void contraGolpeSomaAoTomboUmaVez(GameTestHelper a) {
        int n = nivelDe("cacador", "contra_golpe");
        ServerPlayer com = comNivel(a, 2.5, 8, "cacador", 20), sem = comNivel(a, 6.5, 8, "cacador", n - 1);
        Caldrax c1 = TestesRpg.caldrax(a), c2 = TestesRpg.caldrax(a);
        atravessar(a, com, c1);
        atravessar(a, sem, c2);
        double golpe = 5, extraCom = 1 + ProgressoJogador.perk(com, "tombo_extra"), extraSem = 1 + ProgressoJogador.perk(sem, "tombo_extra");
        double contra = ProgressoJogador.perk(com, "contra_golpe");
        a.assertTrue(contra > 0 && golpe * extraCom * (1 + contra) < DadosMonstro.de(Caldrax.ID).orElseThrow().numero("tombo_dano_cabeca"),
                "o golpe com o perk já derruba: o teste não prova nada");
        c1.hurtParte(c1.parteEntidade("cabeca"), TestesRpg.de(a, com), (float) golpe);
        c2.hurtParte(c2.parteEntidade("cabeca"), TestesRpg.de(a, sem), (float) golpe);
        double primeiro = c1.acumuloTombo();
        a.assertTrue(Math.abs(primeiro - golpe * extraCom * (1 + contra)) < 1e-6, "tombo do contragolpe: " + primeiro);
        a.assertTrue(Math.abs(c2.acumuloTombo() - golpe * extraSem) < 1e-6, "tombo um nível abaixo: " + c2.acumuloTombo());
        c1.invulnerableTime = 0;
        c1.hurtParte(c1.parteEntidade("cabeca"), TestesRpg.de(a, com), (float) golpe);
        a.assertTrue(Math.abs(c1.acumuloTombo() - primeiro - golpe * extraCom) < 1e-6, "o segundo golpe ainda ganhou o contragolpe: " + (c1.acumuloTombo() - primeiro));
        List.of(c1, c2).forEach(Caldrax::discard);
        a.succeed();
    }

    /** Golpes na cabeça (corpo cheio a cada um) até tombar; devolve o Caldrax. */
    private static Caldrax derrubar(GameTestHelper a, ServerPlayer p) {
        Caldrax c = TestesRpg.caldrax(a);
        for (int i = 0; i < 40 && c.maquina().estado() != MaquinaEstadosChefe.Estado.TOMBO; i++) {
            c.invulnerableTime = 0;
            c.setHealth(c.getMaxHealth());
            c.hurtParte(c.parteEntidade("cabeca"), TestesRpg.de(a, p), 10);
        }
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO, "o Caldrax não tombou");
        return c;
    }

    /** tombo_longo: o tombo que o Caçador dispara dura {@code tombo_duracao} × (1 + perk); um nível abaixo, o do JSON. */
    @GameTest(template = "piso_9x9")
    public static void tomboLongoDuraMais(GameTestHelper a) {
        int n = nivelDe("cacador", "tombo_longo");
        ServerPlayer com = comNivel(a, 2.5, 8, "cacador", 20), sem = comNivel(a, 6.5, 8, "cacador", n - 1);
        int duracao = (int) DadosMonstro.de(Caldrax.ID).orElseThrow().numero("tombo_duracao");
        double perk = ProgressoJogador.perk(com, "tombo_longo");
        int esperado = (int) Math.round(duracao * (1 + perk));
        a.assertTrue(esperado > duracao, "o perk não estica o tombo do JSON: o teste não prova nada");
        Caldrax c1 = derrubar(a, com), c2 = derrubar(a, sem);
        a.assertValueEqual(c1.maquina().duracaoTombo(), esperado, "tombo do Caçador com o perk");
        a.assertValueEqual(c2.maquina().duracaoTombo(), duracao, "tombo um nível abaixo");
        List.of(c1, c2).forEach(Caldrax::discard);
        a.succeed();
    }

    // ------------------------------------------------------------ Artilheiro

    private static ItemStack pistola() {
        return new ItemStack(Equipamentos.PISTOLA_DE_PEDERNEIRA.get());
    }

    private static ServerPlayer comPistola(GameTestHelper a, double x, double z, int nivel, int balas) {
        ServerPlayer p = comNivel(a, x, z, "artilheiro", nivel);
        p.setItemInHand(InteractionHand.MAIN_HAND, pistola());
        if (balas > 0) {
            p.getInventory().add(new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get(), balas));
            p.getInventory().add(new ItemStack(Items.GUNPOWDER, balas));
        }
        return p;
    }

    /**
     * bala_marcada: o tiro de quem tem o perk marca o chefão; o golpe de corpo a corpo de outro jogador soma (1 + perk) ao
     * tombo até {@code marca} ticks da arma, e depois volta ao normal. Um nível abaixo, o tiro não marca.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void balaMarcadaSomaAoCorpoACorpoAteAcabar(GameTestHelper a) {
        int n = nivelDe("artilheiro", "bala_marcada");
        ServerPlayer com = comPistola(a, 2.5, 8, n, 0), sem = comPistola(a, 4.5, 8, n - 1, 0), golpeador = Jogadores.sobrevivencia(a, 6.5, 8);
        double perk = ProgressoJogador.perk(com, "bala_marcada");
        int marca = ArmaDeFogoTipo.de(pistola()).orElseThrow().marca();
        a.assertTrue(perk > 0 && marca > 0, "sem perk ou sem marca na arma: o teste não prova nada");
        Caldrax c1 = TestesRpg.caldrax(a), c2 = TestesRpg.caldrax(a);
        c1.hurtParte(c1.parteEntidade("cabeca"), ArmaDeFogo.fonte(com), 2);
        c2.hurtParte(c2.parteEntidade("cabeca"), ArmaDeFogo.fonte(sem), 2);
        double golpe = 5;
        double[] antes = {c1.acumuloTombo(), c2.acumuloTombo()};
        for (Caldrax c : List.of(c1, c2)) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("cabeca"), TestesRpg.de(a, golpeador), (float) golpe);
        }
        a.assertTrue(Math.abs(c1.acumuloTombo() - antes[0] - golpe * (1 + perk)) < 1e-6, "golpe no chefão marcado: " + (c1.acumuloTombo() - antes[0]));
        a.assertTrue(Math.abs(c2.acumuloTombo() - antes[1] - golpe) < 1e-6, "golpe depois do tiro sem o perk: " + (c2.acumuloTombo() - antes[1]));
        a.runAfterDelay(marca + 1, () -> {
            double agora = c1.acumuloTombo();
            c1.invulnerableTime = 0;
            c1.hurtParte(c1.parteEntidade("cabeca"), TestesRpg.de(a, golpeador), (float) golpe);
            a.assertTrue(Math.abs(c1.acumuloTombo() - agora - golpe) < 1e-6, "a marca não acabou depois de " + marca + " ticks: " + (c1.acumuloTombo() - agora));
            List.of(c1, c2).forEach(Caldrax::discard);
            a.succeed();
        });
    }

    private static final ResourceLocation PASSO_FIRME = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "passo_firme");

    /** passo_firme: começar a recarga põe o modificador de velocidade (4 × perk, de 0,2 para 0,2 + 0,8 × perk); parar tira. Um nível abaixo, nada. */
    @GameTest(template = "piso_3x3")
    public static void passoFirmeSoDuranteARecarga(GameTestHelper a) {
        int n = nivelDe("artilheiro", "passo_firme");
        ServerPlayer com = comPistola(a, 0.5, 0.5, 20, 2), sem = comPistola(a, 2.5, 2.5, n - 1, 2);
        for (ServerPlayer p : List.of(com, sem)) {
            p.getMainHandItem().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
            a.assertTrue(p.isUsingItem(), "a recarga não começou");
        }
        double perk = ProgressoJogador.perk(com, "passo_firme");
        var mod = com.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(PASSO_FIRME);
        a.assertTrue(mod != null && Math.abs(mod.amount() - perk * 4) < 1e-9, "modificador na recarga com o perk: " + mod);
        a.assertTrue(sem.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(PASSO_FIRME) == null, "um nível abaixo ganhou passo firme");
        com.stopUsingItem();
        a.assertTrue(com.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(PASSO_FIRME) == null, "o modificador ficou depois da recarga");
        a.succeed();
    }

    private static boolean segunda(ItemStack arma) {
        return arma.has(Componentes.SEGUNDA_CARGA.get());
    }

    /**
     * segunda_carga: a recarga da pistola guarda duas balas (gasta as duas), e a arma atira duas vezes; o mosquete
     * ({@code cargas} 1) guarda uma; um nível abaixo, uma; sem munição para a segunda, uma.
     */
    @GameTest(template = "piso_9x9")
    public static void segundaCargaGuardaDoisTirosSoNaPistola(GameTestHelper a) {
        int n = nivelDe("artilheiro", "segunda_carga");
        ServerPlayer com = comPistola(a, 1.5, 1.5, n, 0), sem = comPistola(a, 7.5, 1.5, n - 1, 2), pouca = comPistola(a, 4.5, 7.5, n, 1);
        com.getInventory().add(new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get(), 2));
        com.getInventory().add(new ItemStack(Items.GUNPOWDER, 2));
        com.getInventory().add(new ItemStack(Equipamentos.CARTUCHO_DE_VAPOR.get(), 2));
        ItemStack arma = com.getMainHandItem();
        var tipo = ArmaDeFogoTipo.de(arma).orElseThrow();
        a.assertTrue(tipo.cargas() == 2, "a pistola não guarda dois tiros no JSON: o teste não prova nada");
        // revisão: guardar duas leva o tempo de duas recargas (sem tiro a mais por segundo); com munição para uma, o de uma
        int uma = sem.getMainHandItem().getUseDuration(sem);
        a.assertTrue(ProgressoJogador.perk(com, "recarga_arma") == ProgressoJogador.perk(sem, "recarga_arma"), "recarga_arma difere: o teste não prova nada");
        a.assertValueEqual(arma.getUseDuration(com), 2 * uma, "recarga de duas balas");
        a.assertValueEqual(pouca.getMainHandItem().getUseDuration(pouca), uma, "recarga com munição para uma");
        arma.finishUsingItem(a.getLevel(), com);
        a.assertTrue(ArmaDeFogo.carregada(arma) && segunda(arma), "a pistola não guardou duas balas");
        a.assertValueEqual(com.getInventory().countItem(Equipamentos.BALA_DE_PRATA_LUNAR.get()), 0, "balas depois de carregar duas");
        ArmaDeFogo.atirar(com, arma, tipo);
        a.assertTrue(ArmaDeFogo.carregada(arma) && !segunda(arma), "depois do primeiro tiro a segunda bala não passou à vez");
        ArmaDeFogo.atirar(com, arma, tipo);
        a.assertFalse(ArmaDeFogo.carregada(arma), "atirou três vezes");
        ItemStack mosquete = new ItemStack(Equipamentos.MOSQUETE_A_VAPOR.get());
        mosquete.finishUsingItem(a.getLevel(), com);
        a.assertTrue(ArmaDeFogo.carregada(mosquete) && !segunda(mosquete), "o mosquete guardou duas");
        ItemStack armaSem = sem.getMainHandItem(), armaPouca = pouca.getMainHandItem();
        armaSem.finishUsingItem(a.getLevel(), sem);
        armaPouca.finishUsingItem(a.getLevel(), pouca);
        a.assertTrue(ArmaDeFogo.carregada(armaSem) && !segunda(armaSem), "um nível abaixo guardou duas");
        a.assertTrue(ArmaDeFogo.carregada(armaPouca) && !segunda(armaPouca), "com munição para uma, guardou duas");
        a.succeed();
    }

    // ------------------------------------------------------------ Engenheiro

    /**
     * ver_rede: com 5 entrando e 2 saindo por tick, o manômetro do dono com o perk mostra 100 e 40 por segundo, além da
     * leitura; o dono um nível abaixo e quem não é dono, só a leitura.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void verRedeMostraEntradaESaidaAoDono(GameTestHelper a) {
        int n = nivelDe("engenheiro", "ver_rede");
        ServerPlayer com = comNivel(a, 0.5, 2.5, "engenheiro", n), sem = comNivel(a, 2.5, 0.5, "engenheiro", n - 1);
        BlockPos m1 = new BlockPos(0, 1, 0), m2 = new BlockPos(2, 1, 2);
        a.setBlock(m1, Maquinas.MANOMETRO.get());
        a.setBlock(m2, Maquinas.MANOMETRO.get());
        ((ComDono) a.getBlockEntity(m1)).definirDono(com);
        ((ComDono) a.getBlockEntity(m2)).definirDono(sem);
        a.assertTrue(TestesRpg.rede(a, 0, 1, 0) != TestesRpg.rede(a, 2, 1, 2), "os dois manômetros na mesma rede");
        a.onEachTick(() -> {
            for (BlockPos m : List.of(m1, m2)) {
                RedeVapor r = TestesRpg.rede(a, m.getX(), m.getY(), m.getZ());
                r.adicionar(5);
                r.retirar(2);
            }
        });
        java.util.function.BiFunction<ServerPlayer, BlockPos, Component> ler = (p, m) ->
                io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.leitura(a.getLevel(), a.absolutePos(m), p);
        a.runAfterDelay(50, () -> {
            Component donoCom = ler.apply(com, m1);
            a.assertTrue(chave(donoCom, "vaporescama.manometro.rede") && args(donoCom)[1].equals(String.format("%.1f", 100.0))
                    && args(donoCom)[2].equals(String.format("%.1f", 40.0)), "dono com o perk: " + donoCom);
            a.assertTrue(chave((Component) args(donoCom)[0], "vaporescama.manometro.leitura"), "a leitura de antes sumiu: " + donoCom);
            a.assertTrue(chave(ler.apply(sem, m2), "vaporescama.manometro.leitura"), "dono um nível abaixo: " + ler.apply(sem, m2));
            a.assertFalse(chave(ler.apply(com, m2), "vaporescama.manometro.rede"), "quem não é dono leu a rede");
            a.succeed();
        });
    }

    private static LavadoraBE lavadora(GameTestHelper a, BlockPos pos, ServerPlayer dono, FluidStack fluido) {
        a.setBlock(pos, Maquinas.LAVADORA.get());
        LavadoraBE be = a.getBlockEntity(pos);
        be.definirDono(dono);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(Items.RAW_IRON), false);
        be.fluido().fill(fluido, IFluidHandler.FluidAction.EXECUTE);
        return be;
    }

    /**
     * economia_fluido: um ferro na lavadora do dono com o perk gasta 250 × (1 − perk), arredondado para cima; um nível
     * abaixo, 250; com o gás reagente do 4x, os 100 da receita mesmo com o perk.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void economiaFluidoGastaMenosAguaENaoNoReagente(GameTestHelper a) {
        int n = nivelDe("engenheiro", "economia_fluido");
        ServerPlayer com = comNivel(a, 0.5, 8.5, "engenheiro", 20), sem = comNivel(a, 8.5, 8.5, "engenheiro", n - 1);
        BlockPos p1 = new BlockPos(1, 1, 1), p2 = new BlockPos(7, 1, 1), p3 = new BlockPos(4, 1, 7);
        LavadoraBE agua = lavadora(a, p1, com, new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000)),
                aguaSem = lavadora(a, p2, sem, new FluidStack(net.minecraft.world.level.material.Fluids.WATER, 1000)),
                gas = lavadora(a, p3, com, new FluidStack(io.github.dyegotkrd.vaporescama.fluido.Gases.REAGENTE.get(), 1000));
        double perk = ProgressoJogador.perk(com, "economia_fluido");
        a.onEachTick(() -> {
            for (BlockPos p : List.of(p1, p2, p3)) {
                RedeVapor r = TestesRpg.rede(a, p.getX(), p.getY(), p.getZ());
                r.adicionar(20 * r.volume() - r.vapor());
            }
        });
        a.succeedWhen(() -> {
            for (LavadoraBE be : List.of(agua, aguaSem, gas)) {
                a.assertFalse(be.itens().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty(), "ainda lavando");
            }
            a.assertValueEqual(agua.fluido().getFluidAmount(), 1000 - (int) Math.ceil(250 * (1 - perk)), "água com o perk");
            a.assertValueEqual(aguaSem.fluido().getFluidAmount(), 750, "água um nível abaixo");
            a.assertValueEqual(gas.fluido().getFluidAmount(), 900, "reagente com o perk (sem desconto)");
        });
    }

    /** Caldeira com carvão, posta por {@code dono}, com terra ao lado, e a rede acima do estouro dela. */
    private static void caldeiraNoEstouro(GameTestHelper a, BlockPos pos, ServerPlayer dono) {
        a.setBlock(pos, Maquinas.CALDEIRA.get());
        a.setBlock(pos.south(), Blocks.DIRT);
        CaldeiraBE be = a.getBlockEntity(pos);
        be.definirDono(dono);
        be.itens().insertItem(0, new ItemStack(Items.COAL, 3), false);
        double estouro = TestesRpg.dadosMaquina("caldeira").faixa().estouro() + ProgressoJogador.perk(dono, "pressao_extra");
        RedeVapor r = TestesRpg.rede(a, pos.getX(), pos.getY(), pos.getZ());
        r.adicionar((estouro + 1) * r.volume());
    }

    private static io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Caldeira dadosCaldeira() {
        return io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de("caldeira", io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Caldeira.class).orElseThrow();
    }

    private static int noChao(GameTestHelper a, BlockPos pos, net.minecraft.world.item.Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(a.absolutePos(pos)).inflate(3)).stream()
                .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * estouro_contido: no lote em que a explosão quebra blocos, a caldeira do dono com o perk some sem quebrar a terra ao
     * lado e devolve o carvão e a glândula; a de um nível abaixo explode e leva a terra.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 60, batch = LOTE_EXPLOSAO_LIGADA)
    public static void estouroContidoNaoExplode(GameTestHelper a) {
        int n = nivelDe("engenheiro", "estouro_contido");
        ServerPlayer com = comNivel(a, 0.5, 8.5, "engenheiro", n), sem = comNivel(a, 8.5, 0.5, "engenheiro", n - 1);
        BlockPos c1 = new BlockPos(1, 1, 1), c2 = new BlockPos(7, 1, 6);
        caldeiraNoEstouro(a, c1, com);
        caldeiraNoEstouro(a, c2, sem);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), c1);
            a.assertBlockNotPresent(Maquinas.CALDEIRA.get(), c2);
            a.assertBlockPresent(Blocks.DIRT, c1.south());
            a.assertBlockNotPresent(Blocks.DIRT, c2.south());
            a.assertValueEqual(noChao(a, c1, Items.COAL), 3, "carvão devolvido");
            a.assertValueEqual(noChao(a, c1, Maquinas.GLANDULA_DE_PRESSAO.get()), dadosCaldeira().glandulasEstouro(), "glândula devolvida");
        });
    }

    /** partida_rapida: com o mesmo carvão, a caldeira do dono com o perk ganha (1 + perk) vezes o calor da de um nível abaixo, tick a tick. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void partidaRapidaEsquentaMaisRapido(GameTestHelper a) {
        int n = nivelDe("engenheiro", "partida_rapida");
        ServerPlayer com = comNivel(a, 0.5, 8.5, "engenheiro", 20), sem = comNivel(a, 8.5, 0.5, "engenheiro", n - 1);
        BlockPos c1 = new BlockPos(1, 1, 1), c2 = new BlockPos(7, 1, 7);
        for (BlockPos c : List.of(c1, c2)) {
            a.setBlock(c, Maquinas.CALDEIRA.get());
            CaldeiraBE be = a.getBlockEntity(c);
            be.definirDono(c == c1 ? com : sem);
            be.itens().insertItem(0, new ItemStack(Items.COAL, 1), false);
        }
        double perk = ProgressoJogador.perk(com, "partida_rapida");
        CaldeiraBE be1 = a.getBlockEntity(c1), be2 = a.getBlockEntity(c2);
        double[] antes = new double[2];
        a.startSequence()
                .thenWaitUntil(() -> a.assertTrue(be1.sim() != null && be2.sim() != null && be1.sim().calor() > 0 && be2.sim().calor() > 0, "as caldeiras ainda não acenderam"))
                .thenExecute(() -> {
                    antes[0] = be1.sim().calor();
                    antes[1] = be2.sim().calor();
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    double d1 = be1.sim().calor() - antes[0], d2 = be2.sim().calor() - antes[1];
                    a.assertTrue(d2 > 0 && Math.abs(d1 - d2 * (1 + perk)) < 1e-6, "calor em 5 ticks: " + d1 + " com o perk, " + d2 + " sem");
                    a.assertTrue(be1.sim().calor() < dadosCaldeira().calorMaximo(), "chegou ao máximo: o teste não prova nada");
                })
                .thenSucceed();
    }

    /**
     * aviso_vazamento: o triturador do dono com o perk começa a vazar e ele lê uma mensagem no chat, uma vez só, com o
     * lugar; o dono um nível abaixo, nada.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void avisoDeVazamentoUmaVezNoChat(GameTestHelper a) {
        int n = nivelDe("engenheiro", "aviso_vazamento");
        List<Component> chatCom = new ArrayList<>(), chatSem = new ArrayList<>();
        ServerPlayer com = comNivel(a, 0.5, 8.5, "engenheiro", n, null, chatCom), sem = comNivel(a, 8.5, 0.5, "engenheiro", n - 1, null, chatSem);
        BlockPos t1 = new BlockPos(1, 1, 1), t2 = new BlockPos(7, 1, 7);
        var f = TestesRpg.dadosMaquina("triturador").faixa().comExtra(ProgressoJogador.perk(com, "pressao_extra"));
        a.assertValueEqual(ProgressoJogador.perk(com, "pressao_extra"), ProgressoJogador.perk(sem, "pressao_extra"), "pressao_extra dos dois");
        for (BlockPos t : List.of(t1, t2)) {
            a.setBlock(t, Maquinas.TRITURADOR.get());
            TrituradorBE be = a.getBlockEntity(t);
            be.definirDono(t == t1 ? com : sem);
            be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE, 4), false);
        }
        double pressao = (f.maxima() + f.estouro()) / 2;
        a.onEachTick(() -> {
            for (BlockPos t : List.of(t1, t2)) {
                RedeVapor r = TestesRpg.rede(a, t.getX(), t.getY(), t.getZ());
                r.adicionar(pressao * r.volume() - r.vapor());
            }
        });
        a.runAfterDelay(40, () -> {
            a.assertBlockProperty(t1, io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE, io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PERIGO);
            a.assertBlockProperty(t2, io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE, io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PERIGO);
            var avisos = chatCom.stream().filter(m -> chave(m, "vaporescama.perk.aviso_vazamento.msg")).toList();
            BlockPos abs = a.absolutePos(t1);
            a.assertTrue(avisos.size() == 1 && args(avisos.get(0))[1].equals(abs.getX()) && args(avisos.get(0))[3].equals(abs.getZ()),
                    "avisos ao dono com o perk: " + chatCom);
            a.assertFalse(chatSem.stream().anyMatch(m -> chave(m, "vaporescama.perk.aviso_vazamento.msg")), "o dono um nível abaixo recebeu aviso");
            a.succeed();
        });
    }

    /**
     * aviso_vazamento (revisão do PLAN-0038): a rede que oscila em volta da máxima (vaza, cai, sobe de novo) avisa uma
     * vez só, não a cada volta ao PERIGO.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 80)
    public static void avisoDeVazamentoNaoRepeteNaOscilacao(GameTestHelper a) {
        List<Component> chat = new ArrayList<>();
        ServerPlayer com = comNivel(a, 0.5, 2.5, "engenheiro", nivelDe("engenheiro", "aviso_vazamento"), null, chat);
        BlockPos t = new BlockPos(1, 1, 1);
        a.setBlock(t, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(t);
        be.definirDono(com);
        var f = TestesRpg.dadosMaquina("triturador").faixa().comExtra(ProgressoJogador.perk(com, "pressao_extra"));
        double acima = (f.maxima() + f.estouro()) / 2, abaixo = (f.minima() + f.maxima()) / 2;
        var perigo = io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PERIGO;
        int[] voltas = {0};
        boolean[] antes = {false};
        a.onEachTick(() -> {
            RedeVapor r = TestesRpg.rede(a, t.getX(), t.getY(), t.getZ());
            double alvo = ((a.getTick() / 4) % 2 == 0 ? acima : abaixo) * r.volume();
            r.adicionar(Math.max(0, alvo - r.vapor()));
            r.retirar(Math.max(0, r.vapor() - alvo));
            boolean agora = a.getBlockState(t).getValue(io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE) == perigo;
            if (agora && !antes[0]) {
                voltas[0]++;
            }
            antes[0] = agora;
        });
        a.runAfterDelay(60, () -> {
            long avisos = chat.stream().filter(m -> chave(m, "vaporescama.perk.aviso_vazamento.msg")).count();
            a.assertTrue(voltas[0] >= 5, "a rede não oscilou: o teste não prova nada");
            a.assertValueEqual((int) avisos, 1, "avisos com a rede oscilando na máxima");
            a.succeed();
        });
    }

    // ------------------------------------------------------------ secundária

    /**
     * Teto da secundária (PLAN-0038: 10): no nível 20, o Caçador principal com o Engenheiro secundário tem os perks do
     * Engenheiro até o 10 e nenhum de 11 em diante; os do Caçador, todos.
     */
    @GameTest(template = "piso_3x3")
    public static void secundariaParaNoDez(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var r = DadosRpg.regras();
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(r.progressao().inicio(20), List.of(), "cacador", "engenheiro", true));
        var perks = ProgressoJogador.perks(p);
        int teto = r.tetoSecundaria();
        a.assertValueEqual(teto, 10, "teto da secundária");
        r.classes().get("engenheiro").perks().forEach((perk, degraus) -> {
            if (degraus.firstKey() <= teto) {
                a.assertValueEqual(perks.getOrDefault(perk, 0.0), degraus.floorEntry(teto).getValue(), "secundária: " + perk);
            } else {
                a.assertFalse(perks.containsKey(perk), "a secundária deu " + perk + ", que é do nível " + degraus.firstKey());
            }
        });
        r.classes().get("cacador").perks().forEach((perk, degraus) ->
                a.assertValueEqual(perks.getOrDefault(perk, 0.0), degraus.lastEntry().getValue(), "principal no 20: " + perk));
        a.succeed();
    }
}
