package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosChefe;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import io.github.dyegotkrd.vaporescama.covil.RegistroCovis;
import io.github.dyegotkrd.vaporescama.covil.RegraCovil;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.mundo.ArenaTeste;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Covil, retorno e isca (PLAN-0007, Fase 4a). Cada teste tira o seu covil do registro e o Caldrax que nasceu do mundo
 * ao terminar: um Caldrax com IA perto de outro teste atacaria os jogadores simulados dele.
 */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesCovil {
    private TestesCovil() {}

    private static BlockPos centro(GameTestHelper a) {
        return a.absolutePos(new BlockPos(4, 1, 4));
    }

    private static RegistroCovis registro(GameTestHelper a) {
        return RegistroCovis.de(a.getLevel());
    }

    private static DadosChefe.Chefe dados() {
        return DadosChefe.de(Caldrax.ID).orElseThrow();
    }

    private static ServerPlayer jogador(GameTestHelper a, double x, double z) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /** Caldrax de covil, sem IA (o teste conduz). */
    private static Caldrax caldraxDeCovil(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).nasceu(centro(a), c.getUUID());
        c.definirCovil(centro(a));
        return c;
    }

    private static List<Caldrax> caldraxNoCentro(GameTestHelper a) {
        return a.getLevel().getEntitiesOfClass(Caldrax.class, new AABB(centro(a)).inflate(2), Caldrax::isAlive);
    }

    /** Fim de teste: sem covil no registro e sem Caldrax nascido dele no mundo. */
    private static void limpar(GameTestHelper a) {
        registro(a).remover(centro(a));
        caldraxNoCentro(a).forEach(Caldrax::discard);
    }

    @GameTest(template = "piso_9x9")
    public static void caldraxComCovilMorreERegistroFicaMorto(GameTestHelper a) {
        Caldrax c = caldraxDeCovil(a);
        c.die(a.getLevel().damageSources().generic());
        var covil = registro(a).de(centro(a)).orElseThrow();
        a.assertTrue(covil.estado() == RegraCovil.Estado.MORTO, "estado " + covil.estado());
        a.assertValueEqual(covil.tickMorte(), a.getLevel().getGameTime(), "tick da morte");
        limpar(a);
        a.succeed();
    }

    /** A vida conta quem está no raio do covil, não a caixa de 32 blocos de quem não tem covil. */
    @GameTest(template = "piso_9x9")
    public static void vidaContaJogadoresNoRaioDoCovil(GameTestHelper a) {
        var d = dados();
        double raio = d.numero("raio_covil");
        jogador(a, 5.5, 5.5);
        ServerPlayer longe = jogador(a, 4.5, 4.5 + raio + 2);
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        a.assertTrue(a.getLevel().getEntitiesOfClass(Player.class, c.getBoundingBox().inflate(32)).contains(longe),
                "o jogador de fora não estaria na caixa de 32: o teste não prova nada");
        c.definirCovil(centro(a));
        c.ataqueEfetivo("investida"); // aplica os dados, como o primeiro tick
        Vec3 meio = Vec3.atBottomCenterOf(centro(a));
        int dentro = a.getLevel().getEntitiesOfClass(Player.class, new AABB(centro(a)).inflate(raio),
                p -> p.isAlive() && p.distanceToSqr(meio) <= raio * raio).size();
        a.assertTrue(dentro >= 1, "o jogador de dentro não contou");
        double esperada = Regras.vidaParaJogadores(d.vida(), dentro, d.numero("fator_por_jogador"));
        a.assertTrue(Math.abs(c.getMaxHealth() - esperada) < 1e-3, "vida " + c.getMaxHealth() + ", esperada " + esperada);
        c.discard();
        a.succeed();
    }

    /** Arrastado além do raio por fora_ticks: volta ao centro do covil e cura fora_cura; dentro do raio, a conta zera. */
    @GameTest(template = "piso_9x9")
    public static void caldraxForaDoCovilVoltaECura(GameTestHelper a) {
        Caldrax c = caldraxDeCovil(a);
        var d = dados();
        c.ataqueEfetivo("investida");
        c.setHealth(c.getMaxHealth() / 2);
        c.teleportTo(c.getX() + 2, c.getY(), c.getZ() + 2);
        double fora = d.numero("raio_covil") + 1;
        float antes = c.getHealth();
        for (int i = 0; i < d.numero("fora_ticks") - 1; i++) {
            c.respostaFora(d, fora);
        }
        a.assertTrue(c.getHealth() == antes, "curou antes da hora");
        c.respostaFora(d, d.numero("raio_covil") - 1); // voltou para dentro: a conta zera
        for (int i = 0; i < d.numero("fora_ticks") - 1; i++) {
            c.respostaFora(d, fora);
        }
        a.assertTrue(c.getHealth() == antes, "a conta não zerou dentro do raio");
        c.respostaFora(d, fora);
        float esperado = antes + (float) (c.getMaxHealth() * d.numero("fora_cura"));
        a.assertTrue(Math.abs(c.getHealth() - esperado) < 1e-3, "vida " + c.getHealth() + ", esperada " + esperado);
        a.assertTrue(c.blockPosition().equals(centro(a)), "não voltou ao centro do covil: " + c.blockPosition());
        limpar(a);
        a.succeed();
    }

    /** Morto há mais de dias_retorno (o tick da morte recuado, no lugar de acelerar o relógio), com jogador no covil: nasce. */
    @GameTest(template = "piso_9x9", timeoutTicks = 100)
    public static void retornoSozinhoComJogadorPerto(GameTestHelper a) {
        jogador(a, 6.5, 6.5);
        long prazo = (long) (dados().numero("dias_retorno") * RegraCovil.TICKS_POR_DIA);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime() - prazo - 1);
        a.succeedWhen(() -> {
            var covil = registro(a).de(centro(a)).orElseThrow();
            a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO, "ainda " + covil.estado());
            List<Caldrax> nascidos = caldraxNoCentro(a);
            a.assertValueEqual(nascidos.size(), 1, "Caldrax no centro");
            a.assertTrue(nascidos.get(0).getUUID().equals(covil.vivo()), "o registro não aponta para o Caldrax nascido");
            a.assertTrue(centro(a).equals(nascidos.get(0).covil()), "o Caldrax nascido não sabe o covil");
            limpar(a);
        });
    }

    /** Prazo ainda não vencido: mesmo com jogador perto, não nasce. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void retornoEsperaOPrazo(GameTestHelper a) {
        jogador(a, 6.5, 6.5);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        a.runAfterDelay(45, () -> {
            a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.MORTO, "nasceu antes do prazo");
            a.assertTrue(caldraxNoCentro(a).isEmpty(), "Caldrax no centro antes do prazo");
            limpar(a);
            a.succeed();
        });
    }

    private static ServerPlayer comIsca(GameTestHelper a) {
        ServerPlayer p = jogador(a, 6.5, 6.5);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(VaporEscama.ISCA_DE_CALDRAX.get()));
        return p;
    }

    private static void usar(GameTestHelper a, ServerPlayer p) {
        VaporEscama.ISCA_DE_CALDRAX.get().use(a.getLevel(), p, InteractionHand.MAIN_HAND);
    }

    /** Isca no covil morto: consumida; o Caldrax nasce no centro depois de isca_aviso, não antes. */
    @GameTest(template = "piso_9x9", timeoutTicks = 300)
    public static void iscaNoCovilMortoChamaOCaldrax(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        registro(a).registrar(centro(a), Caldrax.ID);
        registro(a).morreu(centro(a), a.getLevel().getGameTime());
        usar(a, p);
        a.assertTrue(p.getMainHandItem().isEmpty(), "a isca não foi consumida");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.CHAMADO, "o covil não foi chamado");
        int aviso = (int) dados().numero("isca_aviso");
        a.runAfterDelay(aviso - 5, () -> a.assertTrue(caldraxNoCentro(a).isEmpty(), "nasceu antes do aviso"));
        a.runAfterDelay(aviso + 5, () -> {
            a.assertValueEqual(caldraxNoCentro(a).size(), 1, "Caldrax no centro depois do aviso");
            a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.VIVO, "o covil não ficou vivo");
            limpar(a);
            a.succeed();
        });
    }

    @GameTest(template = "piso_9x9")
    public static void iscaComChefaoVivoNaoConsome(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        Caldrax c = caldraxDeCovil(a);
        usar(a, p);
        a.assertValueEqual(p.getMainHandItem().getCount(), 1, "isca com o chefão vivo");
        a.assertTrue(registro(a).de(centro(a)).orElseThrow().estado() == RegraCovil.Estado.VIVO, "o covil mudou");
        c.discard();
        limpar(a);
        a.succeed();
    }

    /** Longe de qualquer covil (bem longe: os covis dos outros testes estão perto). */
    @GameTest(template = "piso_9x9")
    public static void iscaForaDeCovilNaoConsome(GameTestHelper a) {
        ServerPlayer p = comIsca(a);
        p.moveTo(p.getX() + 5000, p.getY(), p.getZ());
        usar(a, p);
        a.assertValueEqual(p.getMainHandItem().getCount(), 1, "isca fora de covil");
        a.succeed();
    }

    /** A arena de teste é um covil, com o Caldrax como o vivo dele. */
    @GameTest(template = "piso_9x9")
    public static void arenaRegistraCovil(GameTestHelper a) {
        BlockPos piso = a.absolutePos(new BlockPos(4, 0, 4));
        Caldrax c = ArenaTeste.construir(a.getLevel(), piso, 3);
        c.setNoAi(true);
        var covil = registro(a).de(piso.above()).orElseThrow();
        a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO && c.getUUID().equals(covil.vivo()), "covil da arena sem o Caldrax");
        a.assertTrue(piso.above().equals(c.covil()), "o Caldrax da arena não sabe o covil");
        c.discard();
        limpar(a);
        a.succeed();
    }

    // ------------------------------------------------------------ Fase 6: covil gerado

    /** A estrutura, o conjunto (espaçamento) e a conquista carregaram do JSON. */
    @GameTest(template = "piso_9x9")
    public static void estruturaDoCovilRegistrada(GameTestHelper a) {
        var reg = a.getLevel().registryAccess();
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil_caldrax");
        a.assertTrue(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).containsKey(id), "estrutura covil_caldrax");
        a.assertTrue(reg.registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE_SET).containsKey(id), "structure_set covil_caldrax");
        a.assertTrue(a.getLevel().getServer().getAdvancements().get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "covil/respiradouros")) != null,
                "conquista dos respiradouros");
        a.succeed();
    }

    /** O núcleo registra o covil (centro acima dele) e faz nascer o Caldrax; posto de novo com o NBT salvo, não repete. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void nucleoRegistraENaoRepete(GameTestHelper a) {
        BlockPos nucleo = new BlockPos(4, 0, 4);
        a.setBlock(nucleo, io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get());
        net.minecraft.nbt.CompoundTag[] salvo = new net.minecraft.nbt.CompoundTag[1];
        a.startSequence()
                .thenWaitUntil(() -> a.assertValueEqual(caldraxNoCentro(a).size(), 1, "Caldrax no centro"))
                .thenExecute(() -> {
                    Caldrax c = caldraxNoCentro(a).get(0);
                    var covil = registro(a).de(centro(a)).orElseThrow();
                    a.assertTrue(covil.estado() == RegraCovil.Estado.VIVO && c.getUUID().equals(covil.vivo()), "covil sem o Caldrax");
                    a.assertTrue(centro(a).equals(c.covil()), "o Caldrax não sabe o covil");
                    c.discard();
                    io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE be = a.getBlockEntity(nucleo);
                    salvo[0] = be.saveWithoutMetadata(a.getLevel().registryAccess());
                    registro(a).remover(centro(a)); // nem o registro segura: só a marca do núcleo
                    a.setBlock(nucleo, net.minecraft.world.level.block.Blocks.AIR);
                    a.setBlock(nucleo, io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get());
                    io.github.dyegotkrd.vaporescama.covil.NucleoCovilBE novo = a.getBlockEntity(nucleo);
                    novo.loadWithComponents(salvo[0], a.getLevel().registryAccess());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    a.assertTrue(caldraxNoCentro(a).isEmpty(), "o núcleo recarregado fez nascer outro Caldrax");
                    a.assertTrue(registro(a).de(centro(a)).isEmpty(), "o núcleo recarregado registrou de novo");
                    limpar(a);
                })
                .thenSucceed();
    }

    /** A peça montada numa arena pequena (raio 4, altura 3): núcleo no centro, ar em cima, escada e coluna do poço, casca. */
    @GameTest(template = "piso_9x9")
    public static void pecaMontaAArena(GameTestHelper a) {
        BlockPos c = a.absolutePos(new BlockPos(4, 1, 4));
        var peca = new io.github.dyegotkrd.vaporescama.covil.PecaCovil(c, 4, 3, c.getY() + 8, 0, 1);
        var arena = new net.minecraft.world.level.levelgen.structure.BoundingBox(c.getX() - 5, c.getY() - 1, c.getZ() - 5,
                c.getX() + 5, c.getY() + 4, c.getZ() + 5);
        peca.postProcess(a.getLevel(), a.getLevel().structureManager(), a.getLevel().getChunkSource().getGenerator(),
                a.getLevel().getRandom(), arena, new net.minecraft.world.level.ChunkPos(c), c);
        a.assertBlockPresent(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get(), new BlockPos(4, 1, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.CAVE_AIR, new BlockPos(4, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.DEEPSLATE_BRICKS, new BlockPos(5, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.LADDER, new BlockPos(6, 2, 4));
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.LADDER, new BlockPos(6, 5, 4)); // boca do poço no teto
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.CAVE_AIR, new BlockPos(7, 5, 4));
        var parede = a.getBlockState(new BlockPos(-1, 2, 2));
        a.assertTrue(parede.is(net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES) || parede.is(net.minecraft.tags.BlockTags.IRON_ORES)
                || parede.is(net.minecraft.tags.BlockTags.COPPER_ORES) || parede.is(net.minecraft.tags.BlockTags.GOLD_ORES)
                || parede.is(net.minecraft.tags.BlockTags.COAL_ORES), "parede: " + parede);
        a.assertBlockPresent(net.minecraft.world.level.block.Blocks.DEEPSLATE_TILES, new BlockPos(2, 5, 2)); // teto
        a.succeed();
    }
}
