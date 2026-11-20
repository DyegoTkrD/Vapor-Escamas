package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.DadosMontaria;
import io.github.dyegotkrd.vaporescama.entidade.ItemMontaria;
import io.github.dyegotkrd.vaporescama.entidade.Montaria;
import io.github.dyegotkrd.vaporescama.entidade.Montarias;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * Montarias (PLAN-0037). Lote próprio ({@link #LOTE}): o {@code @AfterBatch} tira as montarias (são persistentes) e os
 * jogadores, mesmo com o teste falho, e devolve os números das montarias que algum teste trocou.
 *
 * <p>O servidor não simula a montaria controlada por jogador (é o cliente do piloto quem a move), então velocidade e
 * pulo não se medem aqui: os testes conferem os atributos, e o deslocamento é do roteiro em jogo.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMontarias {
    private TestesMontarias() {}

    static final String LOTE = "vaporescama_montaria";
    private static final java.util.Map<String, DadosMontaria.Montaria> TROCADOS = new java.util.concurrent.ConcurrentHashMap<>();

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel n) {
        n.getEntities(EntityTypeTest.forClass(Montaria.class), m -> true).forEach(Montaria::discard);
        TROCADOS.forEach(DadosMontaria::trocar);
        TROCADOS.clear();
        Jogadores.nenhum(n);
    }

    /** Troca os números de uma montaria até o fim do lote. */
    static void trocar(String id, java.util.function.UnaryOperator<DadosMontaria.Montaria> mudar) {
        var atual = DadosMontaria.de(id).orElseThrow();
        TROCADOS.putIfAbsent(id, atual);
        DadosMontaria.trocar(id, mudar.apply(atual));
    }

    static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        return TestesMonstros.jogador(a, x, 1, z);
    }

    /** Coloca pelo item, com {@code dono}, em {@code onde} no molde (limpa o ar em volta antes). */
    @SuppressWarnings("unchecked")
    static <T extends Montaria> T colocar(GameTestHelper a, DeferredItem<ItemMontaria> item, ServerPlayer dono, Vec3 onde) {
        BlockPos base = BlockPos.containing(onde);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 2, 1))) {
            a.setBlock(p, Blocks.AIR);
        }
        Montaria m = item.get().colocar(a.getLevel(), dono, a.absoluteVec(onde));
        a.assertTrue(m != null, item.getId() + " não foi colocado");
        return (T) m;
    }

    static Montaria andarilho(GameTestHelper a, ServerPlayer dono) {
        return colocar(a, Montarias.ITEM_ANDARILHO, dono, new Vec3(4.5, 1, 4.5));
    }

    // ------------------------------------------------------------ Fase 1: dono, montar, recolher, atributos

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void itemColocaComDonoEODonoMonta(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 2.5, 4.5);
        Montaria m = andarilho(a, dono);
        a.assertEntityPresent(Montarias.ANDARILHO_DE_PISTAO.get(), new BlockPos(4, 1, 4));
        a.assertValueEqual(m.getOwnerUUID(), dono.getUUID(), "dono gravado");
        dono.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertTrue(dono.getVehicle() == m, "o dono não montou");
        a.assertTrue(m.getControllingPassenger() == dono, "o dono montado não controla");
        a.succeed();
    }

    /** Caso "Dono": o jogador B não monta nem recolhe a montaria de A. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void outroJogadorNaoMontaNemRecolhe(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 2.5, 4.5), outro = jogador(a, 6.5, 4.5);
        Montaria m = andarilho(a, dono);
        outro.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertTrue(outro.getVehicle() == null, "outro jogador montou");
        outro.setShiftKeyDown(true);
        outro.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertTrue(m.isAlive() && !m.isRemoved(), "outro jogador recolheu");
        a.assertFalse(outro.getInventory().hasAnyMatching(s -> s.is(Montarias.ITEM_ANDARILHO.get())), "outro jogador ganhou o item");
        a.succeed();
    }

    /** Caso "Recolher": o dono agachado, de mão vazia, recolhe; a entidade some e 1 item vai ao inventário. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void donoAgachadoRecolhe(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 2.5, 4.5);
        Montaria m = andarilho(a, dono);
        dono.setShiftKeyDown(true);
        dono.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertTrue(m.isRemoved(), "a montaria não sumiu");
        a.assertValueEqual(dono.getInventory().countItem(Montarias.ITEM_ANDARILHO.get()), 1, "itens no inventário");
        a.succeed();
    }

    /** Caso "Atributos do JSON": vida, velocidade, pulo, degrau e queda segura do andarilho recém-colocado. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void atributosDoAndarilhoVemDoJson(GameTestHelper a) {
        Montaria m = andarilho(a, jogador(a, 2.5, 4.5));
        var d = DadosMontaria.de("andarilho_de_pistao").orElseThrow();
        a.assertValueEqual(m.getAttributeValue(Attributes.MOVEMENT_SPEED), d.velocidade(), "MOVEMENT_SPEED");
        a.assertValueEqual(m.getAttributeValue(Attributes.JUMP_STRENGTH), d.salto(), "JUMP_STRENGTH");
        a.assertValueEqual(m.getAttributeValue(Attributes.STEP_HEIGHT), d.degrau(), "STEP_HEIGHT");
        a.assertValueEqual(m.getAttributeValue(Attributes.SAFE_FALL_DISTANCE), d.quedaSegura(), "SAFE_FALL_DISTANCE");
        a.assertValueEqual((double) m.getMaxHealth(), d.vida(), "vida");
        a.assertValueEqual(d.velocidade(), 0.25, "velocidade do plano");
        a.assertValueEqual(d.salto(), 0.6, "salto do plano");
        a.succeed();
    }

    /** Caso "Parada vazia": sem piloto, não sai do lugar em 100 ticks. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 140)
    public static void semPilotoNaoSaiDoLugar(GameTestHelper a) {
        Montaria m = andarilho(a, jogador(a, 1.5, 1.5));
        Vec3 antes = m.position();
        a.runAfterDelay(100, () -> {
            a.assertTrue(Math.hypot(m.getX() - antes.x, m.getZ() - antes.z) < 1e-3, "andou sem piloto: " + antes + " → " + m.position());
            a.succeed();
        });
    }
}
