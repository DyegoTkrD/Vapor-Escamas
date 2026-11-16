package io.github.dyegotkrd.vaporescama.teste;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.entidade.Monstro;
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
import java.util.Map;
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
        return a.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(perto, perto).inflate(6), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    /** Morto por jogador, o mob solta {@code item} da loot table. */
    static <T extends Monstro> void soltaNaMorte(GameTestHelper a, EntityType<T> tipo, Item item) {
        T m = mob(a, tipo);
        ServerPlayer p = jogador(a, 4.5, 1, 7);
        Vec3 onde = m.position();
        m.hurt(deJogador(a, p), 1000);
        a.assertTrue(m.isDeadOrDying(), "o golpe de 1000 não matou o " + m.id());
        a.succeedWhen(() -> a.assertTrue(noChao(a, onde, item) >= 1, m.id() + " morto não soltou " + item));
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
        a.succeedWhen(() -> a.assertTrue(noChao(a, s.position(), Mobs.PLACA_REBITADA.get()) >= 1, "a caldeira quebrou sem soltar a placa"));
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
            a.succeed();
        });
    }

    @GameTest(template = "piso_3x3")
    public static void spawnDoSoldadoRegistrado(GameTestHelper a) {
        spawnRegistrado(a, SoldadoAutomato.ID, Mobs.SOLDADO_AUTOMATO.get());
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
