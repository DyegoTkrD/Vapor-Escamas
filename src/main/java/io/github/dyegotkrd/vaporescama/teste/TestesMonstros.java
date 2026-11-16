package io.github.dyegotkrd.vaporescama.teste;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
import io.github.dyegotkrd.vaporescama.entidade.AveDeFole;
import io.github.dyegotkrd.vaporescama.entidade.BesouroCouracado;
import io.github.dyegotkrd.vaporescama.entidade.CaoMecanico;
import io.github.dyegotkrd.vaporescama.entidade.LagartoDeFuligem;
import io.github.dyegotkrd.vaporescama.entidade.SoldadoAutomato;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.AfterBatch;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Mobs do Overworld tier 1 (PLAN-0010): golpe por forma, partes, drops e regra de spawn. O mob olha para +Z. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesMonstros {
    private TestesMonstros() {}

    static <T extends Monstro> T mob(GameTestHelper a, EntityType<T> tipo) {
        return mob(a, tipo, new Vec3(4.5, 1, 4.5));
    }

    static <T extends Monstro> T mob(GameTestHelper a, EntityType<T> tipo, Vec3 onde) {
        // Bloco que outro teste deixou no lugar sufoca o mob (o GameTest não limpa acima do piso).
        BlockPos base = BlockPos.containing(onde);
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-1, 0, -1), base.offset(1, 2, 1))) {
            a.setBlock(p, Blocks.AIR);
        }
        T m = a.spawn(tipo, onde);
        m.setNoAi(true); // o teste conduz a luta
        m.mirar(0);
        m.ataqueEfetivo(m.disparaveis().get(0).substring("telegraph.".length())); // aplica os dados, como o primeiro tick
        m.aiStep(); // posiciona as caixas das partes, como o primeiro tick
        return m;
    }

    static ServerPlayer jogador(GameTestHelper a, double x, double y, double z) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(x, y, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    static DamageSource deJogador(GameTestHelper a, Player p) {
        return a.getLevel().damageSources().playerAttack(p);
    }

    static DadosMonstro.Criatura dados(String id) {
        return DadosMonstro.de(id).orElseThrow();
    }

    /**
     * O golpe {@code ataque} acerta quem está em {@code dentro} e não quem está em {@code fora} (posições no molde; o mob
     * em 4,5 / 1 / 4,5 olha para +Z). Espera os 3 s de invulnerabilidade de quem entra no mundo.
     */
    static void naForma(GameTestHelper a, Monstro m, String ataque, Vec3 dentro, Vec3 fora) {
        ServerPlayer pd = jogador(a, dentro.x, dentro.y, dentro.z), pf = jogador(a, fora.x, fora.y, fora.z);
        a.runAfterDelay(70, () -> {
            m.aplicarGolpe(m.ataqueEfetivo(ataque), dados(m.id()));
            a.assertTrue(pd.getHealth() < pd.getMaxHealth(), m.id() + "." + ataque + ": quem estava dentro da forma não levou dano");
            a.assertTrue(pf.getHealth() == pf.getMaxHealth(), m.id() + "." + ataque + ": quem estava fora da forma levou dano");
            a.succeed();
        });
    }

    static int noChao(GameTestHelper a, Vec3 perto, Item item) {
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(perto, perto).inflate(2.5), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Morto por jogador, o mob solta {@code item} da loot table. */
    static <T extends Monstro> void soltaNaMorte(GameTestHelper a, EntityType<T> tipo, Item item) {
        T m = mob(a, tipo);
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        Vec3 onde = m.position();
        m.hurt(deJogador(a, p), 1000);
        a.assertTrue(m.isDeadOrDying(), "o golpe de 1000 não matou o " + m.id());
        a.assertTrue(noChao(a, onde, item) >= 1, m.id() + " morto não soltou " + item); // o drop nasce na morte, no mesmo tick
        a.succeed();
    }

    /**
     * Decisão do Dyego (2026-11-16): o drop que vira peça ou reforço só cai com jogador matando; morto por lava, cacto ou
     * armadilha (dano genérico aqui), o mob não solta nenhum. Com jogador, os testes {@code …Solta…} provam que solta.
     */
    @GameTest(template = "piso_9x9")
    public static void dropsDeEquipamentoSoComJogador(GameTestHelper a) {
        record Caso(EntityType<? extends Monstro> tipo, Vec3 onde, List<Item> itens) {}
        List<Caso> casos = List.of(
                new Caso(Mobs.SOLDADO_AUTOMATO.get(), new Vec3(1.5, 1, 1.5), List.of(Mobs.ENGRENAGEM.get(), Mobs.PLACA_REBITADA.get())),
                new Caso(Mobs.BESOURO_COURACADO.get(), new Vec3(7.5, 1, 1.5), List.of(Mobs.CARAPACA_DE_BESOURO.get())),
                new Caso(Mobs.LAGARTO_DE_FULIGEM.get(), new Vec3(1.5, 1, 7.5), List.of(Mobs.GLANDULA_DE_OLEO.get())),
                new Caso(Mobs.CAO_MECANICO.get(), new Vec3(7.5, 1, 7.5), List.of(Mobs.MOLA.get())),
                new Caso(Mobs.AVE_DE_FOLE.get(), new Vec3(4.5, 1, 4.5), List.of(Mobs.MEMBRANA_DE_FOLE.get())));
        for (Caso c : casos) {
            Monstro m = mob(a, c.tipo(), c.onde());
            Vec3 onde = m.position();
            m.hurt(a.getLevel().damageSources().generic(), 1000);
            a.assertTrue(m.isDeadOrDying(), "o golpe de 1000 não matou o " + m.id());
            for (Item item : c.itens()) {
                a.assertValueEqual(noChao(a, onde, item), 0, m.id() + " morto sem jogador soltou " + item);
            }
        }
        a.succeed();
    }

    /** Uma caixa fechada de pedra 3×3×3 (por dentro, um bloco de ar) em {@code canto}; com {@code luz}, uma pedra brilhante na parede. */
    static BlockPos caixaFechada(GameTestHelper a, BlockPos canto, boolean luz) {
        for (BlockPos p : BlockPos.betweenClosed(canto, canto.offset(2, 3, 2))) {
            a.setBlock(p, Blocks.STONE);
        }
        BlockPos dentro = canto.offset(1, 1, 1);
        a.setBlock(dentro, Blocks.AIR);
        a.setBlock(dentro.above(), Blocks.AIR);
        if (luz) {
            a.setBlock(dentro.north(), Blocks.GLOWSTONE);
        }
        return a.absolutePos(dentro);
    }

    /**
     * Desfaz a caixa de {@link #caixaFechada}: o GameTest não limpa o que o teste pôs acima do piso, e a pedra que sobra
     * sufoca o mob do teste que usar o mesmo lugar depois (o besouro morria de "inWall").
     */
    static void desmontar(GameTestHelper a, BlockPos canto) {
        for (BlockPos p : BlockPos.betweenClosed(canto, canto.offset(2, 3, 2))) {
            a.setBlock(p, Blocks.AIR);
        }
    }

    /** A regra de spawn aceitou alguma vez em {@code vezes} sorteios (a conta de luz do jogo base sorteia). */
    static boolean aceitaAlgumaVez(SpawnRegra regra, EntityType<? extends Mob> tipo, ServerLevel nivel, BlockPos pos, int vezes) {
        RandomSource acaso = RandomSource.create(42);
        for (int i = 0; i < vezes; i++) {
            if (regra.testar(tipo, nivel, MobSpawnType.NATURAL, pos, acaso)) {
                return true;
            }
        }
        return false;
    }

    @FunctionalInterface
    interface SpawnRegra {
        boolean testar(EntityType<? extends Mob> tipo, ServerLevel nivel, MobSpawnType motivo, BlockPos pos, RandomSource acaso);
    }

    /** O biome modifier {@code spawn_<mob>} põe o mob no Overworld (planícies sim, Nether não), com o tipo certo. */
    static void spawnRegistrado(GameTestHelper a, String nome, EntityType<?> tipo) {
        var reg = a.getLevel().registryAccess();
        var modifier = reg.registryOrThrow(NeoForgeRegistries.Keys.BIOME_MODIFIERS)
                .get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "spawn_" + nome));
        a.assertTrue(modifier instanceof BiomeModifiers.AddSpawnsBiomeModifier, "biome modifier spawn_" + nome + ": " + modifier);
        var add = (BiomeModifiers.AddSpawnsBiomeModifier) modifier;
        a.assertTrue(add.spawners().stream().anyMatch(s -> s.type == tipo), "spawn_" + nome + " não põe o " + tipo);
        a.assertTrue(add.spawners().stream().allMatch(s -> s.minCount >= 1 && s.maxCount >= s.minCount && s.getWeight().asInt() > 0),
                "spawn_" + nome + " com grupo ou peso inválido");
        var biomas = reg.registryOrThrow(Registries.BIOME);
        a.assertTrue(add.biomes().contains(biomas.getHolderOrThrow(Biomes.PLAINS)), "spawn_" + nome + " não vale nas planícies");
        a.assertFalse(add.biomes().contains(biomas.getHolderOrThrow(Biomes.NETHER_WASTES)), "spawn_" + nome + " vale no Nether");
    }

    /** Recarrega {@link DadosMonstro} com os arquivos do mod, como o /reload, depois de {@code mudar} cada JSON. */
    static void recarregar(ServerLevel nivel, Consumer<Map<String, JsonObject>> mudar) {
        var recursos = nivel.getServer().getResourceManager();
        Map<String, JsonObject> jsons = new HashMap<>();
        recursos.listResources(DadosMonstro.PASTA, id -> id.getNamespace().equals(VaporEscama.MODID) && id.getPath().endsWith(".json"))
                .forEach((id, r) -> {
                    try (var leitor = new InputStreamReader(r.open(), StandardCharsets.UTF_8)) {
                        String nome = id.getPath().substring(DadosMonstro.PASTA.length() + 1, id.getPath().length() - 5);
                        jsons.put(nome, JsonParser.parseReader(leitor).getAsJsonObject());
                    } catch (java.io.IOException e) {
                        throw new RuntimeException(e);
                    }
                });
        mudar.accept(jsons);
        Map<ResourceLocation, JsonElement> arquivos = new HashMap<>();
        jsons.forEach((nome, j) -> arquivos.put(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome), j));
        new DadosMonstro().apply(arquivos, recursos, null);
    }

    /** Uso em máquina (pilar "todo drop tem uso industrial"): cada drop entra no triturador e sai {@code resultado}. */
    static void trituradorMoi(GameTestHelper a, Item drop, Item resultado) {
        var nivel = a.getLevel();
        boolean tem = nivel.getRecipeManager().getAllRecipesFor(io.github.dyegotkrd.vaporescama.maquina.Maquinas.TIPO_TRITURADOR.get()).stream()
                .anyMatch(r -> r.value().entrada().test(new net.minecraft.world.item.ItemStack(drop))
                        && r.value().getResultItem(nivel.registryAccess()).is(resultado));
        a.assertTrue(tem, "nenhuma receita do triturador leva " + drop + " a " + resultado);
    }

    // ------------------------------------------------------------ soldado autômato

    @GameTest(template = "piso_3x3")
    public static void dropsDoSoldadoNoTriturador(GameTestHelper a) {
        trituradorMoi(a, Mobs.ENGRENAGEM.get(), net.minecraft.world.item.Items.IRON_NUGGET);
        trituradorMoi(a, Mobs.PLACA_REBITADA.get(), net.minecraft.world.item.Items.IRON_NUGGET);
        a.succeed();
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void soldadoEstocadaNaLinha(GameTestHelper a) {
        naForma(a, mob(a, Mobs.SOLDADO_AUTOMATO.get()), "estocada", new Vec3(4.5, 1, 6.5), new Vec3(6.5, 1, 6.5));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void soldadoPistaoNaFrenteENaoAtras(GameTestHelper a) {
        naForma(a, mob(a, Mobs.SOLDADO_AUTOMATO.get()), "pistao", new Vec3(4.5, 1, 6.5), new Vec3(4.5, 1, 2.5));
    }

    /** Sem teto de dano em mob (decisão do plano): o golpe forte leva o dano cheio. */
    @GameTest(template = "piso_9x9")
    public static void soldadoLevaDanoCheio(GameTestHelper a) {
        SoldadoAutomato s = mob(a, Mobs.SOLDADO_AUTOMATO.get());
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        float vida = s.getMaxHealth();
        a.assertTrue(vida > 25, "vida do soldado ≤ 25: o teste não prova nada");
        s.hurt(deJogador(a, p), 25);
        a.assertValueEqual(s.getHealth(), vida - 25, "vida depois de um golpe de 25");
        a.succeed();
    }

    @GameTest(template = "piso_9x9")
    public static void soldadoSoltaEngrenagem(GameTestHelper a) {
        soltaNaMorte(a, Mobs.SOLDADO_AUTOMATO.get(), Mobs.ENGRENAGEM.get());
    }

    /** Só golpe de jogador quebra a caldeira (invariante 5); quebrar solta a placa rebitada e o pistão perde força. */
    @GameTest(template = "piso_9x9")
    public static void caldeiraSoQuebraComJogadorESoltaPlaca(GameTestHelper a) {
        SoldadoAutomato s = mob(a, Mobs.SOLDADO_AUTOMATO.get());
        var d = dados(SoldadoAutomato.ID);
        double vidaParte = d.partes().get("caldeira").vida();
        a.assertTrue(d.numero("placas_quebra_caldeira") >= 1, "placas_quebra_caldeira 0: o teste não prova nada");
        s.hurtParte(s.parteEntidade("caldeira"), a.getLevel().damageSources().generic(), (float) vidaParte);
        a.assertValueEqual(s.parte("caldeira").vida(), vidaParte, "vida da caldeira depois de golpe que não é de jogador");
        a.assertFalse(s.quebrada("caldeira"), "golpe que não é de jogador quebrou a caldeira");
        s.setHealth(s.getMaxHealth());
        s.invulnerableTime = 0;
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        double pistao = s.ataqueEfetivo("pistao").dano();
        s.hurtParte(s.parteEntidade("caldeira"), deJogador(a, p), (float) vidaParte);
        a.assertTrue(s.quebrada("caldeira"), "golpe de jogador com a vida da caldeira não a quebrou");
        a.assertValueEqual(s.estagio("caldeira"), Monstro.QUEBRADA, "estágio sincronizado da caldeira");
        a.assertValueEqual(s.ataqueEfetivo("pistao").dano(), pistao * d.numero("pistao_sem_caldeira"), "dano do pistão sem a caldeira");
        a.assertTrue(noChao(a, s.position(), Mobs.PLACA_REBITADA.get()) >= 1, "a caldeira quebrou sem soltar a placa"); // no mesmo tick
        a.succeed();
    }

    /** De frente, mirando o peito, o raio chega na caixa da caldeira antes da do corpo (relato do Caldrax: caixa que não se alcança). */
    @GameTest(template = "piso_9x9")
    public static void caldeiraAlcancavelDeFrente(GameTestHelper a) {
        SoldadoAutomato s = mob(a, Mobs.SOLDADO_AUTOMATO.get());
        AABB caldeira = s.parteEntidade("caldeira").getBoundingBox();
        for (double dist : new double[] {1.5, 2.5}) {
            Vec3 olho = s.position().add(0, 1.62, dist);
            Vec3 alvo = caldeira.getCenter();
            double naParte = caldeira.clip(olho, alvo).map(h -> h.distanceToSqr(olho)).orElse(Double.MAX_VALUE);
            double noCorpo = s.getBoundingBox().clip(olho, alvo).map(h -> h.distanceToSqr(olho)).orElse(Double.MAX_VALUE);
            a.assertTrue(naParte < noCorpo, "de frente a " + dist + ", o raio até a caldeira acerta o corpo antes");
        }
        a.succeed();
    }

    /** Posicionamento como monstro do jogo base: no escuro sim, com luz 15 não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void soldadoNasceNoEscuroENaoNaLuz(GameTestHelper a) {
        BlockPos escuro = caixaFechada(a, new BlockPos(0, 1, 0), false), claro = caixaFechada(a, new BlockPos(5, 1, 5), true);
        a.runAfterDelay(20, () -> { // a luz se espalha em alguns ticks
            a.assertTrue(aceitaAlgumaVez(Mobs::noEscuro, Mobs.SOLDADO_AUTOMATO.get(), a.getLevel(), escuro, 32), "recusou o escuro");
            a.assertFalse(aceitaAlgumaVez(Mobs::noEscuro, Mobs.SOLDADO_AUTOMATO.get(), a.getLevel(), claro, 64), "aceitou luz 15");
            desmontar(a, new BlockPos(0, 1, 0));
            desmontar(a, new BlockPos(5, 1, 5));
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoSoldadoRegistrado(GameTestHelper a) {
        spawnRegistrado(a, SoldadoAutomato.ID, Mobs.SOLDADO_AUTOMATO.get());
        a.succeed();
    }

    // ------------------------------------------------------------ besouro couraçado

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void besouroMordidaNaFrente(GameTestHelper a) {
        naForma(a, mob(a, Mobs.BESOURO_COURACADO.get()), "mordida", new Vec3(4.5, 1, 5.8), new Vec3(4.5, 1, 3.2));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void besouroInvestidaNaLinha(GameTestHelper a) {
        naForma(a, mob(a, Mobs.BESOURO_COURACADO.get()), "investida", new Vec3(4.5, 1, 6.3), new Vec3(6.3, 1, 6.3));
    }

    @GameTest(template = "piso_9x9")
    public static void besouroSoltaCarapaca(GameTestHelper a) {
        soltaNaMorte(a, Mobs.BESOURO_COURACADO.get(), Mobs.CARAPACA_DE_BESOURO.get());
    }

    /**
     * Ensina o ricochete (plano). Decisão do Dyego (2026-11-16): dureza 2, para o ricochete aparecer abaixo de y 0, onde o
     * jogador já tem ferro. A espada de madeira (corte 0) e a de ferro (corte 1) ricocheteiam: a carapaça não perde vida
     * e o corpo leva só {@code fracao_ricochete}. A lâmina de chifre (corte 2) corta, e quebrar solta a carapaça.
     */
    @GameTest(template = "piso_9x9")
    public static void ferroRicocheteiaNaCarapacaEChifreCorta(GameTestHelper a) {
        BesouroCouracado b = mob(a, Mobs.BESOURO_COURACADO.get());
        var d = dados(BesouroCouracado.ID);
        double vidaParte = d.partes().get("carapaca").vida();
        ServerPlayer p = jogador(a, 4.5, 1, 6.5);
        int desde = SONS.size(); // lotes reaproveitam a posição: só os sons deste teste
        for (net.minecraft.world.item.Item espada : List.of(net.minecraft.world.item.Items.WOODEN_SWORD, net.minecraft.world.item.Items.IRON_SWORD)) {
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(espada));
            b.setHealth(b.getMaxHealth());
            b.invulnerableTime = 0;
            float vida = b.getHealth();
            b.hurtParte(b.parteEntidade("carapaca"), deJogador(a, p), 10);
            a.assertValueEqual(b.parte("carapaca").vida(), vidaParte, "vida da carapaça depois de " + espada);
            a.assertValueEqual(b.getHealth(), (float) (vida - 10 * d.numero("fracao_ricochete")), "vida do corpo depois do ricochete de " + espada);
        }
        b.setHealth(b.getMaxHealth());
        b.invulnerableTime = 0;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.item.ItemStack(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA_DE_CHIFRE.get()));
        b.hurtParte(b.parteEntidade("carapaca"), deJogador(a, p), (float) vidaParte);
        a.assertTrue(b.quebrada("carapaca"), "a lâmina de chifre com a vida da carapaça não a quebrou");
        a.assertTrue(b.isAlive(), "o besouro morreu: o drop da morte esconderia o da quebra");
        a.assertTrue(noChao(a, b.position(), Mobs.CARAPACA_DE_BESOURO.get()) >= 1, "a carapaça quebrou sem cair"); // no mesmo tick
        // PLAN-0012: os dois ricochetes e a quebra tocam o som próprio, na parte
        var ouvidos = SONS.subList(desde, SONS.size()).stream().filter(o -> o.onde().distanceTo(b.parteEntidade("carapaca").position()) < 2).map(Ouvido::som).toList();
        a.assertValueEqual(ouvidos.stream().filter(som -> som == io.github.dyegotkrd.vaporescama.som.Sons.RICOCHETE.get()).count(), 2L, "sons de ricochete");
        a.assertValueEqual(ouvidos.stream().filter(som -> som == io.github.dyegotkrd.vaporescama.som.Sons.QUEBRA_PARTE.get()).count(), 1L, "sons de quebra de parte");
        a.succeed();
    }

    /** De frente, na altura do corpo, o golpe pega a cabeça (o corpo); de cima, a carapaça. */
    @GameTest(template = "piso_9x9")
    public static void carapacaCobreODorsoENaoACabeca(GameTestHelper a) {
        BesouroCouracado b = mob(a, Mobs.BESOURO_COURACADO.get());
        AABB carapaca = b.parteEntidade("carapaca").getBoundingBox(), corpo = b.getBoundingBox();
        Vec3 centro = b.position().add(0, 0.3, 0);
        Vec3 frente = b.position().add(0, 0.5, 1.5), cima = b.position().add(0, 2, 0);
        a.assertTrue(primeiro(corpo, carapaca, frente, centro), "de frente, o golpe pega a carapaça antes da cabeça");
        a.assertFalse(primeiro(corpo, carapaca, cima, centro), "de cima, o golpe pega o corpo antes da carapaça");
        a.succeed();
    }

    /** O raio de {@code olho} a {@code alvo} toca {@code a} antes de {@code b}. */
    static boolean primeiro(AABB a, AABB b, Vec3 olho, Vec3 alvo) {
        double da = a.clip(olho, alvo).map(h -> h.distanceToSqr(olho)).orElse(Double.MAX_VALUE);
        double db = b.clip(olho, alvo).map(h -> h.distanceToSqr(olho)).orElse(Double.MAX_VALUE);
        return da < db;
    }

    /** No escuro e abaixo de {@code altura_max_spawn}; com luz, não; acima do limite, não. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void besouroNasceNoEscuroAbaixoDoLimite(GameTestHelper a) {
        BlockPos escuro = caixaFechada(a, new BlockPos(0, 1, 0), false), claro = caixaFechada(a, new BlockPos(5, 1, 5), true);
        int limite = (int) dados(BesouroCouracado.ID).numero("altura_max_spawn");
        a.assertTrue(escuro.getY() <= limite, "o molde do teste está acima de altura_max_spawn: o teste não prova o escuro");
        a.runAfterDelay(20, () -> {
            a.assertTrue(aceitaAlgumaVez(Mobs::besouro, Mobs.BESOURO_COURACADO.get(), a.getLevel(), escuro, 32), "recusou o escuro abaixo do limite");
            a.assertFalse(aceitaAlgumaVez(Mobs::besouro, Mobs.BESOURO_COURACADO.get(), a.getLevel(), claro, 64), "aceitou a luz");
            a.assertTrue(Mobs.abaixoDoLimite(limite), "recusou a altura do limite");
            a.assertFalse(Mobs.abaixoDoLimite(limite + 1), "aceitou acima do limite");
            desmontar(a, new BlockPos(0, 1, 0));
            desmontar(a, new BlockPos(5, 1, 5));
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoBesouroRegistrado(GameTestHelper a) {
        spawnRegistrado(a, BesouroCouracado.ID, Mobs.BESOURO_COURACADO.get());
        trituradorMoi(a, Mobs.CARAPACA_DE_BESOURO.get(), net.minecraft.world.item.Items.BONE_MEAL);
        a.succeed();
    }

    // ------------------------------------------------------------ lagarto de fuligem

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void lagartoMordidaNaFrente(GameTestHelper a) {
        naForma(a, mob(a, Mobs.LAGARTO_DE_FULIGEM.get()), "mordida", new Vec3(4.5, 1, 5.7), new Vec3(4.5, 1, 3.3));
    }

    @GameTest(template = "piso_9x9")
    public static void lagartoSoltaGlandula(GameTestHelper a) {
        soltaNaMorte(a, Mobs.LAGARTO_DE_FULIGEM.get(), Mobs.GLANDULA_DE_OLEO.get());
    }

    /**
     * De dia ou de noite, num ponto escuro com lava a até {@code raio_lava} blocos (decisão do Dyego, 2026-11-16: a lava
     * ilumina, ele nasce na penumbra em volta dela). Sem lava, não; claro, ao lado da lava, não. O piso do molde é o y 1.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void lagartoSoNascePertoDeLava(GameTestHelper a) {
        var d = dados(LagartoDeFuligem.ID);
        BlockPos pos = a.absolutePos(new BlockPos(1, 2, 1));
        a.assertTrue(d.numero("raio_lava") >= 6, "raio_lava abaixo de 6: a lava do teste fica fora");
        a.assertTrue(d.numero("luz_max_spawn") >= 2 && d.numero("luz_max_spawn") < 13, "luz_max_spawn fora de 2 a 12: o teste não prova a luz");
        a.assertFalse(aceitaAlgumaVez(Mobs::lagarto, Mobs.LAGARTO_DE_FULIGEM.get(), a.getLevel(), pos, 8), "nasceu sem lava perto");
        BlockPos longe = new BlockPos(7, 1, 7), perto = new BlockPos(2, 1, 1);
        a.setBlock(longe.below(), Blocks.STONE);
        a.setBlock(longe, Blocks.LAVA); // no piso, a 6 + 6 na horizontal e 1 abaixo: luz 2 no ponto
        a.runAfterDelay(20, () -> {
            a.assertTrue(aceitaAlgumaVez(Mobs::lagarto, Mobs.LAGARTO_DE_FULIGEM.get(), a.getLevel(), pos, 8), "não nasceu no escuro com lava a 6 blocos");
            a.setBlock(perto.below(), Blocks.STONE);
            a.setBlock(perto, Blocks.LAVA); // ao lado: luz 13 no ponto
        });
        a.runAfterDelay(40, () -> {
            a.assertFalse(aceitaAlgumaVez(Mobs::lagarto, Mobs.LAGARTO_DE_FULIGEM.get(), a.getLevel(), pos, 8), "nasceu claro, ao lado da lava");
            a.setBlock(longe, Blocks.STONE);
            a.setBlock(perto, Blocks.STONE);
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoLagartoRegistradoEGlandulaQueima(GameTestHelper a) {
        spawnRegistrado(a, LagartoDeFuligem.ID, Mobs.LAGARTO_DE_FULIGEM.get());
        a.assertTrue(new net.minecraft.world.item.ItemStack(Mobs.GLANDULA_DE_OLEO.get()).getBurnTime(net.minecraft.world.item.crafting.RecipeType.SMELTING) > 0,
                "a glândula de óleo não queima na caldeira");
        a.succeed();
    }

    // ------------------------------------------------------------ cão de caça mecânico

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void caoMordidaNaFrente(GameTestHelper a) {
        naForma(a, mob(a, Mobs.CAO_MECANICO.get()), "mordida", new Vec3(4.5, 1, 5.9), new Vec3(4.5, 1, 3.1));
    }

    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void caoBoteNaLinha(GameTestHelper a) {
        naForma(a, mob(a, Mobs.CAO_MECANICO.get()), "bote", new Vec3(4.5, 1, 7.0), new Vec3(6.0, 1, 7.0));
    }

    @GameTest(template = "piso_9x9")
    public static void caoSoltaMola(GameTestHelper a) {
        soltaNaMorte(a, Mobs.CAO_MECANICO.get(), Mobs.MOLA.get());
    }

    /** PLAN-0018: a mandíbula virou reforço, então só cai com jogador matando (chance 0 a 1: 10 cães, 0,5¹⁰ de falso verde). */
    @GameTest(template = "piso_9x9")
    public static void caoSoltaMandibulaSoComJogador(GameTestHelper a) {
        Item mandibula = Mobs.MANDIBULA_MECANICA.get();
        Vec3 onde = a.absoluteVec(new Vec3(4.5, 1, 4.5));
        for (int i = 0; i < 10; i++) {
            mob(a, Mobs.CAO_MECANICO.get()).hurt(a.getLevel().damageSources().generic(), 1000);
        }
        a.assertValueEqual(noChao(a, onde, mandibula), 0, "cães mortos sem jogador soltaram mandíbula");
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        for (int i = 0; i < 10; i++) {
            mob(a, Mobs.CAO_MECANICO.get()).hurt(deJogador(a, p), 1000);
        }
        a.assertTrue(noChao(a, onde, mandibula) >= 1, "10 cães mortos por jogador e nenhuma mandíbula");
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void dropsDoCaoNoTriturador(GameTestHelper a) {
        trituradorMoi(a, Mobs.MOLA.get(), net.minecraft.world.item.Items.IRON_NUGGET);
        trituradorMoi(a, Mobs.MANDIBULA_MECANICA.get(), net.minecraft.world.item.Items.IRON_NUGGET);
        a.succeed();
    }

    private static final String LOTE_CAES = "vaporescama_monstro_caes";

    @BeforeBatch(batch = LOTE_CAES)
    public static void antesCaes(ServerLevel n) {
        recarregar(n, j -> {
            JsonObject s = j.get(SoldadoAutomato.ID);
            s.addProperty("chance_caes", 1);
            s.addProperty("caes_min", 2);
            s.addProperty("caes_max", 3);
        });
    }

    @AfterBatch(batch = LOTE_CAES)
    public static void depoisCaes(ServerLevel n) {
        recarregar(n, j -> {});
    }

    /** Com {@code chance_caes} 1, o soldado nascido no mundo vem com 2 a 3 cães em volta; o do ovo, sem nenhum. */
    @GameTest(template = "piso_9x9", batch = LOTE_CAES)
    public static void soldadoNasceComCaes(GameTestHelper a) {
        var nivel = a.getLevel();
        SoldadoAutomato natural = soldadoNascido(a, new Vec3(2.5, 2, 2.5), MobSpawnType.NATURAL);
        int caes = nivel.getEntitiesOfClass(CaoMecanico.class, natural.getBoundingBox().inflate(3)).size();
        a.assertTrue(caes >= 2 && caes <= 3, "o soldado natural veio com " + caes + " cães (esperado 2 a 3)");
        SoldadoAutomato ovo = soldadoNascido(a, new Vec3(7.5, 2, 7.5), MobSpawnType.SPAWN_EGG);
        a.assertValueEqual(nivel.getEntitiesOfClass(CaoMecanico.class, ovo.getBoundingBox().inflate(1.5)).size(), 0, "cães do soldado do ovo");
        // Nascidos com IA: tirar do mundo, senão andam e atacam os jogadores simulados dos outros testes.
        nivel.getEntitiesOfClass(Monstro.class, natural.getBoundingBox().inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
        a.succeed();
    }

    /** Cercado de pedra, o soldado traz só cão que cabe em lugar livre (revisão, rodada 1: os cães nasciam dentro da parede). */
    @GameTest(template = "piso_9x9", batch = LOTE_CAES)
    public static void caesNaoNascemNaParede(GameTestHelper a) {
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(2, 2, 2), new BlockPos(6, 3, 6))) {
            a.setBlock(p, Blocks.STONE);
        }
        a.setBlock(new BlockPos(4, 2, 4), Blocks.AIR);
        a.setBlock(new BlockPos(4, 3, 4), Blocks.AIR);
        var nivel = a.getLevel();
        SoldadoAutomato s = soldadoNascido(a, new Vec3(4.5, 2, 4.5), MobSpawnType.NATURAL);
        var caes = nivel.getEntitiesOfClass(CaoMecanico.class, s.getBoundingBox().inflate(3));
        for (CaoMecanico c : caes) {
            a.assertTrue(nivel.noCollision(c), "cão nascido dentro do bloco em " + c.blockPosition());
        }
        nivel.getEntitiesOfClass(Monstro.class, s.getBoundingBox().inflate(6)).forEach(net.minecraft.world.entity.Entity::discard);
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(2, 2, 2), new BlockPos(6, 3, 6))) {
            a.setBlock(p, Blocks.AIR);
        }
        a.succeed();
    }

    static SoldadoAutomato soldadoNascido(GameTestHelper a, Vec3 onde, MobSpawnType motivo) {
        var nivel = a.getLevel();
        SoldadoAutomato s = Mobs.SOLDADO_AUTOMATO.get().create(nivel);
        Vec3 pos = a.absoluteVec(onde);
        s.moveTo(pos.x, pos.y, pos.z, 0, 0);
        s.finalizeSpawn(nivel, nivel.getCurrentDifficultyAt(s.blockPosition()), motivo, null);
        nivel.addFreshEntityWithPassengers(s);
        return s;
    }

    // ------------------------------------------------------------ ave de fole

    /** A rajada sopra para baixo: pega quem está embaixo da ave e não quem está ao lado; o dano é de vapor. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void aveRajadaPegaQuemEstaEmbaixo(GameTestHelper a) {
        AveDeFole ave = mob(a, Mobs.AVE_DE_FOLE.get(), new Vec3(4.5, 4, 4.5));
        ave.setNoGravity(true);
        ServerPlayer embaixo = jogador(a, 4.5, 1, 4.5), lado = jogador(a, 6.5, 1, 4.5);
        a.runAfterDelay(70, () -> {
            ave.aplicarGolpe(ave.ataqueEfetivo("rajada"), dados(AveDeFole.ID));
            a.assertTrue(embaixo.getHealth() < embaixo.getMaxHealth(), "quem estava embaixo não levou a rajada");
            a.assertTrue(embaixo.getLastDamageSource() != null
                    && embaixo.getLastDamageSource().is(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR), "a rajada não é dano de vapor");
            a.assertTrue(lado.getHealth() == lado.getMaxHealth(), "quem estava ao lado levou a rajada");
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void aveSoltaMembrana(GameTestHelper a) {
        soltaNaMorte(a, Mobs.AVE_DE_FOLE.get(), Mobs.MEMBRANA_DE_FOLE.get());
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDaAveRegistrado(GameTestHelper a) {
        spawnRegistrado(a, AveDeFole.ID, Mobs.AVE_DE_FOLE.get());
        trituradorMoi(a, Mobs.MEMBRANA_DE_FOLE.get(), net.minecraft.world.item.Items.LEATHER);
        a.succeed();
    }

    /**
     * A ave só nasce vendo o céu: no escuro sob teto, onde o soldado nasce, ela não. O caso "ao ar livre, de noite, sim"
     * não se prova aqui: o GameTest cerca cada teste e nenhuma posição vê o céu (luz do céu 0); fica para mundo novo.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void aveNaoNasceSemCeu(GameTestHelper a) {
        BlockPos teto = caixaFechada(a, new BlockPos(0, 1, 0), false);
        a.runAfterDelay(20, () -> {
            var tipo = Mobs.AVE_DE_FOLE.get();
            a.assertTrue(aceitaAlgumaVez(Mobs::noEscuro, tipo, a.getLevel(), teto, 32), "o escuro sob teto foi recusado: o teste não prova o céu");
            a.assertFalse(aceitaAlgumaVez(Mobs::ave, tipo, a.getLevel(), teto, 64), "a ave nasceu sob teto");
            desmontar(a, new BlockPos(0, 1, 0));
            a.succeed();
        });
    }

    // ------------------------------------------------------------ IA ligada

    private static final String LOTE_IA = "vaporescama_monstro_ia";
    private static final List<Monstro> COM_IA = new CopyOnWriteArrayList<>();

    record Ouvido(Vec3 onde, net.minecraft.sounds.SoundEvent som, net.minecraft.sounds.SoundSource fonte) {
        @Override
        public String toString() {
            return som.getLocation().getPath() + "/" + fonte; // o SoundEvent não se imprime pelo nome
        }
    }

    static final List<Ouvido> SONS = new CopyOnWriteArrayList<>(); // também lido por TestesCaldrax

    static {
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(net.neoforged.neoforge.event.PlayLevelSoundEvent.AtPosition.class, e -> {
            if (e.getSound() != null && !e.getLevel().isClientSide()) {
                SONS.add(new Ouvido(e.getPosition(), e.getSound().value(), e.getSource()));
            }
        });
    }

    @BeforeBatch(batch = LOTE_IA)
    public static void antesIa(ServerLevel n) {
        Jogadores.nenhum(n); // só o jogador de cada teste: o mob escolhe o mais perto
        SONS.clear();
    }

    @AfterBatch(batch = LOTE_IA)
    public static void depoisIa(ServerLevel n) {
        COM_IA.forEach(net.minecraft.world.entity.Entity::discard);
        COM_IA.clear();
        SONS.clear();
        Jogadores.nenhum(n);
    }

    /**
     * IA ligada e jogador parado no alcance: o mob bate de novo e de novo (revisão, rodada 1: com um ataque só para a
     * distância, a regra "não repetir três vezes" devolvia nada para sempre e ele parava no segundo golpe); cada aviso e
     * cada golpe tocam o som.
     */
    static void bateSemParar(GameTestHelper a, EntityType<? extends Monstro> tipo, Vec3 ondeMob, double jx, double jz) {
        Monstro m = mob(a, tipo, ondeMob);
        m.setNoAi(false);
        COM_IA.add(m);
        ServerPlayer p = Jogadores.sobrevivencia(a, jx, jz);
        Vec3 chao = a.absoluteVec(new Vec3(jx, 2, jz)); // em cima do piso do molde, que ocupa o y 1 (o jogador simulado não cai sozinho)
        p.moveTo(chao.x, chao.y, chao.z, 0, 0);
        p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(500);
        p.setHealth(500);
        List<String> ataques = m.disparaveis().stream().filter(n -> n.startsWith("telegraph.")).map(n -> n.substring("telegraph.".length())).toList();
        var avisos = ataques.stream().map(m::somAviso).toList();
        var golpesSom = ataques.stream().map(m::somGolpe).toList();
        int[] golpes = {0};
        float[] vida = {p.getHealth()};
        a.onEachTick(() -> {
            p.invulnerableTime = 0; // o servidor não avança o jogador simulado: sem isto, o golpe igual ao anterior não entra
            if (p.getHealth() < vida[0]) {
                golpes[0]++;
            }
            vida[0] = p.getHealth();
        });
        a.succeedWhen(() -> {
            a.assertTrue(golpes[0] >= 3, m.id() + ": " + golpes[0] + " golpes recebidos (esperado 3 ou mais) (estado " + m.maquina().estado() + ", alvo " + (m.getTarget() == p) + ")");
            long nAvisos = SONS.stream().filter(o -> o.onde().distanceTo(m.position()) < 6 && avisos.contains(o.som())).count();
            long nGolpes = SONS.stream().filter(o -> o.onde().distanceTo(m.position()) < 6 && golpesSom.contains(o.som())).count();
            a.assertTrue(nAvisos >= 3, m.id() + ": " + nAvisos + " sons de aviso em 3 ataques");
            a.assertTrue(nGolpes >= 3, m.id() + ": " + nGolpes + " sons de golpe em 3 ataques");
        });
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 600)
    public static void soldadoBateSemParar(GameTestHelper a) {
        bateSemParar(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 2, 4.5), 4.5, 5.8);
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 600)
    public static void besouroBateSemParar(GameTestHelper a) {
        bateSemParar(a, Mobs.BESOURO_COURACADO.get(), new Vec3(4.5, 2, 4.5), 4.5, 5.3);
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 600)
    public static void lagartoBateSemParar(GameTestHelper a) {
        bateSemParar(a, Mobs.LAGARTO_DE_FULIGEM.get(), new Vec3(4.5, 2, 4.5), 4.5, 5.4);
    }

    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 600)
    public static void caoBateSemParar(GameTestHelper a) {
        bateSemParar(a, Mobs.CAO_MECANICO.get(), new Vec3(4.5, 2, 4.5), 4.5, 5.3);
    }

    /** A ave 3 blocos acima do jogador, sem nada entre os dois (a busca de alvo do jogo base olha só 4 blocos para cima e para baixo). */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 800)
    public static void aveBateSemParar(GameTestHelper a) {
        bateSemParar(a, Mobs.AVE_DE_FOLE.get(), new Vec3(4.5, 5, 4.5), 4.5, 4.5);
    }

    // ------------------------------------------------------------ sons de cada mob (PLAN-0016)

    private static final List<EntityType<? extends Monstro>> CINCO = List.of(Mobs.SOLDADO_AUTOMATO.get(), Mobs.BESOURO_COURACADO.get(),
            Mobs.CAO_MECANICO.get(), Mobs.LAGARTO_DE_FULIGEM.get(), Mobs.AVE_DE_FOLE.get());

    /** Sons tocados a até meio bloco de {@code m}, a partir do índice {@code desde} (lotes reaproveitam a posição). */
    private static List<Ouvido> ouvidos(Monstro m, int desde) {
        return SONS.subList(desde, SONS.size()).stream().filter(o -> o.onde().distanceTo(m.position()) < 0.5).toList();
    }

    private static List<String> ataques(Monstro m) {
        return m.disparaveis().stream().filter(n -> n.startsWith("telegraph.")).map(n -> n.substring("telegraph.".length())).toList();
    }

    /** Cada ataque toca o aviso dele, nenhum outro; os dois ataques do mesmo mob têm aviso e golpe diferentes. */
    @GameTest(template = "piso_9x9")
    public static void avisoEGolpeDeCadaAtaqueSaoDele(GameTestHelper a) {
        for (var tipo : CINCO) {
            List<net.minecraft.sounds.SoundEvent> avisos = new java.util.ArrayList<>(), golpes = new java.util.ArrayList<>();
            for (String ataque : ataques(mob(a, tipo))) {
                Monstro m = mob(a, tipo);
                var aviso = io.github.dyegotkrd.vaporescama.som.Sons.aviso(m.id(), ataque);
                var golpe = io.github.dyegotkrd.vaporescama.som.Sons.golpe(m.id(), ataque);
                a.assertTrue(aviso != null && golpe != null, m.id() + "." + ataque + ": sem aviso ou golpe em Sons");
                int desde = SONS.size();
                m.iniciar(m.ataqueEfetivo(ataque));
                a.assertValueEqual(ouvidos(m, desde).stream().map(Ouvido::toString).toList(), List.of(aviso.getLocation().getPath() + "/HOSTILE"), m.id() + "." + ataque + ": sons ao iniciar");
                a.assertTrue(m.somGolpe(ataque) == golpe, m.id() + "." + ataque + ": golpe " + m.somGolpe(ataque));
                avisos.add(aviso);
                golpes.add(golpe);
                m.discard();
            }
            a.assertValueEqual(new java.util.HashSet<>(avisos).size(), avisos.size(), tipo + ": avisos repetidos " + avisos);
            a.assertValueEqual(new java.util.HashSet<>(golpes).size(), golpes.size(), tipo + ": golpes repetidos " + golpes);
        }
        a.getLevel().getEntitiesOfClass(Monstro.class, new AABB(a.absolutePos(BlockPos.ZERO)).inflate(12)).forEach(Monstro::discard);
        a.succeed();
    }

    private static final String LOTE_GOLPE = "vaporescama_monstro_golpe";
    private static final List<Monstro> DO_GOLPE = new CopyOnWriteArrayList<>();

    @BeforeBatch(batch = LOTE_GOLPE)
    public static void antesGolpe(ServerLevel n) {
        Jogadores.nenhum(n); // sem alvo: o mob faz só o ataque que o teste começou
    }

    @AfterBatch(batch = LOTE_GOLPE)
    public static void depoisGolpe(ServerLevel n) {
        DO_GOLPE.forEach(net.minecraft.world.entity.Entity::discard);
        DO_GOLPE.clear();
        Jogadores.nenhum(n);
    }

    /**
     * Revisão, rodada 1: o som do golpe sai da troca de estado de verdade. Um mob por ataque, IA ligada depois de
     * {@code iniciar}: o servidor avança a máquina até {@code GOLPE}; três ticks depois, o único golpe ouvido perto dele
     * é {@code <id>.golpe.<ataque>}, em HOSTILE.
     */
    static void golpeTocaOSomDoAtaque(GameTestHelper a, EntityType<? extends Monstro> tipo) {
        Monstro primeiro = mob(a, tipo, new Vec3(2.5, 1, 2.5));
        List<String> nomes = ataques(primeiro);
        primeiro.discard();
        int desde = SONS.size();
        int espera = 0;
        Map<Monstro, String> mobs = new HashMap<>();
        Map<Monstro, Vec3> onde = new HashMap<>();
        for (int i = 0; i < nomes.size(); i++) {
            Monstro m = mob(a, tipo, new Vec3(2.5 + 4 * i, 1, 2.5 + 4 * i));
            m.iniciar(m.ataqueEfetivo(nomes.get(i)));
            m.setNoAi(false);
            DO_GOLPE.add(m);
            mobs.put(m, nomes.get(i));
            onde.put(m, m.position());
            espera = Math.max(espera, m.ataqueEfetivo(nomes.get(i)).aviso());
        }
        a.runAfterDelay(espera + 3, () -> {
            mobs.forEach((m, ataque) -> {
                var golpes = SONS.subList(desde, SONS.size()).stream().filter(o -> o.onde().distanceTo(onde.get(m)) < 2.5)
                        .filter(o -> o.som().getLocation().getPath().startsWith(m.id() + ".golpe.")).map(Ouvido::toString).toList();
                a.assertValueEqual(golpes, List.of(m.id() + ".golpe." + ataque + "/HOSTILE"), m.id() + "." + ataque + ": golpes ouvidos");
                m.discard();
            });
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9", batch = LOTE_GOLPE, timeoutTicks = 100)
    public static void golpeDoSoldado(GameTestHelper a) {
        golpeTocaOSomDoAtaque(a, Mobs.SOLDADO_AUTOMATO.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_GOLPE, timeoutTicks = 100)
    public static void golpeDoBesouro(GameTestHelper a) {
        golpeTocaOSomDoAtaque(a, Mobs.BESOURO_COURACADO.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_GOLPE, timeoutTicks = 100)
    public static void golpeDoCao(GameTestHelper a) {
        golpeTocaOSomDoAtaque(a, Mobs.CAO_MECANICO.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_GOLPE, timeoutTicks = 100)
    public static void golpeDoLagarto(GameTestHelper a) {
        golpeTocaOSomDoAtaque(a, Mobs.LAGARTO_DE_FULIGEM.get());
    }

    @GameTest(template = "piso_9x9", batch = LOTE_GOLPE, timeoutTicks = 100)
    public static void golpeDaAve(GameTestHelper a) {
        golpeTocaOSomDoAtaque(a, Mobs.AVE_DE_FOLE.get());
    }

    /** Ferido toca {@code <id>.dano} e morto {@code <id>.morte}, os dois em HOSTILE (também usado por TestesCaldrax). */
    static void danoEMorte(GameTestHelper a, Monstro m) {
        var dano = io.github.dyegotkrd.vaporescama.som.Sons.de(m.id() + ".dano");
        var morte = io.github.dyegotkrd.vaporescama.som.Sons.de(m.id() + ".morte");
        a.assertTrue(dano != null && morte != null, m.id() + ": sem dano ou morte em Sons");
        var fonte = a.getLevel().damageSources().generic();
        int desde = SONS.size();
        m.hurt(fonte, 1);
        a.assertValueEqual(ouvidos(m, desde), List.of(new Ouvido(m.position(), dano, net.minecraft.sounds.SoundSource.HOSTILE)), m.id() + ": ferido");
        m.invulnerableTime = 0; // dentro da invulnerabilidade o jogo não toca o som
        m.setHealth(1);
        Vec3 onde = m.position();
        desde = SONS.size();
        m.hurt(fonte, 5);
        a.assertTrue(m.isDeadOrDying(), m.id() + " não morreu");
        var mortos = SONS.subList(desde, SONS.size()).stream().filter(o -> o.onde().distanceTo(onde) < 0.5).toList();
        a.assertValueEqual(mortos, List.of(new Ouvido(onde, morte, net.minecraft.sounds.SoundSource.HOSTILE)), m.id() + ": morto");
    }

    @GameTest(template = "piso_9x9")
    public static void danoEMorteTemSomProprio(GameTestHelper a) {
        for (var tipo : CINCO) {
            danoEMorte(a, mob(a, tipo));
        }
        a.succeed();
    }

    /** O ambiente toca parado e sem alvo, e cala com alvo e no aviso; o lagarto, que vem em bando, espaça mais. */
    @GameTest(template = "piso_9x9")
    public static void ambienteSoParado(GameTestHelper a) {
        for (var tipo : CINCO) {
            Monstro m = mob(a, tipo);
            int desde = SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(new Ouvido(m.position(), io.github.dyegotkrd.vaporescama.som.Sons.de(m.id() + ".ambiente"),
                    net.minecraft.sounds.SoundSource.HOSTILE)), m.id() + ": ambiente parado");
            ServerPlayer p = jogador(a, 4.5, 1, 6.5); // perto: perseguindo (OCIOSO com alvo), o ambiente cala
            m.setTarget(p);
            desde = SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(), m.id() + ": ambiente com alvo perto");
            m.setTarget(null);
            m.iniciar(m.ataqueEfetivo(ataques(m).get(0)));
            desde = SONS.size();
            m.playAmbientSound();
            a.assertValueEqual(ouvidos(m, desde), List.of(), m.id() + ": ambiente no " + m.maquina().estado());
            m.discard();
        }
        a.assertValueEqual(Mobs.LAGARTO_DE_FULIGEM.get().create(a.getLevel()).getAmbientSoundInterval(),
                io.github.dyegotkrd.vaporescama.som.Sons.INTERVALO_BANDO, "intervalo do ambiente do bando de lagartos");
        a.succeed();
    }

    // ------------------------------------------------------------ partes: NBT e ids

    /** Lido do NBT e salvo de novo sem um tick (chunk que sai logo), a parte quebrada não volta inteira (revisão, rodada 1). */
    @GameTest(template = "piso_3x3")
    public static void partesSalvasSemTick(GameTestHelper a) {
        var tipo = Mobs.SOLDADO_AUTOMATO.get();
        SoldadoAutomato s1 = tipo.create(a.getLevel());
        s1.ataqueEfetivo("estocada"); // cria as partes, como o primeiro tick
        s1.parte("caldeira").restaurar(3);
        SoldadoAutomato s2 = tipo.create(a.getLevel());
        s2.load(s1.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        SoldadoAutomato s3 = tipo.create(a.getLevel());
        s3.load(s2.saveWithoutId(new net.minecraft.nbt.CompoundTag())); // s2 salvo sem tick: as partes dele ainda não existem
        s3.ataqueEfetivo("estocada");
        a.assertValueEqual(s3.parte("caldeira").vida(), 3.0, "vida da caldeira depois de ler e salvar sem tick");
        a.succeed();
    }

    /**
     * O pai e a parte em ids seguidos mesmo com outra thread criando entidades no meio (geração de mundo em paralelo): o
     * cliente põe a parte em id do pai + 1 (revisão, rodada 1; o EnderDragon faz o mesmo).
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 200)
    public static void idsDasPartesSeguidosAoPai(GameTestHelper a) {
        var nivel = a.getLevel();
        var parar = new java.util.concurrent.atomic.AtomicBoolean();
        Thread outra = new Thread(() -> {
            while (!parar.get()) {
                new net.minecraft.world.entity.Marker(EntityType.MARKER, nivel); // só pega um id
            }
        });
        outra.start();
        int fora = 0;
        try {
            for (int i = 0; i < 300; i++) {
                SoldadoAutomato s = Mobs.SOLDADO_AUTOMATO.get().create(nivel);
                if (s.parteEntidade("caldeira").getId() != s.getId() + 1) {
                    fora++;
                }
            }
        } finally {
            parar.set(true);
        }
        a.assertValueEqual(fora, 0, "soldados com a caldeira fora do id do pai + 1, em 300");
        a.succeed();
    }

    /** Com telhado entre a ave e o jogador a rajada não passa (revisão, rodada 1: atacava quem estava em casa). */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void aveRajadaNaoAtravessaTelhado(GameTestHelper a) {
        AveDeFole ave = mob(a, Mobs.AVE_DE_FOLE.get(), new Vec3(4.5, 5, 4.5));
        ave.setNoGravity(true);
        for (BlockPos p : BlockPos.betweenClosed(new BlockPos(3, 4, 3), new BlockPos(5, 4, 5))) {
            a.setBlock(p, Blocks.STONE);
        }
        ServerPlayer embaixo = jogador(a, 4.5, 1, 4.5);
        a.runAfterDelay(70, () -> {
            a.assertTrue(ave.ataqueEfetivo("rajada").forma().contem(new io.github.dyegotkrd.vaporescama.combate.Vetor(ave.getX(), ave.getY(), ave.getZ()), 0,
                    new io.github.dyegotkrd.vaporescama.combate.Vetor(embaixo.getX(), embaixo.getY() + 0.1, embaixo.getZ())),
                    "o jogador está fora da forma da rajada: o teste não prova o telhado");
            ave.aplicarGolpe(ave.ataqueEfetivo("rajada"), dados(AveDeFole.ID));
            a.assertTrue(embaixo.getHealth() == embaixo.getMaxHealth(), "a rajada atravessou o telhado");
            for (BlockPos p : BlockPos.betweenClosed(new BlockPos(3, 4, 3), new BlockPos(5, 4, 5))) {
                a.setBlock(p, Blocks.AIR);
            }
            a.succeed();
        });
    }

    /**
     * Alvo inalcançável (no alto de um pilar de 2 blocos): o caminho acaba a cada tick, e mesmo assim o mob pede caminho novo no
     * máximo a cada 10 ticks (revisão, rodada 1: pedia por tick).
     */
    @GameTest(template = "piso_9x9", batch = LOTE_IA, timeoutTicks = 200)
    public static void alvoInalcancavelSemCaminhoPorTick(GameTestHelper a) {
        for (int y = 2; y <= 3; y++) {
            a.setBlock(new BlockPos(4, y, 8), Blocks.STONE);
        }
        SoldadoAutomato s = mob(a, Mobs.SOLDADO_AUTOMATO.get(), new Vec3(4.5, 2, 1.5));
        s.setNoAi(false);
        COM_IA.add(s);
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8.5);
        Vec3 topo = a.absoluteVec(new Vec3(4.5, 4, 8.5)); // pilar de 2: o mob não sobe e ainda vê o jogador do pé dele
        p.moveTo(topo.x, topo.y, topo.z, 0, 0);
        int[] antes = {-1};
        a.runAfterDelay(40, () -> {
            a.assertTrue(s.getTarget() == p, "o soldado não mirou o jogador do pilar: o teste não prova nada");
            antes[0] = s.caminhos();
        });
        a.runAfterDelay(140, () -> {
            a.assertTrue(s.getTarget() == p, "o soldado não mirou o jogador do pilar: o teste não prova nada");
            int pedidos = s.caminhos() - antes[0];
            a.assertTrue(pedidos >= 1 && pedidos <= 11, pedidos + " caminhos pedidos em 100 ticks (esperado de 1 a 11)");
            for (int y = 2; y <= 3; y++) {
                a.setBlock(new BlockPos(4, y, 8), Blocks.AIR);
            }
            a.succeed();
        });
    }

    // ------------------------------------------------------------ drops no equipamento (PLAN-0009, Fase 8)

    private static net.minecraft.world.item.ItemStack mesa(GameTestHelper a, Item... itens) {
        var entrada = net.minecraft.world.item.crafting.CraftingInput.of(itens.length, 1,
                java.util.Arrays.stream(itens).map(net.minecraft.world.item.ItemStack::new).toList());
        return a.getLevel().getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, entrada, a.getLevel())
                .map(r -> r.value().assemble(entrada, a.getLevel().registryAccess())).orElse(net.minecraft.world.item.ItemStack.EMPTY);
    }

    /** Engrenagem no chassi, mola no cabo (graveto ou empunhadura de oricalco), na mesa. */
    @GameTest(template = "piso_3x3")
    public static void partesComDropNaMesa(GameTestHelper a) {
        a.assertTrue(mesa(a, io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI.get(), Mobs.ENGRENAGEM.get())
                .is(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI_ENGRENADO.get()), "chassi + engrenagem não dá o chassi engrenado");
        a.assertTrue(mesa(a, net.minecraft.world.item.Items.STICK, Mobs.MOLA.get())
                .is(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_MOLA.get()), "graveto + mola não dá a empunhadura de mola");
        a.assertTrue(mesa(a, io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_ORICALCO.get(), Mobs.MOLA.get())
                .is(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_MOLA.get()), "empunhadura de oricalco + mola não dá a de mola");
        a.succeed();
    }

    /** A montadora monta a lâmina com o chassi engrenado e a empunhadura de mola: mais rápida e mais durável que a básica. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void montadoraMontaComPartesDeMob(GameTestHelper a) {
        BlockPos pos = new BlockPos(0, 1, 0);
        var be = TestesMontagem.montadora(a, pos, VaporEscama.CHIFRE_INCANDESCENTE.get(),
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI_ENGRENADO.get(),
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.EMPUNHADURA_DE_MOLA.get());
        TestesMontagem.pressao(a, pos, 5);
        net.minecraft.world.item.ItemStack basica = TestesMontagem.laminaMontada();
        a.succeedWhen(() -> {
            var saida = be.itens().getStackInSlot(io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.SAIDA);
            a.assertTrue(saida.is(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.LAMINA.get()), "saída: " + saida);
            double v = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(saida).orElseThrow().velocidadeAtaque().orElseThrow();
            double vb = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(basica).orElseThrow().velocidadeAtaque().orElseThrow();
            a.assertTrue(v > vb, "velocidade com o chassi engrenado " + v + ", básica " + vb);
            a.assertTrue(saida.getMaxDamage() > basica.getMaxDamage(), "durabilidade com a mola " + saida.getMaxDamage() + ", básica " + basica.getMaxDamage());
        });
    }

    /** Placa rebitada na bancada de ajuste: o peitoral de adamantino sai rebitado, com mais armadura. */
    @GameTest(template = "piso_3x3", timeoutTicks = 300)
    public static void bancadaRebitaOPeitoral(GameTestHelper a) {
        var peitoral = new net.minecraft.world.item.ItemStack(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PEITORAL_DE_ADAMANTINO.get());
        var be = TestesAjuste.bancada(a, peitoral.copy(), new net.minecraft.world.item.ItemStack(Mobs.PLACA_REBITADA.get()));
        TestesAjuste.vaporNaFaixa(a);
        double antes = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(peitoral).orElseThrow().armadura().orElseThrow();
        a.succeedWhen(() -> {
            var saida = be.itens().getStackInSlot(io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.SAIDA);
            a.assertTrue(saida.is(peitoral.getItem()), "saída: " + saida);
            double depois = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(saida).orElseThrow().armadura().orElseThrow();
            a.assertTrue(depois > antes, "armadura " + antes + " → " + depois);
        });
    }

    /**
     * Carapaça soma 2 de resistência (revisão, rodada 1: perdia para a placa rebitada); membrana de fole acelera o fôlego;
     * glândula de óleo é um óleo mais fraco que o do Caldrax: só na armadura, gasto de fôlego menor, mas menos.
     */
    @GameTest(template = "piso_3x3")
    public static void reforcosDosMobs(GameTestHelper a) {
        var peitoral = new net.minecraft.world.item.ItemStack(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PEITORAL_DE_ADAMANTINO.get());
        var base = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(peitoral).orElseThrow();
        var couracado = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(TestesAjuste.comReforcos(peitoral, Mobs.CARAPACA_DE_BESOURO.get())).orElseThrow();
        a.assertValueEqual(couracado.resistencia().orElseThrow() - base.resistencia().orElseThrow(), 2.0, "resistência da carapaça numa peça");
        var foleado = io.github.dyegotkrd.vaporescama.equipamento.Equipamento.de(TestesAjuste.comReforcos(peitoral, Mobs.MEMBRANA_DE_FOLE.get())).orElseThrow();
        a.assertTrue(foleado.habilidades().valor("folego", "fator_regen") > 1, "a membrana não acelerou o fôlego");
        var glandula = io.github.dyegotkrd.vaporescama.equipamento.Reforco.de(new net.minecraft.world.item.ItemStack(Mobs.GLANDULA_DE_OLEO.get())).orElseThrow();
        var oleo = io.github.dyegotkrd.vaporescama.equipamento.Reforco.de(new net.minecraft.world.item.ItemStack(VaporEscama.OLEO_DE_CALDRAX.get())).orElseThrow();
        a.assertTrue(glandula.arma().isEmpty(), "a glândula de óleo engraxa arma");
        double fg = glandula.armadura().orElseThrow().habilidades().valor("folego", "fator_custo");
        double fo = oleo.armadura().orElseThrow().habilidades().valor("folego", "fator_custo");
        a.assertTrue(fg < 1 && fg > fo, "fator de custo da glândula " + fg + " (o óleo do Caldrax: " + fo + "): devia ficar entre ele e 1");
        a.succeed();
    }

    // ------------------------------------------------------------ dificuldade pacífica

    private static final String LOTE_PACIFICO = "vaporescama_monstro_pacifico";
    private static Difficulty dificuldadeAntes;

    @BeforeBatch(batch = LOTE_PACIFICO)
    public static void antesPacifico(ServerLevel n) {
        dificuldadeAntes = n.getDifficulty();
        n.getServer().setDifficulty(Difficulty.PEACEFUL, true);
    }

    @AfterBatch(batch = LOTE_PACIFICO)
    public static void depoisPacifico(ServerLevel n) {
        n.getServer().setDifficulty(dificuldadeAntes, true);
    }

    /** No pacífico, mob do mod não nasce nem no escuro, e o que existe some (como monstro do jogo base). */
    @GameTest(template = "piso_9x9", batch = LOTE_PACIFICO, timeoutTicks = 100)
    public static void pacificoSemMob(GameTestHelper a) {
        BlockPos escuro = caixaFechada(a, new BlockPos(0, 1, 0), false);
        a.runAfterDelay(20, () -> {
            a.assertFalse(aceitaAlgumaVez(Mobs::noEscuro, Mobs.SOLDADO_AUTOMATO.get(), a.getLevel(), escuro, 32), "nasceu no pacífico");
            a.assertTrue(a.spawn(Mobs.SOLDADO_AUTOMATO.get(), new Vec3(6.5, 1, 6.5)).shouldDespawnInPeaceful(), "o soldado não some no pacífico");
            desmontar(a, new BlockPos(0, 1, 0));
            a.succeed();
        });
    }

    // ------------------------------------------------------------ /reload

    private static final String LOTE_RELOAD = "vaporescama_monstro_reload";

    @AfterBatch(batch = LOTE_RELOAD)
    public static void depoisReload(ServerLevel n) {
        recarregar(n, j -> {});
    }

    /** O /reload vale para o mob vivo: dano do golpe e vida máxima mudam sem reiniciar (regra 2). */
    @GameTest(template = "piso_9x9", batch = LOTE_RELOAD, timeoutTicks = 120)
    public static void reloadMudaDanoEVidaDoSoldadoVivo(GameTestHelper a) {
        SoldadoAutomato s = mob(a, Mobs.SOLDADO_AUTOMATO.get());
        recarregar(a.getLevel(), j -> {
            JsonObject sol = j.get(SoldadoAutomato.ID);
            sol.addProperty("vida", 41);
            sol.getAsJsonObject("ataques").getAsJsonObject("estocada").addProperty("dano", 1);
        });
        ServerPlayer p = jogador(a, 4.5, 1, 6.5);
        a.runAfterDelay(70, () -> {
            s.aplicarGolpe(s.ataqueEfetivo("estocada"), dados(SoldadoAutomato.ID));
            a.assertValueEqual(p.getMaxHealth() - p.getHealth(), 1f, "dano da estocada depois do /reload");
            a.assertValueEqual(s.getMaxHealth(), 41f, "vida máxima do soldado vivo depois do /reload");
            a.succeed();
        });
    }
}
