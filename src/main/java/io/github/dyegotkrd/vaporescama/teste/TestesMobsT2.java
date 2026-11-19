package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.OperarioDeForja;
import io.github.dyegotkrd.vaporescama.entidade.TecelaoDeCabos;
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
     * Ar de {@code de} a {@code ate} (posições no molde, y 1 a 3): golpe longo atravessa o molde, e o bloco que um teste
     * anterior deixou no mesmo lugar tapava a linha de visão (o cabo falhou assim na primeira rodada).
     */
    static void limpar(GameTestHelper a, BlockPos de, BlockPos ate) {
        for (BlockPos p : BlockPos.betweenClosed(de.atY(1), ate.atY(3))) {
            a.setBlock(p, net.minecraft.world.level.block.Blocks.AIR);
        }
    }

    // ------------------------------------------------------------ tecelão de cabos

    /**
     * O cabo prende quem está na linha (lentidão com a duração e o nível do JSON, dano do JSON) e não quem está fora; a
     * mordida, que não é o cabo, fere sem prender.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void caboPrendeQuemEstaNaLinha(GameTestHelper a) {
        limpar(a, new BlockPos(0, 1, 0), new BlockPos(8, 1, 8));
        TecelaoDeCabos t = mob(a, Mobs.TECELAO_DE_CABOS.get(), new Vec3(4.5, 1, 0.5));
        var d = dados(TecelaoDeCabos.ID);
        ServerPlayer linha = jogador(a, 4.5, 1, 7.5), fora = jogador(a, 7.5, 1, 4.5);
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
        limpar(a, new BlockPos(4, 1, 0), new BlockPos(4, 1, 7));
        TecelaoDeCabos t = mob(a, Mobs.TECELAO_DE_CABOS.get(), new Vec3(4.5, 1, 0.5));
        ServerPlayer p = jogador(a, 4.5, 1, 6.5);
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

    /** Porta com dureza 2 (o corte da lâmina de chifre): o mesmo que o corte 3 do PLAN-0031 faz na porta de dureza 3. */
    @BeforeBatch(batch = LOTE_OPERARIO)
    public static void antesOperario(ServerLevel n) {
        TestesMonstros.recarregar(n, j -> j.get(OperarioDeForja.ID).getAsJsonObject("partes").getAsJsonObject("porta").addProperty("dureza", 2));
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

    // ------------------------------------------------------------ comum aos seis

    record Caso(EntityType<? extends Monstro> tipo, List<Item> itens) {}

    static List<Caso> casos() {
        return List.of(new Caso(Mobs.TECELAO_DE_CABOS.get(), List.of(Mobs.CABO_TRANCADO.get())),
                new Caso(Mobs.OPERARIO_DE_FORJA.get(), List.of(Mobs.PLACA_DE_FORNALHA.get())));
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

    /** Ferido e morto tocam os sons próprios, em HOSTILE. */
    @GameTest(template = "piso_9x9")
    public static void danoEMorteDoTier2(GameTestHelper a) {
        for (Caso c : casos()) {
            TestesMonstros.danoEMorte(a, mob(a, c.tipo()));
        }
        a.succeed();
    }
}
