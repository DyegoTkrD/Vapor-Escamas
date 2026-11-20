package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.AtiradorDeRebites;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.OperarioDeForja;
import io.github.dyegotkrd.vaporescama.entidade.SapoAlambique;
import io.github.dyegotkrd.vaporescama.entidade.TecelaoDeCabos;
import io.github.dyegotkrd.vaporescama.entidade.VermeBroca;
import io.github.dyegotkrd.vaporescama.entidade.ZangaoDeLatao;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.core.BlockPos;
import com.google.gson.JsonObject;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.dados;
import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.deJogador;
import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.jogador;
import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.mob;

/**
 * Mobs terrestres do tier 2 (PLAN-0028): a lição de cada um (cabo que prende, porta que ricocheteia, tiro com mira
 * travada, alvo alto, verme enterrado, caça limpa do sapo), drops e spawn. Usa os ajudantes de {@link TestesMonstros};
 * o mob em 4,5 / 1 / 4,5 olha para +Z.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMobsT2 {
    private TestesMobsT2() {}

    /**
     * Ar de {@code de} a {@code ate} (posições no molde, y 2 a 4, acima do piso, que ocupa o y 1): bloco que um teste
     * anterior deixou no mesmo lugar tapa a linha de visão de golpe longo e o caminho de quem anda.
     */
    static void limpar(GameTestHelper a, BlockPos de, BlockPos ate) {
        for (BlockPos p : BlockPos.betweenClosed(de.atY(2), ate.atY(4))) {
            a.setBlock(p, net.minecraft.world.level.block.Blocks.AIR);
        }
    }

    /** O jogador de verdade ({@link Jogadores#sobrevivencia}, que nasce no y 1) posto em cima do piso, no y 2. */
    static ServerPlayer emCima(GameTestHelper a, ServerPlayer p) {
        p.moveTo(p.getX(), p.getY() + 1, p.getZ(), 0, 0);
        return p;
    }

    // ------------------------------------------------------------ tecelão de cabos

    /**
     * O cabo prende quem está na linha (lentidão com a duração e o nível do JSON, dano do JSON) e não quem está fora; a
     * mordida, que não é o cabo, fere sem prender.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void caboPrendeQuemEstaNaLinha(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        // Em cima do piso (y 2): no y 1 o mob fica no buraco que o ajudante abre no piso, e o piso tapa a visão longe.
        TecelaoDeCabos t = mob(a, Mobs.TECELAO_DE_CABOS.get(), new Vec3(4.5, 2, 0.5));
        var d = dados(TecelaoDeCabos.ID);
        ServerPlayer linha = jogador(a, 4.5, 2, 7.5), fora = jogador(a, 7.5, 2, 4.5);
        a.runAfterDelay(70, () -> {
            t.aplicarGolpe(t.ataqueEfetivo("cabo"), d);
            a.assertValueEqual(linha.getMaxHealth() - linha.getHealth(), (float) d.ataques().get("cabo").dano(), "dano do cabo");
            var lento = linha.getEffect(MobEffects.MOVEMENT_SLOWDOWN);
            a.assertTrue(lento != null, "o cabo não prendeu quem estava na linha");
            a.assertValueEqual(lento.getDuration(), (int) d.numero("cabo_lentidao_ticks"), "duração da lentidão");
            a.assertValueEqual(lento.getAmplifier(), (int) d.numero("cabo_lentidao_nivel"), "nível da lentidão");
            a.assertTrue(fora.getHealth() == fora.getMaxHealth() && !fora.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "quem estava fora da linha foi preso");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void mordidaDoTecelaoNaoPrende(GameTestHelper a) {
        TecelaoDeCabos t = mob(a, Mobs.TECELAO_DE_CABOS.get());
        ServerPlayer p = jogador(a, 4.5, 1, 5.8);
        a.runAfterDelay(70, () -> {
            t.aplicarGolpe(t.ataqueEfetivo("mordida"), dados(TecelaoDeCabos.ID));
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a mordida não acertou: o teste não prova nada");
            a.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "a mordida prendeu como o cabo");
            a.succeed();
        });
    }

    /** Quem esquiva na janela não leva o cabo: nem dano nem lentidão ({@code aoAcertar} só roda em quem foi ferido). */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void esquivaEscapaDoCabo(GameTestHelper a) {
        limpar(a, new BlockPos(4, 2, 0), new BlockPos(4, 2, 7));
        TecelaoDeCabos t = mob(a, Mobs.TECELAO_DE_CABOS.get(), new Vec3(4.5, 2, 0.5));
        ServerPlayer p = jogador(a, 4.5, 2, 6.5);
        Vec3 pos = p.position();
        a.runAfterDelay(70, () -> {
            a.assertTrue(Esquiva.tentar(p, 0, 0), "esquiva recusada");
            p.moveTo(pos.x, pos.y, pos.z); // o impulso não tira o jogador da linha
            t.aplicarGolpe(t.ataqueEfetivo("cabo"), dados(TecelaoDeCabos.ID));
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "levou o cabo esquivando");
            a.assertFalse(p.hasEffect(MobEffects.MOVEMENT_SLOWDOWN), "preso esquivando");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void tecelaoSoltaCabo(GameTestHelper a) {
        TestesMonstros.soltaNaMorte(a, Mobs.TECELAO_DE_CABOS.get(), Mobs.CABO_TRANCADO.get());
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoTecelaoRegistrado(GameTestHelper a) {
        TestesMonstros.spawnRegistrado(a, TecelaoDeCabos.ID, Mobs.TECELAO_DE_CABOS.get());
        TestesMonstros.trituradorMoi(a, Mobs.CABO_TRANCADO.get(), Items.STRING);
        a.succeed();
    }

    /** No escuro sob teto e abaixo de {@code altura_max_spawn}: sim; com luz, não; acima do limite, só a regra pura (JUnit). */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void tecelaoNasceNoEscuroDaCaverna(GameTestHelper a) {
        BlockPos escuro = TestesMonstros.caixaFechada(a, new BlockPos(0, 1, 0), false), claro = TestesMonstros.caixaFechada(a, new BlockPos(5, 1, 5), true);
        a.assertTrue(escuro.getY() <= dados(TecelaoDeCabos.ID).numero("altura_max_spawn"), "o molde está acima do limite: o teste não prova o escuro");
        a.runAfterDelay(20, () -> {
            var tipo = Mobs.TECELAO_DE_CABOS.get();
            a.assertTrue(TestesMonstros.aceitaAlgumaVez(Mobs::tecelao, tipo, a.getLevel(), escuro, 32), "recusou o escuro da caverna");
            a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::tecelao, tipo, a.getLevel(), claro, 64), "aceitou a luz");
            TestesMonstros.desmontar(a, new BlockPos(0, 1, 0));
            TestesMonstros.desmontar(a, new BlockPos(5, 1, 5));
            a.succeed();
        });
    }

    // ------------------------------------------------------------ operário de forja

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void marteladaNaFrenteENaoAtras(GameTestHelper a) {
        TestesMonstros.naForma(a, mob(a, Mobs.OPERARIO_DE_FORJA.get()), "martelada", new Vec3(4.5, 1, 6.8), new Vec3(4.5, 1, 2.2));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void empurraoNaLinha(GameTestHelper a) {
        TestesMonstros.naForma(a, mob(a, Mobs.OPERARIO_DE_FORJA.get()), "empurrao", new Vec3(4.5, 1, 6.2), new Vec3(6.5, 1, 6.2));
    }

    /**
     * Ensina o corte 3: a lâmina de chifre (corte 2, a melhor do tier 1) e a espada de ferro ricocheteiam na porta, que
     * não perde vida; o corpo leva só {@code fracao_ricochete} do golpe.
     */
    @GameTest(template = "piso_9x9")
    public static void portaRicocheteiaNaArmaDoTier1(GameTestHelper a) {
        OperarioDeForja o = mob(a, Mobs.OPERARIO_DE_FORJA.get());
        var d = dados(OperarioDeForja.ID);
        double vidaPorta = d.partes().get("porta").vida();
        a.assertTrue(d.partes().get("porta").dureza() > 2, "porta com dureza até 2: a lâmina de chifre corta e o teste não prova nada");
        ServerPlayer p = jogador(a, 4.5, 1, 6.5);
        for (Item arma : List.of(Items.IRON_SWORD, io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA_DE_CHIFRE.get())) {
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(arma));
            o.setHealth(o.getMaxHealth());
            o.invulnerableTime = 0;
            o.hurtParte(o.parteEntidade("porta"), deJogador(a, p), 10);
            a.assertValueEqual(o.parte("porta").vida(), vidaPorta, "vida da porta depois de " + arma);
            a.assertValueEqual(o.getHealth(), (float) (o.getMaxHealth() - 10 * d.numero("fracao_ricochete")), "vida do corpo depois do ricochete de " + arma);
        }
        a.succeed();
    }

    /** De frente, na altura do peito, o golpe pega a porta antes do corpo; por trás e pelo lado, o corpo. */
    @GameTest(template = "piso_9x9")
    public static void portaCobreSoAFrente(GameTestHelper a) {
        OperarioDeForja o = mob(a, Mobs.OPERARIO_DE_FORJA.get());
        AABB porta = o.parteEntidade("porta").getBoundingBox(), corpo = o.getBoundingBox();
        Vec3 peito = o.position().add(0, 1.1, 0);
        a.assertTrue(TestesMonstros.primeiro(porta, corpo, o.position().add(0, 1.5, 2.5), peito), "de frente, o golpe pega o corpo antes da porta");
        a.assertTrue(TestesMonstros.primeiro(corpo, porta, o.position().add(0, 1.5, -2.5), peito), "por trás, o golpe pega a porta antes do corpo");
        a.assertTrue(TestesMonstros.primeiro(corpo, porta, o.position().add(2.5, 1.5, 0.2), o.position().add(0, 1.1, 0.2)), "pelo lado, o golpe pega a porta antes do corpo");
        a.succeed();
    }

    private static final String LOTE_OPERARIO = "vaporescama_t2_operario";

    /**
     * Porta com dureza 2 (o corte da lâmina de chifre): o mesmo que o corte 3 do PLAN-0031 faz na porta de dureza 3. E
     * {@code chance_atirador} 1, para o operário nascido no mundo trazer a escolta sempre.
     */
    @BeforeBatch(batch = LOTE_OPERARIO)
    public static void antesOperario(ServerLevel n) {
        TestesMonstros.recarregar(n, j -> {
            JsonObject o = j.get(OperarioDeForja.ID);
            o.getAsJsonObject("partes").getAsJsonObject("porta").addProperty("dureza", 2);
            o.addProperty("chance_atirador", 1);
        });
    }

    @AfterBatch(batch = LOTE_OPERARIO)
    public static void depoisOperario(ServerLevel n) {
        TestesMonstros.recarregar(n, j -> {});
    }

    /**
     * Arma com corte igual à dureza corta a porta com dano cheio (nenhuma arma tem corte 3 até o PLAN-0031: o lote baixa
     * a dureza para 2). Quebrada, solta a placa de fornalha e o empurrão sai da escolha.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_OPERARIO)
    public static void portaCedeAoCorteDaDurezaESoltaPlaca(GameTestHelper a) {
        OperarioDeForja o = mob(a, Mobs.OPERARIO_DE_FORJA.get());
        var d = dados(OperarioDeForja.ID);
        a.assertValueEqual(d.partes().get("porta").dureza(), 2, "dureza da porta no lote");
        a.assertTrue(o.escolha(d).stream().anyMatch(op -> op.ataque().equals("empurrao")), "o empurrão não estava na escolha antes da quebra");
        ServerPlayer p = jogador(a, 4.5, 1, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA_DE_CHIFRE.get()));
        double vidaPorta = d.partes().get("porta").vida();
        o.hurtParte(o.parteEntidade("porta"), deJogador(a, p), 10);
        a.assertValueEqual(o.parte("porta").vida(), vidaPorta - 10, "vida da porta depois de um golpe de 10 com corte igual à dureza");
        o.invulnerableTime = 0;
        o.hurtParte(o.parteEntidade("porta"), deJogador(a, p), (float) vidaPorta);
        a.assertTrue(o.quebrada("porta"), "a porta não quebrou");
        a.assertTrue(o.isAlive(), "o operário morreu: o drop da morte esconderia o da quebra");
        a.assertTrue(TestesMonstros.noChao(a, o.position(), Mobs.PLACA_DE_FORNALHA.get()) >= (int) d.numero("placas_quebra_porta"), "a porta quebrou sem soltar a placa");
        a.assertFalse(o.escolha(d).stream().anyMatch(op -> op.ataque().equals("empurrao")), "sem a porta, o empurrão continua na escolha");
        a.assertTrue(o.escolha(d).stream().anyMatch(op -> op.ataque().equals("martelada")), "sem a porta, a martelada saiu da escolha");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void operarioSoltaPlaca(GameTestHelper a) {
        TestesMonstros.soltaNaMorte(a, Mobs.OPERARIO_DE_FORJA.get(), Mobs.PLACA_DE_FORNALHA.get());
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoOperarioRegistrado(GameTestHelper a) {
        TestesMonstros.spawnRegistrado(a, OperarioDeForja.ID, Mobs.OPERARIO_DE_FORJA.get());
        TestesMonstros.trituradorMoi(a, Mobs.PLACA_DE_FORNALHA.get(), Items.IRON_NUGGET);
        a.succeed();
    }

    /** O operário é da superfície: no escuro sob teto, onde o soldado nasce, ele não (o positivo, ao ar livre, é o JUnit da ave). */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void operarioNaoNasceSobTeto(GameTestHelper a) {
        BlockPos teto = TestesMonstros.caixaFechada(a, new BlockPos(0, 1, 0), false);
        a.runAfterDelay(20, () -> {
            var tipo = Mobs.OPERARIO_DE_FORJA.get();
            a.assertTrue(TestesMonstros.aceitaAlgumaVez(Mobs::noEscuro, tipo, a.getLevel(), teto, 32), "o escuro sob teto foi recusado: o teste não prova o céu");
            a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::ave, tipo, a.getLevel(), teto, 64), "o operário nasceu sob teto");
            TestesMonstros.desmontar(a, new BlockPos(0, 1, 0));
            a.succeed();
        });
    }

    /** Com {@code chance_atirador} 1, o operário nascido no mundo vem com um atirador perto; o do ovo, sozinho. */
    @GameTest(template = "piso_9x9", batch = LOTE_OPERARIO)
    public static void operarioNasceComAtirador(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8)); // acima do piso livre: o atirador só nasce onde cabe
        var nivel = a.getLevel();
        OperarioDeForja natural = operarioNascido(a, new Vec3(2.5, 2, 2.5), net.minecraft.world.entity.MobSpawnType.NATURAL);
        a.assertValueEqual(nivel.getEntitiesOfClass(AtiradorDeRebites.class, natural.getBoundingBox().inflate(3)).size(), 1, "atiradores do operário natural");
        OperarioDeForja ovo = operarioNascido(a, new Vec3(7.5, 2, 7.5), net.minecraft.world.entity.MobSpawnType.SPAWN_EGG);
        a.assertValueEqual(nivel.getEntitiesOfClass(AtiradorDeRebites.class, ovo.getBoundingBox().inflate(1.5)).size(), 0, "atiradores do operário do ovo");
        // Nascidos com IA: tirar do mundo, senão andam e atacam os jogadores simulados dos outros testes.
        nivel.getEntitiesOfClass(Monstro.class, new AABB(a.absolutePos(BlockPos.ZERO)).inflate(12)).forEach(net.minecraft.world.entity.Entity::discard);
        a.succeed();
    }

    static OperarioDeForja operarioNascido(GameTestHelper a, Vec3 onde, net.minecraft.world.entity.MobSpawnType motivo) {
        var nivel = a.getLevel();
        OperarioDeForja o = Mobs.OPERARIO_DE_FORJA.get().create(nivel);
        Vec3 pos = a.absoluteVec(onde);
        o.moveTo(pos.x, pos.y, pos.z, 0, 0);
        o.finalizeSpawn(nivel, nivel.getCurrentDifficultyAt(o.blockPosition()), motivo, null);
        nivel.addFreshEntityWithPassengers(o);
        return o;
    }

    // ------------------------------------------------------------ atirador de rebites

    /** O tiro pega quem está na linha a 8 blocos e não quem está 2 blocos ao lado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void tiroNaLinhaLonga(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        TestesMonstros.naForma(a, mob(a, Mobs.ATIRADOR_DE_REBITES.get(), new Vec3(4.5, 2, 0.5)), "tiro", new Vec3(4.5, 2, 8.5), new Vec3(6.5, 2, 8.5));
    }

    /** Atrás de um bloco o tiro não passa ({@code golpeExigeVisao}), mesmo com o jogador dentro da forma. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void tiroNaoAtravessaParede(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        AtiradorDeRebites t = mob(a, Mobs.ATIRADOR_DE_REBITES.get(), new Vec3(4.5, 2, 0.5));
        for (int y = 2; y <= 4; y++) {
            a.setBlock(new BlockPos(4, y, 4), net.minecraft.world.level.block.Blocks.STONE);
        }
        ServerPlayer p = jogador(a, 4.5, 2, 7.5);
        a.runAfterDelay(70, () -> {
            a.assertTrue(t.ataqueEfetivo("tiro").forma().contem(new io.github.dyegotkrd.vaporescama.combate.Vetor(t.getX(), t.getY(), t.getZ()), 0,
                    new io.github.dyegotkrd.vaporescama.combate.Vetor(p.getX(), p.getY() + 0.1, p.getZ())), "o jogador está fora da linha: o teste não prova a parede");
            t.aplicarGolpe(t.ataqueEfetivo("tiro"), dados(AtiradorDeRebites.ID));
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "o tiro atravessou a parede");
            limpar(a, new BlockPos(4, 2, 4), new BlockPos(4, 2, 4));
            a.succeed();
        });
    }

    /** O tiro não é pesado: o escudo erguido segura o dano e não é desativado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void escudoSeguraOTiro(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        AtiradorDeRebites t = mob(a, Mobs.ATIRADOR_DE_REBITES.get(), new Vec3(4.5, 2, 0.5));
        a.assertFalse(dados(AtiradorDeRebites.ID).ataques().get("tiro").pesado(), "o tiro é pesado: o escudo seria desativado");
        ServerPlayer p = jogador(a, 4.5, 2, 6.5);
        p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        p.setYRot(180); // de frente para o atirador: o escudo só segura o que vem da frente
        a.runAfterDelay(70, () -> {
            p.startUsingItem(InteractionHand.OFF_HAND);
            for (int i = 0; i < 6; i++) {
                p.doTick(); // o jogador simulado não é avançado pelo servidor; o escudo só bloqueia depois de 5 ticks
            }
            p.moveTo(a.absoluteVec(new Vec3(4.5, 2, 6.5)), 180, 0); // o doTick aplica gravidade e o tira da linha
            a.assertTrue(p.isBlocking(), "o jogador simulado não está bloqueando: o teste não prova nada");
            t.aplicarGolpe(t.ataqueEfetivo("tiro"), dados(AtiradorDeRebites.ID));
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "o escudo não segurou o tiro");
            a.assertFalse(p.getCooldowns().isOnCooldown(Items.SHIELD), "o tiro desativou o escudo");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void atiradorSoltaRebite(GameTestHelper a) {
        TestesMonstros.trituradorMoi(a, Mobs.REBITE.get(), Items.IRON_NUGGET);
        TestesMonstros.soltaNaMorte(a, Mobs.ATIRADOR_DE_REBITES.get(), Mobs.REBITE.get());
    }

    private static final String LOTE_IA = "vaporescama_t2_ia";

    @BeforeBatch(batch = LOTE_IA)
    public static void antesIa(ServerLevel n) {
        Jogadores.nenhum(n); // só o jogador de cada teste: o mob escolhe o mais perto
    }

    /** Tira os mobs do tier 2 que os testes deixaram com IA (e os jogadores): andariam e atacariam nos lotes seguintes. */
    @AfterBatch(batch = LOTE_IA)
    public static void depoisIa(ServerLevel n) {
        var tipos = casos().stream().map(Caso::tipo).toList();
        List.copyOf(n.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Monstro.class), m -> tipos.contains(m.getType())))
                .forEach(Monstro::discard);
        Jogadores.nenhum(n);
    }

    /**
     * Atirador com IA mirando o jogador a 7 blocos; {@code mexer} ticks depois do começo do aviso o jogador dá 2 passos
     * para o lado. Devolve o jogador, para o teste conferir o dano depois do golpe.
     */
    static ServerPlayer tiroComPasso(GameTestHelper a, int mexer) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        AtiradorDeRebites t = mob(a, Mobs.ATIRADOR_DE_REBITES.get(), new Vec3(4.5, 2, 0.5));
        ServerPlayer p = emCima(a, Jogadores.sobrevivencia(a, 4.5, 7.5));
        var tiro = dados(AtiradorDeRebites.ID).ataques().get("tiro");
        a.runAfterDelay(70, () -> { // a invulnerabilidade de quem entra no mundo
            t.setTarget(p);
            t.setNoAi(false);
            t.iniciar(tiro);
        });
        a.runAfterDelay(70 + mexer, () -> p.moveTo(a.absoluteVec(new Vec3(6.5, 2, 7.5))));
        return p;
    }

    /** Depois da trava ({@code tiro_travar_aviso} ticks antes do golpe), o passo para o lado tira o jogador da linha. */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void miraTravadaDeixaEscapar(GameTestHelper a) {
        var d = dados(AtiradorDeRebites.ID);
        var tiro = d.ataques().get("tiro");
        int trava = (int) d.numero("tiro_travar_aviso");
        a.assertTrue(trava > 1 && trava < tiro.aviso(), "tiro_travar_aviso fora do aviso: o teste não prova nada");
        ServerPlayer p = tiroComPasso(a, tiro.aviso() - trava + 2);
        a.runAfterDelay(70 + tiro.aviso() + tiro.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() == p.getMaxHealth(), "quem saiu da linha depois da trava levou o tiro");
            a.succeed();
        });
    }

    /** Antes da trava a mira segue: o mesmo passo, dado no começo do aviso, não salva (o teste de cima não passa por acaso). */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void miraSegueAntesDaTrava(GameTestHelper a) {
        var tiro = dados(AtiradorDeRebites.ID).ataques().get("tiro");
        ServerPlayer p = tiroComPasso(a, 3);
        a.runAfterDelay(70 + tiro.aviso() + tiro.golpe() + 2, () -> {
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "quem saiu da linha antes da trava escapou: a mira não seguiu");
            a.succeed();
        });
    }

    /** Com o jogador a 3 blocos (abaixo de {@code distancia_recuo}), o atirador se afasta em vez de atirar: mais de 1 bloco em 40 ticks. */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void atiradorRecua(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        // O jogador na borda do molde e o atirador com o molde todo atrás: a fuga reta (até distancia_preferida) cabe no piso.
        AtiradorDeRebites t = mob(a, Mobs.ATIRADOR_DE_REBITES.get(), new Vec3(4.5, 2, 3.5));
        ServerPlayer p = emCima(a, Jogadores.sobrevivencia(a, 4.5, 0.5));
        a.assertTrue(dados(AtiradorDeRebites.ID).numero("distancia_recuo") > 3.5, "distancia_recuo até 3,5: a 3 blocos ele não recua e o teste não prova nada");
        double[] antes = new double[1];
        a.runAfterDelay(70, () -> {
            antes[0] = t.distanceTo(p);
            t.setTarget(p);
            t.setNoAi(false);
        });
        a.runAfterDelay(110, () -> {
            a.assertTrue(t.distanceTo(p) > antes[0] + 1, "distância " + antes[0] + " → " + t.distanceTo(p) + " em 40 ticks: não recuou");
            a.succeed();
        });
    }

    // ------------------------------------------------------------ zangão de latão

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void ferroadaNaLinhaCurta(GameTestHelper a) {
        ZangaoDeLatao z = mob(a, Mobs.ZANGAO_DE_LATAO.get());
        z.setNoGravity(true);
        TestesMonstros.naForma(a, z, "ferroada", new Vec3(4.5, 1, 6.5), new Vec3(4.5, 1, 8.5));
    }

    /** O zumbido sopra para baixo: pega quem está embaixo do zangão e não quem está 2 blocos ao lado. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void zumbidoPegaQuemEstaEmbaixo(GameTestHelper a) {
        ZangaoDeLatao z = mob(a, Mobs.ZANGAO_DE_LATAO.get(), new Vec3(4.5, 5, 4.5));
        z.setNoGravity(true);
        TestesMonstros.naForma(a, z, "zumbido", new Vec3(4.5, 1, 4.5), new Vec3(6.5, 1, 4.5));
    }

    /**
     * Perseguindo, o zangão voa a {@code altura_voo} acima do alvo, fora do alcance da lâmina: solto 5 blocos acima e 7
     * longe, chega ao alcance da ferroada ainda lá em cima (altura no começo do primeiro aviso ≥ {@code altura_voo} − 1).
     */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void zangaoPairaForaDoAlcance(GameTestHelper a) {
        ServerPlayer p = emCima(a, Jogadores.sobrevivencia(a, 4.5, 7.5));
        double voo = dados(ZangaoDeLatao.ID).numero("altura_voo");
        a.assertTrue(voo >= 4, "altura_voo abaixo de 4: a lâmina alcança e o teste não prova nada");
        ZangaoDeLatao z = mob(a, Mobs.ZANGAO_DE_LATAO.get(), new Vec3(4.5, 2 + voo, 0.5));
        z.setTarget(p);
        z.setNoAi(false);
        double[] noAviso = {Double.NaN};
        a.onEachTick(() -> {
            if (Double.isNaN(noAviso[0]) && z.maquina().estado() == io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.AVISO) {
                noAviso[0] = z.getY() - p.getY();
            }
        });
        // Longe da ferroada (7 blocos na horizontal) ele só persegue: o destino do voo é altura_voo acima do alvo. Sem isto o
        // teste passava com altura_voo ignorada (o zangão solto lá em cima não descia a tempo; mutante do log).
        a.runAfterDelay(3, () -> a.assertValueEqual(z.getMoveControl().getWantedY() - p.getY(), voo, "altura do destino do voo acima do alvo"));
        a.succeedWhen(() -> {
            a.assertFalse(Double.isNaN(noAviso[0]), "o zangão não atacou");
            a.assertTrue(noAviso[0] >= voo - 1, "no primeiro aviso o zangão estava " + noAviso[0] + " acima do alvo (altura_voo " + voo + ")");
        });
    }

    /** A ferroada mergulha: na recuperação o zangão está na altura do alvo (é a janela de quem só tem lâmina). */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void ferroadaDesceAteOAlvo(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        ZangaoDeLatao z = mob(a, Mobs.ZANGAO_DE_LATAO.get(), new Vec3(4.5, 7, 2.5));
        ServerPlayer p = emCima(a, Jogadores.sobrevivencia(a, 4.5, 4.5));
        var ferroada = dados(ZangaoDeLatao.ID).ataques().get("ferroada");
        StringBuilder dbg = new StringBuilder(); // o trajeto vai na mensagem: foi o que achou o zangão caindo no aviso
        a.onEachTick(() -> dbg.append(String.format(java.util.Locale.ROOT, " %s:%.2f", z.maquina().estado().name().charAt(0), z.getY() - p.getY())));
        a.runAfterDelay(5, () -> {
            a.assertTrue(z.getY() - p.getY() > 3, "o zangão começou baixo: o teste não prova o mergulho");
            z.setTarget(p);
            z.setNoAi(false);
            z.iniciar(ferroada);
        });
        a.runAfterDelay(5 + ferroada.aviso() + ferroada.golpe() + 4, () -> {
            a.assertValueEqual(z.maquina().estado(), io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.RECUPERACAO, "estado do zangão");
            a.assertTrue(Math.abs(z.getY() - p.getY()) < 1, "na recuperação da ferroada o zangão está " + (z.getY() - p.getY()) + " acima do alvo; trajeto (estado:altura acima do alvo):" + dbg);
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void zangaoSoltaFavoQueQueimaODobro(GameTestHelper a) {
        var queima = net.minecraft.world.item.crafting.RecipeType.SMELTING;
        int favo = new ItemStack(Mobs.FAVO_DE_OLEO.get()).getBurnTime(queima), glandula = new ItemStack(Mobs.GLANDULA_DE_OLEO.get()).getBurnTime(queima);
        a.assertTrue(favo > glandula && glandula > 0, "favo queima " + favo + " ticks, a glândula " + glandula + ": o favo devia queimar mais");
        TestesMonstros.soltaNaMorte(a, Mobs.ZANGAO_DE_LATAO.get(), Mobs.FAVO_DE_OLEO.get());
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoZangaoRegistrado(GameTestHelper a) {
        TestesMonstros.spawnRegistrado(a, ZangaoDeLatao.ID, Mobs.ZANGAO_DE_LATAO.get());
        a.succeed();
    }

    private static final String LOTE_HORA = "vaporescama_t2_hora";
    private static long horaAntes;

    /** O lote mexe no relógio do mundo (o servidor de teste não roda o ciclo do dia): guarda a hora e devolve no fim. */
    @BeforeBatch(batch = LOTE_HORA)
    public static void antesHora(ServerLevel n) {
        horaAntes = n.getDayTime();
    }

    @AfterBatch(batch = LOTE_HORA)
    public static void depoisHora(ServerLevel n) {
        n.setDayTime(horaAntes);
    }

    /**
     * O zangão nasce de dia pelo relógio: à meia-noite, não; ao meio-dia, sim (a luz de tocha não conta). E só vendo o
     * céu: sob teto, ao meio-dia, não. O positivo ao ar livre é o JUnit {@code RegraSpawnTest}: no GameTest nada vê o céu.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_HORA, timeoutTicks = 100)
    public static void zangaoSoDeDiaEAoArLivre(GameTestHelper a) {
        ServerLevel n = a.getLevel();
        BlockPos teto = TestesMonstros.caixaFechada(a, new BlockPos(0, 1, 0), true);
        n.setDayTime(18000);
        a.runAfterDelay(2, () -> {
            a.assertFalse(Mobs.deDia(n), "meia-noite contou como dia");
            n.setDayTime(6000);
        });
        a.runAfterDelay(20, () -> {
            a.assertTrue(Mobs.deDia(n), "meio-dia não contou como dia");
            a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::zangao, Mobs.ZANGAO_DE_LATAO.get(), n, teto, 64), "o zangão nasceu sob teto");
            TestesMonstros.desmontar(a, new BlockPos(0, 1, 0));
            a.succeed();
        });
    }

    // ------------------------------------------------------------ verme-broca

    /** Enterrado (como nasce sobre pedra), a caixa é baixa, o golpe de 10 tira 10 × {@code fracao_enterrado} e só o emergir está na escolha. */
    @GameTest(template = "piso_9x9")
    public static void vermeEnterradoLevaSoAFracao(GameTestHelper a) {
        VermeBroca v = mob(a, Mobs.VERME_BROCA.get());
        var d = dados(VermeBroca.ID);
        a.assertTrue(v.enterrado(), "o verme sobre pedra não nasceu enterrado");
        a.assertTrue(v.getBbHeight() < Mobs.VERME_BROCA.get().getHeight(), "enterrado com a caixa inteira: " + v.getBbHeight());
        a.assertValueEqual(v.escolha(d).stream().map(o -> o.ataque()).toList(), List.of("emergir"), "escolha enterrado");
        float vida = v.getHealth();
        v.hurt(a.getLevel().damageSources().generic(), 10);
        a.assertValueEqual(vida - v.getHealth(), (float) (10 * d.numero("fracao_enterrado")), "dano de um golpe de 10 no verme enterrado");
        a.succeed();
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void emergirPegaEmVolta(GameTestHelper a) {
        TestesMonstros.naForma(a, mob(a, Mobs.VERME_BROCA.get()), "emergir", new Vec3(4.5, 1, 2.5), new Vec3(4.5, 1, 8.0));
    }

    /**
     * Depois de emergir fica exposto: o golpe de 10 tira 10 e o chicote substitui o emergir na escolha; passados
     * {@code ticks_exposto} ticks, parado sobre pedra, enterra-se de novo.
     */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 300)
    public static void vermeEmergeFicaExpostoEVoltaAoChao(GameTestHelper a) {
        VermeBroca v = mob(a, Mobs.VERME_BROCA.get());
        var d = dados(VermeBroca.ID);
        var emergir = d.ataques().get("emergir");
        v.setNoAi(false);
        v.iniciar(emergir);
        int saiu = emergir.aviso() + emergir.golpe();
        a.runAfterDelay(saiu, () -> {
            a.assertFalse(v.enterrado(), "depois do golpe do emergir o verme continua enterrado");
            a.assertTrue(v.getBbHeight() == Mobs.VERME_BROCA.get().getHeight(), "exposto com a caixa baixa: " + v.getBbHeight());
            a.assertValueEqual(v.escolha(d).stream().map(o -> o.ataque()).toList(), List.of("chicote"), "escolha exposto");
            float vida = v.getHealth();
            v.invulnerableTime = 0;
            v.hurt(a.getLevel().damageSources().generic(), 10);
            a.assertValueEqual(vida - v.getHealth(), 10f, "dano de um golpe de 10 no verme exposto");
        });
        a.runAfterDelay(saiu + (int) d.numero("ticks_exposto") - 10, () -> a.assertFalse(v.enterrado(), "enterrou-se antes de ticks_exposto"));
        a.runAfterDelay(saiu + (int) d.numero("ticks_exposto") + 10, () -> {
            a.assertTrue(v.enterrado(), "passados ticks_exposto ticks, parado sobre pedra, o verme não se enterrou");
            a.succeed();
        });
    }

    /** Sobre tábua (fora de {@code vaporescama:verme_cava}) ele não fica enterrado: luta exposto. */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void vermeSobreTabuaNaoSeEnterra(GameTestHelper a) {
        a.setBlock(new BlockPos(4, 0, 4), net.minecraft.world.level.block.Blocks.OAK_PLANKS); // o piso do molde, embaixo do verme
        VermeBroca v = mob(a, Mobs.VERME_BROCA.get());
        v.setNoAi(false);
        a.runAfterDelay(5, () -> {
            a.assertFalse(v.enterrado(), "o verme ficou enterrado sobre tábua");
            a.assertFalse(v.escolha(dados(VermeBroca.ID)).stream().anyMatch(o -> o.ataque().equals("emergir")), "sobre tábua, o emergir continua na escolha");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void vermeSoltaPonta(GameTestHelper a) {
        TestesMonstros.trituradorMoi(a, Mobs.PONTA_DE_BROCA.get(), Items.FLINT);
        TestesMonstros.soltaNaMorte(a, Mobs.VERME_BROCA.get(), Mobs.PONTA_DE_BROCA.get());
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoVermeRegistrado(GameTestHelper a) {
        TestesMonstros.spawnRegistrado(a, VermeBroca.ID, Mobs.VERME_BROCA.get());
        a.succeed();
    }

    /** No escuro, sobre pedra e abaixo de {@code altura_max_spawn}: sim; com luz, não. Tábua e altura: o JUnit. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void vermeNasceNoEscuroSobrePedra(GameTestHelper a) {
        BlockPos escuro = TestesMonstros.caixaFechada(a, new BlockPos(0, 1, 0), false), claro = TestesMonstros.caixaFechada(a, new BlockPos(5, 1, 5), true);
        a.assertTrue(escuro.getY() <= dados(VermeBroca.ID).numero("altura_max_spawn"), "o molde está acima do limite: o teste não prova o escuro");
        a.runAfterDelay(20, () -> {
            var tipo = Mobs.VERME_BROCA.get();
            a.assertTrue(TestesMonstros.aceitaAlgumaVez(Mobs::verme, tipo, a.getLevel(), escuro, 32), "recusou o escuro sobre pedra");
            a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::verme, tipo, a.getLevel(), claro, 64), "aceitou a luz");
            TestesMonstros.desmontar(a, new BlockPos(0, 1, 0));
            TestesMonstros.desmontar(a, new BlockPos(5, 1, 5));
            a.succeed();
        });
    }

    // ------------------------------------------------------------ sapo-alambique

    /** Caça limpa: morto por jogador com o alambique inteiro, cai a carcaça. */
    @GameTest(template = "piso_9x9")
    public static void sapoInteiroDaCarcaca(GameTestHelper a) {
        TestesMonstros.soltaNaMorte(a, Mobs.SAPO_ALAMBIQUE.get(), Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get());
    }

    /**
     * Quebrar o alambique (pouca vida, sem dureza) desarma o sapo e estraga a carcaça: o cuspe sai da escolha e, morto
     * por jogador, nenhuma carcaça cai.
     */
    @GameTest(template = "piso_9x9")
    public static void alambiqueQuebradoEstragaACarcaca(GameTestHelper a) {
        SapoAlambique s = mob(a, Mobs.SAPO_ALAMBIQUE.get());
        var d = dados(SapoAlambique.ID);
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        a.assertTrue(s.escolha(d).stream().anyMatch(o -> o.ataque().equals("cuspe")), "o cuspe não estava na escolha antes da quebra");
        s.hurtParte(s.parteEntidade("alambique"), deJogador(a, p), (float) d.partes().get("alambique").vida());
        a.assertTrue(s.quebrada("alambique"), "um golpe com a vida do alambique não o quebrou");
        a.assertFalse(s.escolha(d).stream().anyMatch(o -> o.ataque().equals("cuspe")), "sem o alambique, o cuspe continua na escolha");
        Vec3 onde = s.position();
        s.invulnerableTime = 0;
        s.hurt(deJogador(a, p), 1000);
        a.assertTrue(s.isDeadOrDying(), "o golpe de 1000 não matou o sapo");
        a.assertValueEqual(TestesMonstros.noChao(a, onde, Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get()), 0, "carcaças do sapo morto sem o alambique");
        a.succeed();
    }

    /** O cuspe envenena quem está no cone (duração e nível do JSON); a cabeçada fere sem envenenar. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void cuspeEnvenena(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        SapoAlambique s = mob(a, Mobs.SAPO_ALAMBIQUE.get(), new Vec3(4.5, 2, 1.5));
        var d = dados(SapoAlambique.ID);
        // A cabeçada é de outro sapo: quem um golpe já atingiu não entra no seguinte do mesmo mob (lista atingidos).
        SapoAlambique s2 = mob(a, Mobs.SAPO_ALAMBIQUE.get(), new Vec3(7.5, 2, 6.5));
        ServerPlayer cone = jogador(a, 4.5, 2, 5.5), perto = jogador(a, 7.5, 2, 7.8);
        a.runAfterDelay(70, () -> {
            s.aplicarGolpe(s.ataqueEfetivo("cuspe"), d);
            var veneno = cone.getEffect(MobEffects.POISON);
            a.assertTrue(veneno != null, "o cuspe não envenenou quem estava no cone");
            a.assertValueEqual(veneno.getDuration(), (int) d.numero("cuspe_veneno_ticks"), "duração do veneno");
            a.assertValueEqual(veneno.getAmplifier(), (int) d.numero("cuspe_veneno_nivel"), "nível do veneno");
            a.assertTrue(perto.getHealth() == perto.getMaxHealth(), "o cuspe pegou quem estava fora do cone: o teste da cabeçada não prova nada");
            float vida = perto.getHealth();
            s2.aplicarGolpe(s2.ataqueEfetivo("cabecada"), d);
            a.assertTrue(perto.getHealth() < vida, "a cabeçada não acertou: o teste não prova nada");
            a.assertFalse(perto.hasEffect(MobEffects.POISON), "a cabeçada envenenou como o cuspe");
            a.succeed();
        });
    }

    /** De cima e por trás o golpe pega o alambique; de frente, na altura da cabeça, o corpo. */
    @GameTest(template = "piso_9x9")
    public static void alambiqueNasCostas(GameTestHelper a) {
        SapoAlambique s = mob(a, Mobs.SAPO_ALAMBIQUE.get());
        AABB alambique = s.parteEntidade("alambique").getBoundingBox(), corpo = s.getBoundingBox();
        Vec3 centro = alambique.getCenter();
        a.assertTrue(TestesMonstros.primeiro(alambique, corpo, centro.add(0, 2, 0), centro), "de cima, o golpe pega o corpo antes do alambique");
        a.assertTrue(TestesMonstros.primeiro(alambique, corpo, s.position().add(0, 1.0, -2.5), s.position().add(0, 1.0, 0)), "por trás, o golpe pega o corpo antes do alambique");
        a.assertTrue(TestesMonstros.primeiro(corpo, alambique, s.position().add(0, 0.5, 2.5), s.position().add(0, 0.5, 0)), "de frente, o golpe pega o alambique antes do corpo");
        a.succeed();
    }

    /** O sapo nasce com água a até {@code raio_agua} blocos: a 6 sim, a 7 não (água posta e conferida no mesmo tick, sem escorrer). */
    @GameTest(template = "piso_9x9")
    public static void sapoNasceComAguaPerto(GameTestHelper a) {
        limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        a.assertValueEqual((int) dados(SapoAlambique.ID).numero("raio_agua"), 6, "raio_agua (o teste põe a água a 6 e a 7)");
        var tipo = Mobs.SAPO_ALAMBIQUE.get();
        BlockPos pos = a.absolutePos(new BlockPos(1, 2, 4)); // em cima do piso, que ocupa o y 1
        a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::sapo, tipo, a.getLevel(), pos, 8), "nasceu sem água perto");
        a.setBlock(new BlockPos(7, 2, 4), net.minecraft.world.level.block.Blocks.WATER);
        a.assertTrue(TestesMonstros.aceitaAlgumaVez(Mobs::sapo, tipo, a.getLevel(), pos, 8), "não nasceu com água a 6 blocos");
        a.setBlock(new BlockPos(7, 2, 4), net.minecraft.world.level.block.Blocks.AIR);
        a.setBlock(new BlockPos(8, 2, 4), net.minecraft.world.level.block.Blocks.WATER);
        a.assertFalse(TestesMonstros.aceitaAlgumaVez(Mobs::sapo, tipo, a.getLevel(), pos, 8), "nasceu com a água a 7 blocos");
        a.setBlock(new BlockPos(8, 2, 4), net.minecraft.world.level.block.Blocks.AIR);
        a.succeed();
    }

    /** O sapo é do pântano: o biome modifier vale no pântano e no mangue, não na planície nem no Nether. */
    @GameTest(template = "piso_3x3")
    public static void spawnDoSapoNoPantano(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var modifier = reg.registryOrThrow(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.BIOME_MODIFIERS)
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "spawn_" + SapoAlambique.ID));
        a.assertTrue(modifier instanceof net.neoforged.neoforge.common.world.BiomeModifiers.AddSpawnsBiomeModifier, "biome modifier do sapo: " + modifier);
        var add = (net.neoforged.neoforge.common.world.BiomeModifiers.AddSpawnsBiomeModifier) modifier;
        a.assertTrue(add.spawners().stream().anyMatch(sp -> sp.type == Mobs.SAPO_ALAMBIQUE.get()), "o biome modifier não põe o sapo");
        var biomas = reg.registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        a.assertTrue(add.biomes().contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.SWAMP)), "o sapo não vale no pântano");
        a.assertTrue(add.biomes().contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP)), "o sapo não vale no mangue");
        a.assertFalse(add.biomes().contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.PLAINS)), "o sapo vale na planície");
        a.assertFalse(add.biomes().contains(biomas.getHolderOrThrow(net.minecraft.world.level.biome.Biomes.NETHER_WASTES)), "o sapo vale no Nether");
        a.succeed();
    }

    // ------------------------------------------------------------ comum aos seis

    record Caso(EntityType<? extends Monstro> tipo, List<Item> itens) {}

    static List<Caso> casos() {
        return List.of(new Caso(Mobs.TECELAO_DE_CABOS.get(), List.of(Mobs.CABO_TRANCADO.get())),
                new Caso(Mobs.OPERARIO_DE_FORJA.get(), List.of(Mobs.PLACA_DE_FORNALHA.get())),
                new Caso(Mobs.ATIRADOR_DE_REBITES.get(), List.of(Mobs.REBITE.get())),
                new Caso(Mobs.ZANGAO_DE_LATAO.get(), List.of(Mobs.FAVO_DE_OLEO.get())),
                new Caso(Mobs.VERME_BROCA.get(), List.of(Mobs.PONTA_DE_BROCA.get())),
                new Caso(Mobs.SAPO_ALAMBIQUE.get(), List.of(Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get())));
    }

    /** Decisão fixa: drop de equipamento só com jogador matando; morto por dano genérico, nenhum dos seis solta nada. */
    @GameTest(template = "piso_9x9")
    public static void dropsDoTier2SoComJogador(GameTestHelper a) {
        for (Caso c : casos()) {
            Monstro m = mob(a, c.tipo());
            Vec3 onde = m.position();
            m.hurt(a.getLevel().damageSources().generic(), 1000);
            a.assertTrue(m.isDeadOrDying(), "o golpe de 1000 não matou o " + m.id());
            for (Item item : c.itens()) {
                a.assertValueEqual(TestesMonstros.noChao(a, onde, item), 0, m.id() + " morto sem jogador soltou " + item);
            }
        }
        a.succeed();
    }

    private static List<TestesMonstros.Ouvido> ouvidos(Monstro m, int desde) {
        var sons = TestesMonstros.SONS;
        return sons.subList(desde, sons.size()).stream().filter(o -> o.onde().distanceTo(m.position()) < 0.5).toList();
    }

    private static List<String> ataques(Monstro m) {
        return m.disparaveis().stream().filter(n -> n.startsWith("telegraph.")).map(n -> n.substring("telegraph.".length())).toList();
    }

    /** Cada ataque toca o aviso dele ao começar, e aviso e golpe de cada ataque são sons próprios do mob. */
    @GameTest(template = "piso_9x9")
    public static void avisoEGolpeDoTier2SaoDeCadaAtaque(GameTestHelper a) {
        for (Caso c : casos()) {
            List<net.minecraft.sounds.SoundEvent> avisos = new java.util.ArrayList<>(), golpes = new java.util.ArrayList<>();
            Monstro primeiro = mob(a, c.tipo());
            List<String> nomes = ataques(primeiro);
            primeiro.discard();
            for (String ataque : nomes) {
                Monstro m = mob(a, c.tipo());
                var aviso = io.github.dyegotkrd.vaporescama.som.Sons.aviso(m.id(), ataque);
                var golpe = io.github.dyegotkrd.vaporescama.som.Sons.golpe(m.id(), ataque);
                a.assertTrue(aviso != null && golpe != null, m.id() + "." + ataque + ": sem aviso ou golpe em Sons");
                int desde = TestesMonstros.SONS.size();
                m.iniciar(m.ataqueEfetivo(ataque));
                a.assertValueEqual(ouvidos(m, desde).stream().map(Object::toString).toList(), List.of(aviso.getLocation().getPath() + "/HOSTILE"), m.id() + "." + ataque + ": sons ao iniciar");
                avisos.add(aviso);
                golpes.add(golpe);
                m.discard();
            }
            a.assertValueEqual(new java.util.HashSet<>(avisos).size(), avisos.size(), c.tipo() + ": avisos repetidos");
            a.assertValueEqual(new java.util.HashSet<>(golpes).size(), golpes.size(), c.tipo() + ": golpes repetidos");
        }
        a.succeed();
    }

    /** O ambiente toca parado e sem alvo, e cala com alvo e no aviso. */
    @GameTest(template = "piso_9x9")
    public static void ambienteDoTier2SoParado(GameTestHelper a) {
        for (Caso c : casos()) {
            Monstro m = mob(a, c.tipo());
            int desde = TestesMonstros.SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(new TestesMonstros.Ouvido(m.position(), io.github.dyegotkrd.vaporescama.som.Sons.de(m.id() + ".ambiente"),
                    net.minecraft.sounds.SoundSource.HOSTILE)), m.id() + ": ambiente parado");
            m.setTarget(jogador(a, 4.5, 1, 6.5));
            desde = TestesMonstros.SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(), m.id() + ": ambiente com alvo");
            m.setTarget(null);
            m.iniciar(m.ataqueEfetivo(ataques(m).get(0)));
            desde = TestesMonstros.SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(), m.id() + ": ambiente no aviso");
            m.discard();
        }
        a.succeed();
    }

    /** O som do golpe sai da troca de estado de verdade (IA ligada depois de {@code iniciar}): um teste por mob. */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoTecelao(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.TECELAO_DE_CABOS.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoOperario(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.OPERARIO_DE_FORJA.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoAtirador(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.ATIRADOR_DE_REBITES.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoZangao(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.ZANGAO_DE_LATAO.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoVerme(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.VERME_BROCA.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 100)
    public static void golpeDoSapo(GameTestHelper a) {
        TestesMonstros.golpeTocaOSomDoAtaque(a, Mobs.SAPO_ALAMBIQUE.get());
    }

    /** Ferido e morto tocam os sons próprios, em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteDoTier2(GameTestHelper a) {
        for (Caso c : casos()) {
            TestesMonstros.danoEMorte(a, mob(a, c.tipo()));
        }
        a.succeed();
    }
}
