package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.EnguiaDeBobina;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.MonstroAquatico;
import io.github.dyegotkrd.vaporescama.entidade.PiranhaDeRebite;
import io.github.dyegotkrd.vaporescama.entidade.SanguessugaDeFole;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.equipamento.Habilidades;
import io.github.dyegotkrd.vaporescama.jogador.Esquiva;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.function.Consumer;
import java.util.concurrent.CopyOnWriteArrayList;

import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.dados;
import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.deJogador;
import static io.github.dyegotkrd.vaporescama.teste.TestesMonstros.mob;

/**
 * Mobs aquáticos do tier 2 (PLAN-0029). Lote próprio ({@link #LOTE}): o tanque de vidro com água é montado por código
 * em cima do piso (o GameTest não limpa acima do piso, e estrutura nova é NBT binário) e o {@code @AfterBatch} o desmonta
 * mesmo com o teste falho, junto com os mobs e os jogadores.
 *
 * <p>Tanque ({@link #tanque}): paredes de vidro na borda do molde (x e z 0 e 8), y 2 a 6; água por dentro (x e z 1 a 7,
 * y 2 a 6, cinco de fundo). A borda seca é o alto da parede: o jogador de pé em 8,5 / 7 / z.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMobsAgua {
    private TestesMobsAgua() {}

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    static final String LOTE = "vaporescama_monstro_agua";
    /** Cantos absolutos dos tanques montados no lote, para o {@code @AfterBatch} desmontar. */
    private static final List<BlockPos> TANQUES = new CopyOnWriteArrayList<>();
    static final int FUNDO = 2, TOPO = 6;

    @BeforeBatch(batch = LOTE)
    public static void antes(ServerLevel n) {
        Jogadores.nenhum(n); // só os jogadores de cada teste: o mob escolhe o mais perto
    }

    @AfterBatch(batch = LOTE)
    public static void depois(ServerLevel n) {
        for (BlockPos canto : TANQUES) {
            esvaziar(n, canto, true);
            n.getEntitiesOfClass(Monstro.class, new AABB(canto).inflate(16)).forEach(Monstro::discard);
        }
        TANQUES.clear();
        Jogadores.nenhum(n);
    }

    /** Monta o tanque no molde 9×9 e devolve o canto absoluto (o 0 / 0 / 0 do molde). */
    static BlockPos tanque(GameTestHelper a) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(0, FUNDO, 0), new BlockPos(8, TOPO + 2, 8))) {
            boolean parede = p.getX() == 0 || p.getX() == 8 || p.getZ() == 0 || p.getZ() == 8;
            a.setBlock(p, p.getY() > TOPO ? Blocks.AIR : parede ? Blocks.GLASS : Blocks.WATER);
        }
        BlockPos canto = a.absolutePos(BlockPos.ZERO);
        TANQUES.add(canto);
        return canto;
    }

    /** Tira a água do tanque (o "lago drenado"); com {@code paredes}, também o vidro. */
    static void esvaziar(ServerLevel n, BlockPos canto, boolean paredes) {
        for (BlockPos p : BlockPos.betweenClosed(canto.offset(0, FUNDO, 0), canto.offset(8, TOPO + 2, 8))) {
            if (paredes || !n.getBlockState(p).is(Blocks.GLASS)) {
                n.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    /** O jogador simulado em {@code onde} (no molde), com a água vista: o servidor não o avança, então um tick à mão. */
    static ServerPlayer jogador(GameTestHelper a, Vec3 onde) {
        ServerPlayer p = TestesMonstros.jogador(a, onde.x, onde.y, onde.z);
        p.doTick(); // atualiza isInWater; o tick aplica a gravidade, então volta ao lugar
        Vec3 abs = a.absoluteVec(onde);
        p.moveTo(abs.x, abs.y, abs.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        return p;
    }

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void tanqueTemAgua(GameTestHelper a) {
        tanque(a);
        a.assertBlockPresent(Blocks.WATER, new BlockPos(4, 4, 4));
        a.assertBlockPresent(Blocks.GLASS, new BlockPos(8, TOPO, 4));
        a.assertTrue(jogador(a, new Vec3(4.5, 3, 4.5)).isInWater(), "o jogador no tanque não está na água");
        a.assertFalse(jogador(a, new Vec3(8.5, TOPO + 1, 4.5)).isInWater(), "o jogador na borda está na água");
        a.succeed();
    }

    // ------------------------------------------------------------ esquiva submersa (medição do passo 2)

    /** Quantos blocos na horizontal a esquiva leva o jogador em 30 ticks, de {@code onde} para +X. */
    private static double esquiva(GameTestHelper a, Vec3 onde) {
        ServerPlayer p = jogador(a, onde);
        a.assertTrue(Esquiva.tentar(p, 1, 0), "esquiva recusada");
        Vec3 antes = p.position();
        for (int i = 0; i < 30; i++) {
            p.doTick();
        }
        return Math.hypot(p.getX() - antes.x, p.getZ() - antes.z);
    }

    /**
     * Mede a esquiva em terra (em cima do piso, fora do tanque) e submersa (no fundo do tanque), com o mesmo impulso;
     * a razão vai ao log do plano. Passa sempre que as duas andam: é medição, não regra.
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 100)
    public static void medirEsquivaNaAgua(GameTestHelper a) {
        TestesMobsT2.limpar(a, new BlockPos(0, FUNDO, 0), new BlockPos(8, FUNDO, 8));
        double terra = esquiva(a, new Vec3(0.5, FUNDO, 4.5));
        tanque(a);
        double agua = esquiva(a, new Vec3(1.5, FUNDO, 4.5));
        LOG.info("PLAN-0029 esquiva: terra {} blocos, submersa {} blocos, razão {}", terra, agua, agua / terra);
        a.assertTrue(terra > 0 && agua > 0, "a esquiva não andou: terra " + terra + ", água " + agua);
        a.succeed();
    }

    // ------------------------------------------------------------ comuns

    /** O jogador em sobrevivência de verdade (o alvo da IA), em {@code onde} no molde, com a água vista. */
    static ServerPlayer alvo(GameTestHelper a, Vec3 onde) {
        ServerPlayer p = Jogadores.sobrevivencia(a, onde.x, onde.z);
        p.doTick();
        Vec3 abs = a.absoluteVec(onde);
        p.moveTo(abs.x, abs.y, abs.z, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        return p;
    }

    /** Mob com IA ligada perseguindo {@code alvo}. */
    static <T extends Monstro> T caçando(GameTestHelper a, EntityType<T> tipo, Vec3 onde, ServerPlayer alvo) {
        T m = mob(a, tipo, onde);
        m.setTarget(alvo);
        m.setNoAi(false);
        return m;
    }

    /** A regra de spawn da água ({@link Mobs#agua}) como a regra dos testes de spawn de {@link TestesMonstros}. */
    @SuppressWarnings("unchecked")
    static TestesMonstros.SpawnRegra agua(String id) {
        return (tipo, nivel, motivo, pos, acaso) -> Mobs.<net.minecraft.world.entity.Mob>agua(id).test((EntityType<net.minecraft.world.entity.Mob>) tipo, nivel, motivo, pos, acaso);
    }

    /** O biome modifier {@code spawn_<id>} põe o mob nos biomas {@code sim} e não nos {@code nao}. */
    @SafeVarargs
    static void spawnNosBiomas(GameTestHelper a, String id, EntityType<?> tipo, List<net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>> sim,
                               net.minecraft.resources.ResourceKey<net.minecraft.world.level.biome.Biome>... nao) {
        var reg = a.getLevel().registryAccess();
        var modifier = reg.registryOrThrow(net.neoforged.neoforge.registries.NeoForgeRegistries.Keys.BIOME_MODIFIERS)
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "spawn_" + id));
        a.assertTrue(modifier instanceof net.neoforged.neoforge.common.world.BiomeModifiers.AddSpawnsBiomeModifier, "biome modifier spawn_" + id + ": " + modifier);
        var add = (net.neoforged.neoforge.common.world.BiomeModifiers.AddSpawnsBiomeModifier) modifier;
        a.assertTrue(add.spawners().stream().anyMatch(sp -> sp.type == tipo), "spawn_" + id + " não põe o " + tipo);
        a.assertTrue(add.spawners().stream().allMatch(sp -> sp.minCount >= 1 && sp.maxCount >= sp.minCount && sp.getWeight().asInt() > 0), "spawn_" + id + " com grupo ou peso inválido");
        a.assertValueEqual(tipo.getCategory(), net.minecraft.world.entity.MobCategory.MONSTER, id + ": categoria (o teto de monstros, some no pacífico)");
        var biomas = reg.registryOrThrow(net.minecraft.core.registries.Registries.BIOME);
        for (var b : sim) {
            a.assertTrue(add.biomes().contains(biomas.getHolderOrThrow(b)), "spawn_" + id + " não vale em " + b.location());
        }
        for (var b : nao) {
            a.assertFalse(add.biomes().contains(biomas.getHolderOrThrow(b)), "spawn_" + id + " vale em " + b.location());
        }
    }

    /** O pó de cobre do mod (PLAN-0014): o jogo base 1.21.1 não tem pepita de cobre. */
    static Item poDeCobre() {
        return io.github.dyegotkrd.vaporescama.mundo.Minerios.POS_DO_JOGO_BASE.stream().filter(p -> p.id().equals("copper")).findFirst().orElseThrow().po().get();
    }

    /** Mata {@code n} mobs por jogador e devolve quantos {@code item} caíram (drop com chance: um só não prova). */
    static int dropsDe(GameTestHelper a, EntityType<? extends Monstro> tipo, Item item, int n) {
        ServerPlayer p = TestesMonstros.jogador(a, 4.5, 1, 7);
        int total = 0;
        for (int i = 0; i < n; i++) {
            Monstro m = mob(a, tipo);
            Vec3 onde = m.position();
            m.hurt(deJogador(a, p), 1000);
            a.assertTrue(m.isDeadOrDying(), "o golpe de 1000 não matou o " + m.id());
            total += TestesMonstros.noChao(a, onde, item);
            a.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new AABB(onde, onde).inflate(2.5)).forEach(net.minecraft.world.entity.Entity::discard);
        }
        return total;
    }

    // ------------------------------------------------------------ piranha de rebite

    /**
     * Perseguindo o jogador 3 blocos acima e 1 ao lado, a piranha nada na altura dele (a diferença de Y cai abaixo de 1) e
     * só começa o ataque com o alvo na altura da forma ({@code alcanca}): no primeiro aviso, a diferença é de até 1,2. A
     * 3,2 blocos a investida (até 3) já está na escolha: sem o {@code alcanca}, ela sai de baixo, a 2,8 de altura.
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 200)
    public static void piranhaSegueEm3D(GameTestHelper a) {
        tanque(a);
        ServerPlayer p = alvo(a, new Vec3(3.5, FUNDO + 3, 4.5));
        PiranhaDeRebite m = caçando(a, Mobs.PIRANHA_DE_REBITE.get(), new Vec3(2.5, FUNDO, 4.5), p);
        double[] menor = {Double.MAX_VALUE}, noAviso = {Double.NaN};
        a.onEachTick(() -> {
            menor[0] = Math.min(menor[0], Math.abs(m.getY() - p.getY()));
            if (Double.isNaN(noAviso[0]) && m.maquina().estado() == io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.AVISO) {
                noAviso[0] = p.getY() + 0.1 - m.getY();
            }
        });
        a.succeedWhen(() -> {
            a.assertTrue(menor[0] < 1, "diferença de Y nunca abaixo de 1 (menor " + menor[0] + ", agora " + (p.getY() - m.getY()) + ")");
            a.assertFalse(Double.isNaN(noAviso[0]), "a piranha não atacou");
            a.assertTrue(Math.abs(noAviso[0]) <= 1.2, "atacou com o alvo " + noAviso[0] + " acima, fora da altura da forma");
        });
    }

    /** Com o jogador de pé na borda seca, a piranha persegue e não sai da água. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 200)
    public static void piranhaNaoSaiDaAgua(GameTestHelper a) {
        tanque(a);
        ServerPlayer p = alvo(a, new Vec3(8.5, TOPO + 1, 4.5));
        PiranhaDeRebite m = caçando(a, Mobs.PIRANHA_DE_REBITE.get(), new Vec3(5.5, TOPO - 1, 4.5), p);
        a.onEachTick(() -> a.assertTrue(m.tickCount < 3 || m.isInWater(), "a piranha saiu da água em " + m.position())); // a água é vista no primeiro tick dela
        a.runAfterDelay(120, a::succeed);
    }

    /**
     * No tanque esvaziado a piranha morre de ressecamento em {@code ticks_seco} ticks (viva 10 antes) e, sem jogador na
     * morte, não deixa a nadadeira: drenar o lago não é farm.
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 200)
    public static void piranhaMorreEmSecoSemDrop(GameTestHelper a) {
        BlockPos canto = tanque(a);
        PiranhaDeRebite m = mob(a, Mobs.PIRANHA_DE_REBITE.get(), new Vec3(4.5, FUNDO, 4.5));
        m.setNoAi(false);
        int seco = (int) dados(PiranhaDeRebite.ID).numero("ticks_seco");
        a.runAfterDelay(5, () -> {
            a.assertValueEqual(m.seco(), 0, "ticks em seco dentro d'água");
            esvaziar(a.getLevel(), canto, false);
        });
        Vec3[] onde = new Vec3[1];
        a.runAfterDelay(5 + seco - 10, () -> {
            a.assertTrue(m.isAlive(), "morreu antes de ticks_seco (" + m.seco() + " ticks em seco)");
            onde[0] = m.position();
        });
        a.runAfterDelay(5 + seco + 10, () -> {
            a.assertTrue(m.isDeadOrDying(), "viva depois de " + m.seco() + " ticks em seco (ticks_seco " + seco + ")");
            a.assertValueEqual(TestesMonstros.noChao(a, onde[0], Mobs.NADADEIRA_DE_LATAO.get()), 0, "nadadeiras da piranha morta em seco");
            a.succeed();
        });
    }

    /** A mordida é uma caixa alta: pega quem está à frente um bloco acima e um abaixo, e não quem está longe. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void mordidaDaPiranhaPegaAcimaEAbaixo(GameTestHelper a) {
        TestesMobsT2.limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        PiranhaDeRebite m = mob(a, Mobs.PIRANHA_DE_REBITE.get(), new Vec3(4.5, 3, 4.5));
        m.setNoGravity(true);
        ServerPlayer cima = TestesMonstros.jogador(a, 4.5, 4, 5.5), baixo = TestesMonstros.jogador(a, 3.8, 2, 5.5), longe = TestesMonstros.jogador(a, 4.5, 3, 7.8);
        a.runAfterDelay(70, () -> {
            m.aplicarGolpe(m.ataqueEfetivo("mordida"), dados(PiranhaDeRebite.ID));
            a.assertTrue(cima.getHealth() < cima.getMaxHealth(), "a mordida não pegou quem estava um bloco acima");
            a.assertTrue(baixo.getHealth() < baixo.getMaxHealth(), "a mordida não pegou quem estava um bloco abaixo");
            a.assertTrue(longe.getHealth() == longe.getMaxHealth(), "a mordida pegou quem estava longe");
            a.succeed();
        });
    }

    /** Morta por jogador, a piranha solta a nadadeira em parte das mortes (0 a 1: vem em cardume). */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void piranhaSoltaNadadeira(GameTestHelper a) {
        a.assertTrue(dropsDe(a, Mobs.PIRANHA_DE_REBITE.get(), Mobs.NADADEIRA_DE_LATAO.get(), 20) >= 1, "nenhuma nadadeira em 20 piranhas");
        a.succeed();
    }

    @GameTest(template = "piso_3x3", batch = LOTE)
    public static void spawnDaPiranhaNoRioENoPantano(GameTestHelper a) {
        spawnNosBiomas(a, PiranhaDeRebite.ID, Mobs.PIRANHA_DE_REBITE.get(),
                List.of(net.minecraft.world.level.biome.Biomes.RIVER, net.minecraft.world.level.biome.Biomes.SWAMP, net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP),
                net.minecraft.world.level.biome.Biomes.PLAINS, net.minecraft.world.level.biome.Biomes.OCEAN, net.minecraft.world.level.biome.Biomes.NETHER_WASTES);
        TestesMonstros.trituradorMoi(a, Mobs.NADADEIRA_DE_LATAO.get(), poDeCobre());
        a.succeed();
    }

    /** Na coluna de 5 blocos do tanque, nasce; num bloco de água só (abaixo de {@code profundidade_min} 2), não. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void piranhaSoNasceNaAguaFunda(GameTestHelper a) {
        a.assertValueEqual((int) dados(PiranhaDeRebite.ID).numero("profundidade_min"), 2, "profundidade_min (o teste usa 1 e 5 blocos)");
        BlockPos canto = tanque(a);
        var tipo = Mobs.PIRANHA_DE_REBITE.get();
        a.assertTrue(TestesMonstros.aceitaAlgumaVez(agua(PiranhaDeRebite.ID), tipo, a.getLevel(), canto.offset(4, FUNDO + 2, 4), 1), "recusou a coluna de 5 blocos");
        esvaziar(a.getLevel(), canto, false);
        a.setBlock(new BlockPos(4, FUNDO, 4), Blocks.WATER);
        a.assertFalse(TestesMonstros.aceitaAlgumaVez(agua(PiranhaDeRebite.ID), tipo, a.getLevel(), canto.offset(4, FUNDO, 4), 1), "nasceu num bloco de água só");
        a.succeed();
    }

    // ------------------------------------------------------------ reforços da água

    /** Peças com o reforço: o atributo do jogo base no jogador é a soma delas, até o teto de {@code combate/habilidades.json}. */
    static void reforcoNoAtributo(GameTestHelper a, Item material, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> atributo,
                                  String habilidade, String parametro, double teto) {
        double uma = Habilidades.vestido(vestido(a, material, 1), habilidade, parametro);
        a.assertTrue(uma > 0 && 4 * uma > teto && uma < teto, habilidade + ": uma peça dá " + uma + " e o teto é " + teto + ": o teste não prova a soma nem o corte");
        ServerPlayer umaPeca = vestido(a, material, 1), quatro = vestido(a, material, 4), nenhuma = vestido(a, material, 0);
        a.assertValueEqual(umaPeca.getAttributeValue(atributo) - atributo.value().getDefaultValue(), uma, habilidade + " com uma peça");
        a.assertValueEqual(quatro.getAttributeValue(atributo) - atributo.value().getDefaultValue(), teto, habilidade + " com quatro peças (teto)");
        a.assertValueEqual(nenhuma.getAttributeValue(atributo), atributo.value().getDefaultValue(), habilidade + " sem reforço");
        quatro.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        quatro.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        quatro.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        quatro.doTick();
        a.assertValueEqual(quatro.getAttributeValue(atributo) - atributo.value().getDefaultValue(), uma, habilidade + " depois de tirar três peças");
    }

    /** Jogador com {@code pecas} peças de adamantino, cada uma com o reforço; um tick para o jogo ver a troca. */
    private static ServerPlayer vestido(GameTestHelper a, Item material, int pecas) {
        ServerPlayer p = TestesMonstros.jogador(a, 4.5, 1, 4.5);
        List<Item> armadura = List.of(Equipamentos.BOTAS_DE_ADAMANTINO.get(), Equipamentos.CALCAS_DE_ADAMANTINO.get(),
                Equipamentos.PEITORAL_DE_ADAMANTINO.get(), Equipamentos.CAPACETE_DE_ADAMANTINO.get());
        for (int i = 0; i < pecas; i++) {
            ItemStack peca = TestesAjuste.comReforcos(new ItemStack(armadura.get(i)), material);
            p.setItemSlot(((net.minecraft.world.item.ArmorItem) peca.getItem()).getEquipmentSlot(), peca);
        }
        p.doTick(); // o servidor não avança o jogador simulado: é no tick que o jogo vê a troca de peça
        return p;
    }

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void nadadeiraDaNadoAteOTeto(GameTestHelper a) {
        reforcoNoAtributo(a, Mobs.NADADEIRA_DE_LATAO.get(), Attributes.WATER_MOVEMENT_EFFICIENCY, "nado", "eficiencia", 0.5);
        a.succeed();
    }

    // ------------------------------------------------------------ enguia de bobina

    /**
     * A descarga pega quem está no raio dentro d'água (dano do JSON, 3 blocos ao lado, submerso) e não quem está no
     * raio fora dela (de pé na borda seca, 2 blocos ao lado e 1,6 acima).
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void descargaSoPegaQuemEstaNaAgua(GameTestHelper a) {
        tanque(a);
        EnguiaDeBobina m = mob(a, Mobs.ENGUIA_DE_BOBINA.get(), new Vec3(6.5, TOPO - 0.5, 4.5));
        m.setNoGravity(true);
        var d = dados(EnguiaDeBobina.ID);
        ServerPlayer submerso = jogador(a, new Vec3(3.5, TOPO - 1, 4.5)), borda = jogador(a, new Vec3(8.5, TOPO + 1, 4.5));
        a.assertTrue(submerso.isInWater() && !borda.isInWater(), "um na água e o outro fora: o teste não prova nada");
        var descarga = m.ataqueEfetivo("descarga");
        var origem = new io.github.dyegotkrd.vaporescama.combate.Vetor(m.getX(), m.getY(), m.getZ());
        a.assertTrue(descarga.forma().contem(origem, 0, new io.github.dyegotkrd.vaporescama.combate.Vetor(borda.getX(), borda.getY() + 0.1, borda.getZ())),
                "quem está na borda está fora da forma: o teste não prova a água");
        a.runAfterDelay(70, () -> {
            m.aplicarGolpe(descarga, d);
            a.assertValueEqual(submerso.getMaxHealth() - submerso.getHealth(), (float) descarga.dano(), "dano da descarga em quem está na água");
            a.assertValueEqual(borda.getHealth(), borda.getMaxHealth(), "vida de quem está na borda seca, no raio da descarga");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void enguiaSoltaBobina(GameTestHelper a) {
        TestesMonstros.soltaNaMorte(a, Mobs.ENGUIA_DE_BOBINA.get(), Mobs.BOBINA_DE_ENGUIA.get());
    }

    /** A enguia é da água funda: rio, pântano e mar, não a planície. A bobina mói em 2 pós de cobre e é chassi de arma. */
    @GameTest(template = "piso_3x3", batch = LOTE)
    public static void spawnDaEnguiaNoRioENoMar(GameTestHelper a) {
        spawnNosBiomas(a, EnguiaDeBobina.ID, Mobs.ENGUIA_DE_BOBINA.get(),
                List.of(net.minecraft.world.level.biome.Biomes.RIVER, net.minecraft.world.level.biome.Biomes.SWAMP, net.minecraft.world.level.biome.Biomes.OCEAN,
                        net.minecraft.world.level.biome.Biomes.DEEP_OCEAN),
                net.minecraft.world.level.biome.Biomes.PLAINS, net.minecraft.world.level.biome.Biomes.NETHER_WASTES);
        TestesMonstros.trituradorMoi(a, Mobs.BOBINA_DE_ENGUIA.get(), poDeCobre());
        var parte = new ItemStack(Mobs.BOBINA_DE_ENGUIA.get()).getItemHolder().getData(io.github.dyegotkrd.vaporescama.equipamento.ParteArma.TIPO);
        a.assertTrue(parte != null && parte.parte() == io.github.dyegotkrd.vaporescama.equipamento.ParteArma.Tipo.CHASSI, "a bobina não é chassi: " + parte);
        a.succeed();
    }

    // ------------------------------------------------------------ sanguessuga de fole

    /**
     * A ventosa tira {@code ar_drenado} do ar de quem acerta (300 → 240, dano do JSON) e não passa de zero (30 → 0);
     * quem esquiva não perde ar. Três sanguessugas: quem um golpe já pegou não entra no seguinte do mesmo mob.
     */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void ventosaTiraArSemPassarDeZero(GameTestHelper a) {
        TestesMobsT2.limpar(a, new BlockPos(0, 2, 0), new BlockPos(8, 2, 8));
        var d = dados(SanguessugaDeFole.ID);
        int dreno = (int) d.numero("ar_drenado");
        a.assertTrue(dreno > 30 && dreno < 300, "ar_drenado " + dreno + ": o teste usa 300 e 30 de ar");
        SanguessugaDeFole cheio = mob(a, Mobs.SANGUESSUGA_DE_FOLE.get(), new Vec3(1.5, 2, 1.5)), quase = mob(a, Mobs.SANGUESSUGA_DE_FOLE.get(), new Vec3(4.5, 2, 1.5)),
                esquiva = mob(a, Mobs.SANGUESSUGA_DE_FOLE.get(), new Vec3(7.5, 2, 1.5));
        ServerPlayer p1 = TestesMonstros.jogador(a, 1.5, 2, 2.3), p2 = TestesMonstros.jogador(a, 4.5, 2, 2.3), p3 = TestesMonstros.jogador(a, 7.5, 2, 2.3);
        a.runAfterDelay(70, () -> {
            var ventosa = cheio.ataqueEfetivo("ventosa");
            p1.setAirSupply(300);
            cheio.aplicarGolpe(ventosa, d);
            a.assertValueEqual(p1.getAirSupply(), 300 - dreno, "ar depois de uma ventosa");
            a.assertValueEqual(p1.getMaxHealth() - p1.getHealth(), (float) ventosa.dano(), "dano da ventosa");
            p2.setAirSupply(30);
            quase.aplicarGolpe(ventosa, d);
            a.assertValueEqual(p2.getAirSupply(), 0, "ar de quem tinha 30 depois da ventosa");
            p3.setAirSupply(300);
            a.assertTrue(Esquiva.tentar(p3, 1, 0), "esquiva recusada");
            p3.moveTo(a.absoluteVec(new Vec3(7.5, 2, 2.3)));
            esquiva.aplicarGolpe(ventosa, d);
            a.assertValueEqual(p3.getAirSupply(), 300, "ar de quem esquivou da ventosa");
            a.succeed();
        });
    }

    /** A mordida fere e não tira ar: o dreno é só da ventosa. */
    @GameTest(template = "piso_9x9", batch = LOTE, timeoutTicks = 120)
    public static void mordidaDaSanguessugaNaoTiraAr(GameTestHelper a) {
        SanguessugaDeFole m = mob(a, Mobs.SANGUESSUGA_DE_FOLE.get());
        ServerPlayer p = TestesMonstros.jogador(a, 4.5, 1, 5.3);
        a.runAfterDelay(70, () -> {
            p.setAirSupply(300);
            m.aplicarGolpe(m.ataqueEfetivo("mordida"), dados(SanguessugaDeFole.ID));
            a.assertTrue(p.getHealth() < p.getMaxHealth(), "a mordida não acertou: o teste não prova nada");
            a.assertValueEqual(p.getAirSupply(), 300, "ar depois da mordida");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void sanguessugaSoltaBexiga(GameTestHelper a) {
        TestesMonstros.soltaNaMorte(a, Mobs.SANGUESSUGA_DE_FOLE.get(), Mobs.BEXIGA_DE_AR.get());
    }

    @GameTest(template = "piso_3x3", batch = LOTE)
    public static void spawnDaSanguessugaNoPantano(GameTestHelper a) {
        spawnNosBiomas(a, SanguessugaDeFole.ID, Mobs.SANGUESSUGA_DE_FOLE.get(),
                List.of(net.minecraft.world.level.biome.Biomes.SWAMP, net.minecraft.world.level.biome.Biomes.MANGROVE_SWAMP),
                net.minecraft.world.level.biome.Biomes.RIVER, net.minecraft.world.level.biome.Biomes.OCEAN, net.minecraft.world.level.biome.Biomes.PLAINS);
        TestesMonstros.trituradorMoi(a, Mobs.BEXIGA_DE_AR.get(), net.minecraft.world.item.Items.SLIME_BALL);
        a.succeed();
    }

    /** Reforço arejada: a bexiga dá {@code oxygen_bonus} 1 por peça (o ar dura o dobro), até o teto 2. */
    @GameTest(template = "piso_9x9", batch = LOTE)
    public static void bexigaDaFolegoAteOTeto(GameTestHelper a) {
        reforcoNoAtributo(a, Mobs.BEXIGA_DE_AR.get(), Attributes.OXYGEN_BONUS, "folego_agua", "bonus", 2);
        a.succeed();
    }
}
