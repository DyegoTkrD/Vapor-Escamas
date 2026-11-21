package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Golpe;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Parte;
import io.github.dyegotkrd.vaporescama.entidade.BonecoTeste;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogoTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import io.github.dyegotkrd.vaporescama.rpg.DadosRpg;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Armas de fogo e Artilheiro (PLAN-0032): recarga (gasta só no fim, cancela sem gastar), tiro por raio (alcance,
 * parede, parte alta), corte da bala, tombo que a bala prepara e a lâmina dispara, teto, intervalo, munição no
 * triturador e os cinco perks. O jogador simulado não é avançado pelo servidor: a recarga anda por {@code doTick}.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesArmaDeFogo {
    private TestesArmaDeFogo() {}

    private static ItemStack pistola() {
        return new ItemStack(Equipamentos.PISTOLA_DE_PEDERNEIRA.get());
    }

    private static ItemStack mosquete() {
        return new ItemStack(Equipamentos.MOSQUETE_A_VAPOR.get());
    }

    private static ArmaDeFogoTipo tipo(ItemStack arma) {
        return ArmaDeFogoTipo.de(arma).orElseThrow();
    }

    /** Jogador em sobrevivência segurando {@code arma}, com {@code n} balas de prata e {@code n} pólvoras no inventário. */
    private static ServerPlayer comPistola(GameTestHelper a, int n) {
        ServerPlayer p = emPe(a, 1.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, pistola());
        if (n > 0) {
            p.getInventory().add(new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get(), n));
            p.getInventory().add(new ItemStack(Items.GUNPOWDER, n));
        }
        return p;
    }

    /**
     * Jogador em cima do piso (y 2): o piso dos moldes ocupa y 1, e o {@code doTick} da recarga, com o jogador dentro
     * dele, o deixava deitado (pose de nado), com o olho dentro do bloco.
     */
    private static ServerPlayer emPe(GameTestHelper a, double x, double z) {
        ServerPlayer p = Jogadores.sobrevivencia(a, x, z);
        Vec3 pos = a.absoluteVec(new Vec3(x, 2, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /** O clique de usar como o servidor recebe (passa pelo intervalo do jogo base). */
    private static void usar(GameTestHelper a, ServerPlayer p) {
        p.gameMode.useItem(p, a.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
    }

    private static void ticks(ServerPlayer p, int n) {
        for (int i = 0; i < n; i++) {
            p.doTick();
        }
    }

    private static int balas(ServerPlayer p) {
        return p.getInventory().countItem(Equipamentos.BALA_DE_PRATA_LUNAR.get());
    }

    private static int polvora(ServerPlayer p) {
        return p.getInventory().countItem(Items.GUNPOWDER);
    }

    /** Artilheiro como principal no nível dado. */
    private static ServerPlayer artilheiro(GameTestHelper a, int nivel) {
        ServerPlayer p = comPistola(a, 20);
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(DadosRpg.regras().progressao().inicio(nivel), List.of(), "artilheiro", "", true));
        return p;
    }

    // ------------------------------------------------------------ recarga

    /** Recarga completa: carrega só no último tick da recarga do data map e gasta 1 bala e 1 pólvora. */
    @GameTest(template = "piso_3x3")
    public static void recargaCompletaGastaUmaDeCada(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 3);
        int recarga = tipo(p.getMainHandItem()).recarga();
        usar(a, p);
        a.assertTrue(p.isUsingItem(), "não começou a recarga com munição");
        ticks(p, recarga - 1);
        a.assertFalse(ArmaDeFogo.carregada(p.getMainHandItem()), "carregou antes da recarga " + recarga);
        a.assertValueEqual(balas(p), 3, "balas antes do fim da recarga");
        ticks(p, 1);
        a.assertTrue(ArmaDeFogo.carregada(p.getMainHandItem()), "não carregou em " + recarga + " ticks");
        a.assertValueEqual(balas(p) + "/" + polvora(p), "2/2", "balas/pólvora depois da recarga");
        a.succeed();
    }

    /** Soltar antes do fim não gasta nada e não carrega. */
    @GameTest(template = "piso_3x3")
    public static void soltarAntesNaoGasta(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 1);
        usar(a, p);
        ticks(p, tipo(p.getMainHandItem()).recarga() / 2);
        p.releaseUsingItem();
        a.assertFalse(p.isUsingItem(), "ainda recarregando depois de soltar");
        a.assertFalse(ArmaDeFogo.carregada(p.getMainHandItem()), "carregou soltando antes");
        a.assertValueEqual(balas(p) + "/" + polvora(p), "1/1", "balas/pólvora depois de soltar");
        a.succeed();
    }

    /** Sem munição a recarga não começa; com bala e sem pólvora também não. */
    @GameTest(template = "piso_3x3")
    public static void semMunicaoNaoComeca(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 0);
        usar(a, p);
        a.assertFalse(p.isUsingItem(), "começou a recarga sem munição");
        p.getInventory().add(new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get()));
        usar(a, p);
        a.assertFalse(p.isUsingItem(), "começou a recarga com bala e sem pólvora");
        a.succeed();
    }

    /** Criativo carrega sem munição e não gasta a que tem. */
    @GameTest(template = "piso_3x3")
    public static void criativoNaoGasta(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 1);
        p.setGameMode(GameType.CREATIVE);
        usar(a, p);
        ticks(p, tipo(p.getMainHandItem()).recarga());
        a.assertTrue(ArmaDeFogo.carregada(p.getMainHandItem()), "o criativo não carregou");
        a.assertValueEqual(balas(p) + "/" + polvora(p), "1/1", "balas/pólvora do criativo");
        a.succeed();
    }

    /** A bala de rebite carrega a pistola quando não há de prata, e o tiro sai com o dano dela (menor). */
    @GameTest(template = "piso_9x9")
    public static void balaDeRebiteCarregaComDanoMenor(GameTestHelper a) {
        ServerPlayer p = emPe(a, 4.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, pistola());
        p.getInventory().add(new ItemStack(Equipamentos.BALA_DE_REBITE.get()));
        p.getInventory().add(new ItemStack(Items.GUNPOWDER));
        usar(a, p);
        ticks(p, tipo(p.getMainHandItem()).recarga());
        a.assertTrue(p.getMainHandItem().get(Componentes.CARREGADA.get()).value() == Equipamentos.BALA_DE_REBITE.get(), "não carregou com o rebite");
        a.assertValueEqual(p.getInventory().countItem(Equipamentos.BALA_DE_REBITE.get()), 0, "rebites depois da recarga");
        double rebite = tipo(p.getMainHandItem()).municao(Equipamentos.BALA_DE_REBITE.get()).dano();
        double prata = tipo(p.getMainHandItem()).municao(Equipamentos.BALA_DE_PRATA_LUNAR.get()).dano();
        a.assertTrue(rebite < prata, "a bala de rebite (" + rebite + ") não fica abaixo da de prata (" + prata + ")");
        BonecoTeste b = boneco(a, 4.5, 6.5);
        mirar(p, b.getBoundingBox().getCenter());
        usar(a, p);
        a.assertTrue(Math.abs(b.getMaxHealth() - b.getHealth() - rebite) < 1e-3, "o boneco perdeu " + (b.getMaxHealth() - b.getHealth()) + ", esperado " + rebite
                + " (olho em " + a.relativeVec(p.getEyePosition()) + ", pose " + p.getPose() + ")");
        a.succeed();
    }

    // ------------------------------------------------------------ tiro

    /** O piso dos moldes ocupa y 1: o boneco (1×1) fica em cima dele, senão o raio bate no piso antes. */
    private static BonecoTeste boneco(GameTestHelper a, double x, double z) {
        return a.spawn(VaporEscama.BONECO_TESTE.get(), new Vec3(x, 2, z));
    }

    private static void mirar(ServerPlayer p, Vec3 alvo) {
        p.lookAt(EntityAnchorArgument.Anchor.EYES, alvo);
    }

    private static ItemStack carregada(ItemStack arma) {
        arma.set(Componentes.CARREGADA.get(), tipo(arma).municoes().get(0).consome().get(0));
        return arma;
    }

    /** Com o alcance do data map, a pistola acerta o boneco a 5 blocos: o dano da bala de prata, pela fonte vaporescama:bala. */
    @GameTest(template = "piso_9x9")
    public static void tiroAcertaNoAlcance(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, carregada(pistola()));
        BonecoTeste b = boneco(a, 4.5, 6.5);
        mirar(p, b.getBoundingBox().getCenter());
        usar(a, p);
        double dano = tipo(p.getMainHandItem()).municoes().get(0).dano();
        a.assertTrue(Math.abs(b.getMaxHealth() - b.getHealth() - dano) < 1e-3, "o boneco perdeu " + (b.getMaxHealth() - b.getHealth()) + ", esperado " + dano);
        a.assertTrue(b.getLastDamageSource() != null && b.getLastDamageSource().is(ArmaDeFogo.BALA), "fonte do tiro: " + b.getLastDamageSource());
        a.assertFalse(ArmaDeFogo.carregada(p.getMainHandItem()), "a arma segue carregada depois do tiro");
        a.succeed();
    }

    /**
     * Revisão do PLAN-0032: o tiro sai da arma que atirou, não da mão principal. Lâmina com {@code incendiar} na principal
     * e pistola na secundária: a bala fere sem acender; mosquete na principal e pistola na secundária: corte da pistola.
     */
    @GameTest(template = "piso_9x9")
    public static void tiroUsaAArmaQueAtirou(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        p.setItemInHand(InteractionHand.OFF_HAND, carregada(pistola()));
        BonecoTeste b = boneco(a, 4.5, 6.5);
        mirar(p, b.getBoundingBox().getCenter());
        p.gameMode.useItem(p, a.getLevel(), p.getOffhandItem(), InteractionHand.OFF_HAND);
        a.assertTrue(b.getHealth() < b.getMaxHealth(), "a pistola da secundária não acertou");
        a.assertValueEqual(b.getRemainingFireTicks() > 0, false, "a bala acendeu o alvo com o incendiar da lâmina");
        p.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        a.assertTrue(tipo(pistola()).corte() != tipo(mosquete()).corte(), "pistola e mosquete com o mesmo corte: o teste não prova nada");
        a.assertValueEqual(Monstro.golpe(ArmaDeFogo.fonte(p, p.getOffhandItem()), 10).corte(), tipo(pistola()).corte(), "corte do tiro da pistola com o mosquete na principal");
        a.succeed();
    }

    /** Alcance 4 não pega o boneco a 5 blocos; 6 pega (mesmo raio, mesmo alvo: só o alcance muda). */
    @GameTest(template = "piso_9x9")
    public static void tiroNaoPassaDoAlcance(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 1.5);
        BonecoTeste b = boneco(a, 4.5, 6.5);
        mirar(p, b.getBoundingBox().getCenter());
        a.assertTrue(p.getEyePosition().distanceTo(b.getBoundingBox().getCenter()) > 4.5, "boneco perto demais: o teste não prova nada");
        var real = tipo(pistola());
        var curto = new ArmaDeFogoTipo(real.corte(), 4, real.recarga(), 0, real.tombo(), real.municoes(), real.cargas(), real.marca());
        var longo = new ArmaDeFogoTipo(real.corte(), 6, real.recarga(), 0, real.tombo(), real.municoes(), real.cargas(), real.marca());
        ArmaDeFogo.atirar(p, carregada(pistola()), curto);
        a.assertValueEqual(b.getHealth(), b.getMaxHealth(), "vida do boneco além do alcance");
        ArmaDeFogo.atirar(p, carregada(pistola()), longo);
        a.assertTrue(b.getHealth() < b.getMaxHealth(), "o boneco dentro do alcance não levou o tiro");
        a.succeed();
    }

    /** Parede entre o jogador e o boneco: o tiro para nela. */
    @GameTest(template = "piso_9x9")
    public static void tiroNaoAtravessaParede(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, carregada(pistola()));
        BonecoTeste b = boneco(a, 4.5, 6.5);
        mirar(p, b.getBoundingBox().getCenter());
        for (int x = 3; x <= 5; x++) for (int y = 2; y <= 4; y++) {
            a.setBlock(x, y, 4, Blocks.STONE);
        }
        usar(a, p);
        a.assertValueEqual(b.getHealth(), b.getMaxHealth(), "vida do boneco atrás da parede");
        for (int x = 3; x <= 5; x++) for (int y = 2; y <= 4; y++) {
            a.setBlock(x, y, 4, Blocks.AIR);
        }
        a.succeed();
    }

    private static Caldrax caldrax(GameTestHelper a) {
        return TestesRpg.caldrax(a);
    }

    /** Do chão, de frente, o raio do mosquete pega o chifre (a parte alta), não a cabeça nem o corpo. */
    @GameTest(template = "piso_9x9")
    public static void tiroDoChaoAcertaOChifre(GameTestHelper a) {
        Caldrax c = caldrax(a);
        c.aiStep(); // posiciona as caixas das partes
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, carregada(mosquete()));
        mirar(p, c.parteEntidade("chifre").getBoundingBox().getCenter());
        usar(a, p);
        a.assertTrue(c.parte("chifre").vida() < c.parte("chifre").vidaMaxima(), "o chifre não perdeu vida com o tiro do chão");
        c.discard();
        a.succeed();
    }

    /** Dois mosquetes carregados, dois cliques: o segundo espera o intervalo (por tipo de arma); a pistola atira. */
    @GameTest(template = "piso_3x3")
    public static void intervaloPorTipoDeArma(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        a.assertTrue(tipo(mosquete()).intervalo() > 0, "intervalo 0 no JSON: o teste não prova nada");
        ItemStack primeiro = carregada(mosquete()), segundo = carregada(mosquete());
        p.setItemInHand(InteractionHand.MAIN_HAND, primeiro);
        usar(a, p);
        a.assertFalse(ArmaDeFogo.carregada(primeiro), "o primeiro mosquete não atirou");
        p.setItemInHand(InteractionHand.MAIN_HAND, segundo);
        usar(a, p);
        a.assertTrue(ArmaDeFogo.carregada(segundo), "o segundo mosquete atirou dentro do intervalo");
        ItemStack outra = carregada(pistola());
        p.setItemInHand(InteractionHand.MAIN_HAND, outra);
        usar(a, p);
        a.assertFalse(ArmaDeFogo.carregada(outra), "a pistola esperou o intervalo do mosquete");
        a.succeed();
    }

    // ------------------------------------------------------------ bala na parte e no tombo

    /** O golpe da bala como a parte o recebe: o mosquete (corte 2) danifica dureza 2, ricocheteia em 3; parte de lâmina ignora. */
    @GameTest(template = "piso_3x3")
    public static void corteDaBalaVemDaArma(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        int corte = tipo(mosquete()).corte();
        Golpe g = Monstro.golpe(ArmaDeFogo.fonte(p), 10);
        a.assertValueEqual(g.tipo(), Golpe.Tipo.BALA, "tipo do golpe");
        a.assertValueEqual(g.corte(), corte, "corte da bala do mosquete");
        a.assertValueEqual(new Parte("x", 100, corte, false, 3).receber(g), Parte.Resultado.DANO, "parte de dureza " + corte);
        a.assertValueEqual(new Parte("x", 100, corte + 1, false, 3).receber(g), Parte.Resultado.RICOCHETE, "parte de dureza " + (corte + 1));
        a.assertValueEqual(new Parte("x", 100, 0, true, 3).receber(g), Parte.Resultado.IGNORADO, "parte que exige lâmina");
        a.succeed();
    }

    private static void naCabeca(Caldrax c, net.minecraft.world.damagesource.DamageSource fonte, float dano) {
        c.invulnerableTime = 0;
        c.setHealth(c.getMaxHealth());
        c.hurtParte(c.parteEntidade("cabeca"), fonte, dano);
    }

    private static boolean tombou(Caldrax c) {
        return c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO;
    }

    /** Dez tiros na cabeça passam do limiar e não derrubam; o golpe de lâmina seguinte, de 1, derruba. */
    @GameTest(template = "piso_9x9")
    public static void balaPreparaLaminaDerruba(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer atirador = Jogadores.sobrevivencia(a, 4.5, 8.5), espadachim = Jogadores.sobrevivencia(a, 3.5, 8.5);
        atirador.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        espadachim.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        double limiar = DadosMonstro.de(Caldrax.ID).orElseThrow().numero("tombo_dano_cabeca");
        for (int i = 0; i < 10; i++) {
            naCabeca(c, ArmaDeFogo.fonte(atirador), 16);
        }
        a.assertTrue(c.acumuloTombo() >= limiar, "dez tiros acumularam " + c.acumuloTombo() + ", abaixo do limiar " + limiar + ": o teste não prova nada");
        a.assertFalse(tombou(c), "a bala derrubou");
        naCabeca(c, a.getLevel().damageSources().playerAttack(espadachim), 1);
        a.assertTrue(tombou(c), "a lâmina depois das balas não derrubou");
        c.discard();
        a.succeed();
    }

    /** No aviso do superaquecimento o tiro na cabeça não derruba (o golpe de perto derruba sempre). */
    @GameTest(template = "piso_9x9")
    public static void balaNaoDerrubaNoSuperaquecimento(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        c.iniciar(DadosMonstro.de(Caldrax.ID).orElseThrow().ataques().get("superaquecimento"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, "superaquecimento não começou");
        naCabeca(c, ArmaDeFogo.fonte(p), 16);
        a.assertFalse(tombou(c), "o tiro no aviso do superaquecimento derrubou");
        c.discard();
        a.succeed();
    }

    /** A flecha também é bala: vinte flechas na cabeça não derrubam. */
    @GameTest(template = "piso_9x9")
    public static void flechaNaoDerruba(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        var flecha = new net.minecraft.world.entity.projectile.Arrow(a.getLevel(), p, new ItemStack(Items.ARROW), null);
        for (int i = 0; i < 20; i++) {
            naCabeca(c, a.getLevel().damageSources().arrow(flecha, p), 10);
        }
        a.assertTrue(c.acumuloTombo() >= DadosMonstro.de(Caldrax.ID).orElseThrow().numero("tombo_dano_cabeca"), "as flechas não acumularam o limiar");
        a.assertFalse(tombou(c), "a flecha derrubou");
        c.discard();
        a.succeed();
    }

    private static boolean tombou(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira c) {
        return c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO;
    }

    /**
     * Aranha (TASK-0100): dez tiros nas pernas acumulam tombo e não derrubam, nem quebram a perna (exige lâmina); o golpe
     * de lâmina seguinte, de 1, derruba. A bala na perna acumula (pergunta 8 do PLAN-0032 sem resposta: o de hoje).
     */
    @GameTest(template = "piso_9x9")
    public static void balaNasPernasPreparaLaminaDerruba(GameTestHelper a) {
        var c = TestesAranha.aranha(a);
        ServerPlayer atirador = TestesAranha.jogador(a, 4.5, 8.5), espadachim = TestesAranha.jogador(a, 3.5, 8.5);
        atirador.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        espadachim.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.laminaMontada());
        double limiar = DadosMonstro.de(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID).orElseThrow().numero("tombo_dano_pernas");
        for (int i = 0; i < 10; i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(i % 2 == 0 ? "perna_de" : "perna_td"), ArmaDeFogo.fonte(atirador), 16);
        }
        a.assertTrue(c.acumuloTombo() >= limiar, "dez tiros acumularam " + c.acumuloTombo() + ", abaixo do limiar " + limiar + ": o teste não prova nada");
        a.assertFalse(c.quebrada("perna_de") || c.quebrada("perna_td"), "a bala quebrou uma perna (exige lâmina)");
        a.assertFalse(tombou(c), "a bala nas pernas derrubou");
        c.invulnerableTime = 0;
        c.hurtParte(c.parteEntidade("perna_dd"), a.getLevel().damageSources().playerAttack(espadachim), 1);
        a.assertTrue(tombou(c), "a lâmina depois das balas não derrubou");
        c.discard();
        a.succeed();
    }

    /** Aranha (TASK-0100): no aviso da sobrepressão o tiro na válvula baixa não derruba (o golpe de perto derruba sempre). */
    @GameTest(template = "piso_9x9")
    public static void balaNaValvulaNaoDerrubaNaSobrepressao(GameTestHelper a) {
        var c = TestesAranha.aranha(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 0.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        c.iniciar(DadosMonstro.de(io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.ID).orElseThrow().ataques().get("sobrepressao"));
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO && c.valvulaBaixa(), "a sobrepressão não começou");
        c.hurtParte(c.parteEntidade("valvula"), ArmaDeFogo.fonte(p), 16);
        a.assertFalse(tombou(c), "o tiro na válvula no aviso da sobrepressão derrubou");
        c.discard();
        a.succeed();
    }

    /** Teto: tiro de 1000 tira no máximo o teto de chefão da parte e do corpo, como qualquer golpe. */
    @GameTest(template = "piso_9x9")
    public static void tiroRespeitaOTeto(GameTestHelper a) {
        Caldrax c = caldrax(a);
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        c.hurtParte(c.parteEntidade("chifre"), ArmaDeFogo.fonte(p), 1000);
        double teto = c.getMaxHealth() * io.github.dyegotkrd.vaporescama.ConfigServidor.TETO_DANO_CHEFE.get();
        double parte = c.parte("chifre").vidaMaxima() - c.parte("chifre").vida(), corpo = c.getMaxHealth() - c.getHealth();
        a.assertTrue(parte > 0 && parte <= teto + 1e-3, "o chifre perdeu " + parte + " (teto " + teto + ")");
        a.assertTrue(corpo > 0 && corpo <= teto + 1e-3, "o corpo perdeu " + corpo + " (teto " + teto + ")");
        c.discard();
        a.succeed();
    }

    // ------------------------------------------------------------ recarga vulnerável

    /** Esquivar no meio da recarga a cancela: descarregada e a munição fica. */
    @GameTest(template = "piso_9x9")
    public static void esquivaCancelaARecarga(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 1);
        usar(a, p);
        ticks(p, 5);
        a.assertTrue(Esquiva.tentar(p, 1, 0), "a esquiva foi recusada");
        a.assertFalse(p.isUsingItem(), "a esquiva não cancelou a recarga");
        ticks(p, tipo(p.getMainHandItem()).recarga());
        a.assertFalse(ArmaDeFogo.carregada(p.getMainHandItem()), "carregou depois da esquiva");
        a.assertValueEqual(balas(p) + "/" + polvora(p), "1/1", "balas/pólvora depois da esquiva");
        a.succeed();
    }

    /** Levar dano no meio da recarga a cancela, sem gastar. */
    @GameTest(template = "piso_3x3")
    public static void danoCancelaARecarga(GameTestHelper a) {
        ServerPlayer p = comPistola(a, 1);
        usar(a, p);
        ticks(p, 5);
        // fellOutOfWorld passa da invulnerabilidade de quem acabou de entrar no mundo
        a.assertTrue(p.hurt(a.getLevel().damageSources().fellOutOfWorld(), 1), "o dano não entrou");
        a.assertFalse(p.isUsingItem(), "o dano não cancelou a recarga");
        a.assertValueEqual(balas(p) + "/" + polvora(p), "1/1", "balas/pólvora depois do dano");
        a.succeed();
    }

    // ------------------------------------------------------------ munição no triturador

    /** Um lingote de prata lunar no triturador dá 8 balas; tirar da saída dá a chave processado:triturador/bala_de_prata_lunar. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void lingoteDaOitoBalas(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Minerios.PRATA_LUNAR.lingote().get()), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou o lingote");
        var redes = GerenciadorRedes.de(a.getLevel());
        a.onEachTick(() -> {
            var rede = redes.rede(a.absolutePos(pos));
            if (rede != null) rede.adicionar(10 - rede.vapor());
        });
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(TrituradorBE.SAIDA);
            a.assertTrue(saida.is(Equipamentos.BALA_DE_PRATA_LUNAR.get()), "ainda triturando: " + saida);
            a.assertValueEqual(saida.getCount(), 8, "balas por lingote");
            ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
            TestesRpg.menu(a, p, pos).clicked(MaquinaProcessoBE.SAIDA, 0, ClickType.PICKUP, p);
            a.assertTrue(ProgressoJogador.de(p).chaves().contains("processado:triturador/bala_de_prata_lunar"), "chaves: " + ProgressoJogador.de(p).chaves());
        });
    }

    /** O cartucho (tier_minimo 2) não sai do triturador comum, só do médio. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void cartuchoSoNoTrituradorMedio(GameTestHelper a) {
        BlockPos comum = new BlockPos(1, 1, 1), medio = new BlockPos(7, 1, 7);
        a.setBlock(comum, Maquinas.TRITURADOR.get());
        a.setBlock(medio, Maquinas.TRITURADOR_MEDIO.get());
        TrituradorBE bc = a.getBlockEntity(comum), bm = a.getBlockEntity(medio);
        bc.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get()), false);
        bm.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Equipamentos.BALA_DE_PRATA_LUNAR.get()), false);
        a.assertFalse(bc.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador comum recusou a bala na entrada");
        var redes = GerenciadorRedes.de(a.getLevel());
        int[] comumTrabalhou = {0};
        a.onEachTick(() -> {
            var rc = redes.rede(a.absolutePos(comum));
            if (rc != null) rc.adicionar(5 * rc.volume() - rc.vapor()); // dentro da faixa do comum
            var rm = redes.rede(a.absolutePos(medio));
            if (rm != null) rm.adicionar(20 * rm.volume() - rm.vapor()); // dentro da faixa do médio
            comumTrabalhou[0] += bc.progresso() > 0 ? 1 : 0;
        });
        a.succeedWhen(() -> {
            a.assertTrue(bm.itens().getStackInSlot(TrituradorBE.SAIDA).is(Equipamentos.CARTUCHO_DE_VAPOR.get()), "o médio ainda não fez o cartucho");
            a.assertValueEqual(comumTrabalhou[0], 0, "ticks em que o triturador comum trabalhou na bala");
            a.assertTrue(bc.itens().getStackInSlot(TrituradorBE.SAIDA).isEmpty(), "o triturador comum fez o cartucho");
        });
    }

    /**
     * TASK-0101 (provisório, pergunta 7 do PLAN-0032 sem resposta): o rebite vira 2 balas de rebite só no triturador médio
     * ({@code tier_minimo} 2); o comum segue dando a pepita do PLAN-0028.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void rebiteViraBalaSoNoTrituradorMedio(GameTestHelper a) {
        BlockPos comum = new BlockPos(1, 1, 1), medio = new BlockPos(7, 1, 7);
        a.setBlock(comum, Maquinas.TRITURADOR.get());
        a.setBlock(medio, Maquinas.TRITURADOR_MEDIO.get());
        TrituradorBE bc = a.getBlockEntity(comum), bm = a.getBlockEntity(medio);
        bc.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.REBITE.get()), false);
        bm.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.REBITE.get()), false);
        var redes = GerenciadorRedes.de(a.getLevel());
        a.onEachTick(() -> {
            var rc = redes.rede(a.absolutePos(comum));
            if (rc != null) rc.adicionar(5 * rc.volume() - rc.vapor()); // dentro da faixa do comum
            var rm = redes.rede(a.absolutePos(medio));
            if (rm != null) rm.adicionar(20 * rm.volume() - rm.vapor()); // dentro da faixa do médio
        });
        a.succeedWhen(() -> {
            ItemStack sm = bm.itens().getStackInSlot(TrituradorBE.SAIDA), sc = bc.itens().getStackInSlot(TrituradorBE.SAIDA);
            a.assertTrue(sm.is(Equipamentos.BALA_DE_REBITE.get()) && sm.getCount() == 2, "o médio deu " + sm + ", esperadas 2 balas de rebite");
            a.assertTrue(sc.is(Items.IRON_NUGGET), "o comum deu " + sc + ", esperada a pepita de ferro");
        });
    }

    // ------------------------------------------------------------ Artilheiro

    /** recarga_arma no 2: a recarga do Artilheiro fica mais curta pela fração; no 1, a do data map. */
    @GameTest(template = "piso_3x3")
    public static void recargaArmaEncurtaNo2(GameTestHelper a) {
        ServerPlayer um = artilheiro(a, 1), dois = artilheiro(a, 2);
        int base = tipo(pistola()).recarga();
        double perk = ProgressoJogador.perk(dois, "recarga_arma");
        a.assertTrue(perk > 0 && ProgressoJogador.perk(um, "recarga_arma") == 0, "degrau do 2 sem recarga_arma no JSON");
        int esperado = (int) Math.round(base * (1 - perk));
        a.assertValueEqual(um.getMainHandItem().getUseDuration(um), base, "recarga no 1");
        a.assertValueEqual(dois.getMainHandItem().getUseDuration(dois), esperado, "recarga no 2");
        usar(a, dois);
        ticks(dois, esperado);
        a.assertTrue(ArmaDeFogo.carregada(dois.getMainHandItem()), "não carregou em " + esperado + " ticks no 2");
        a.succeed();
    }

    /** economia_municao no 3 (0,10): dez recargas seguidas gastam nove balas; a décima é grátis. */
    @GameTest(template = "piso_3x3", timeoutTicks = 100)
    public static void economiaMunicaoDecimaGratis(GameTestHelper a) {
        ServerPlayer p = artilheiro(a, 3);
        double perk = ProgressoJogador.perk(p, "economia_municao");
        a.assertTrue(Math.abs(perk - 0.1) < 1e-9, "economia_municao no 3 não é 0,10 no JSON: " + perk);
        int recarga = p.getMainHandItem().getUseDuration(p);
        int antes = balas(p);
        for (int i = 0; i < 10; i++) {
            p.getMainHandItem().remove(Componentes.CARREGADA.get());
            usar(a, p);
            ticks(p, recarga);
            a.assertTrue(ArmaDeFogo.carregada(p.getMainHandItem()), "a recarga " + (i + 1) + " não carregou");
        }
        a.assertValueEqual(antes - balas(p), 9, "balas gastas em dez recargas");
        a.succeed();
    }

    /** tombo_bala no 4: o mesmo tiro na cabeça acumula tombo × (1 + perk). */
    @GameTest(template = "piso_9x9")
    public static void tomboBalaAcumulaMaisNo4(GameTestHelper a) {
        ServerPlayer tres = artilheiro(a, 3), quatro = artilheiro(a, 4);
        tres.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        quatro.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        double perk = ProgressoJogador.perk(quatro, "tombo_bala");
        a.assertTrue(perk > 0 && ProgressoJogador.perk(tres, "tombo_bala") == 0, "degrau do 4 sem tombo_bala no JSON");
        Caldrax c3 = caldrax(a), c4 = caldrax(a);
        naCabeca(c3, ArmaDeFogo.fonte(tres), 10);
        naCabeca(c4, ArmaDeFogo.fonte(quatro), 10);
        double base = 10 * tipo(mosquete()).tombo();
        a.assertTrue(Math.abs(c3.acumuloTombo() - base) < 1e-6, "acúmulo no 3: " + c3.acumuloTombo() + ", esperado " + base);
        a.assertTrue(Math.abs(c4.acumuloTombo() - base * (1 + perk)) < 1e-6, "acúmulo no 4: " + c4.acumuloTombo() + ", esperado " + base * (1 + perk));
        c3.discard();
        c4.discard();
        a.succeed();
    }

    /** bala_perfurante no 6: +1 de corte; o mosquete passa a danificar a parte de dureza 3. */
    @GameTest(template = "piso_3x3")
    public static void balaPerfuranteNo6(GameTestHelper a) {
        ServerPlayer cinco = artilheiro(a, 5), seis = artilheiro(a, 6);
        cinco.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        seis.setItemInHand(InteractionHand.MAIN_HAND, mosquete());
        int corte = tipo(mosquete()).corte();
        a.assertValueEqual(Monstro.golpe(ArmaDeFogo.fonte(cinco), 10).corte(), corte, "corte no 5");
        a.assertValueEqual(Monstro.golpe(ArmaDeFogo.fonte(seis), 10).corte(), corte + 1, "corte no 6");
        a.assertValueEqual(new Parte("x", 100, corte + 1, false, 3).receber(Monstro.golpe(ArmaDeFogo.fonte(seis), 10)), Parte.Resultado.DANO,
                "parte de dureza " + (corte + 1) + " no 6");
        a.succeed();
    }

    /** recarga_rolando no 10: esquivar não cancela a recarga; no 9, cancela. */
    @GameTest(template = "piso_9x9")
    public static void recargaRolandoNo10(GameTestHelper a) {
        ServerPlayer nove = artilheiro(a, 9), dez = artilheiro(a, 10);
        for (ServerPlayer p : List.of(nove, dez)) {
            usar(a, p);
            ticks(p, 3);
            a.assertTrue(Esquiva.tentar(p, 1, 0), "a esquiva foi recusada");
        }
        a.assertFalse(nove.isUsingItem(), "no 9 a esquiva não cancelou a recarga");
        a.assertTrue(dez.isUsingItem(), "no 10 a esquiva cancelou a recarga");
        int resto = dez.getMainHandItem().getUseDuration(dez) - 3;
        ticks(dez, resto);
        a.assertTrue(ArmaDeFogo.carregada(dez.getMainHandItem()), "no 10 a recarga não terminou depois da esquiva");
        a.succeed();
    }

    /** Quem já joga: com a secundária vazia, escolhe o Artilheiro; com as duas cheias, é recusado e nada muda. */
    @GameTest(template = "piso_3x3")
    public static void artilheiroSoEmVagaVazia(GameTestHelper a) {
        ServerPlayer vazia = Jogadores.sobrevivencia(a, 0.5, 0.5), cheia = Jogadores.sobrevivencia(a, 2.5, 2.5);
        vazia.setData(ProgressoJogador.TIPO, new ProgressoJogador(100, List.of(), "cacador", "", true));
        var cheio = new ProgressoJogador(100, List.of(), "cacador", "engenheiro", true);
        cheia.setData(ProgressoJogador.TIPO, cheio);
        a.assertTrue(ProgressoJogador.escolher(vazia, ProgressoJogador.SECUNDARIA, "artilheiro"), "a secundária vazia recusou o Artilheiro");
        a.assertValueEqual(ProgressoJogador.de(vazia).secundaria(), "artilheiro", "secundária");
        a.assertFalse(ProgressoJogador.escolher(cheia, ProgressoJogador.SECUNDARIA, "artilheiro"), "a secundária cheia aceitou o Artilheiro");
        a.assertFalse(ProgressoJogador.escolher(cheia, ProgressoJogador.PRINCIPAL, "artilheiro"), "a principal cheia aceitou o Artilheiro");
        a.assertValueEqual(ProgressoJogador.de(cheia), cheio, "progresso de quem tem as duas vagas");
        a.succeed();
    }
}
