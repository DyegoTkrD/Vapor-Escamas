package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Reforços de armadura no fôlego: engraxada e forrada (PLAN-0009, Fase 7). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesFolego {
    private TestesFolego() {}

    private static ServerPlayer jogador(GameTestHelper a, double x, ItemStack peitoral) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        p.setItemSlot(EquipmentSlot.CHEST, peitoral);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, 4.5));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /** Fôlego guardado como o de quem acabou de esquivar agora (as chaves que a Esquiva grava). */
    private static void folego(GameTestHelper a, ServerPlayer p, double valor) {
        p.getPersistentData().putDouble("vaporescama:folego", valor);
        p.getPersistentData().putLong("vaporescama:folego_em", a.getLevel().getGameTime());
    }

    /**
     * Peitoral engraxado pela bancada de ajuste: com fôlego para uma esquiva só sem o reforço (custo cheio), o jogador
     * esquiva duas vezes; sem o reforço, uma.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void peitoralEngraxadoDaUmaEsquivaAMais(GameTestHelper a) {
        BancadaAjusteBE be = TestesAjuste.bancada(a, new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get()),
                new ItemStack(VaporEscama.OLEO_DE_CALDRAX.get()));
        TestesAjuste.vaporNaFaixa(a);
        Esquiva.Numeros n = Esquiva.numeros();
        double justo = 2 * n.custo() - 1; // uma esquiva cheia e não a segunda
        int passo = n.recarga() + 1; // sem recuperar: a espera do fôlego é maior que a recarga
        a.assertTrue(passo < n.esperaRegen(), "a recarga passa da espera do fôlego: o teste não isola o custo");
        ServerPlayer[] p = new ServerPlayer[2];
        a.startSequence()
                .thenWaitUntil(() -> a.assertFalse(be.itens().getStackInSlot(BancadaAjusteBE.SAIDA).isEmpty(), "ajustando"))
                .thenExecute(() -> {
                    p[0] = jogador(a, 2.5, new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get()));
                    p[1] = jogador(a, 6.5, be.itens().getStackInSlot(BancadaAjusteBE.SAIDA).copy());
                    for (ServerPlayer j : p) {
                        folego(a, j, justo);
                        a.assertTrue(Esquiva.tentar(j, 0, 0), "primeira esquiva recusada");
                    }
                })
                .thenIdle(passo)
                .thenExecute(() -> {
                    a.assertFalse(Esquiva.tentar(p[0], 0, 0), "sem reforço esquivou duas vezes com " + justo + " de fôlego");
                    a.assertTrue(Esquiva.tentar(p[1], 0, 0), "engraxado não esquivou a segunda vez (custo " + Esquiva.numeros(p[1]).custo() + ")");
                })
                .thenSucceed();
    }

    /** Peitoral forrado: depois da espera e de 20 ticks, o fôlego está acima do de quem não tem o reforço. */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void peitoralForradoRecuperaAntes(GameTestHelper a) {
        ItemStack forrado = TestesAjuste.comReforcos(new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get()), VaporEscama.ESCAMA_TERMICA.get());
        ServerPlayer sem = jogador(a, 2.5, new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get())), com = jogador(a, 6.5, forrado);
        Esquiva.Numeros n = Esquiva.numeros();
        folego(a, sem, 10);
        folego(a, com, 10);
        a.runAfterDelay(n.esperaRegen() + 20, () -> {
            long agora = a.getLevel().getGameTime();
            double fSem = Esquiva.folego(sem, Esquiva.numeros(sem), agora), fCom = Esquiva.folego(com, Esquiva.numeros(com), agora);
            a.assertTrue(fCom > fSem, "forrado " + fCom + ", sem reforço " + fSem);
            a.succeed();
        });
    }

    /**
     * Revisão rodada 1: o que se recuperou antes de trocar a armadura fica com a recuperação de então. Esquiva sem
     * reforço, recupera 10 ticks, veste o peitoral forrado: o fôlego na hora da troca não muda, e daí em diante sobe
     * mais rápido.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void trocarAArmaduraNaoMudaOFolegoJaRecuperado(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, ItemStack.EMPTY);
        p.doTick(); // o primeiro tick registra o que está vestido
        Esquiva.Numeros n = Esquiva.numeros();
        folego(a, p, n.custo() + 10);
        a.assertTrue(Esquiva.tentar(p, 0, 0), "esquiva recusada");
        double[] naTroca = new double[1];
        a.startSequence()
                .thenIdle(n.esperaRegen() + 10)
                .thenExecute(() -> {
                    long agora = a.getLevel().getGameTime();
                    double antes = Esquiva.folego(p, Esquiva.numeros(p), agora);
                    a.assertTrue(antes > 10, "não recuperou nada antes da troca: " + antes);
                    p.setItemSlot(EquipmentSlot.CHEST, TestesAjuste.comReforcos(new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get()),
                            VaporEscama.ESCAMA_TERMICA.get()));
                    p.doTick(); // dispara a troca de equipamento
                    a.assertTrue(Esquiva.numeros(p).regen() > n.regen(), "o peitoral forrado não mudou a recuperação");
                    naTroca[0] = Esquiva.folego(p, Esquiva.numeros(p), agora);
                    a.assertTrue(Math.abs(naTroca[0] - antes) < 1e-9, "trocar a armadura mudou o fôlego já recuperado: " + antes + " → " + naTroca[0]);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    double depois = Esquiva.folego(p, Esquiva.numeros(p), a.getLevel().getGameTime());
                    a.assertTrue(depois > naTroca[0] + 10 * n.regen() + 1e-9, "depois da troca subiu " + (depois - naTroca[0]) + " em 10 ticks");
                })
                .thenSucceed();
    }

    /** Revisão rodada 1: com as quatro peças engraxadas, o custo fica no piso de {@code combate/habilidades.json}, não no produto. */
    @GameTest(template = "piso_9x9", timeoutTicks = 20)
    public static void fatoresDoFolegoTemPiso(GameTestHelper a) {
        ServerPlayer p = jogador(a, 4.5, ItemStack.EMPTY);
        for (var peca : Equipamentos.ARMADURA_DE_ADAMANTINO) {
            ItemStack s = TestesAjuste.comReforcos(new ItemStack(peca.get()), VaporEscama.OLEO_DE_CALDRAX.get());
            p.setItemSlot(((net.minecraft.world.item.ArmorItem) s.getItem()).getEquipmentSlot(), s);
        }
        double produto = io.github.dyegotkrd.vaporescama.equipamento.Habilidades.vestido(p, "folego", "fator_custo");
        double piso = io.github.dyegotkrd.vaporescama.equipamento.Habilidades.pisoFolego();
        a.assertTrue(produto < piso, "o produto " + produto + " não passa do piso " + piso + ": o teste não prova nada");
        a.assertTrue(Math.abs(Esquiva.numeros(p).custo() - Esquiva.numeros().custo() * piso) < 1e-9,
                "custo " + Esquiva.numeros(p).custo() + ", piso dá " + Esquiva.numeros().custo() * piso);
        a.succeed();
    }
}
