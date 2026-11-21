package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.ConfigServidor;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.covil.EstruturaCovil;
import io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE;
import io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import io.github.dyegotkrd.vaporescama.entidade.VespaRainha;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo;
import io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogoTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import net.minecraft.commands.arguments.EntityAnchorArgument;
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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import java.util.List;

/**
 * Vespa-rainha de latão (PLAN-0035): voo, os cinco ataques, as duas partes, as três respostas, colmeia, peças e sons.
 * Classe própria, como a da aranha e a do colosso, para o merge. A vespa nasce no 9×9 a 6 blocos do piso (y 7), olhando
 * para +Z; os testes de luta ligam a IA e marcam o jogador como alvo pelo dano recente (como os da aranha).
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesVespa {
    private TestesVespa() {}

    /**
     * Lote dos testes com IA: os jogadores simulados de outros testes ficam no mundo (armadilha do repositório) e
     * entram na escolha do alvo e na resposta "longe"; o lote os tira antes e depois, e some com as vespas que sobrarem.
     */
    private static final String LOTE = "vaporescama_vespa";
    /** Lote da colmeia montada longe da grade: gera chunks novos no meio do lote (como a mina da aranha). */
    private static final String LOTE_COLMEIA = "vaporescama_vespa_colmeia";
    private static final List<BlockPos> LIMPAR = new ArrayList<>();

    @BeforeBatch(batch = LOTE)
    public static void antes(ServerLevel nivel) {
        Jogadores.nenhum(nivel);
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel nivel) {
        for (BlockPos p : LIMPAR) {
            nivel.getEntitiesOfClass(VespaRainha.class, new AABB(p).inflate(32)).forEach(Entity::discard);
        }
        LIMPAR.clear();
        Jogadores.nenhum(nivel);
    }

    /** O jogador simulado nasce com 60 ticks de invulnerabilidade (spawnInvulnerableTime): a luta começa depois (como nos testes da aranha). */
    private static final int INICIO = 70;

    private static DadosMonstro.Criatura dados() {
        return DadosMonstro.de(VespaRainha.ID).orElseThrow();
    }

    /**
     * Vespa sem IA em (x, y, z) do molde, com a vida base do JSON. Limpa o 9×9 até 14 de altura antes (o que outros
     * testes deixaram acima do piso fica no lugar: armadilha do repositório).
     */
    static VespaRainha vespa(GameTestHelper a, double x, double y, double z) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 0), new BlockPos(8, 14, 8))) {
            a.setBlock(pos, Blocks.AIR);
        }
        VespaRainha c = a.spawn(VaporEscama.VESPA_RAINHA.get(), new Vec3(x, y, z));
        c.setNoAi(true);
        c.mirar(0);
        var d = dados();
        c.ataqueEfetivo("mergulho"); // aplica os dados, como o primeiro tick
        c.getAttribute(Attributes.MAX_HEALTH).setBaseValue(d.vida());
        c.setHealth((float) d.vida());
        LIMPAR.add(c.blockPosition());
        return c;
    }

    static VespaRainha vespa(GameTestHelper a) {
        return vespa(a, 4.5, 7, 4.5);
    }

    private static DamageSource deJogador(GameTestHelper a, Player p) {
        return a.getLevel().damageSources().playerAttack(p);
    }

    private static boolean em(VespaRainha c, MaquinaEstadosChefe.Estado e) {
        return c.maquina().estado() == e;
    }

    /** O jogador vira o alvo (maior dano recente) e a IA liga; depois o teste começa o ataque. */
    private static void lutar(GameTestHelper a, VespaRainha c, ServerPlayer p) {
        c.hurt(deJogador(a, p), 1);
        c.invulnerableTime = 0;
        c.setNoAi(false);
    }

    // ------------------------------------------------------------ Fase 1: voo e os três ataques do ar

    /** Com alvo e sem atacar, paira altura_voo acima dele e distancia_voo de lado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 260, batch = LOTE)
    public static void pairaNaAlturaDeVoo(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 2, 4.5);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 1.5);
        var d = dados();
        lutar(a, c, p);
        c.pausar(400);
        a.runAfterDelay(100, () -> {
            double alto = c.getY() - p.getY(), lado = Math.hypot(c.getX() - p.getX(), c.getZ() - p.getZ());
            a.assertTrue(Math.abs(alto - d.numero("altura_voo")) < 1.0, "pairando a " + alto + " acima do alvo, altura_voo " + d.numero("altura_voo"));
            a.assertTrue(Math.abs(lado - d.numero("distancia_voo")) < 1.5, "a " + lado + " de lado, distancia_voo " + d.numero("distancia_voo"));
            a.assertTrue(c.isNoGravity(), "voando com gravidade");
            c.discard();
            a.succeed();
        });
    }

    /** Queda não fere: a vespa cai cravada ou tonta, e o jogo daria dano de queda pela altura do voo. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void naoTomaDanoDeQueda(GameTestHelper a) {
        VespaRainha c = vespa(a);
        float vida = c.getHealth();
        a.assertFalse(c.causeFallDamage(20, 1, a.getLevel().damageSources().fall()), "a queda de 20 blocos feriu");
        a.assertTrue(c.getHealth() == vida, "vida " + vida + " → " + c.getHealth());
        c.discard();
        a.succeed();
    }

    /**
     * Mergulho que erra: o alvo sai do ponto depois da trava; ela desce até o ponto, crava o ferrão e fica
     * ferrao_cravado ticks no chão. Com o alvo perto quando a janela acaba, o zumbido vem.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void mergulhoErraECrava(GameTestHelper a) {
        VespaRainha c = vespa(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        var d = dados();
        RegistroAtaque m = d.ataques().get("mergulho");
        int trava = (int) d.numero("mergulho_travar_aviso"), cravada = (int) d.numero("ferrao_cravado");
        a.assertTrue(trava > 0 && trava < m.aviso(), "mergulho_travar_aviso fora do aviso: o teste não prova nada");
        int fim = INICIO + m.aviso() + m.golpe();
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(m);
        });
        a.runAfterDelay(INICIO + m.aviso() - trava + 2, () -> p.moveTo(a.absoluteVec(new Vec3(1.5, 1, 4.5))));
        a.runAfterDelay(fim + 3, () -> {
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "quem saiu do ponto depois da trava levou o mergulho");
            a.assertTrue(em(c, MaquinaEstadosChefe.Estado.TOMBO) && c.cravada(), "errou e não cravou: " + c.maquina().estado());
            a.assertTrue(c.getY() - a.absoluteVec(new Vec3(0, 1, 0)).y < 0.5, "cravada fora do chão: y " + c.getY());
        });
        a.runAfterDelay(fim + cravada - 3, () -> a.assertTrue(em(c, MaquinaEstadosChefe.Estado.TOMBO), "a cravada acabou antes de ferrao_cravado"));
        a.runAfterDelay(fim + cravada + 6, () -> {
            a.assertFalse(c.cravada(), "segue cravada depois de ferrao_cravado");
            a.assertTrue(c.maquina().ataque() != null && c.maquina().ataque().nome().equals("zumbido"),
                    "com o alvo perto no fim da janela, devia vir o zumbido: " + c.maquina().estado() + " " + c.maquina().ataque());
            c.discard();
            a.succeed();
        });
    }

    /** Mergulho que acerta o alvo parado: dano, veneno e recuperação de 20 no ar (decola, não crava). */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void mergulhoAcertaEDecola(GameTestHelper a) {
        VespaRainha c = vespa(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        RegistroAtaque m = dados().ataques().get("mergulho");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(m);
        });
        a.runAfterDelay(INICIO + m.aviso() + m.golpe() + 4, () -> {
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o alvo parado não levou o mergulho");
            a.assertTrue(p.hasEffect(MobEffects.POISON), "o mergulho acertou sem veneno");
            a.assertTrue(em(c, MaquinaEstadosChefe.Estado.RECUPERACAO) && !c.cravada(), "acertou e não recuperou no ar: " + c.maquina().estado());
            a.assertValueEqual(c.maquina().ataque().recuperacao(), m.recuperacao(), "recuperação do mergulho que acertou");
            c.discard();
            a.succeed();
        });
    }

    /** Rajada: o feixe para baixo acerta quem está à vista. */
    @GameTest(template = "piso_9x9", timeoutTicks = 220, batch = LOTE)
    public static void rajadaAcertaQuemEstaAVista(GameTestHelper a) {
        rajada(a, false);
    }

    /** Rajada: o mesmo alvo sob um bloco (o pilar-favo, a cobertura) não leva nada. */
    @GameTest(template = "piso_9x9", timeoutTicks = 220, batch = LOTE)
    public static void coberturaSeguraARajada(GameTestHelper a) {
        rajada(a, true);
    }

    private static void rajada(GameTestHelper a, boolean coberto) {
        VespaRainha c = vespa(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        if (coberto) {
            a.setBlock(new BlockPos(4, 3, 4), Blocks.HONEYCOMB_BLOCK);
        }
        RegistroAtaque r = dados().ataques().get("rajada");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(r);
        });
        a.runAfterDelay(INICIO + r.aviso() + r.golpe() + 2, () -> {
            if (coberto) {
                a.assertTrue(p.getHealth() == p.getMaxHealth(), "a rajada atravessou a cobertura");
            } else {
                a.assertTrue(p.getHealth() < p.getMaxHealth(), "a rajada não acertou quem estava à vista");
            }
            a.setBlock(new BlockPos(4, 3, 4), Blocks.AIR);
            c.discard();
            a.succeed();
        });
    }

    /** Rasante: recua, baixa a rasante_altura do chão e atravessa a linha; o alvo no meio dela leva. */
    @GameTest(template = "piso_9x9", timeoutTicks = 240, batch = LOTE)
    public static void rasanteAtravessaOAlvo(GameTestHelper a) {
        VespaRainha c = vespa(a);
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 7.5);
        var d = dados();
        RegistroAtaque r = d.ataques().get("rasante");
        double[] menor = {Double.MAX_VALUE};
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(r);
        });
        for (int t = INICIO + r.aviso(); t < INICIO + r.aviso() + r.golpe(); t++) {
            a.runAfterDelay(t, () -> menor[0] = Math.min(menor[0], c.getY() - p.getY()));
        }
        a.runAfterDelay(INICIO + r.aviso() + r.golpe() + 2, () -> {
            a.assertTrue(Math.abs(menor[0] - d.numero("rasante_altura")) < 0.6, "o rasante passou a " + menor[0] + " do chão");
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o rasante não pegou quem estava na linha");
            c.discard();
            a.succeed();
        });
    }

    /** Rasante contra uma parede: ela para nela, e quem está atrás não leva (o trecho é o que ela andou, não o tempo). */
    @GameTest(template = "piso_9x9", timeoutTicks = 240, batch = LOTE)
    public static void rasanteNaoPassaDaParede(GameTestHelper a) {
        VespaRainha c = vespa(a);
        for (int x = 0; x <= 8; x++) {
            for (int y = 1; y <= 6; y++) {
                a.setBlock(new BlockPos(x, y, 6), Blocks.STONE);
            }
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 7.5);
        RegistroAtaque r = dados().ataques().get("rasante");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(r);
        });
        a.runAfterDelay(INICIO + r.aviso() + r.golpe() + 2, () -> {
            a.assertTrue(c.getZ() < a.absoluteVec(new Vec3(0, 0, 6)).z, "a vespa passou da parede: o teste não prova nada");
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "o rasante atravessou a parede: " + p.getHealth());
            for (int x = 0; x <= 8; x++) {
                for (int y = 1; y <= 6; y++) {
                    a.setBlock(new BlockPos(x, y, 6), Blocks.AIR);
                }
            }
            c.discard();
            a.succeed();
        });
    }

    // ------------------------------------------------------------ Fase 2: partes

    private static int golpes(VespaRainha c, String parte, DamageSource fonte, float dano, int max) {
        int n = 0;
        while (!c.quebrada(parte) && n < max) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade(parte), fonte, dano);
            n++;
        }
        return n;
    }

    private static ServerPlayer comArma(GameTestHelper a, ItemStack arma) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, arma);
        return p;
    }

    /** Só golpe de jogador quebra parte (invariante 5), bala incluída: golpe de mob e flecha sem dono não tiram vida. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void parteSoQuebraPorJogador(GameTestHelper a) {
        VespaRainha c = vespa(a);
        c.aiStep();
        golpes(c, "asas", a.getLevel().damageSources().generic(), 100, 10);
        var flecha = new net.minecraft.world.entity.projectile.Arrow(EntityType.ARROW, a.getLevel());
        golpes(c, "asas", a.getLevel().damageSources().arrow(flecha, null), 100, 10);
        a.assertTrue(c.parte("asas").vida() == c.parte("asas").vidaMaxima(), "as asas perderam vida sem golpe de jogador: " + c.parte("asas").vida());
        c.discard();
        a.succeed();
    }

    /** Asas quebradas: voa a altura_voo_ferida (ao alcance), o rasante vira linha de rasante_ferida e o mergulho perde o pesado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 260, batch = LOTE)
    public static void asasQuebradasVoaBaixo(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        golpes(c, "asas", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("asas"), "a lâmina montada não quebrou as asas");
        a.assertTrue(c.alturaVoo(d) <= 2 && c.alturaVoo(d) == d.numero("altura_voo_ferida"), "altura sem asas " + c.alturaVoo(d));
        a.assertValueEqual(((Forma.Linha) c.ataqueEfetivo("rasante").forma()).comprimento(), d.numero("rasante_ferida"), "linha do rasante sem asas");
        a.assertTrue(((Forma.Linha) c.ataqueEfetivo("rasante").forma()).comprimento() < ((Forma.Linha) d.ataques().get("rasante").forma()).comprimento(),
                "rasante_ferida não encurta: o teste não prova nada");
        a.assertFalse(c.ataqueEfetivo("mergulho").pesado(), "o mergulho sem asas segue pesado");
        p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 1.5)));
        lutar(a, c, p);
        c.pausar(400);
        double[] em100 = {0};
        a.runAfterDelay(100, () -> em100[0] = c.getY() - p.getY());
        a.runAfterDelay(240, () -> {
            double alto = c.getY() - p.getY();
            a.assertTrue(Math.abs(alto - d.numero("altura_voo_ferida")) < 0.5, "sem asas pairando a " + alto + " acima do alvo (a " + em100[0] + " com 100 ticks)");
            c.discard();
            a.succeed();
        });
    }

    /** No ar as asas e o ferrão ficam fora do alcance de quem está no chão; cravada, os dois se alcançam. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void partesSoAoAlcanceNoChao(GameTestHelper a) {
        VespaRainha c = vespa(a);
        c.aiStep();
        double piso = a.absoluteVec(new Vec3(0, 1, 0)).y;
        for (String parte : VespaRainha.PARTES) {
            String onde = deOndeAlcanca(c, parte, piso);
            a.assertTrue(onde == null, parte + " se alcança do chão com ela no ar: " + onde);
        }
        c.teleportTo(c.getX(), piso, c.getZ());
        c.cravar(dados());
        c.aiStep();
        for (String parte : VespaRainha.PARTES) {
            a.assertTrue(deOndeAlcanca(c, parte, piso) != null, parte + " fora de alcance com ela cravada");
        }
        c.discard();
        a.succeed();
    }

    /** De onde um jogador em pé no piso alcança a parte (o primeiro que o raio do olho atravessa, a até 3 blocos); nulo se de nenhum lugar. */
    private static String deOndeAlcanca(VespaRainha c, String parte, double piso) {
        for (double r : new double[]{1.5, 2.0, 2.5, 3.0, 3.5, 4.0}) {
            for (int graus = 0; graus < 360; graus += 30) {
                double ang = Math.toRadians(graus);
                Vec3 olho = new Vec3(c.getX() + Math.sin(ang) * r, piso + 1.62, c.getZ() + Math.cos(ang) * r);
                for (var caixa : c.getParts()) {
                    if (!((io.github.dyegotkrd.vaporescama.entidade.ParteMonstro) caixa).nome.equals(parte)) {
                        continue;
                    }
                    Vec3 alvo = caixa.getBoundingBox().getCenter();
                    double dist = caixa.getBoundingBox().clip(olho, alvo).map(h -> h.distanceTo(olho)).orElse(caixa.getBoundingBox().contains(olho) ? 0 : Double.MAX_VALUE);
                    double corpo = c.getBoundingBox().clip(olho, alvo).map(h -> h.distanceTo(olho)).orElse(Double.MAX_VALUE);
                    if (dist <= 3.0 && dist <= corpo) {
                        return graus + "° a " + r;
                    }
                }
            }
        }
        return null;
    }

    /** Ferrão quebrado: o mergulho errado deixa ela tonta por tonta ticks, sem cravar; a janela continua. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void ferraoQuebradoMantemAJanela(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        ServerPlayer p = comArma(a, new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get()));
        golpes(c, "ferrao", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("ferrao"), "o machado de prata lunar (corte 3) não quebrou o ferrão");
        p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 4.5)));
        RegistroAtaque m = d.ataques().get("mergulho");
        int trava = (int) d.numero("mergulho_travar_aviso"), tonta = (int) d.numero("tonta");
        int fim = INICIO + m.aviso() + m.golpe();
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(m);
        });
        a.runAfterDelay(INICIO + m.aviso() - trava + 2, () -> p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 0.5))));
        a.runAfterDelay(fim + 3, () -> a.assertTrue(em(c, MaquinaEstadosChefe.Estado.TOMBO) && !c.cravada(),
                "sem ferrão devia cair tonta, sem cravar: " + c.maquina().estado() + ", cravada " + c.cravada()));
        a.runAfterDelay(fim + tonta + 4, () -> {
            a.assertFalse(em(c, MaquinaEstadosChefe.Estado.TOMBO), "tonta por mais que tonta ticks");
            c.discard();
            a.succeed();
        });
    }

    /** Ferrão quebrado e o mergulho acerta: pancada de corpo (mergulho_sem_ferrao_dano), sem veneno. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void ferraoQuebradoSemVeneno(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        ServerPlayer p = comArma(a, new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get()));
        golpes(c, "ferrao", deJogador(a, p), 100, 40);
        a.assertTrue(c.quebrada("ferrao"), "o ferrão não quebrou");
        a.assertTrue(d.numero("mergulho_sem_ferrao_dano") != d.ataques().get("mergulho").dano(), "dano sem ferrão igual: o teste não prova nada");
        p.moveTo(a.absoluteVec(new Vec3(4.5, 1, 4.5)));
        RegistroAtaque m = d.ataques().get("mergulho");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(m);
        });
        a.runAfterDelay(INICIO + m.aviso() + m.golpe() + 4, () -> {
            a.assertFalse(p.hasEffect(MobEffects.POISON), "sem ferrão o mergulho envenenou");
            a.assertTrue(Math.abs(p.getMaxHealth() - p.getHealth() - d.numero("mergulho_sem_ferrao_dano")) < 1e-3,
                    "dano " + (p.getMaxHealth() - p.getHealth()) + ", esperado " + d.numero("mergulho_sem_ferrao_dano"));
            c.discard();
            a.succeed();
        });
    }

    // ------------------------------------------------------------ bala na parte (PLAN-0032)

    private static ItemStack mosqueteCarregado() {
        ItemStack arma = new ItemStack(Equipamentos.MOSQUETE_A_VAPOR.get());
        arma.set(Componentes.CARREGADA.get(), ArmaDeFogoTipo.de(arma).orElseThrow().municoes().get(0).consome().get(0));
        return arma;
    }

    private static void atirar(GameTestHelper a, ServerPlayer p, Vec3 alvo) {
        p.setItemInHand(InteractionHand.MAIN_HAND, mosqueteCarregado());
        p.lookAt(EntityAnchorArgument.Anchor.EYES, alvo);
        p.gameMode.useItem(p, a.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
        a.assertFalse(ArmaDeFogo.carregada(p.getMainHandItem()), "o mosquete não atirou");
    }

    /** Bala alcança a asa em voo: o mosquete (corte 2) tira vida das asas (dureza 2, sem exigir lâmina), do chão. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void balaAlcancaAAsa(GameTestHelper a) {
        VespaRainha c = vespa(a);
        c.aiStep();
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        atirar(a, p, c.parteEntidade("asas").getBoundingBox().getCenter());
        a.assertTrue(c.parte("asas").vida() < c.parte("asas").vidaMaxima(), "a bala do chão não tirou vida da asa em voo");
        c.discard();
        a.succeed();
    }

    /** Bala não corta o ferrão cravado (dureza 3, exige lâmina): a parte fica inteira; o corpo leva o ricochete. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void balaNaoCortaOFerrao(GameTestHelper a) {
        VespaRainha c = vespa(a);
        c.teleportTo(c.getX(), a.absoluteVec(new Vec3(0, 1, 0)).y, c.getZ());
        c.cravar(dados());
        c.aiStep();
        float corpo = c.getHealth();
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        atirar(a, p, c.parteEntidade("ferrao").getBoundingBox().getCenter());
        a.assertTrue(c.getHealth() < corpo, "o tiro não chegou ao ferrão (o corpo não levou o ricochete): o teste não prova nada");
        a.assertTrue(c.parte("ferrao").vida() == c.parte("ferrao").vidaMaxima(), "a bala cortou o ferrão: " + c.parte("ferrao").vida());
        c.discard();
        a.succeed();
    }

    // ------------------------------------------------------------ zumbido e ferroadas

    /** O zumbido pega em volta, através de parede (não exige visão), e empurra para longe dela. */
    @GameTest(template = "piso_9x9", timeoutTicks = 160, batch = LOTE)
    public static void zumbidoAtravessaParedeEEmpurra(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 1, 4.5);
        for (int y = 1; y <= 3; y++) {
            for (int x = 0; x <= 8; x++) {
                a.setBlock(new BlockPos(x, y, 7), Blocks.STONE);
            }
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8.5);
        a.runAfterDelay(INICIO, () -> {
            a.assertFalse(c.hasLineOfSight(p), "a parede não tapa a vista: o teste não prova nada");
            c.aplicarGolpe(c.ataqueEfetivo("zumbido"), dados());
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o zumbido não atravessou a parede");
            // o golpe do jogo base já empurra 0,4; o zumbido soma zumbido_empurrao
            a.assertTrue(p.getDeltaMovement().z > 0.4 + dados().numero("zumbido_empurrao") / 2, "o zumbido não empurrou para longe: " + p.getDeltaMovement());
            for (int y = 1; y <= 3; y++) {
                for (int x = 0; x <= 8; x++) {
                    a.setBlock(new BlockPos(x, y, 7), Blocks.AIR);
                }
            }
            c.discard();
            a.succeed();
        });
    }

    /** As ferroadas só entram na escolha abaixo de ferroadas_vida. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void ferroadasSoComPoucaVida(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        c.setHealth((float) (c.getMaxHealth() * (d.numero("ferroadas_vida") + 0.1)));
        a.assertFalse(c.escolha(d).stream().anyMatch(o -> o.ataque().equals("ferroadas")), "ferroadas com vida acima de ferroadas_vida");
        c.setHealth((float) (c.getMaxHealth() * (d.numero("ferroadas_vida") - 0.1)));
        a.assertTrue(c.escolha(d).stream().anyMatch(o -> o.ataque().equals("ferroadas")), "sem ferroadas com pouca vida");
        c.discard();
        a.succeed();
    }

    /**
     * As ferroadas encadeiam ferroadas_quantidade mergulhos curtos; só o último, errado, crava. O alvo fica sob um teto:
     * cada mergulho para no teto e erra (sem alvo, ela escolheria o jogador de outro teste do lote).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void ferroadasEncadeiamESoAUltimaCrava(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                a.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
            }
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        RegistroAtaque f = d.ataques().get("ferroadas");
        int n = (int) d.numero("ferroadas_quantidade"), ciclo = f.aviso() + f.golpe();
        a.assertTrue(n > 1, "ferroadas_quantidade 1: o teste não prova o encadeamento");
        int[] avisos = {0};
        boolean[] antes = {false}, cravouCedo = {false};
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(f);
        });
        for (int t = 6; t < INICIO + n * ciclo + 10; t++) {
            int tt = t;
            a.runAfterDelay(t, () -> {
                boolean aviso = em(c, MaquinaEstadosChefe.Estado.AVISO) && c.maquina().ataque().nome().equals("ferroadas");
                if (aviso && !antes[0]) {
                    avisos[0]++;
                }
                antes[0] = aviso;
                if (tt < INICIO + (n - 1) * ciclo && em(c, MaquinaEstadosChefe.Estado.TOMBO)) {
                    cravouCedo[0] = true;
                }
            });
        }
        a.runAfterDelay(INICIO + n * ciclo + 12, () -> {
            a.assertFalse(cravouCedo[0], "cravou antes da última ferroada");
            a.assertValueEqual(avisos[0], n, "avisos de ferroada");
            a.assertTrue(em(c, MaquinaEstadosChefe.Estado.TOMBO) && c.cravada(), "a última ferroada errada não cravou: " + c.maquina().estado());
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "uma ferroada passou o teto: o teste não prova o erro");
            for (int x = 3; x <= 5; x++) {
                for (int z = 3; z <= 5; z++) {
                    a.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
                }
            }
            c.discard();
            a.succeed();
        });
    }

    /** Um tombo no meio da cadeia não encurta a próxima: depois dele, as ferroadas voltam a ser ferroadas_quantidade. */
    @GameTest(template = "piso_9x9", timeoutTicks = 360, batch = LOTE)
    public static void tomboNaCadeiaNaoEncurtaAProxima(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                a.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
            }
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        RegistroAtaque f = d.ataques().get("ferroadas");
        int n = (int) d.numero("ferroadas_quantidade"), ciclo = f.aviso() + f.golpe();
        a.assertTrue(n > 1, "ferroadas_quantidade 1: o teste não prova o encadeamento");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(f);
        });
        a.runAfterDelay(INICIO + ciclo + 2, () -> {
            a.assertTrue(em(c, MaquinaEstadosChefe.Estado.AVISO), "a segunda ferroada não começou: " + c.maquina().estado());
            c.pausar(400); // ocioso depois do tombo: sem zumbido
            c.maquina().tombar(2);
        });
        int novo = INICIO + ciclo + 8;
        int[] avisos = {0};
        boolean[] antes = {false}, cravouCedo = {false};
        a.runAfterDelay(novo, () -> c.iniciar(f));
        for (int t = novo; t < novo + n * ciclo + 10; t++) {
            int tt = t;
            a.runAfterDelay(t, () -> {
                boolean aviso = em(c, MaquinaEstadosChefe.Estado.AVISO) && c.maquina().ataque().nome().equals("ferroadas");
                if (aviso && !antes[0]) {
                    avisos[0]++;
                }
                antes[0] = aviso;
                if (tt > novo && tt < novo + (n - 1) * ciclo && em(c, MaquinaEstadosChefe.Estado.TOMBO)) {
                    cravouCedo[0] = true;
                }
            });
        }
        a.runAfterDelay(novo + n * ciclo + 12, () -> {
            a.assertFalse(cravouCedo[0], "depois do tombo, cravou antes da última ferroada");
            a.assertValueEqual(avisos[0], n, "avisos de ferroada depois do tombo");
            for (int x = 3; x <= 5; x++) {
                for (int z = 3; z <= 5; z++) {
                    a.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
                }
            }
            c.discard();
            a.succeed();
        });
    }

    // ------------------------------------------------------------ as três respostas

    /** Alto: o alvo no topo de um pilar de 6 leva o mergulho (ela mira em três dimensões). */
    @GameTest(template = "piso_9x9", timeoutTicks = 300, batch = LOTE)
    public static void alvoNoAltoLevaOMergulho(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 13, 4.5);
        for (int y = 1; y <= 6; y++) {
            a.setBlock(new BlockPos(4, y, 4), Blocks.STONE);
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        p.moveTo(a.absoluteVec(new Vec3(4.5, 7, 4.5)));
        RegistroAtaque m = dados().ataques().get("mergulho");
        a.runAfterDelay(INICIO, () -> {
            lutar(a, c, p);
            c.iniciar(m);
        });
        a.runAfterDelay(INICIO + m.aviso() + m.golpe() + 4, () -> {
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "quem estava no alto do pilar não levou o mergulho");
            for (int y = 1; y <= 6; y++) {
                a.setBlock(new BlockPos(4, y, 4), Blocks.AIR);
            }
            c.discard();
            a.succeed();
        });
    }

    /** Entocado: o alvo sob um teto de pedra; ela pousa em cima, o zumbido acerta através do teto e o pulso quebra a pedra. */
    @GameTest(template = "piso_9x9", timeoutTicks = 320, batch = LOTE)
    public static void entocadoPousaEZumbe(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 8, 4.5);
        for (int x = 3; x <= 5; x++) {
            for (int z = 3; z <= 5; z++) {
                a.setBlock(new BlockPos(x, 3, z), Blocks.STONE);
            }
        }
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 4.5);
        a.assertTrue(c.respostaPara(p, dados()) != null && c.respostaPara(p, dados()).nome().equals("zumbido"), "sob o teto não é entocado");
        boolean[] pousou = {false};
        a.runAfterDelay(INICIO, () -> lutar(a, c, p));
        for (int t = INICIO + 1; t < INICIO + 180; t++) {
            a.runAfterDelay(t, () -> pousou[0] |= c.pousada() && c.entocada());
        }
        a.runAfterDelay(INICIO + 181, () -> {
            a.assertTrue(pousou[0], "não pousou em cima do abrigo");
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "o zumbido não acertou através do teto");
            a.assertTrue(a.getLevel().getBlockState(a.absolutePos(new BlockPos(4, 3, 4))).isAir(), "o pulso não quebrou a pedra embaixo dela");
            for (int x = 3; x <= 5; x++) {
                for (int z = 3; z <= 5; z++) {
                    a.setBlock(new BlockPos(x, 3, z), Blocks.AIR);
                }
            }
            c.discard();
            a.succeed();
        });
    }

    /** Longe é horizontal: o alvo 30 blocos acima, na vertical, não conta como fuga; 30 de lado, conta. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void longeNaoESubir(GameTestHelper a) {
        VespaRainha c = vespa(a);
        var d = dados();
        ServerPlayer acima = TestesAranha.jogador(a, 4.5, 4.5);
        acima.moveTo(c.getX(), c.getY() + 30, c.getZ());
        ServerPlayer lado = TestesAranha.jogador(a, 4.5, 4.5);
        lado.moveTo(c.getX() + 30, c.getY(), c.getZ());
        c.setHealth(c.getMaxHealth() / 2);
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("longe_ticks") + 1; i++) {
            c.respostaLonge(d, c.distanciaLonge(acima));
        }
        a.assertTrue(c.getHealth() == antes, "o alvo 30 acima contou como longe: curou");
        for (int i = 0; i < d.numero("longe_ticks"); i++) {
            c.respostaLonge(d, c.distanciaLonge(lado));
        }
        a.assertTrue(c.getHealth() > antes, "30 de lado por longe_ticks e não curou");
        c.discard();
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 3: peças, primeira morte, covil

    private static int noChao(GameTestHelper a, Entity perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, perto.getBoundingBox().inflate(8), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Asas quebradas soltam asas_quebra_asas asas de latão; o ferrão, ferroes_quebra_ferrao ferrões. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void partesQuebradasSoltamAsPecas(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 1, 4.5);
        c.aiStep();
        var d = dados();
        a.assertTrue(d.numero("asas_quebra_asas") > 0 && d.numero("ferroes_quebra_ferrao") > 0, "drop de parte 0 no JSON: o teste não prova nada");
        ServerPlayer p = comArma(a, TestesMontagem.laminaMontada());
        golpes(c, "asas", deJogador(a, p), 100, 40);
        a.assertValueEqual(noChao(a, c, VaporEscama.ASA_DE_LATAO.get()), (int) d.numero("asas_quebra_asas"), "asas no chão");
        a.assertValueEqual(noChao(a, c, VaporEscama.FERRAO_DE_LATAO.get()), 0, "ferrão sem quebrar o ferrão");
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipamentos.MACHADO_DE_PRATA_LUNAR.get()));
        golpes(c, "ferrao", deJogador(a, p), 100, 40);
        a.assertValueEqual(noChao(a, c, VaporEscama.FERRAO_DE_LATAO.get()), (int) d.numero("ferroes_quebra_ferrao"), "ferrões no chão");
        a.getLevel().getEntitiesOfClass(ItemEntity.class, c.getBoundingBox().inflate(8)).forEach(Entity::discard);
        c.discard();
        a.succeed();
    }

    private static void contribuir(GameTestHelper a, VespaRainha c, ServerPlayer p) {
        double minima = ConfigServidor.CONTRIBUICAO_MINIMA.get();
        c.invulnerableTime = 0;
        c.hurt(deJogador(a, p), (float) (c.getMaxHealth() * minima * 1.5));
        a.assertTrue(Regras.contribuiu(c.danoTotal(p.getUUID()), c.getMaxHealth(), minima), "o golpe não passou da contribuição mínima");
    }

    private static void matar(GameTestHelper a, ServerPlayer... quem) {
        VespaRainha c = vespa(a, 4.5, 1, 4.5);
        for (ServerPlayer p : quem) {
            contribuir(a, c, p);
        }
        c.die(a.getLevel().damageSources().generic());
    }

    /** Cada contribuinte recebe a carcaça; na primeira morte, giroscopio_primeira_morte giroscópio, e a marca fica. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void carcacaEGiroscopioNaPrimeiraMorte(GameTestHelper a) {
        ServerPlayer p1 = TestesAranha.jogador(a, 1.5, 8), p2 = TestesAranha.jogador(a, 7.5, 8);
        int giro = (int) dados().numero("giroscopio_primeira_morte");
        a.assertTrue(giro > 0, "giroscopio_primeira_morte 0: o teste não prova nada");
        matar(a, p1, p2);
        for (ServerPlayer p : List.of(p1, p2)) {
            a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_VESPA_RAINHA.get()), 1, "carcaças");
            a.assertValueEqual(p.getInventory().countItem(VaporEscama.GIROSCOPIO_DA_RAINHA.get()), giro, "giroscópios na primeira morte");
            a.assertTrue(MarcaGlandula.recebeu(p, VespaRainha.MARCA_GIROSCOPIO), "a marca do giroscópio não ficou");
        }
        a.succeed();
    }

    /** A segunda morte, para o mesmo jogador: só a carcaça. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void segundaMorteSoACarcaca(GameTestHelper a) {
        ServerPlayer p = TestesAranha.jogador(a, 4.5, 8);
        matar(a, p);
        matar(a, p);
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.GIROSCOPIO_DA_RAINHA.get()), (int) dados().numero("giroscopio_primeira_morte"), "giroscópios depois da segunda morte");
        a.assertValueEqual(p.getInventory().countItem(VaporEscama.CARCACA_DE_VESPA_RAINHA.get()), 2, "carcaças depois da segunda morte");
        var chaves = ProgressoJogador.de(p).chaves();
        a.assertTrue(chaves.contains("chefe:vespa_rainha"), "sem a descoberta do chefão: " + chaves);
        a.succeed();
    }

    private static final BlockPos MAQUINA = new BlockPos(1, 1, 1);

    /** A carcaça na bancada do tier 1 com vapor rende 1 giroscópio e 3 ceras. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void carcacaRendeGiroscopioECera(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.BANCADA.get());
        BancadaBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(MaquinaProcessoBE.ENTRADA, new ItemStack(VaporEscama.CARCACA_DE_VESPA_RAINHA.get()), false);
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
            a.assertValueEqual(conta.applyAsInt(VaporEscama.GIROSCOPIO_DA_RAINHA.get()), 1, "giroscópios");
            a.assertValueEqual(conta.applyAsInt(VaporEscama.CERA_DE_LATAO.get()), 3, "ceras");
        });
    }

    /** Duas ceras no triturador viram a isca da vespa. */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void trituradorFazAIscaDaVespa(GameTestHelper a) {
        a.setBlock(MAQUINA, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(MAQUINA);
        be.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(VaporEscama.CERA_DE_LATAO.get(), 2), false);
        a.assertFalse(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "o triturador recusou a cera");
        var rede = GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(MAQUINA));
        a.onEachTick(() -> rede.adicionar(10 - rede.vapor()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.SAIDA).is(VaporEscama.ISCA_DE_VESPA_RAINHA.get()), "sem isca na saída");
            a.assertTrue(be.itens().getStackInSlot(TrituradorBE.ENTRADA).isEmpty(), "sobrou cera");
        });
    }

    /** /vaporescama arena vespa_rainha faz nascer a vespa, e o covil é dela. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void arenaNasceAVespa(GameTestHelper a) {
        BlockPos centro = a.absolutePos(new BlockPos(4, 0, 4));
        var c = ArenaTeste.construir(a.getLevel(), centro, 3, VespaRainha.ID);
        var registro = io.github.dyegotkrd.vaporescama.covil.RegistroCovis.de(a.getLevel());
        try {
            a.assertTrue(c instanceof VespaRainha, "nasceu " + (c == null ? "nada" : c.getType()) + " na arena da vespa");
            a.assertValueEqual(registro.de(centro.above()).orElseThrow().chefe, VespaRainha.ID, "chefão do covil");
        } finally {
            registro.remover(centro.above());
            if (c != null) {
                c.discard();
            }
        }
        a.succeed();
    }

    /** Estrutura, conjunto e tag de biomas (floresta, floresta de flores, campina; sem deserto) carregaram. */
    @GameTest(template = "piso_3x3")
    public static void colmeiaRegistrada(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var id = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_vespa_rainha");
        a.assertTrue(reg.registryOrThrow(Registries.STRUCTURE).containsKey(id), "estrutura covil_vespa_rainha");
        a.assertTrue(reg.registryOrThrow(Registries.STRUCTURE_SET).containsKey(id), "structure_set covil_vespa_rainha");
        var biomas = reg.registryOrThrow(Registries.BIOME);
        var tag = biomas.getTag(net.minecraft.tags.TagKey.create(Registries.BIOME,
                ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "has_structure/covil_vespa_rainha"))).orElseThrow();
        for (var b : List.of(net.minecraft.world.level.biome.Biomes.FOREST, net.minecraft.world.level.biome.Biomes.FLOWER_FOREST,
                net.minecraft.world.level.biome.Biomes.MEADOW)) {
            a.assertTrue(tag.contains(biomas.getHolderOrThrow(b)), "a tag da colmeia não tem " + b.location());
        }
        a.assertFalse(tag.contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.DESERT)), "a tag da colmeia tem deserto");
        a.succeed();
    }

    /**
     * A colmeia do JSON montada chunk a chunk, como a geração, a 20 000 blocos da grade, sobre um chão de terra com uma
     * "árvore": clareira de piso firme no raio, céu livre (LIVRE blocos) fora da torre e dos pilares, a árvore cortada,
     * a torre de altura_arena com o núcleo da vespa no alto, e os pilares-favo de altura_parapeito.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200, batch = LOTE_COLMEIA)
    public static void colmeiaGeraClareiraTorreEPilares(GameTestHelper a) {
        var nivel = a.getLevel();
        var e = (EstruturaCovil) nivel.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_vespa_rainha"));
        a.assertTrue(e != null, "estrutura covil_vespa_rainha não carregou");
        BlockPos o = a.absolutePos(BlockPos.ZERO).offset(0, 20, 20_000);
        BlockPos c = new BlockPos((o.getX() >> 4 << 4) + 8, o.getY(), (o.getZ() >> 4 << 4) + 8);
        int r = e.raio;
        for (int y = 1; y <= 6; y++) {
            nivel.setBlock(c.offset(r - 3, y, 0), Blocks.OAK_LOG.defaultBlockState(), Block.UPDATE_CLIENTS); // a árvore
        }
        StructurePiece peca = e.peca(c, c.getY(), (x, z) -> c.getY());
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
            List<String> erros = new ArrayList<>();
            int pilares = 0;
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (x * x + z * z > r * r) {
                        continue;
                    }
                    if (nivel.getBlockState(c.offset(x, 0, z)).getCollisionShape(nivel, c.offset(x, 0, z)).isEmpty() && erros.size() < 5) {
                        erros.add("piso aberto em " + x + "," + z);
                    }
                    boolean torre = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    boolean pilar = nivel.getBlockState(c.offset(x, 1, z)).is(Blocks.HONEYCOMB_BLOCK);
                    if (pilar && !torre && nivel.getBlockState(c.offset(x, e.parapeito, z)).is(Blocks.HONEYCOMB_BLOCK)
                            && nivel.getBlockState(c.offset(x, e.parapeito + 1, z)).isAir()) {
                        pilares++;
                    }
                    for (int y = 1; y <= 16; y++) {
                        boolean ocupado = torre && y <= e.altura || pilar && y <= e.parapeito;
                        if (!ocupado && !nivel.getBlockState(c.offset(x, y, z)).isAir() && erros.size() < 10) {
                            erros.add("céu fechado em " + x + "," + y + "," + z + ": " + nivel.getBlockState(c.offset(x, y, z)));
                        }
                    }
                }
            }
            a.assertTrue(erros.isEmpty(), "colmeia: " + erros);
            a.assertValueEqual(pilares, 4 * e.respiradouros, "colunas de pilar-favo (2×2 cada)");
            a.assertTrue(nivel.getBlockEntity(c.above(e.altura)) instanceof NucleoCovilBE n && n.chefe().equals(VespaRainha.ID),
                    "núcleo sem a vespa no alto da torre: " + nivel.getBlockState(c.above(e.altura)));
        } finally {
            for (BlockPos p : BlockPos.betweenClosed(caixa.minX(), caixa.minY(), caixa.minZ(), caixa.maxX(), caixa.maxY(), caixa.maxZ())) {
                if (!nivel.getBlockState(p).isAir()) {
                    nivel.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                }
            }
        }
        a.succeed();
    }

    // ------------------------------------------------------------ fogo e sons

    /** Imune a fogo (latão; a chama desenhada atrapalhava a luta da aranha): fogo aplicado não acende nem tira vida. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200, batch = LOTE)
    public static void imuneAFogo(GameTestHelper a) {
        VespaRainha c = vespa(a, 4.5, 1, 4.5);
        c.igniteForSeconds(8);
        float vida = c.getHealth();
        a.runAfterDelay(40, () -> {
            a.assertFalse(c.isOnFire() || c.displayFireAnimation(), "a vespa está em chamas");
            a.assertTrue(c.getHealth() == vida, "o fogo tirou vida");
            c.discard();
            a.succeed();
        });
    }

    /** Entrar no aviso de cada ataque toca o som daquele ataque, uma vez. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void avisoTocaOSomDoAtaque(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            VespaRainha c = vespa(a);
            int desde = TestesMonstros.SONS.size();
            c.iniciar(c.ataqueEfetivo(ataque));
            a.assertTrue(em(c, MaquinaEstadosChefe.Estado.AVISO), ataque + ": não entrou no aviso");
            var ouvidos = TestesMonstros.SONS.subList(desde, TestesMonstros.SONS.size()).stream()
                    .filter(o -> o.onde().distanceTo(c.position()) < 0.5).map(TestesMonstros.Ouvido::som)
                    .filter(s -> s.getLocation().getPath().startsWith(VespaRainha.ID + ".aviso.")).toList();
            a.assertTrue(ouvidos.size() == 1 && ouvidos.get(0).getLocation().getPath().equals(VespaRainha.ID + ".aviso." + ataque),
                    ataque + ": ouvido " + ouvidos.stream().map(s -> s.getLocation().getPath()).toList());
            c.discard();
        }
        a.succeed();
    }

    /** O servidor manda o aviso a até Sons.ALCANCE_AVISO: o evento é de alcance fixo. */
    @GameTest(template = "piso_3x3")
    public static void avisoTemOAlcanceFixo(GameTestHelper a) {
        for (String ataque : dados().ataques().keySet()) {
            a.assertValueEqual(io.github.dyegotkrd.vaporescama.som.Sons.aviso(VespaRainha.ID, ataque).getRange(1f),
                    io.github.dyegotkrd.vaporescama.som.Sons.ALCANCE_AVISO, ataque + ": alcance do aviso");
        }
        a.succeed();
    }

    /** Vespa ferida e morta toca o dela, em HOSTILE. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        TestesMonstros.danoEMorte(a, vespa(a, 4.5, 1, 4.5));
        a.succeed();
    }
}
