package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.TecelaoDeCabos;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.dados;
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

    // ------------------------------------------------------------ comum aos seis

    record Caso(EntityType<? extends Monstro> tipo, List<Item> itens) {}

    static List<Caso> casos() {
        return List.of(new Caso(Mobs.TECELAO_DE_CABOS.get(), List.of(Mobs.CABO_TRANCADO.get())));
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
