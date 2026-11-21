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
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;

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

    /** Cantos dos tanques montados neste lote ({@link TestesMobsAgua#tanque}), para desmontar no fim. */
    private static final java.util.List<BlockPos> TANQUES = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** Lote que troca os números das montarias ({@link #trocar}): os testes de um lote rodam juntos, e a troca vazaria. */
    static final String LOTE_DADOS = "vaporescama_montaria_dados";

    @AfterBatch(batch = LOTE_DADOS)
    public static void depoisDados(ServerLevel n) {
        depois(n);
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel n) {
        TANQUES.forEach(c -> TestesMobsAgua.esvaziar(n, c, true));
        TANQUES.clear();
        n.getEntities(EntityTypeTest.forClass(Monstro.class), m -> true).stream()
                .filter(m -> m.getTags().contains(LOTE)).forEach(Monstro::discard);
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
    // ------------------------------------------------------------ Fase 2: arraia

    static BlockPos tanque(GameTestHelper a) {
        BlockPos c = TestesMobsAgua.tanque(a);
        TANQUES.add(c);
        return c;
    }

    /** Piloto montado em {@code m}, no tanque; a cada tick um {@code doTick} (o servidor não avança o jogador simulado). */
    static ServerPlayer montadoNaAgua(GameTestHelper a, Montaria m) {
        ServerPlayer p = TestesMobsAgua.jogador(a, new Vec3(2.5, 2, 2.5));
        p.startRiding(m, true);
        a.assertTrue(p.getVehicle() == m, "não montou");
        p.setAirSupply(p.getMaxAirSupply()); // o tick de montagem do jogador, já na água, gastou 1
        return p;
    }

    /** {@code ticks} ticks do jogador; no fim, o menor ar visto e o que aconteceu no primeiro tick em que o ar caiu. */
    static void respirar(GameTestHelper a, ServerPlayer p, int ticks, java.util.function.BiConsumer<Integer, String> fim) {
        int[] menor = {p.getAirSupply()}, n = {0};
        String[] caiu = {"nunca"};
        a.onEachTick(() -> {
            if (n[0]++ < ticks) {
                p.doTick();
                if (p.getAirSupply() < menor[0] && caiu[0].equals("nunca")) {
                    caiu[0] = "tick " + n[0] + ", montado em " + p.getVehicle() + ", olho na água " + p.isEyeInFluidType(net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE.value());
                }
                menor[0] = Math.min(menor[0], p.getAirSupply());
            }
        });
        a.runAfterDelay(ticks + 2, () -> fim.accept(menor[0], caiu[0]));
    }

    /** Caso "Ar do piloto": montado na arraia e submerso, o ar fica no máximo por 100 ticks. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 160)
    public static void arraiaGuardaOArDoPiloto(GameTestHelper a) {
        tanque(a);
        ServerPlayer dono = TestesMobsAgua.jogador(a, new Vec3(8.5, TestesMobsAgua.TOPO + 1, 4.5));
        Montaria m = colocar(a, Montarias.ITEM_ARRAIA, dono, new Vec3(4.5, 2, 4.5));
        ServerPlayer p = montadoNaAgua(a, m);
        respirar(a, p, 100, (menor, caiu) -> {
            a.assertTrue(p.isEyeInFluidType(net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE.value()), "o piloto não está submerso");
            a.assertTrue(menor == p.getMaxAirSupply(), "o ar do piloto na arraia caiu a " + menor + " (" + caiu + ")");
            a.succeed();
        });
    }

    /** O contrário: sem {@code ar_do_piloto} (o andarilho no fundo) e desmontado da arraia, o ar cai. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 160)
    public static void semArDoPilotoOArCai(GameTestHelper a) {
        tanque(a);
        ServerPlayer dono = TestesMobsAgua.jogador(a, new Vec3(8.5, TestesMobsAgua.TOPO + 1, 4.5));
        Montaria andarilho = colocar(a, Montarias.ITEM_ANDARILHO, dono, new Vec3(3.5, 2, 3.5));
        ServerPlayer noAndarilho = montadoNaAgua(a, andarilho);
        ServerPlayer solto = TestesMobsAgua.jogador(a, new Vec3(5.5, 2, 5.5));
        respirar(a, noAndarilho, 100, (menor, caiu) -> a.assertTrue(menor < noAndarilho.getMaxAirSupply(), "o ar no andarilho não caiu: " + menor));
        respirar(a, solto, 100, (menor, caiu) -> {
            a.assertTrue(menor < solto.getMaxAirSupply(), "o ar de quem está sem montaria não caiu: " + menor);
            a.succeed();
        });
    }

    /** Caso "Portal": a arraia não muda para o Nether; o andarilho (lista vazia) muda. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void arraiaNaoVaiAoNether(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 1.5, 1.5);
        ServerLevel nether = a.getLevel().getServer().getLevel(Level.NETHER);
        a.assertTrue(nether != null, "o servidor de teste não tem o Nether");
        Montaria arraia = colocar(a, Montarias.ITEM_ARRAIA, dono, new Vec3(4.5, 1, 4.5));
        Montaria andarilho = colocar(a, Montarias.ITEM_ANDARILHO, dono, new Vec3(4.5, 1, 7.5));
        a.assertFalse(arraia.canChangeDimensions(a.getLevel(), nether), "a arraia vai ao Nether");
        a.assertTrue(arraia.canChangeDimensions(a.getLevel(), a.getLevel()), "a arraia não fica no Overworld");
        a.assertTrue(andarilho.canChangeDimensions(a.getLevel(), nether), "o andarilho não vai ao Nether");
        a.succeed();
    }

    /** O item fora de uma dimensão permitida é recusado: a lista da arraia trocada por só o Nether, usada no Overworld. */
    @GameTest(template = "piso_9x9", batch = LOTE_DADOS)
    public static void itemDaArraiaRecusadoForaDaDimensao(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 1.5, 1.5);
        colocar(a, Montarias.ITEM_ARRAIA, dono, new Vec3(4.5, 1, 2.5)); // controle: com a lista do JSON, coloca
        trocar("arraia_de_cobre", d -> new DadosMontaria.Montaria(d.vida(), d.velocidade(), d.fatorRe(), d.fatorLado(), d.salto(), d.degrau(),
                d.quedaSegura(), d.ticksAtordoada(), d.arDoPiloto(), java.util.List.of("minecraft:the_nether")));
        BlockPos livre = new BlockPos(4, 1, 6);
        for (BlockPos p : BlockPos.betweenClosed(livre.offset(-1, 0, -1), livre.offset(1, 2, 1))) {
            a.setBlock(p, Blocks.AIR);
        }
        a.assertTrue(Montarias.ITEM_ARRAIA.get().colocar(a.getLevel(), dono, a.absoluteVec(new Vec3(4.5, 1, 6.5))) == null, "colocou fora da dimensão");
        a.assertValueEqual(a.getEntities(Montarias.ARRAIA_DE_COBRE.get()).size(), 1, "arraias no molde");
        a.succeed();
    }

    /**
     * O ar do piloto vem do dado sincronizado da entidade, não de {@code DadosMontaria}: no cliente de um servidor dedicado
     * os dados não existem, e o evento de respirar corre lá também (revisão). Aqui a entidade diz o contrário do JSON.
     */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void arDoPilotoVemDaEntidade(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 1.5, 1.5);
        Montaria m = colocar(a, Montarias.ITEM_ARRAIA, dono, new Vec3(4.5, 1, 4.5));
        dono.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertTrue(dono.getVehicle() == m, "não montou");
        a.assertTrue(m.arDoPiloto(), "a arraia colocada não leva ar_do_piloto");
        var d = m.dados().orElseThrow();
        m.aplicarDados(new DadosMontaria.Montaria(d.vida(), d.velocidade(), d.fatorRe(), d.fatorLado(), d.salto(), d.degrau(),
                d.quedaSegura(), d.ticksAtordoada(), false, d.dimensoes()));
        var e = new net.neoforged.neoforge.event.entity.living.LivingBreatheEvent(dono, false, 1, 0);
        Montarias.aoRespirar(e);
        a.assertFalse(e.canBreathe(), "o ar do piloto seguiu DadosMontaria, não a entidade");
        a.succeed();
    }

    /** Máquina não respira: as duas, submersas e sem ar, não perdem vida (senão a arraia afogava com o piloto a bordo). */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 100)
    public static void montariaNaoAfoga(GameTestHelper a) {
        tanque(a);
        ServerPlayer dono = TestesMobsAgua.jogador(a, new Vec3(8.5, TestesMobsAgua.TOPO + 1, 4.5));
        Montaria arraia = Montarias.ITEM_ARRAIA.get().colocar(a.getLevel(), dono, a.absoluteVec(new Vec3(3.5, TestesMobsAgua.FUNDO + 2, 3.5)));
        Montaria andarilho = Montarias.ITEM_ANDARILHO.get().colocar(a.getLevel(), dono, a.absoluteVec(new Vec3(5.5, TestesMobsAgua.FUNDO + 1, 5.5)));
        a.assertTrue(arraia != null && andarilho != null, "não colocou no tanque");
        arraia.setAirSupply(0);
        andarilho.setAirSupply(0);
        a.runAfterDelay(60, () -> {
            for (Montaria m : java.util.List.of(arraia, andarilho)) {
                a.assertTrue(m.isEyeInFluidType(net.neoforged.neoforge.common.NeoForgeMod.WATER_TYPE.value()), m.id() + " não está submersa");
                a.assertValueEqual(m.getHealth(), m.getMaxHealth(), "vida de " + m.id() + " submersa");
            }
            a.succeed();
        });
    }

    /** Atordoada, não se recolhe: recolher e recolocar apagava o atordoamento (revisão). */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void atordoadaNaoSeRecolhe(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 2.5, 4.5);
        Montaria m = andarilho(a, dono);
        dono.interactOn(m, InteractionHand.MAIN_HAND);
        m.derrubar(dono);
        a.assertTrue(m.atordoada(), "não ficou atordoada");
        dono.setShiftKeyDown(true);
        dono.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertFalse(m.isRemoved(), "recolheu atordoada");
        a.assertValueEqual(dono.getInventory().countItem(Montarias.ITEM_ANDARILHO.get()), 0, "itens no inventário");
        a.succeed();
    }

    /** Laço não prende a montaria (nem a alheia): senão outro jogador a arrastava para a lava e levava o item. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void lacoNaoPrende(GameTestHelper a) {
        ServerPlayer dono = jogador(a, 2.5, 4.5), outro = jogador(a, 6.5, 4.5);
        Montaria m = andarilho(a, dono);
        outro.setItemInHand(InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.LEAD));
        outro.interactOn(m, InteractionHand.MAIN_HAND);
        a.assertFalse(m.isLeashed(), "outro jogador prendeu a montaria com laço");
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 3: combate

    /** Soldado sem IA em 4,5 / 1 / 4,5 olhando para +Z (marcado para o {@code @AfterBatch}). */
    static Monstro soldado(GameTestHelper a) {
        Monstro s = TestesMonstros.mob(a, Mobs.SOLDADO_AUTOMATO.get());
        s.addTag(LOTE);
        return s;
    }

    /** Andarilho em 4,5 / 1 / 6,5 (na frente do soldado) com o dono montado. */
    static ServerPlayer montadoNaFrente(GameTestHelper a, Montaria[] montaria) {
        ServerPlayer p = jogador(a, 4.5, 8.5);
        montaria[0] = colocar(a, Montarias.ITEM_ANDARILHO, p, new Vec3(4.5, 1, 6.5));
        p.interactOn(montaria[0], InteractionHand.MAIN_HAND);
        a.assertTrue(p.getVehicle() == montaria[0], "não montou");
        return p;
    }

    /** Casos "Golpe pesado" e "Atordoada": o pistão derruba; a montaria recusa no tick 50 e aceita no 101. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 200)
    public static void pistaoDerrubaEAtordoa(GameTestHelper a) {
        Monstro s = soldado(a);
        Montaria[] m = new Montaria[1];
        ServerPlayer p = montadoNaFrente(a, m);
        s.aplicarGolpe(s.ataqueEfetivo("pistao"), TestesMonstros.dados(SoldadoAutomato.ID));
        a.assertTrue(p.getVehicle() == null, "o pistão não derrubou");
        a.assertTrue(m[0].atordoada(), "não ficou atordoada");
        int ticks = DadosMontaria.de("andarilho_de_pistao").orElseThrow().ticksAtordoada();
        a.runAfterDelay(50, () -> {
            p.interactOn(m[0], InteractionHand.MAIN_HAND);
            a.assertTrue(p.getVehicle() == null, "montou atordoada (tick 50)");
        });
        a.runAfterDelay(ticks + 1, () -> {
            p.interactOn(m[0], InteractionHand.MAIN_HAND);
            a.assertTrue(p.getVehicle() == m[0], "não montou depois do atordoamento (tick " + (ticks + 1) + ")");
            a.succeed();
        });
    }

    /** Caso "Golpe leve": a estocada pega o piloto (dano) e ele segue montado. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void estocadaNaoDerruba(GameTestHelper a) {
        Monstro s = soldado(a);
        Montaria[] m = new Montaria[1];
        ServerPlayer p = montadoNaFrente(a, m);
        a.runAfterDelay(70, () -> { // os 3 s de invulnerabilidade de quem entra no mundo
            s.aplicarGolpe(s.ataqueEfetivo("estocada"), TestesMonstros.dados(SoldadoAutomato.ID));
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a estocada não pegou o piloto");
            a.assertTrue(p.getVehicle() == m[0], "a estocada derrubou");
            a.succeed();
        });
    }

    /** Golpe leve e curto de teste: uma linha de {@code altura} à frente. */
    static RegistroAtaque leve(double altura) {
        return new RegistroAtaque("teste", 0, 1, 0, 0, 1, new Forma.Linha(4, 2, altura), 2, false);
    }

    /** Caso "Golpe de chefão": um golpe leve do Caldrax derruba. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void golpeLeveDeChefaoDerruba(GameTestHelper a) {
        Monstro c = TestesMonstros.mob(a, VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 3.5));
        c.addTag(LOTE);
        Montaria[] m = new Montaria[1];
        ServerPlayer p = montadoNaFrente(a, m);
        c.aplicarGolpe(leve(3), TestesMonstros.dados(c.id()));
        a.assertTrue(p.getVehicle() == null, "o golpe leve do Caldrax não derrubou");
        a.assertTrue(m[0].atordoada(), "não ficou atordoada");
        a.succeed();
    }

    /** Forma na posição da montaria: uma linha de altura 0,8 pega o piloto, que tem os pés a 0,95 bloco acima dela. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void formaBaixaPegaOPilotoMontado(GameTestHelper a) {
        Monstro s = soldado(a);
        Montaria[] m = new Montaria[1];
        ServerPlayer p = montadoNaFrente(a, m);
        a.runAfterDelay(70, () -> {
            a.assertTrue(p.getY() - m[0].getY() > 0.8, "o piloto não está acima da forma: " + (p.getY() - m[0].getY()));
            s.aplicarGolpe(leve(0.8), TestesMonstros.dados(SoldadoAutomato.ID));
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a linha de altura 0,8 não pegou o piloto montado");
            a.succeed();
        });
    }

    /** Caso "Esquiva montado": recusada, sem gastar fôlego e sem invulnerabilidade. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void esquivaRecusadaMontado(GameTestHelper a) {
        Montaria[] m = new Montaria[1];
        ServerPlayer p = montadoNaFrente(a, m);
        var n = Esquiva.numeros(p);
        long agora = a.getLevel().getGameTime();
        a.assertFalse(Esquiva.tentar(p, 1, 0), "esquivou montado");
        a.assertFalse(Esquiva.ativa(p), "invulnerável montado");
        a.assertValueEqual(Esquiva.folego(p, n, agora), n.folegoMax(), "fôlego");
        a.assertTrue(p.getVehicle() == m[0], "a esquiva desmontou");
        a.succeed();
    }

    /** Caso "Morte por ambiente": dano de lava até zerar deixa 1 item, que não queima; golpe de jogador não fere. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 60)
    public static void vidaZeradaViraItem(GameTestHelper a) {
        ServerPlayer p = jogador(a, 1.5, 1.5);
        Montaria m = andarilho(a, p);
        a.assertFalse(m.hurt(TestesMonstros.deJogador(a, p), 10), "golpe de jogador feriu a montaria");
        a.assertValueEqual(m.getHealth(), m.getMaxHealth(), "vida depois do golpe de jogador");
        m.hurt(a.getLevel().damageSources().lava(), 1000);
        a.runAfterDelay(5, () -> {
            a.assertTrue(m.isRemoved(), "a montaria morta não sumiu");
            var itens = a.getLevel().getEntitiesOfClass(ItemEntity.class, m.getBoundingBox().inflate(3), e -> e.getItem().is(Montarias.ITEM_ANDARILHO.get()));
            a.assertValueEqual(itens.size(), 1, "itens no chão");
            a.assertValueEqual(itens.get(0).getTarget(), p.getUUID(), "quem pode pegar o item");
            a.assertFalse(itens.get(0).hurt(a.getLevel().damageSources().lava(), 10), "o item queimou na lava");
            a.assertTrue(itens.get(0).isAlive(), "o item sumiu na lava");
            a.succeed();
        });
    }
}
