package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.covil.EstruturaCovil;
import io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.entidade.Colosso;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Colosso de fornalha (PLAN-0033). Arena 9×9; o Colosso no centro olha para +Z (sul): "frente f" é z = 4,5 + f e "direita
 * d" é x = 4,5 − d (o braço-pistão fica em −X). Os testes de reforço chamam soldados a {@code reforco_distancia} do centro,
 * fora da arena: ficam em lotes próprios e desligam a IA dos soldados na hora.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesColosso {
    private TestesColosso() {}

    private static final String LOTE_REFORCO = "vaporescama_colosso_reforco", LOTE_TETO = "vaporescama_colosso_teto",
            LOTE_ESCALA = "vaporescama_colosso_escala", LOTE_FABRICA = "vaporescama_colosso_fabrica";

    @BeforeBatch(batch = LOTE_REFORCO)
    public static void antesReforco(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_REFORCO)
    public static void depoisReforco(ServerLevel n) { Jogadores.nenhum(n); }
    @BeforeBatch(batch = LOTE_TETO)
    public static void antesTeto(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_TETO)
    public static void depoisTeto(ServerLevel n) { Jogadores.nenhum(n); }
    @BeforeBatch(batch = LOTE_ESCALA)
    public static void antesEscala(ServerLevel n) { Jogadores.nenhum(n); }
    @AfterBatch(batch = LOTE_ESCALA)
    public static void depoisEscala(ServerLevel n) { Jogadores.nenhum(n); }

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(Colosso.ID).orElseThrow();
    }

    /** Limpa a arena até 9 de altura (o que outros testes deixam acima do piso fica) e cria o Colosso sem IA. */
    private static Colosso semAjuste(GameTestHelper a) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 9, 8))) {
            a.setBlock(pos, Blocks.AIR);
        }
        Colosso c = a.spawn(VaporEscama.COLOSSO.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true); // o teste conduz a luta
        c.mirar(0);
        return c;
    }

    /** Colosso com a vida base do JSON (os jogadores simulados de outros testes inflariam a vida em grupo) e as caixas postas. */
    static Colosso colosso(GameTestHelper a) {
        Colosso c = semAjuste(a);
        var d = dados();
        c.ataqueEfetivo("pisao"); // aplica os dados, como o primeiro tick
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(d.vida());
        c.setHealth((float) d.vida());
        c.aiStep(); // posiciona as caixas
        return c;
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        return TestesAranha.jogador(a, x, z);
    }

    private static DamageSource deJogador(GameTestHelper a, Player p) {
        return a.getLevel().damageSources().playerAttack(p);
    }

    private static ServerPlayer comArma(GameTestHelper a, ItemStack arma) {
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    /** Machado de prata lunar: corte 3 (PLAN-0031), o único que corta a porta. */
    private static ItemStack corteTres() {
        return new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get());
    }

    /** Golpes de {@code dano} na parte, em ticks diferentes, até quebrar ou {@code max}; devolve quantos deu. */
    private static int golpes(Colosso c, String parte, DamageSource fonte, float dano, int max) {
        int n = 0;
        while (!c.quebrada(parte) && n < max) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(parte), fonte, dano);
            n++;
        }
        return n;
    }

    private static boolean caido(Colosso c) {
        return c.maquina().estado() == MaquinaEstadosChefe.Estado.TOMBO;
    }

    private static void avancar(Colosso c, int ticks) {
        for (int i = 0; i < ticks; i++) {
            c.maquina().tick(); // a IA está desligada: o teste avança a máquina
        }
        c.aiStep();
    }

    // ---------------------------------------------------------------- partes (Fase 2)

    /** Porta fechada (ocioso): até o corte 3 ricocheteia, a parte não perde vida e o corpo leva a fração. */
    @GameTest(template = "piso_9x9")
    public static void portaFechadaRicocheteia(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer p = comArma(a, corteTres());
        double porta = c.parte(Colosso.PORTA).vida();
        float corpo = c.getHealth();
        c.hurtParte(c.parteEntidade(Colosso.PORTA), deJogador(a, p), 10);
        a.assertValueEqual(c.parte(Colosso.PORTA).vida(), porta, "vida da porta fechada depois do golpe de corte 3");
        float esperado = corpo - (float) Regras.ricochete(10, dados().numero("fracao_ricochete"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "corpo " + c.getHealth() + ", esperado " + esperado);
        a.succeed();
    }

    /** No aviso do sopro a porta abre: o corte 3 tira vida dela; a lâmina de chifre (corte 2) ricocheteia na dureza 3. */
    @GameTest(template = "piso_9x9")
    public static void portaAbertaNoSopro(GameTestHelper a) {
        Colosso c = colosso(a);
        c.iniciar(dados().ataques().get("sopro"));
        c.aiStep();
        a.assertTrue(c.portaAberta(), "a porta não abriu no aviso do sopro");
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        double porta = c.parte(Colosso.PORTA).vida();
        c.hurtParte(c.parteEntidade(Colosso.PORTA), deJogador(a, p), 10);
        a.assertValueEqual(c.parte(Colosso.PORTA).vida(), porta, "a lâmina de corte 2 tirou vida da porta de dureza 3");
        p.setItemInHand(InteractionHand.MAIN_HAND, corteTres());
        c.invulnerableTime = 0;
        c.hurtParte(c.parteEntidade(Colosso.PORTA), deJogador(a, p), 10);
        a.assertTrue(c.parte(Colosso.PORTA).vida() < porta, "a porta aberta não perdeu vida com o corte 3");
        a.succeed();
    }

    /** Dano acumulado nas pernas ({@code tombo_dano_pernas}), mesmo com a espada de ferro: ajoelha e a porta abre. */
    @GameTest(template = "piso_9x9")
    public static void tomboPelasPernas(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer p = comArma(a, new ItemStack(Items.IRON_SWORD));
        int max = (int) Math.ceil(dados().numero("tombo_dano_pernas") / 10) + 1;
        for (int i = 0; i < max && !caido(c); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(Colosso.PERNAS), deJogador(a, p), 10);
        }
        a.assertTrue(caido(c), "dano acumulado nas pernas não derrubou");
        a.assertTrue(c.portaAberta(), "de joelhos a porta não abriu");
        a.succeed();
    }

    /** Só golpe de jogador quebra parte (invariante 5): o soldado do reforço não quebra o braço. */
    @GameTest(template = "piso_9x9")
    public static void soldadoNaoQuebraParte(GameTestHelper a) {
        Colosso c = colosso(a);
        SoldadoAutomato s = a.spawn(Mobs.SOLDADO_AUTOMATO.get(), new Vec3(1.5, 1, 1.5));
        s.setNoAi(true);
        golpes(c, Colosso.BRACO, a.getLevel().damageSources().mobAttack(s), 100, 10);
        a.assertFalse(c.quebrada(Colosso.BRACO), "o soldado quebrou o braço");
        s.discard();
        a.succeed();
    }

    /** Primeira caixa que um raio do olho até {@code alvo} atravessa, entre o corpo e as caixas, e a que distância. */
    private static String primeiraAtingida(Colosso c, Vec3 olho, Vec3 alvo, double[] distancia) {
        var caixas = new LinkedHashMap<String, AABB>();
        caixas.put("corpo", c.getBoundingBox());
        for (String n : List.of(Colosso.PERNAS, Colosso.BRACO, Colosso.PORTA)) {
            caixas.put(n, c.parteEntidade(n).getBoundingBox());
        }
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

    /** De onde (graus e distância do centro) o jogador no chão alcança a parte ({@code entity_interaction_range} 3); nulo se de nenhum. */
    private static String deOndeAlcanca(Colosso c, String parte) {
        Vec3 v = c.parteEntidade(parte).getBoundingBox().getCenter();
        double[] dist = new double[1];
        for (double r : new double[] {2.4, 2.8, 3.2, 3.6, 4.0, 4.5}) {
            for (int graus = 0; graus < 360; graus += 15) {
                double ang = Math.toRadians(graus);
                Vec3 olho = c.position().add(Math.sin(ang) * r, 1.62, Math.cos(ang) * r);
                if (parte.equals(primeiraAtingida(c, olho, v, dist)) && dist[0] <= 3.0) {
                    return graus + "° a " + r + " (" + parte + " em " + c.parteEntidade(parte).getBoundingBox() + ")";
                }
            }
        }
        return null;
    }

    /**
     * O primeiro monstro alto: de pé, braço e porta ficam fora do alcance do chão. A janela se fabrica (tombo: os dois
     * descem) ou se espera (sopro: a porta desce; recuperação do soco: o braço cravado no chão).
     */
    @GameTest(template = "piso_9x9")
    public static void bracoEPortaSoAoAlcanceNasJanelas(GameTestHelper a) {
        Colosso c = colosso(a);
        var d = dados();
        String braco = deOndeAlcanca(c, Colosso.BRACO), porta = deOndeAlcanca(c, Colosso.PORTA);
        a.assertTrue(braco == null && porta == null, "de pé se alcança do chão: braço " + braco + ", porta " + porta);
        c.iniciar(d.ataques().get("sopro"));
        c.aiStep();
        a.assertTrue(deOndeAlcanca(c, Colosso.PORTA) != null, "no sopro a porta não se alcança");
        c.maquina().tombar(60);
        c.aiStep();
        a.assertTrue(deOndeAlcanca(c, Colosso.PORTA) != null, "no tombo a porta não se alcança");
        a.assertTrue(deOndeAlcanca(c, Colosso.BRACO) != null, "no tombo o braço não se alcança");
        avancar(c, 60);
        RegistroAtaque soco = d.ataques().get("soco_pistao");
        c.iniciar(soco);
        avancar(c, soco.aviso() + soco.golpe());
        a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.RECUPERACAO, "estado " + c.maquina().estado() + ", esperada a recuperação do soco");
        a.assertTrue(deOndeAlcanca(c, Colosso.BRACO) != null, "na recuperação do soco o braço cravado não se alcança");
        a.succeed();
    }

    /** Porta quebrada: o núcleo fica exposto e golpe de jogador no peito vale {@code nucleo_exposto_fator}; na perna, não. */
    @GameTest(template = "piso_9x9")
    public static void nucleoExpostoValeMais(GameTestHelper a) {
        Colosso c = colosso(a);
        var d = dados();
        a.assertTrue(d.numero("nucleo_exposto_fator") > 1, "nucleo_exposto_fator até 1: o teste não prova nada");
        ServerPlayer p = comArma(a, corteTres());
        c.maquina().tombar(200);
        c.aiStep();
        golpes(c, Colosso.PORTA, deJogador(a, p), 100, 10);
        a.assertTrue(c.quebrada(Colosso.PORTA), "a porta não quebrou");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        c.invulnerableTime = 0;
        float antes = c.getHealth();
        c.hurtParte(c.parteEntidade(Colosso.PORTA), deJogador(a, p), 10);
        float noPeito = antes - c.getHealth();
        c.invulnerableTime = 0;
        antes = c.getHealth();
        c.hurtParte(c.parteEntidade(Colosso.PERNAS), deJogador(a, p), 10);
        float naPerna = antes - c.getHealth();
        a.assertTrue(Math.abs(noPeito - 10 * d.numero("nucleo_exposto_fator")) < 1e-3, "no peito tirou " + noPeito);
        a.assertTrue(Math.abs(naPerna - 10) < 1e-3, "na perna tirou " + naPerna);
        a.succeed();
    }

    // ---------------------------------------------------------------- ataques e mudanças por parte (Fases 1 e 2)

    /** Braço quebrado: o soco vira golpe de toco, que não chega a 4 blocos e não é pesado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void bracoQuebradoMudaOSoco(GameTestHelper a) {
        Colosso c = colosso(a);
        // quem bate fica fora do alcance dos golpes; "depois" espera atrás e entra na linha só para o segundo soco
        ServerPlayer antes = jogador(a, 4.5, 8.5), depois = jogador(a, 4.5, 0.5), batedor = jogador(a, 8.5, 0.5);
        batedor.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("soco_pistao"), dados());
            a.assertTrue(antes.getHealth() < antes.getMaxHealth(), "o soco inteiro não chegou a 4 blocos: o teste não prova nada");
            golpes(c, Colosso.BRACO, deJogador(a, batedor), 100, 20);
            a.assertTrue(c.quebrada(Colosso.BRACO), "o martelo não quebrou o braço");
            RegistroAtaque toco = c.ataqueEfetivo("soco_pistao");
            a.assertFalse(toco.pesado(), "o soco de toco ainda é pesado");
            a.assertValueEqual(toco.dano(), dados().numero("soco_toco_dano"), "dano do soco de toco");
            depois.moveTo(a.absoluteVec(new Vec3(4.5, 1, 8.5)));
            c.aplicarGolpe(toco, dados());
            a.assertTrue(depois.getHealth() == depois.getMaxHealth(), "o soco de toco chegou a 4 blocos");
            a.succeed();
        });
    }

    /** Varredura: quem cola (dentro do raio interno) não leva; de lado leva. Sem o braço o arco fecha e o lado escapa. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void varreduraPoupaQuemColaEFechaSemBraco(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer colado = jogador(a, 4.5, 7.0), frente = jogador(a, 4.5, 8.5), lado = jogador(a, 0.5, 4.5),
                ladoDepois = jogador(a, 4.5, -3.5), batedor = jogador(a, 4.5, -4.5);
        batedor.setItemInHand(InteractionHand.MAIN_HAND, TestesMontagem.marteloMontado());
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("varredura"), dados());
            a.assertTrue(colado.getHealth() == colado.getMaxHealth(), "quem colou nas pernas levou a varredura");
            a.assertTrue(frente.getHealth() < frente.getMaxHealth(), "quem estava na frente não levou a varredura");
            a.assertTrue(lado.getHealth() < lado.getMaxHealth(), "quem estava ao lado não levou a varredura inteira");
            golpes(c, Colosso.BRACO, deJogador(a, batedor), 100, 20);
            a.assertTrue(c.quebrada(Colosso.BRACO), "o martelo não quebrou o braço");
            ladoDepois.moveTo(a.absoluteVec(new Vec3(0.5, 1, 4.5)));
            c.aplicarGolpe(c.ataqueEfetivo("varredura"), dados());
            a.assertTrue(ladoDepois.getHealth() == ladoDepois.getMaxHealth(), "sem o braço a varredura ainda pegou o lado");
            a.succeed();
        });
    }

    /** Pisão: castigo de quem acampa nas pernas; a 6 blocos não pega. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void pisaoPegaPertoENaoLonge(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer perto = jogador(a, 4.5, 7.0), longe = jogador(a, 4.5, 10.5);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("pisao"), dados());
            a.assertTrue(perto.getHealth() < perto.getMaxHealth(), "quem estava nas pernas não levou o pisão");
            a.assertTrue(longe.getHealth() == longe.getMaxHealth(), "quem estava a 6 blocos levou o pisão");
            a.succeed();
        });
    }

    /** Sopro: dano de vapor a 8 blocos; sem a porta perde pressão (sopro_alcance_sem_porta) e não chega mais lá. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void soproEVaporEPerdePressaoSemPorta(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer antes = jogador(a, 4.5, 12.5), depois = jogador(a, 4.5, -3.5), batedor = jogador(a, 4.5, -4.5);
        batedor.setItemInHand(InteractionHand.MAIN_HAND, corteTres());
        a.assertTrue(dados().numero("sopro_alcance_sem_porta") < 8, "sopro_alcance_sem_porta chega a 8: o teste não prova nada");
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("sopro"), dados());
            a.assertTrue(antes.getHealth() < antes.getMaxHealth(), "o sopro não chegou a 8 blocos");
            DamageSource fonte = antes.getLastDamageSource();
            a.assertTrue(fonte != null && fonte.is(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR),
                    "o sopro não foi dano de vapor: " + (fonte == null ? "nenhum" : fonte.typeHolder()));
            c.iniciar(dados().ataques().get("sopro"));
            c.aiStep();
            golpes(c, Colosso.PORTA, deJogador(a, batedor), 100, 20);
            a.assertTrue(c.quebrada(Colosso.PORTA), "a porta não quebrou no sopro");
            depois.moveTo(a.absoluteVec(new Vec3(4.5, 1, 12.5)));
            c.aplicarGolpe(c.ataqueEfetivo("sopro"), dados());
            a.assertTrue(depois.getHealth() == depois.getMaxHealth(), "sem a porta o sopro ainda chegou a 8 blocos");
            a.succeed();
        });
    }

    /** Nos últimos soco_travar_aviso ticks a mira congela: o passo lateral depois da trava escapa do soco. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void socoTravadoDeixaEscaparDeLado(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        var d = dados();
        RegistroAtaque soco = d.ataques().get("soco_pistao");
        int trava = (int) d.numero("soco_travar_aviso");
        a.assertTrue(trava > 0 && trava < soco.aviso(), "soco_travar_aviso fora do aviso: o teste não prova nada");
        a.runAfterDelay(70, () -> {
            c.hurt(deJogador(a, p), 1); // o maior dano recente: é o alvo
            c.invulnerableTime = 0;
            c.setNoAi(false);
            c.iniciar(soco);
        });
        a.runAfterDelay(70 + soco.aviso() - trava + 1, () -> p.moveTo(a.absoluteVec(new Vec3(7.5, 1, 8.5))));
        a.runAfterDelay(70 + soco.aviso() + soco.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "o passo lateral depois da trava levou o soco");
            c.discard();
            a.succeed();
        });
    }

    // ---------------------------------------------------------------- respostas e base de chefão

    /** Jogador numa torre de 6: a resposta "no alto" é o sopro erguido, que o pega lá em cima. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void alvoNoAltoLevaOSoproErguido(GameTestHelper a) {
        Colosso c = colosso(a);
        for (int y = 1; y <= 6; y++) {
            a.setBlock(new BlockPos(4, y, 8), Blocks.STONE);
        }
        ServerPlayer p = jogador(a, 4.5, 8.5);
        p.moveTo(a.absoluteVec(new Vec3(4.5, 7, 8.5)));
        a.runAfterDelay(70, () -> {
            RegistroAtaque resposta = c.respostaPara(p, dados());
            a.assertTrue(resposta != null && resposta.nome().equals("sopro"), "no alto devia vir o sopro: " + resposta);
            c.aplicarGolpe(resposta, dados());
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o sopro erguido não pegou quem está na torre");
            for (int y = 1; y <= 6; y++) {
                a.setBlock(new BlockPos(4, y, 8), Blocks.AIR); // o próximo teste no lugar não herda a torre
            }
            a.succeed();
        });
    }

    /** Contra alvo entocado, o soco abre caminho: ardósia (dureza 3, entocado_dureza_max) cai, obsidiana segura. */
    @GameTest(template = "piso_9x9")
    public static void entocadoSocoQuebraArdosiaENaoObsidiana(GameTestHelper a) {
        Colosso c = colosso(a); // olha para +Z; a caixa vai de z 2,5 a 6,5, a frente até 7,5
        BlockPos ardosia = new BlockPos(4, 1, 7), obsidiana = new BlockPos(4, 2, 7);
        a.setBlock(ardosia, Blocks.DEEPSLATE);
        a.setBlock(obsidiana, Blocks.OBSIDIAN);
        c.quebrarAFrente(dados());
        a.assertBlockPresent(Blocks.AIR, ardosia);
        a.assertBlockPresent(Blocks.OBSIDIAN, obsidiana);
        a.setBlock(obsidiana, Blocks.AIR);
        a.succeed();
    }

    /** Ninguém perto por longe_ticks: cura longe_cura, volta ao centro e dispensa os soldados que chamou. */
    @GameTest(template = "piso_9x9", batch = LOTE_REFORCO)
    public static void alvoLongeCuraVoltaEDispensaOReforco(GameTestHelper a) {
        Colosso c = colosso(a);
        var d = dados();
        BlockPos centro = c.centro();
        List<SoldadoAutomato> soldados = c.chamarReforco(d);
        soldados.forEach(s -> s.setNoAi(true));
        a.assertTrue(!soldados.isEmpty(), "nenhum soldado veio: o teste não prova a dispensa");
        c.setHealth(c.getMaxHealth() / 2);
        c.teleportTo(c.getX() + 2, c.getY(), c.getZ() + 2);
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("longe_ticks"); i++) {
            c.respostaLonge(d, 30);
        }
        float esperado = antes + (float) (c.getMaxHealth() * d.numero("longe_cura"));
        a.assertTrue(c.getHealth() > antes && Math.abs(c.getHealth() - esperado) < 1e-3, "vida " + c.getHealth() + ", esperada " + esperado);
        a.assertTrue(c.blockPosition().equals(centro), "não voltou ao centro: " + c.blockPosition() + " ≠ " + centro);
        a.assertTrue(soldados.stream().allMatch(Entity::isRemoved), "voltou ao centro e os soldados ficaram");
        c.discard();
        a.succeed();
    }

    /**
     * Imune a fogo, sem chama desenhada: é uma fornalha (lição da aranha). A lâmina de chifre ({@code incendiar}) não o
     * acende e fogo aplicado não tira vida.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void imuneAFogo(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        p.attack(c);
        a.assertFalse(c.isOnFire(), "a lâmina de chifre acendeu o colosso");
        c.igniteForSeconds(8);
        float vida = c.getHealth();
        a.runAfterDelay(60, () -> {
            a.assertFalse(c.isOnFire(), "o colosso ficou em chamas");
            a.assertFalse(c.displayFireAnimation(), "o colosso desenha chama");
            a.assertTrue(c.getHealth() == vida, "o fogo tirou vida: " + vida + " -> " + c.getHealth());
            a.succeed();
        });
    }

    /** Cinco jogadores: a vida escala pelo grupo e passa de 1024 (resposta do Dyego no PLAN-0024); as partes escalam junto. */
    @GameTest(template = "piso_9x9", batch = LOTE_ESCALA)
    public static void vidaEscalaComCincoJogadores(GameTestHelper a) {
        for (int i = 0; i < 5; i++) {
            Jogadores.sobrevivencia(a, 0.5 + i * 1.5, 0.5);
        }
        Colosso c = semAjuste(a);
        var d = dados();
        c.ataqueEfetivo("pisao");
        double esperada = Regras.vidaParaJogadores(d.vida(), 5, d.numero("fator_por_jogador"));
        a.assertTrue(esperada > 1024, "a vida de 5 jogadores não passa de 1024: o teste não prova o teto");
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        double fator = c.getMaxHealth() / d.vida();
        a.assertTrue(Math.abs(c.parte(Colosso.PORTA).vidaMaxima() - d.partes().get(Colosso.PORTA).vida() * fator) < 1e-3,
                "a porta não escalou pelo fator " + fator);
        c.discard();
        a.succeed();
    }

    /** /vaporescama arena colosso faz nascer o Colosso, e o covil é dele. */
    @GameTest(template = "piso_9x9")
    public static void arenaNasceOColosso(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 0, 4));
        var c = ArenaTeste.construir(a.getLevel(), centro, 3, Colosso.ID);
        var registro = io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(a.getLevel());
        try {
            a.assertTrue(c instanceof Colosso, "nasceu " + c.getType() + " na arena do colosso");
            a.assertValueEqual(registro.de(centro.above()).orElseThrow().chefe, Colosso.ID, "chefão do covil");
        } finally {
            registro.remover(centro.above());
            c.discard();
        }
        a.succeed();
    }

    // ---------------------------------------------------------------- linha de montagem (Fase 2, passo 2)

    /** Com a IA, a 59% da vida ele para tudo e chama a linha de montagem: nascem {@code reforco_quantidade} soldados. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE_REFORCO)
    public static void linhaDeMontagemAbaixoDoLimiar(GameTestHelper a) {
        Colosso c = colosso(a);
        ServerPlayer p = jogador(a, 4.5, 8.5);
        var d = dados();
        RegistroAtaque linha = d.ataques().get("linha_de_montagem");
        a.runAfterDelay(70, () -> {
            c.setHealth((float) (c.getMaxHealth() * (d.numero("reforco_vida_1") - 0.01)));
            c.hurt(deJogador(a, p), 1);
            c.invulnerableTime = 0;
            c.setNoAi(false);
        });
        a.runAfterDelay(70 + linha.aviso() + 3, () -> {
            var soldados = c.soldados();
            soldados.forEach(s -> s.setNoAi(true));
            a.assertValueEqual(soldados.size(), (int) d.numero("reforco_quantidade"), "soldados a 59% da vida");
            c.discard();
            a.assertTrue(soldados.stream().allMatch(Entity::isRemoved), "o colosso saiu e os soldados ficaram");
            a.succeed();
        });
    }

    /** O colosso morre com soldados vivos: nenhum soldado dele resta. */
    @GameTest(template = "piso_9x9", batch = LOTE_REFORCO)
    public static void reforcoSomeNaMorte(GameTestHelper a) {
        Colosso c = colosso(a);
        List<SoldadoAutomato> soldados = c.chamarReforco(dados());
        soldados.forEach(s -> s.setNoAi(true));
        a.assertTrue(!soldados.isEmpty(), "nenhum soldado veio: o teste não prova nada");
        c.die(a.getLevel().damageSources().generic());
        a.assertTrue(soldados.stream().allMatch(Entity::isRemoved), "o colosso morreu e os soldados ficaram");
        a.succeed();
    }

    /**
     * Três jogadores: cada chamada traz {@code reforco_quantidade} + {@code reforco_por_jogador} × 2; um limiar a 59% e
     * outro a 29%, e nunca mais de {@code reforco_teto} vivos.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_TETO)
    public static void reforcoComTeto(GameTestHelper a) {
        for (int i = 0; i < 3; i++) {
            Jogadores.sobrevivencia(a, 0.5 + i * 1.5, 0.5);
        }
        Colosso c = colosso(a);
        var d = dados();
        int pedidos = (int) d.numero("reforco_quantidade") + 2 * (int) d.numero("reforco_por_jogador"), teto = (int) d.numero("reforco_teto");
        a.assertTrue(pedidos < teto && 2 * pedidos > teto, "teto fora de alcance de duas chamadas: o teste não prova o teto");
        c.setHealth((float) (c.getMaxHealth() * (d.numero("reforco_vida_1") - 0.01)));
        a.assertValueEqual(c.reforcosDevidos(d), 1, "limiares a 59%");
        List<SoldadoAutomato> todos = new ArrayList<>(c.chamarReforco(d));
        todos.forEach(s -> s.setNoAi(true));
        a.assertValueEqual(todos.size(), pedidos, "soldados na primeira chamada");
        c.setHealth((float) (c.getMaxHealth() * (d.numero("reforco_vida_2") - 0.01)));
        a.assertValueEqual(c.reforcosDevidos(d), 2, "limiares a 29%");
        var segunda = c.chamarReforco(d);
        segunda.forEach(s -> s.setNoAi(true));
        todos.addAll(segunda);
        a.assertValueEqual(c.soldados().size(), teto, "soldados vivos depois da segunda chamada");
        a.assertValueEqual(c.chamarReforco(d).size(), 0, "soldados além do teto");
        c.discard();
        a.assertTrue(todos.stream().allMatch(Entity::isRemoved), "o colosso saiu e os soldados ficaram");
        a.succeed();
    }

    // ---------------------------------------------------------------- drops (Fase 3)

    private static int noChao(GameTestHelper a, Entity perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, perto.getBoundingBox().inflate(6), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** O martelo quebra o braço: cai {@code bracos_quebra_braco} braço-pistão, e nenhuma porta. */
    @GameTest(template = "piso_9x9")
    public static void bracoQuebradoSoltaOBraco(GameTestHelper a) {
        Colosso c = colosso(a);
        int n = (int) dados().numero("bracos_quebra_braco");
        a.assertTrue(n > 0, "bracos_quebra_braco 0 no JSON: o teste não prova nada");
        golpes(c, Colosso.BRACO, deJogador(a, comArma(a, TestesMontagem.marteloMontado())), 100, 20);
        a.assertTrue(c.quebrada(Colosso.BRACO), "o martelo não quebrou o braço");
        a.assertValueEqual(noChao(a, c, VaporEscama.BRACO_PISTAO.get()), n, "braços no chão");
        a.assertValueEqual(noChao(a, c, VaporEscama.PORTA_DA_FORNALHA.get()), 0, "porta sem quebrar a porta");
        c.discard();
        a.succeed();
    }

    /** O corte 3 quebra a porta aberta: cai {@code portas_quebra_porta} porta. */
    @GameTest(template = "piso_9x9")
    public static void portaQuebradaSoltaAPorta(GameTestHelper a) {
        Colosso c = colosso(a);
        int n = (int) dados().numero("portas_quebra_porta");
        a.assertTrue(n > 0, "portas_quebra_porta 0 no JSON: o teste não prova nada");
        c.maquina().tombar(200);
        c.aiStep();
        golpes(c, Colosso.PORTA, deJogador(a, comArma(a, corteTres())), 100, 20);
        a.assertTrue(c.quebrada(Colosso.PORTA), "o corte 3 não quebrou a porta aberta");
        a.assertValueEqual(noChao(a, c, VaporEscama.PORTA_DA_FORNALHA.get()), n, "portas no chão");
        c.discard();
        a.succeed();
    }

    /** Golpe de 1,5 × a contribuição mínima (abaixo do teto de chefão): quem bateu fica elegível. */
    private static void contribuir(GameTestHelper a, Colosso c, ServerPlayer p) {
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        c.invulnerableTime = 0;
        c.hurt(a.getLevel().damageSources().playerAttack(p), (float) (c.getMaxHealth() * minima * 1.5));
        a.assertTrue(Regras.contribuiu(c.danoTotal(p.getUUID()), c.getMaxHealth(), minima), "o golpe não passou da contribuição mínima");
    }

    private static void matar(GameTestHelper a, ServerPlayer... quem) {
        Colosso c = colosso(a);
        for (ServerPlayer p : quem) {
            contribuir(a, c, p);
        }
        c.die(a.getLevel().damageSources().generic());
    }

    /** Cada jogador que contribuiu recebe a própria carcaça; o primeiro núcleo vem uma vez só, por jogador. */
    @GameTest(template = "piso_9x9")
    public static void carcacaPorJogadorENucleoNaPrimeiraMorte(GameTestHelper a) {
        ServerPlayer p1 = jogador(a, 1.5, 8), p2 = jogador(a, 7.5, 8);
        int nucleos = (int) dados().numero("nucleo_primeira_morte");
        a.assertTrue(nucleos > 0, "nucleo_primeira_morte 0 no JSON: o teste não prova nada");
        matar(a, p1, p2);
        matar(a, p1);
        a.assertValueEqual(p1.getInventory().countItem(VaporEscama.CARCACA_DE_COLOSSO.get()), 2, "carcaças de quem matou duas vezes");
        a.assertValueEqual(p2.getInventory().countItem(VaporEscama.CARCACA_DE_COLOSSO.get()), 1, "carcaças de quem matou uma vez");
        a.assertValueEqual(p1.getInventory().countItem(VaporEscama.NUCLEO_DA_FORNALHA.get()), nucleos, "núcleos depois da segunda morte");
        a.assertValueEqual(p2.getInventory().countItem(VaporEscama.NUCLEO_DA_FORNALHA.get()), nucleos, "núcleos do segundo jogador");
        a.assertTrue(MarcaGlandula.recebeu(p1, Colosso.MARCA_NUCLEO), "a marca do núcleo não ficou");
        a.succeed();
    }

    private static final BlockPos MAQUINA = new BlockPos(1, 1, 1);

    /** A carcaça na bancada do tier 1 com vapor rende o núcleo e três escórias. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaRendeNucleoEEscoria(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(VaporEscama.CARCACA_DE_COLOSSO.get()), false);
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
            a.assertValueEqual(conta.applyAsInt(VaporEscama.NUCLEO_DA_FORNALHA.get()), 1, "núcleos");
            a.assertValueEqual(conta.applyAsInt(VaporEscama.ESCORIA_DE_FORNALHA.get()), 3, "escórias");
        });
    }

    /** Duas escórias no triturador viram a isca do colosso. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDoColosso(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(VaporEscama.ESCORIA_DE_FORNALHA.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou a escória");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(VaporEscama.ISCA_DE_COLOSSO.get()), "sem isca na saída");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "sobrou escória");
        });
    }

    // ---------------------------------------------------------------- covil (Fase 3)

    /**
     * A fábrica do JSON montada chunk a chunk, como a geração, longe da grade e no ar (a fundação desce até o chão): piso
     * de tijolo com fundação, ar no meio até a altura do JSON, a entrada ao sul aberta, uma esteira de trilho a
     * {@code reforco_distancia} do centro em cada lado (de onde saem os soldados), e o núcleo com o colosso.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_FABRICA)
    public static void fabricaGeraPisoEsteirasENucleo(GameTestHelper a) {
        var nivel = a.getLevel();
        var e = (EstruturaCovil) nivel.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_colosso"));
        a.assertTrue(e != null, "estrutura covil_colosso não carregou");
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 20, -20_000);
        BlockPos c = new BlockPos((o.getX() >> 4 << 4) + 8, o.getY(), (o.getZ() >> 4 << 4) + 8);
        StructurePiece peca = e.peca(new BlockPos(c.getX(), -60, c.getZ()), c.getY(), (x, z) -> c.getY());
        BoundingBox caixa = peca.getBoundingBox();
        try {
            for (int cx = caixa.minX() >> 4; cx <= caixa.maxX() >> 4; cx++) {
                for (int cz = caixa.minZ() >> 4; cz <= caixa.maxZ() >> 4; cz++) {
                    var chunk = new ChunkPos(cx, cz);
                    var doChunk = new BoundingBox(Math.max(caixa.minX(), chunk.getMinBlockX()), caixa.minY(), Math.max(caixa.minZ(), chunk.getMinBlockZ()),
                            Math.min(caixa.maxX(), chunk.getMaxBlockX()), caixa.maxY(), Math.min(caixa.maxZ(), chunk.getMaxBlockZ()));
                    peca.postProcess(nivel, nivel.structureManager(), nivel.getChunkSource().getGenerator(), nivel.getRandom(), doChunk, chunk, c);
                }
            }
            int cy = c.getY(), r = e.raio, esteira = (int) dados().numero("reforco_distancia");
            a.assertValueEqual(e.distancia, esteira, "esteira da fábrica (distancia_respiradouros) e reforco_distancia do colosso");
            List<String> erros = new ArrayList<>();
            for (int x = c.getX() - 5; x <= c.getX() + 5; x++) for (int z = c.getZ() - 5; z <= c.getZ() + 5; z++) {
                for (int y = cy + 1; y <= cy + e.altura; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!nivel.getBlockState(p).getCollisionShape(nivel, p).isEmpty() && erros.size() < 5) erros.add("meio " + p.subtract(c) + ": " + nivel.getBlockState(p));
                }
                BlockPos piso = new BlockPos(x, cy, z);
                if (!(x == c.getX() && z == c.getZ()) && !nivel.getBlockState(piso).is(Blocks.BRICKS) && !nivel.getBlockState(piso).is(Blocks.COBBLESTONE) && erros.size() < 10)
                    erros.add("piso " + piso.subtract(c) + ": " + nivel.getBlockState(piso));
            }
            if (!nivel.getBlockState(c.below()).is(Blocks.STONE_BRICKS)) erros.add("sem fundação: " + nivel.getBlockState(c.below()));
            if (!nivel.getBlockState(new BlockPos(c.getX(), cy + 1, c.getZ() + r + 1)).isAir()) erros.add("a entrada ao sul está fechada");
            for (int[] l : new int[][] {{esteira, 0}, {-esteira, 0}, {0, esteira}, {0, -esteira}}) {
                BlockPos trilho = c.offset(l[0], 1, l[1]);
                if (!nivel.getBlockState(trilho).is(Blocks.RAIL)) erros.add("sem esteira em " + trilho.subtract(c) + ": " + nivel.getBlockState(trilho));
                if (!nivel.getBlockState(trilho.above()).isAir()) erros.add("esteira coberta em " + trilho.subtract(c));
            }
            a.assertTrue(erros.isEmpty(), "fábrica: " + erros);
            a.assertTrue(nivel.getBlockEntity(c) instanceof NucleoCovilBE n && n.chefe().equals(Colosso.ID), "núcleo sem o colosso: " + nivel.getBlockState(c));
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(caixa.minX(), caixa.minY(), caixa.minZ(), caixa.maxX(), caixa.maxY(), caixa.maxZ())) {
                if (!nivel.getBlockState(p).isAir()) {
                    nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
            nivel.getEntitiesOfClass(ItemEntity.class, AABB.of(caixa)).forEach(Entity::discard);
        }
        a.succeed();
    }

    // ---------------------------------------------------------------- sons (Fase 4)

    /** Entrar no aviso de cada ataque toca o som daquele ataque, uma vez. */
    @GameTest(template = "piso_9x9")
    public static void avisoTocaOSomDoAtaque(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            Colosso c = colosso(a);
            int desde = TestesMonstros.SONS.size();
            c.iniciar(c.ataqueEfetivo(ataque));
            a.assertTrue(c.maquina().estado() == MaquinaEstadosChefe.Estado.AVISO, ataque + ": não entrou no aviso");
            var ouvidos = TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .filter(o -> o.onde().distanceTo(c.position()) < 0.5).map(TestesMonstros.Ouvido::som)
                    .filter(s -> s.getLocation().getPath().startsWith(Colosso.ID + ".aviso.")).toList();
            a.assertTrue(ouvidos.size() == 1 && ouvidos.get(0).getLocation().getPath().equals(Colosso.ID + ".aviso." + ataque),
                    ataque + ": ouvido " + ouvidos.stream().map(s -> s.getLocation().getPath()).toList());
            c.discard();
        }
        a.succeed();
    }

    /** O servidor manda o aviso a até {@code Sons.ALCANCE_AVISO}: o evento é de alcance fixo. */
    @GameTest(template = "piso_9x9")
    public static void avisoTemOAlcanceFixo(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.aviso(Colosso.ID, ataque).getRange(1f),
                    io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, ataque + ": alcance do aviso");
        }
        a.succeed();
    }

    /** Colosso ferido e morto toca o dele, em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        TestesMonstros.danoEMorte(a, colosso(a));
        a.succeed();
    }
}
