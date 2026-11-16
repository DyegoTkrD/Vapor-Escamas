package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandlerModifiable;

import java.util.List;

/** Bancada de ajuste e reforços (PLAN-0009, Fase 4). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesAjuste {
    private TestesAjuste() {}

    static final BlockPos BANCADA = new BlockPos(1, 1, 1);

    private static RedeVapor rede(GameTestHelper a) {
        return GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(BANCADA));
    }

    /** Bancada com o equipamento e o material postos direto (a tela não filtra aqui: os testes de recusa usam o funil). */
    static BancadaAjusteBE bancada(GameTestHelper a, ItemStack equipamento, ItemStack material) {
        a.setBlock(BANCADA, Maquinas.AJUSTE.get());
        BancadaAjusteBE be = a.getBlockEntity(BANCADA);
        var tela = (IItemHandlerModifiable) be.itensDaTela();
        tela.setStackInSlot(BancadaAjusteBE.EQUIPAMENTO, equipamento);
        tela.setStackInSlot(BancadaAjusteBE.MATERIAL, material);
        return be;
    }

    static void vaporNaFaixa(GameTestHelper a) {
        rede(a).adicionar(10 - rede(a).vapor()); // volume 2: pressão 5, dentro da faixa 2–9
        a.onEachTick(() -> rede(a).adicionar(10 - rede(a).vapor()));
    }

    static ItemStack comReforcos(ItemStack item, Item... materiais) {
        ItemStack r = item.copy();
        r.set(Componentes.REFORCOS.get(), java.util.Arrays.stream(materiais).map(i -> (Holder<Item>) i.builtInRegistryHolder()).toList());
        return r;
    }

    private static ItemStack oleo(int n) {
        return new ItemStack(VaporEscama.OLEO_DE_CALDRAX.get(), n);
    }

    /** (a) Lâmina + óleo com vapor: sai a lâmina engraxada, mais rápida, e um óleo gasto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void oleoEngraxaALamina(GameTestHelper a) {
        ItemStack lamina = TestesMontagem.laminaMontada();
        BancadaAjusteBE be = bancada(a, lamina.copy(), oleo(2));
        vaporNaFaixa(a);
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(BancadaAjusteBE.SAIDA);
            a.assertTrue(saida.is(lamina.getItem()), "saída: " + saida);
            a.assertValueEqual(saida.get(Componentes.REFORCOS.get()), List.of((Holder<Item>) VaporEscama.OLEO_DE_CALDRAX.get().builtInRegistryHolder()),
                    "reforços da lâmina");
            a.assertValueEqual(saida.get(Componentes.PARTES.get()), lamina.get(Componentes.PARTES.get()), "a lâmina perdeu as partes");
            double antes = Equipamento.de(lamina).orElseThrow().velocidadeAtaque().orElseThrow();
            double depois = Equipamento.de(saida).orElseThrow().velocidadeAtaque().orElseThrow();
            a.assertTrue(depois > antes, "velocidade " + antes + " → " + depois);
            a.assertTrue(be.itens().getStackInSlot(BancadaAjusteBE.EQUIPAMENTO).isEmpty(), "a lâmina ficou na entrada");
            a.assertValueEqual(be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL).getCount(), 1, "óleos que sobraram");
        });
    }

    /** PLAN-0018: lâmina + mandíbula com vapor: sai a lâmina dentada, com o {@code dano} do lado {@code arma} do data map somado. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void mandibulaDentaALamina(GameTestHelper a) {
        ItemStack lamina = TestesMontagem.laminaMontada();
        Item mandibula = io.github.dyegotkrd.vaporescama.entidade.Mobs.MANDIBULA_MECANICA.get();
        BancadaAjusteBE be = bancada(a, lamina.copy(), new ItemStack(mandibula));
        vaporNaFaixa(a);
        double soma = io.github.dyegotkrd.vaporescama.equipamento.Reforco.de(new ItemStack(mandibula)).orElseThrow().arma().orElseThrow().dano();
        a.assertTrue(soma > 0, "a mandíbula sem dano no lado arma do reforco.json");
        a.succeedWhen(() -> {
            ItemStack saida = be.itens().getStackInSlot(BancadaAjusteBE.SAIDA);
            a.assertTrue(saida.is(lamina.getItem()), "saída: " + saida);
            a.assertValueEqual(saida.get(Componentes.REFORCOS.get()), List.of((Holder<Item>) mandibula.builtInRegistryHolder()), "reforços da lâmina");
            double antes = Equipamento.de(lamina).orElseThrow().dano().orElseThrow();
            double depois = Equipamento.de(saida).orElseThrow().dano().orElseThrow();
            a.assertTrue(Math.abs(depois - (antes + soma)) < 1e-9, "dano " + antes + " → " + depois + ", esperado +" + soma);
        });
    }

    private static void naoComeca(GameTestHelper a, BancadaAjusteBE be, String caso) {
        int material = be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL).getCount();
        a.runAfterDelay(30, () -> {
            a.assertValueEqual(be.progresso(), 0.0, "progresso com " + caso);
            a.assertValueEqual(be.itens().getStackInSlot(BancadaAjusteBE.MATERIAL).getCount(), material, "material gasto com " + caso);
            a.succeed();
        });
    }

    /** (b) Lâmina já engraxada + óleo: encaixe cheio, não começa e nada é gasto. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void encaixeCheioNaoComeca(GameTestHelper a) {
        BancadaAjusteBE be = bancada(a, comReforcos(TestesMontagem.laminaMontada(), VaporEscama.OLEO_DE_CALDRAX.get()), oleo(2));
        vaporNaFaixa(a);
        naoComeca(a, be, "encaixe cheio");
    }

    /** (c) Item sem encaixe (espada de ferro) e lâmina já cheia: o compartimento recusa; material só no compartimento dele. */
    @GameTest(template = "piso_3x3", timeoutTicks = 20)
    public static void compartimentosRecusamOQueNaoCabe(GameTestHelper a) {
        BancadaAjusteBE be = bancada(a, ItemStack.EMPTY, ItemStack.EMPTY);
        var funil = be.itens();
        a.assertTrue(funil.insertItem(BancadaAjusteBE.EQUIPAMENTO, new ItemStack(Items.IRON_SWORD), false).is(Items.IRON_SWORD), "a espada de ferro entrou");
        ItemStack cheia = comReforcos(TestesMontagem.laminaMontada(), VaporEscama.OLEO_DE_CALDRAX.get());
        a.assertFalse(funil.insertItem(BancadaAjusteBE.EQUIPAMENTO, cheia, false).isEmpty(), "a lâmina sem encaixe livre entrou");
        a.assertFalse(funil.insertItem(BancadaAjusteBE.EQUIPAMENTO, oleo(1), false).isEmpty(), "o óleo entrou no compartimento do equipamento");
        a.assertFalse(funil.insertItem(BancadaAjusteBE.MATERIAL, new ItemStack(Items.DIRT), false).isEmpty(), "terra entrou como material");
        a.assertTrue(funil.insertItem(BancadaAjusteBE.EQUIPAMENTO, TestesMontagem.laminaMontada(), false).isEmpty(), "o funil não pôs a lâmina");
        a.assertTrue(funil.insertItem(BancadaAjusteBE.MATERIAL, oleo(3), false).isEmpty(), "o funil não pôs o óleo");
        a.assertTrue(funil.insertItem(BancadaAjusteBE.SAIDA, TestesMontagem.laminaMontada(), false).is(TestesMontagem.laminaMontada().getItem()),
                "o funil pôs na saída");
        a.assertTrue(funil.extractItem(BancadaAjusteBE.EQUIPAMENTO, 1, false).isEmpty(), "o funil tirou o equipamento");
        a.assertTrue(funil.extractItem(BancadaAjusteBE.MATERIAL, 1, false).isEmpty(), "o funil tirou o material");
        a.succeed();
    }

    /** (d) Com vapor abaixo da mínima da faixa (pressão 1, faixa a partir de 2) não progride nem gasta vapor. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void abaixoDaMinimaNaoProgride(GameTestHelper a) {
        BancadaAjusteBE be = bancada(a, TestesMontagem.laminaMontada(), oleo(2));
        rede(a).adicionar(2); // volume 2: pressão 1
        naoComeca(a, be, "pressão abaixo da mínima");
        a.runAfterDelay(29, () -> a.assertTrue(Math.abs(rede(a).vapor() - 2) < 1e-9, "gastou vapor parada: " + rede(a).vapor()));
    }

    /** (e) Saída ocupada: não começa. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void saidaOcupadaNaoComeca(GameTestHelper a) {
        BancadaAjusteBE be = bancada(a, TestesMontagem.laminaMontada(), oleo(2));
        ((IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(BancadaAjusteBE.SAIDA, TestesMontagem.marteloMontado());
        vaporNaFaixa(a);
        naoComeca(a, be, "saída ocupada");
    }

    /** Revisão rodada 1: no estouro a bancada quebra e solta o que tinha (a lâmina com as partes e os óleos). */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void estouroSoltaOsItens(GameTestHelper a) {
        ItemStack lamina = TestesMontagem.laminaMontada();
        bancada(a, lamina.copy(), oleo(2));
        var d = io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de("bancada_ajuste", io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Ajuste.class).orElseThrow();
        // Acima do estouro a cada tick até a bancada quebrar (revisão do PLAN-0010, rodada 1: posto uma vez, com prazo de 40).
        Runnable estourar = () -> {
            var r = rede(a);
            if (r != null) r.adicionar((d.faixa().estouro() + 1) * r.volume() - r.vapor());
        };
        estourar.run();
        a.onEachTick(estourar);
        a.succeedWhen(() -> {
            a.assertBlockNotPresent(Maquinas.AJUSTE.get(), BANCADA);
            var soltos = a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(a.absolutePos(BANCADA)).inflate(3)).stream().map(e -> e.getItem()).toList();
            a.assertTrue(soltos.stream().anyMatch(i -> ItemStack.isSameItemSameComponents(i, lamina)), "a lâmina não caiu inteira: " + soltos);
            a.assertValueEqual(soltos.stream().filter(i -> i.is(VaporEscama.OLEO_DE_CALDRAX.get())).mapToInt(ItemStack::getCount).sum(), 2, "óleos soltos");
        });
    }

    /**
     * Revisão rodada 1: vazando (acima da máxima, abaixo do estouro), a bancada trabalha no fator máximo, gasta
     * {@code fator_vazamento} vezes o consumo e mostra perigo.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void vazandoGastaMaisEMostraPerigo(GameTestHelper a) {
        BancadaAjusteBE be = bancada(a, TestesMontagem.laminaMontada(), oleo(2));
        var d = io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de("bancada_ajuste", io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Ajuste.class).orElseThrow();
        double pressao = (d.faixa().maxima() + d.faixa().estouro()) / 2, cheio = pressao * rede(a).volume();
        a.assertTrue(d.fatorVazamento() > 1, "fator_vazamento 1 no JSON: o teste não prova nada");
        double[] gasto = {0};
        rede(a).adicionar(cheio - rede(a).vapor());
        a.onEachTick(() -> {
            gasto[0] += cheio - rede(a).vapor();
            rede(a).adicionar(cheio - rede(a).vapor());
        });
        a.runAfterDelay(20, () -> {
            double total = gasto[0] + cheio - rede(a).vapor();
            double esperado = be.progresso() / d.fatorMaximo() * d.consumo() * d.fatorVazamento();
            a.assertTrue(be.progresso() > 0, "não trabalhou vazando");
            a.assertTrue(Math.abs(total - esperado) < 1e-6, "gastou " + total + " em " + be.progresso() + " de progresso; esperado " + esperado);
            a.assertTrue(a.getBlockState(BANCADA).getValue(io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE)
                    == io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PERIGO, "o bloco não mostra perigo");
            a.succeed();
        });
    }
}
