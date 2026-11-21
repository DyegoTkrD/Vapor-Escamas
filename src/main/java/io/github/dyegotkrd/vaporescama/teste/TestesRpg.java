package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.maquina.MaquinaProcessoBE;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import io.github.dyegotkrd.vaporescama.maquina.TrituradorBE;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import io.github.dyegotkrd.vaporescama.rpg.DadosRpg;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** RPG (PLAN-0011): progresso no jogador, fontes de XP, escolha de classe, recomeço e perks. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesRpg {
    private TestesRpg() {}

    static int xp(String tipo) {
        return DadosRpg.regras().xpPorTipo().get(tipo);
    }

    static ProgressoJogador pr(Player p) {
        return ProgressoJogador.de(p);
    }

    /** Coloca o bloco do item como o jogador (useOn: dispara o EntityPlaceEvent), em cima de {@code chao} (o piso dos moldes é y 1). */
    static void colocar(GameTestHelper a, ServerPlayer p, ItemStack item, BlockPos chao) {
        BlockPos abs = a.absolutePos(chao);
        p.setItemInHand(InteractionHand.MAIN_HAND, item);
        item.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false)));
    }

    @GameTest(template = "piso_3x3")
    public static void progressoSalvaECarrega(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var pr = new ProgressoJogador(123, List.of("maquina:caldeira", "chefe:caldrax"), "cacador", "engenheiro", true);
        p.setData(ProgressoJogador.TIPO, pr);
        var nbt = ProgressoJogador.CODEC.encodeStart(NbtOps.INSTANCE, pr(p)).getOrThrow();
        a.assertValueEqual(ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow(), pr, "progresso depois de codificar e decodificar");
        a.assertValueEqual(ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, new CompoundTag()).getOrThrow(), ProgressoJogador.VAZIO, "NBT vazio");
        var igual = ProgressoJogador.CODEC.encodeStart(NbtOps.INSTANCE, new ProgressoJogador(50, List.of(), "cacador", "cacador", true)).getOrThrow();
        a.assertValueEqual(ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, igual).getOrThrow(), new ProgressoJogador(50, List.of(), "cacador", "", true),
                "save com principal e secundária iguais (secundária apagada ao carregar)");
        a.succeed();
    }

    /** Coloca, quebra e recoloca a caldeira: XP uma vez. Pedra (fora da tag) não dá nada. */
    @GameTest(template = "piso_3x3")
    public static void maquinaDaXpUmaVez(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        colocar(a, p, new ItemStack(Maquinas.CALDEIRA.get()), new BlockPos(2, 1, 2));
        a.assertBlockPresent(Maquinas.CALDEIRA.get(), new BlockPos(2, 2, 2));
        a.assertValueEqual(pr(p).xp(), xp("maquina"), "XP da primeira caldeira");
        a.setBlock(2, 2, 2, Blocks.AIR);
        colocar(a, p, new ItemStack(Maquinas.CALDEIRA.get()), new BlockPos(2, 1, 2));
        a.assertBlockPresent(Maquinas.CALDEIRA.get(), new BlockPos(2, 2, 2));
        colocar(a, p, new ItemStack(Items.STONE), new BlockPos(2, 1, 0));
        a.assertBlockPresent(Blocks.STONE, new BlockPos(2, 2, 0));
        a.assertValueEqual(pr(p).xp(), xp("maquina"), "XP depois de recolocar a caldeira e pôr pedra");
        a.assertValueEqual(pr(p).chaves(), List.of("maquina:caldeira"), "chaves");
        a.succeed();
    }

    static Caldrax caldrax(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        var d = DadosMonstro.de(Caldrax.ID).orElseThrow();
        c.ataqueEfetivo("investida");
        c.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(d.vida());
        c.setHealth((float) d.vida());
        return c;
    }

    static DamageSource de(GameTestHelper a, Player p) {
        return a.getLevel().damageSources().playerAttack(p);
    }

    static void quebrarChifre(Caldrax c, DamageSource fonte) {
        for (int i = 0; i < 20 && !c.quebrada("chifre"); i++) {
            c.invulnerableTime = 0;
            c.hurtParte(c.parteEntidade("chifre"), fonte, 100);
        }
    }

    /** Como {@link #quebrarChifre}, mas com o corpo cheio a cada golpe: o chefão não morre (nem dá o XP de chefe) antes da parte. */
    static void quebrarComCorpoCheio(Caldrax c, DamageSource fonte) {
        for (int i = 0; i < 100 && !c.quebrada("chifre"); i++) {
            golpe(c, fonte, 100);
        }
    }

    static void golpe(Caldrax c, DamageSource fonte, double dano) {
        c.invulnerableTime = 0;
        // Corpo cheio: com muitos jogadores simulados no mundo o chifre escala e o corpo (fixado pelo caldrax()) não, e morreria antes da parte
        c.setHealth(c.getMaxHealth());
        c.hurtParte(c.parteEntidade("chifre"), fonte, (float) dano);
    }

    /**
     * XP de parte em grupo (PLAN-0017): B tira 1 do chifre (abaixo de 5% da vida dele), A e C tiram metade cada e C
     * quebra com um golpe de 1000 (conta o que a parte perdeu, não o golpe pedido): A e C recebem 23 de 30, B e quem
     * olhava de longe nada; golpe de zumbi não quebra. No segundo Caldrax, C quebra sozinho e fecha a descoberta em 30;
     * no terceiro, nada.
     */
    @GameTest(template = "piso_9x9")
    public static void parteRepartidaEntreQuemContribuiu(GameTestHelper a) {
        ServerPlayer longe = Jogadores.sobrevivencia(a, 0.5, 0.5);
        ServerPlayer pa = Jogadores.sobrevivencia(a, 4.5, 8), pb = Jogadores.sobrevivencia(a, 3.5, 8), pc = Jogadores.sobrevivencia(a, 5.5, 8);
        Caldrax c1 = caldrax(a);
        var zumbi = a.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new Vec3(1.5, 1, 7.5));
        for (int i = 0; i < 20; i++) {
            c1.invulnerableTime = 0;
            c1.hurtParte(c1.parteEntidade("chifre"), a.getLevel().damageSources().mobAttack(zumbi), 100);
        }
        a.assertFalse(c1.quebrada("chifre"), "golpe de zumbi quebrou o chifre");
        golpe(c1, de(a, pb), 1);
        // O caldrax() fixa o corpo na vida base, mas o chifre já escalou pelos jogadores simulados no mundo: volta a 1×,
        // para o teto (8% do corpo) não cortar os golpes de (vida − 1)/10
        c1.parte("chifre").escalar(1);
        double vm = c1.parte("chifre").vidaMaxima(), x = (vm - 1) / 10;
        a.assertTrue(1 < vm * io.github.dyegotkrd.vaporescama.ConfigServidor.CONTRIBUICAO_MINIMA.get(), "o 1 de B entrou na contribuição: o teste não prova nada");
        for (int i = 0; i < 4; i++) {
            golpe(c1, de(a, pa), x);
            golpe(c1, de(a, pc), x);
        }
        golpe(c1, de(a, pa), x);
        a.assertFalse(c1.quebrada("chifre"), "o chifre quebrou antes do golpe de C");
        golpe(c1, de(a, pc), 1000);
        a.assertTrue(c1.quebrada("chifre"), "o chifre não quebrou: ficaram " + c1.parte("chifre").vida() + " de " + vm);
        String chave = "parte:caldrax/chifre";
        a.assertValueEqual(pr(pa).xp(), 23, "XP de A");
        a.assertValueEqual(pr(pc).xp(), 23, "XP de C (quebrou)");
        a.assertValueEqual(pr(pb).xp(), 0, "XP de B (abaixo do mínimo)");
        a.assertValueEqual(pr(longe).xp(), 0, "XP de quem estava longe");
        a.assertValueEqual(pr(pc).chaves(), List.of(), "a chave fechou com 23 de 30");
        a.assertValueEqual(pr(pc).parciais(), java.util.Map.of(chave, 23), "parcial de C");
        Caldrax c2 = caldrax(a);
        quebrarComCorpoCheio(c2, de(a, pc));
        a.assertTrue(c2.quebrada("chifre"), "o segundo chifre não quebrou");
        a.assertValueEqual(pr(pc).xp(), 30, "XP de C depois da segunda quebra");
        a.assertValueEqual(pr(pc).chaves(), List.of(chave), "chaves de C depois da segunda quebra");
        a.assertValueEqual(pr(pc).parciais(), java.util.Map.of(), "parciais de C depois de fechar");
        a.assertValueEqual(pr(pa).xp(), 23, "XP de A, que não bateu no segundo");
        Caldrax c3 = caldrax(a);
        quebrarComCorpoCheio(c3, de(a, pc));
        a.assertTrue(c3.quebrada("chifre"), "o terceiro chifre não quebrou");
        a.assertValueEqual(pr(pc).xp(), 30, "XP de C depois da terceira quebra");
        zumbi.discard();
        List.of(c1, c2, c3).forEach(Caldrax::discard);
        a.succeed();
    }

    /**
     * A contribuição na parte vai no NBT do Caldrax (PLAN-0017): A e D batem, o Caldrax é salvo e lido noutro, D sai do
     * servidor, C quebra. A recebe; D não recebe e não derruba nada. Golpes de 1000: o teto (8% da vida do chefão, 40%
     * da do chifre) passa da contribuição mínima com qualquer número de jogadores simulados por perto.
     */
    @GameTest(template = "piso_9x9")
    public static void contribuicaoDaParteSobreviveAoSalvar(GameTestHelper a) {
        ServerPlayer pa = Jogadores.sobrevivencia(a, 4.5, 8), pc = Jogadores.sobrevivencia(a, 5.5, 8), pd = Jogadores.sobrevivencia(a, 3.5, 8);
        Caldrax c1 = caldrax(a);
        golpe(c1, de(a, pa), 1000);
        golpe(c1, de(a, pd), 1000);
        CompoundTag nbt = new CompoundTag();
        c1.addAdditionalSaveData(nbt);
        c1.discard();
        Caldrax c2 = caldrax(a);
        c2.readAdditionalSaveData(nbt);
        a.getLevel().getServer().getPlayerList().remove(pd);
        quebrarComCorpoCheio(c2, de(a, pc));
        a.assertTrue(c2.quebrada("chifre"), "o chifre não quebrou");
        a.assertTrue(pr(pa).xp() > 0, "A bateu antes de salvar e não recebeu");
        a.assertTrue(pr(pc).xp() > 0, "C quebrou e não recebeu");
        a.assertValueEqual(pr(pd).xp(), 0, "XP de D, que saiu do servidor");
        c2.discard();
        a.succeed();
    }

    /**
     * Rodada 1 da revisão: a contribuição é a fração da vida da parte no golpe. A tira metade do chifre; o grupo cresce e
     * o chifre reescala para 1,5× (mantém a fração); C tira a outra metade, que é mais vida absoluta, e quebra. Cada um
     * fez 50%: 23 e 23 (com vida absoluta seriam 18 e 27).
     */
    @GameTest(template = "piso_9x9")
    public static void contribuicaoDaParteEmFracaoQuandoOGrupoMuda(GameTestHelper a) {
        ServerPlayer pa = Jogadores.sobrevivencia(a, 4.5, 8), pc = Jogadores.sobrevivencia(a, 5.5, 8);
        Caldrax c = caldrax(a);
        golpe(c, de(a, pa), 0.001); // cria as partes
        var chifre = c.parte("chifre");
        chifre.escalar(1); // o corpo está na vida base (caldrax()): o chifre também, para o teto não cortar os golpes
        double vm = chifre.vidaMaxima();
        for (int i = 0; i < 5; i++) {
            golpe(c, de(a, pa), vm / 10);
        }
        chifre.escalar(1.5); // o que a recontagem faz quando chega gente
        a.assertTrue(Math.abs(chifre.vida() / chifre.vidaMaxima() - 0.5) < 0.01, "o chifre não manteve a fração: " + chifre.vida() + " de " + chifre.vidaMaxima());
        for (int i = 0; i < 40 && !c.quebrada("chifre"); i++) {
            golpe(c, de(a, pc), chifre.vidaMaxima() / 10);
        }
        a.assertTrue(c.quebrada("chifre"), "o chifre não quebrou");
        a.assertValueEqual(pr(pa).xp(), 23, "XP de A (50% do chifre antes de reescalar)");
        a.assertValueEqual(pr(pc).xp(), 23, "XP de C (50% depois)");
        c.discard();
        a.succeed();
    }

    /** Rodada 1 da revisão: FakePlayer que tira bem mais que o mínimo do chifre não entra na repartição; o jogador solo recebe 30. */
    @GameTest(template = "piso_9x9")
    public static void fakePlayerNaoEntraNaReparticao(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8);
        ServerPlayer falso = net.neoforged.neoforge.common.util.FakePlayerFactory.get(a.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[vaporescama-teste]"));
        Vec3 pos = a.absoluteVec(new Vec3(3.5, 1, 8));
        falso.moveTo(pos.x, pos.y, pos.z, 0, 0);
        Caldrax c = caldrax(a);
        golpe(c, de(a, p), 0.001); // cria as partes
        c.parte("chifre").escalar(1); // o corpo está na vida base (caldrax()): o chifre também, e o teto vale 40% dele
        golpe(c, de(a, falso), 1000);
        // Acima de 1/3: se o FakePlayer entrasse, o jogador ficaria com 45 × 2/3 = 30 ou menos e não fecharia a chave
        a.assertTrue(c.parte("chifre").vida() < c.parte("chifre").vidaMaxima() * 0.6, "o golpe do FakePlayer tirou menos de 40% do chifre: "
                + c.parte("chifre").vida() + " de " + c.parte("chifre").vidaMaxima());
        quebrarComCorpoCheio(c, de(a, p));
        a.assertTrue(c.quebrada("chifre"), "o chifre não quebrou");
        a.assertValueEqual(pr(p).xp(), xp("parte"), "XP do jogador sozinho com um FakePlayer batendo");
        c.discard();
        a.succeed();
    }

    /** Rodada 1 da revisão: o parcial de 19 de 30 fica ao escolher classe; a chave continua pagando só os 11 que faltam. */
    @GameTest(template = "piso_3x3")
    public static void parcialFicaAoEscolherClasse(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        String chave = "parte:caldrax/chifre";
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(19, List.of(), "", "", true, java.util.Map.of(chave, 19)));
        a.assertTrue(ProgressoJogador.escolher(p, ProgressoJogador.PRINCIPAL, "cacador"), "principal recusada");
        a.assertTrue(ProgressoJogador.escolher(p, ProgressoJogador.SECUNDARIA, "engenheiro"), "secundária recusada");
        a.assertValueEqual(pr(p).parciais(), java.util.Map.of(chave, 19), "parciais depois de escolher as classes");
        a.assertValueEqual(ProgressoJogador.ganhar(p, chave, 30), xp("parte") - 19, "XP da quebra seguinte");
        a.succeed();
    }

    /** ganhar com valor (PLAN-0017): 19 e depois 19 somam 30 e fecham a chave; a terceira paga 0. */
    @GameTest(template = "piso_3x3")
    public static void parteParcialFechaNaSegundaQuebra(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        String chave = "parte:caldrax/cauda";
        a.assertValueEqual(ProgressoJogador.ganhar(p, chave, 19), 19, "primeira quebra");
        a.assertValueEqual(pr(p).chaves(), List.of(), "a chave fechou com 19");
        a.assertValueEqual(ProgressoJogador.ganhar(p, chave, 19), xp("parte") - 19, "segunda quebra");
        a.assertValueEqual(pr(p).xp(), xp("parte"), "XP total");
        a.assertValueEqual(pr(p).chaves(), List.of(chave), "chaves");
        a.assertValueEqual(ProgressoJogador.ganhar(p, chave, 19), 0, "terceira quebra");
        a.assertValueEqual(pr(p).xp(), xp("parte"), "XP depois da terceira");
        a.succeed();
    }

    /** O parcial vai no NBT do jogador e passa na morte, como o resto do progresso; NBT sem ele carrega vazio. */
    @GameTest(template = "piso_3x3")
    public static void parcialSobreviveAMorteESalvar(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        var pr = new ProgressoJogador(19, List.of("maquina:caldeira"), "cacador", "", true, java.util.Map.of("parte:caldrax/chifre", 19));
        p.setData(ProgressoJogador.TIPO, pr);
        var nbt = ProgressoJogador.CODEC.encodeStart(NbtOps.INSTANCE, pr).getOrThrow();
        a.assertValueEqual(ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow(), pr, "progresso com parcial depois de salvar");
        ((CompoundTag) nbt).remove("parciais");
        a.assertValueEqual(ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow().parciais(), java.util.Map.of(), "save sem parciais");
        ServerPlayer renascido = Jogadores.sobrevivencia(a, 2.5, 2.5);
        renascido.restoreFrom(p, false);
        a.assertValueEqual(pr(renascido), pr, "progresso com parcial depois de morrer");
        a.succeed();
    }

    /** A carapaça do besouro (PLAN-0010) também é parte: a base dá a descoberta com o id da criatura. */
    @GameTest(template = "piso_9x9")
    public static void parteDeMobDaXp(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 4.5, 8);
        var b = a.spawn(io.github.dyegotkrd.vaporescama.entidade.Mobs.BESOURO_COURACADO.get(), new Vec3(4.5, 1, 4.5));
        b.setNoAi(true);
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Equipamentos.MACHADO_DE_ORICALCO.get())); // corte 2 ≥ dureza 2 da carapaça
        for (int i = 0; i < 20 && !b.quebrada("carapaca"); i++) {
            b.invulnerableTime = 0;
            b.setHealth(b.getMaxHealth());
            b.hurtParte(b.parteEntidade("carapaca"), de(a, p), 4);
        }
        a.assertTrue(b.quebrada("carapaca"), "a carapaça não quebrou");
        a.assertValueEqual(pr(p).chaves(), List.of("parte:besouro_couracado/carapaca"), "chaves");
        b.discard();
        a.succeed();
    }

    /** A morte dá {@code chefe:caldrax} a quem contribuiu e está no servidor; a quem só olhou, nada. */
    @GameTest(template = "piso_9x9")
    public static void chefeDaXpAQuemBateu(GameTestHelper a) {
        ServerPlayer olhou = Jogadores.sobrevivencia(a, 1.5, 1.5), bateu = Jogadores.sobrevivencia(a, 7.5, 7.5);
        Caldrax c = caldrax(a);
        for (int i = 0; i < 2; i++) {
            c.invulnerableTime = 0;
            c.hurt(de(a, bateu), 1000); // no teto: 16% da vida, acima da contribuição mínima
        }
        c.die(a.getLevel().damageSources().generic());
        a.assertTrue(pr(bateu).chaves().contains("chefe:caldrax"), "quem bateu não ganhou o chefão: " + pr(bateu).chaves());
        a.assertValueEqual(pr(olhou).chaves(), List.of(), "chaves de quem só olhou");
        a.succeed();
    }

    static MenuMaquina menu(GameTestHelper a, ServerPlayer p, BlockPos pos) {
        MenuMaquina.ComTela be = a.getBlockEntity(pos);
        return new MenuMaquina(0, p.getInventory(), be, a.absolutePos(pos), a.getLevel());
    }

    /** Pó de oricalco tirado da saída: por clique dá XP; por shift-clique noutro jogador também. Areia não dá. */
    @GameTest(template = "piso_3x3")
    public static void tirarDaSaidaDaXp(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        TrituradorBE be = a.getBlockEntity(pos);
        var saida = (net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela();
        ServerPlayer clique = Jogadores.sobrevivencia(a, 0.5, 0.5), shift = Jogadores.sobrevivencia(a, 2.5, 2.5);
        String chave = "processado:triturador/" + Minerios.ORICALCO.po().getId().getPath();

        saida.setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(Minerios.ORICALCO.po().get(), 2));
        menu(a, clique, pos).clicked(MaquinaProcessoBE.SAIDA, 0, ClickType.PICKUP, clique);
        a.assertValueEqual(pr(clique).chaves(), List.of(chave), "chaves depois do clique");

        saida.setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(Minerios.ORICALCO.po().get(), 2));
        menu(a, shift, pos).clicked(MaquinaProcessoBE.SAIDA, 0, ClickType.QUICK_MOVE, shift);
        a.assertTrue(shift.getInventory().contains(new ItemStack(Minerios.ORICALCO.po().get())), "o shift-clique não moveu o pó");
        a.assertValueEqual(pr(shift).chaves(), List.of(chave), "chaves depois do shift-clique");

        saida.setStackInSlot(MaquinaProcessoBE.SAIDA, new ItemStack(Items.SAND));
        menu(a, clique, pos).clicked(MaquinaProcessoBE.SAIDA, 0, ClickType.QUICK_MOVE, clique);
        a.assertTrue(clique.getInventory().contains(new ItemStack(Items.SAND)), "a areia não saiu");
        a.assertValueEqual(pr(clique).xp(), xp("processado"), "XP depois de tirar areia (item do jogo base)");
        a.succeed();
    }

    /** O funil esvazia a saída do triturador: ninguém ganha nada, nem o dono da máquina ao lado. */
    @GameTest(template = "piso_3x3", timeoutTicks = 60)
    public static void funilNaoDaXp(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 2, 1);
        a.setBlock(pos, Maquinas.TRITURADOR.get());
        a.setBlock(new BlockPos(1, 1, 1), Blocks.HOPPER);
        TrituradorBE be = a.getBlockEntity(pos);
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        be.definirDono(p);
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA,
                new ItemStack(Minerios.ORICALCO.po().get()));
        a.succeedWhen(() -> {
            a.assertTrue(be.itensDaTela().getStackInSlot(MaquinaProcessoBE.SAIDA).isEmpty(), "o funil não esvaziou a saída");
            a.assertValueEqual(pr(p).xp(), 0, "XP do dono do triturador esvaziado pelo funil");
        });
    }

    /** Morte e renascimento (o {@code restoreFrom} do jogo, sem guardar tudo): XP, chaves e classes ficam no jogador novo. */
    @GameTest(template = "piso_3x3")
    public static void progressoSobreviveAMorte(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        var pr = new ProgressoJogador(123, List.of("maquina:caldeira"), "cacador", "engenheiro", true);
        p.setData(ProgressoJogador.TIPO, pr);
        // Outro jogador simulado, não um ServerPlayer com o mesmo UUID: este tomaria as conquistas de p e sem conexão derrubaria o tick.
        ServerPlayer renascido = Jogadores.sobrevivencia(a, 2.5, 2.5);
        renascido.restoreFrom(p, false);
        a.assertValueEqual(pr(renascido), pr, "progresso depois de morrer");
        a.succeed();
    }

    /** Lâmina engraxada tirada da bancada de ajuste: {@code reforco:oleo_de_caldrax/arma}. */
    @GameTest(template = "piso_3x3")
    public static void reforcoDaXp(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.AJUSTE.get());
        BancadaAjusteBE be = a.getBlockEntity(pos);
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        var lamina = new ItemStack(Equipamentos.LAMINA.get());
        lamina.set(Componentes.REFORCOS.get(), List.of(VaporEscama.OLEO_DE_CALDRAX.get().builtInRegistryHolder()));
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(BancadaAjusteBE.SAIDA, lamina);
        menu(a, p, pos).clicked(BancadaAjusteBE.SAIDA, 0, ClickType.PICKUP, p);
        a.assertValueEqual(pr(p).chaves(), List.of("reforco:oleo_de_caldrax/arma"), "chaves");
        a.assertValueEqual(pr(p).xp(), xp("reforco"), "XP");
        a.succeed();
    }

    /** O pedido do cliente (o tratador do pacote chama {@code escolher}): só a ordem principal → secundária vale, uma vez cada. */
    @GameTest(template = "piso_3x3")
    public static void escolhaDeClasseSoNaOrdemEUmaVez(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        a.assertFalse(ProgressoJogador.escolher(p, ProgressoJogador.SECUNDARIA, "engenheiro"), "secundária antes da principal aceita");
        a.assertFalse(ProgressoJogador.escolher(p, ProgressoJogador.PRINCIPAL, "admin"), "classe 'admin' aceita");
        a.assertFalse(ProgressoJogador.escolher(p, 7, "cacador"), "vaga 7 aceita");
        a.assertValueEqual(pr(p).principal(), "", "principal depois dos pedidos recusados");
        a.assertTrue(ProgressoJogador.escolher(p, ProgressoJogador.PRINCIPAL, "cacador"), "principal recusada");
        a.assertFalse(ProgressoJogador.escolher(p, ProgressoJogador.PRINCIPAL, "engenheiro"), "troca de principal aceita");
        a.assertFalse(ProgressoJogador.escolher(p, ProgressoJogador.SECUNDARIA, "cacador"), "secundária igual à principal aceita");
        a.assertValueEqual(pr(p).principal(), "cacador", "principal");
        a.assertValueEqual(pr(p).secundaria(), "", "secundária depois dos pedidos recusados");
        a.assertTrue(ProgressoJogador.escolher(p, ProgressoJogador.SECUNDARIA, "engenheiro"), "secundária recusada");
        a.assertFalse(ProgressoJogador.escolher(p, ProgressoJogador.SECUNDARIA, "cacador"), "troca de secundária aceita");
        a.assertValueEqual(pr(p).secundaria(), "engenheiro", "secundária");
        a.succeed();
    }

    /** {@code recomecar} sem "confirmar" não muda nada; com, zera nível, descobertas e classes, e a marca da glândula fica. */
    @GameTest(template = "piso_3x3")
    public static void recomecarZeraMenosAGlandula(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var cheio = new ProgressoJogador(400, List.of("maquina:caldeira", "chefe:caldrax"), "cacador", "engenheiro", true);
        p.setData(ProgressoJogador.TIPO, cheio);
        p.setData(io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.RECEBIDA, true);
        var servidor = a.getLevel().getServer();
        var fonte = servidor.createCommandSourceStack().withSuppressedOutput().withEntity(p); // @s: os simulados têm o mesmo nome
        servidor.getCommands().performPrefixedCommand(fonte, "vaporescama recomecar @s");
        a.assertValueEqual(pr(p), cheio, "progresso depois do recomecar sem confirmar");
        servidor.getCommands().performPrefixedCommand(fonte, "vaporescama recomecar @s confirmar");
        a.assertValueEqual(pr(p).xp(), 0, "XP");
        a.assertValueEqual(pr(p).nivel(DadosRpg.regras()), 1, "nível");
        a.assertValueEqual(pr(p).chaves(), List.of(), "descobertas");
        a.assertValueEqual(pr(p).principal() + "|" + pr(p).secundaria(), "|", "classes");
        a.assertTrue(io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula.recebeu(p), "a marca da glândula foi zerada");
        a.succeed();
    }

    /** Roda o comando como o próprio jogador (@s: os simulados têm o mesmo nome) e devolve as mensagens que a fonte recebeu. */
    private static List<net.minecraft.network.chat.Component> xp(GameTestHelper a, ServerPlayer p, int permissao, String comando) {
        var servidor = a.getLevel().getServer();
        var msgs = new java.util.ArrayList<net.minecraft.network.chat.Component>();
        var origem = new net.minecraft.commands.CommandSource() {
            public void sendSystemMessage(net.minecraft.network.chat.Component m) { msgs.add(m); }
            public boolean acceptsSuccess() { return true; }
            public boolean acceptsFailure() { return true; }
            public boolean shouldInformAdmins() { return false; }
        };
        var fonte = servidor.createCommandSourceStack().withSource(origem).withEntity(p).withPermission(permissao);
        servidor.getCommands().performPrefixedCommand(fonte, "vaporescama xp @s " + comando);
        return msgs;
    }

    private static ProgressoJogador cheio() {
        return new ProgressoJogador(400, List.of("maquina:caldeira", "chefe:caldrax"), "cacador", "engenheiro", true, java.util.Map.of("drop:x", 3));
    }

    /** {@code xp @s 55} define (não soma) e mexe só no XP. */
    @GameTest(template = "piso_3x3")
    public static void xpDefineOValor(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.setData(ProgressoJogador.TIPO, cheio());
        xp(a, p, 2, "55");
        var c = cheio(); // montado sem comXp, para o mutante em comXp não mexer no esperado também
        a.assertValueEqual(pr(p), new ProgressoJogador(55, c.chaves(), c.principal(), c.secundaria(), c.boasVindas(), c.parciais()),
                "progresso depois de xp 55");
        a.succeed();
    }

    /** {@code nivel N} põe o XP no início do nível N da curva carregada. */
    @GameTest(template = "piso_3x3")
    public static void xpNivelPoeNoMinimo(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var curva = DadosRpg.regras().progressao();
        var msgs = xp(a, p, 2, "nivel 10");
        a.assertValueEqual(pr(p).xp(), curva.inicio(10), "XP no nível 10");
        a.assertValueEqual(pr(p).nivel(DadosRpg.regras()), 10, "nível 10");
        a.assertTrue(msgs.size() == 1 && msgs.get(0).getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().equals("vaporescama.comando.xp.definido") && t.getArgs().length == 5 && t.getArgs()[1].equals(0) && t.getArgs()[2].equals(1) && t.getArgs()[3].equals(curva.inicio(10)) && t.getArgs()[4].equals(10), "mensagem de lang com XP e nível de antes e de depois: " + msgs);
        xp(a, p, 2, "nivel 1");
        a.assertValueEqual(pr(p).xp(), 0, "XP no nível 1");
        a.assertValueEqual(pr(p).nivel(DadosRpg.regras()), 1, "nível 1");
        a.succeed();
    }

    /** Bordas: 0 XP, nível 20 com XP muito acima (guardado, sem subir), e {@code nivel 21} recusado. */
    @GameTest(template = "piso_3x3")
    public static void xpNivelNoLimite(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var curva = DadosRpg.regras().progressao();
        xp(a, p, 2, "0");
        a.assertValueEqual(pr(p).xp(), 0, "XP 0");
        int alto = curva.inicio(20) + 5000;
        xp(a, p, 2, Integer.toString(alto));
        a.assertValueEqual(pr(p).xp(), alto, "XP acima do nível 20 é guardado");
        a.assertValueEqual(pr(p).nivel(DadosRpg.regras()), 20, "nível continua 20");
        xp(a, p, 2, "nivel 21");
        a.assertValueEqual(pr(p).xp(), alto, "nivel 21 não executa");
        a.succeed();
    }

    /** PLAN-0038: o comando de nível aceita o 20 (o teto novo) e põe o XP no início dele. */
    @GameTest(template = "piso_3x3")
    public static void xpNivelVinteAceito(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        xp(a, p, 2, "nivel 20");
        a.assertValueEqual(pr(p).xp(), DadosRpg.regras().progressao().inicio(20), "XP no nível 20");
        a.assertValueEqual(pr(p).nivel(DadosRpg.regras()), 20, "nível 20");
        a.succeed();
    }

    /**
     * PLAN-0038, save de antes do teto 20: o NBT de um jogador com todo o XP do tier 1 (625, acima do 10 antigo) abre no
     * 10, não no 11; a primeira descoberta de parte do tier 2 (30) leva ao 11 e avisa a subida no chat.
     */
    @GameTest(template = "piso_3x3")
    public static void saveDoTier1AbreNo10ESobeComODescobrir(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        var nbt = new CompoundTag();
        nbt.putInt("xp", 625);
        var chaves = new net.minecraft.nbt.ListTag();
        chaves.add(net.minecraft.nbt.StringTag.valueOf("chefe:caldrax"));
        nbt.put("chaves", chaves);
        nbt.putString("principal", "cacador");
        nbt.putBoolean("boas_vindas", true);
        p.setData(ProgressoJogador.TIPO, ProgressoJogador.CODEC.parse(NbtOps.INSTANCE, nbt).getOrThrow());
        var r = DadosRpg.regras();
        a.assertTrue(625 >= r.progressao().inicio(10) && 625 < r.progressao().inicio(11) && 625 + xp("parte") >= r.progressao().inicio(11),
                "a curva do JSON não deixa mais o 625 entre o 10 e o 11 com uma parte de folga: o teste não prova nada");
        a.assertValueEqual(pr(p).nivel(r), 10, "nível do save antigo");
        a.assertValueEqual(pr(p).xp(), 625, "XP do save antigo");
        ProgressoJogador.ganhar(p, "parte:aranha_caldeira/perna");
        a.assertValueEqual(pr(p).xp(), 625 + xp("parte"), "XP depois da descoberta");
        a.assertValueEqual(pr(p).nivel(r), 11, "nível depois da primeira descoberta do tier 2");
        a.succeed();
    }

    /** O parser recusa o que o argumento não aceita: lança {@code CommandSyntaxException}, sem rodar o comando. */
    private static void recusadoPeloParser(GameTestHelper a, ServerPlayer p, String comando) {
        var servidor = a.getLevel().getServer();
        var fonte = servidor.createCommandSourceStack().withEntity(p).withPermission(2);
        try {
            servidor.getCommands().getDispatcher().execute("vaporescama xp @s " + comando, fonte);
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            return;
        } catch (RuntimeException e) {
            a.fail("xp " + comando + " passou pelo parser e quebrou dentro do comando: " + e);
        }
        a.fail("xp " + comando + " não foi recusado pelo parser");
    }

    /** O teto do argumento (sanidade) é aceito; um int gigante não passa pelo parser. */
    @GameTest(template = "piso_3x3")
    public static void xpTetoDoArgumento(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        xp(a, p, 2, Integer.toString(ProgressoJogador.XP_MAXIMO_COMANDO));
        a.assertValueEqual(pr(p).xp(), ProgressoJogador.XP_MAXIMO_COMANDO, "XP no teto");
        recusadoPeloParser(a, p, "2147483647");
        recusadoPeloParser(a, p, Integer.toString(ProgressoJogador.XP_MAXIMO_COMANDO + 1));
        a.assertValueEqual(pr(p).xp(), ProgressoJogador.XP_MAXIMO_COMANDO, "XP depois das recusas");
        a.succeed();
    }

    /** {@code nivel 0} e {@code nivel 21} morrem no parser, não dentro do comando. */
    @GameTest(template = "piso_3x3")
    public static void xpNivelForaDaFaixaEhRecusadoPeloParser(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        recusadoPeloParser(a, p, "nivel 0");
        recusadoPeloParser(a, p, "nivel 21");
        recusadoPeloParser(a, p, "-1");
        a.succeed();
    }

    /** Descoberta com o XP quase no limite do int satura em vez de estourar para negativo. */
    @GameTest(template = "piso_3x3")
    public static void ganharSaturaOXp(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(Integer.MAX_VALUE - 1, List.of(), "", "", true));
        int ganho = ProgressoJogador.ganhar(p, "maquina:caldeira");
        a.assertTrue(ganho > 1, "a descoberta pagou XP (" + ganho + ")");
        a.assertValueEqual(pr(p).xp(), Integer.MAX_VALUE, "XP saturado, não negativo");
        a.succeed();
    }

    /** Valor inválido não executa o comando. */
    @GameTest(template = "piso_3x3")
    public static void xpRecusaValorInvalido(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.setData(ProgressoJogador.TIPO, cheio());
        for (String c : List.of("-1", "nivel 0", "nivel 21")) {
            xp(a, p, 2, c);
            a.assertValueEqual(pr(p), cheio(), "progresso depois de xp " + c);
        }
        a.succeed();
    }

    /** Só operador (nível 2+). */
    @GameTest(template = "piso_3x3")
    public static void xpSoOperador(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.setData(ProgressoJogador.TIPO, cheio());
        xp(a, p, 1, "500");
        a.assertValueEqual(pr(p), cheio(), "progresso com permissão 1");
        // @s já exige permissão 2 no seletor, então o XP inalterado não prova a raiz do comando: confere o requires dela
        var no = a.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild(VaporEscama.MODID).getChild("xp");
        a.assertTrue(!no.canUse(a.getLevel().getServer().createCommandSourceStack().withPermission(1)), "permissão 1 não usa o ramo xp");
        var raiz = a.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild(VaporEscama.MODID);
        var servidor = a.getLevel().getServer();
        a.assertTrue(!raiz.canUse(servidor.createCommandSourceStack().withPermission(1)), "permissão 1 não usa /vaporescama");
        a.assertTrue(raiz.canUse(servidor.createCommandSourceStack().withPermission(2)), "permissão 2 usa /vaporescama");
        a.succeed();
    }

    /** Jogador no nível 10 com a classe como principal (todos os degraus). */
    static ServerPlayer comClasse(GameTestHelper a, double x, double z, String classe) {
        ServerPlayer p = Jogadores.sobrevivencia(a, x, z);
        int dez = DadosRpg.regras().progressao().inicio(10);
        p.setData(ProgressoJogador.TIPO, new ProgressoJogador(dez, List.of(), classe, "", true));
        return p;
    }

    /** Vida que a parte perdeu (começou cheia; a máxima já escalada pelo grupo, se escalou no golpe). */
    static double perdeu(Caldrax c, String parte) {
        return c.parte(parte).vidaMaxima() - c.parte(parte).vida();
    }

    /**
     * dano_parte depois do teto (PLAN-0017): golpe 10 tira 10 sem a classe e 10 × (1 + perk) do Caçador; golpe 1000 do
     * Caçador tira teto × (1 + perk) da parte, nem mais nem menos. O corpo perde o mesmo com e sem o perk.
     */
    @GameTest(template = "piso_9x9")
    public static void danoParteDepoisDoTeto(GameTestHelper a) {
        ServerPlayer cacador = comClasse(a, 4.5, 8, "cacador"), comum = Jogadores.sobrevivencia(a, 3.5, 8);
        double perk = ProgressoJogador.perk(cacador, "dano_parte");
        a.assertTrue(perk > 0, "o Caçador no 10 sem dano_parte");
        Caldrax c1 = caldrax(a), c2 = caldrax(a), c3 = caldrax(a);
        c1.hurtParte(c1.parteEntidade("chifre"), de(a, comum), 10);
        c2.hurtParte(c2.parteEntidade("chifre"), de(a, cacador), 10);
        c3.hurtParte(c3.parteEntidade("chifre"), de(a, cacador), 1000);
        double teto = c3.getMaxHealth() * io.github.dyegotkrd.vaporescama.ConfigServidor.TETO_DANO_CHEFE.get(); // depois do golpe: a vida pode ter escalado
        a.assertTrue(teto * (1 + perk) < c3.parte("chifre").vidaMaxima(), "o teto com o perk quebra o chifre: o teste não prova nada");
        a.assertTrue(Math.abs(perdeu(c1, "chifre") - 10) < 1e-3, "sem a classe o chifre perdeu " + perdeu(c1, "chifre"));
        a.assertTrue(Math.abs(perdeu(c2, "chifre") - 10 * (1 + perk)) < 1e-3, "com o perk o chifre perdeu " + perdeu(c2, "chifre"));
        a.assertTrue(Math.abs(perdeu(c3, "chifre") - teto * (1 + perk)) < 1e-3, "golpe alto do Caçador: o chifre perdeu "
                + perdeu(c3, "chifre") + ", esperado " + teto * (1 + perk) + " (teto " + teto + ")");
        double corpo1 = c1.getMaxHealth() - c1.getHealth(), corpo2 = c2.getMaxHealth() - c2.getHealth();
        a.assertTrue(corpo1 > 0 && Math.abs(corpo1 - corpo2) < 1e-3, "o corpo perdeu " + corpo1 + " sem o perk e " + corpo2 + " com");
        List.of(c1, c2, c3).forEach(Caldrax::discard);
        a.succeed();
    }

    /** tombo_extra: três golpes de 12 na cabeça (36, abaixo dos 40 do tombo) derrubam com o perk e não derrubam sem. */
    @GameTest(template = "piso_9x9")
    public static void tomboExtraDerrubaComMenosGolpes(GameTestHelper a) {
        ServerPlayer cacador = comClasse(a, 4.5, 8, "cacador"), comum = Jogadores.sobrevivencia(a, 3.5, 8);
        double limite = DadosMonstro.de(Caldrax.ID).orElseThrow().numero("tombo_dano_cabeca");
        double golpe = 12;
        a.assertTrue(3 * golpe < limite && 3 * golpe * (1 + ProgressoJogador.perk(cacador, "tombo_extra")) >= limite,
                "os números do teste não cabem mais no JSON (tombo_dano_cabeca " + limite + ")");
        Caldrax sem = caldrax(a), com = caldrax(a);
        for (int i = 0; i < 3; i++) {
            sem.invulnerableTime = 0;
            com.invulnerableTime = 0;
            sem.hurtParte(sem.parteEntidade("cabeca"), de(a, comum), (float) golpe);
            com.hurtParte(com.parteEntidade("cabeca"), de(a, cacador), (float) golpe);
        }
        a.assertTrue(sem.maquina().estado() != io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.TOMBO, "sem o perk tombou");
        a.assertTrue(com.maquina().estado() == io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe.Estado.TOMBO, "com o perk não tombou");
        sem.discard();
        com.discard();
        a.succeed();
    }

    /** recarga_esquiva: a segunda esquiva é aceita, para o Caçador, no tick em que a de quem não tem o perk é recusada. */
    @GameTest(template = "piso_9x9", timeoutTicks = 60)
    public static void recargaDaEsquivaMenorComPerk(GameTestHelper a) {
        ServerPlayer cacador = comClasse(a, 2.5, 4.5, "cacador"), comum = Jogadores.sobrevivencia(a, 6.5, 4.5);
        var jogador = io.github.dyegotkrd.vaporescama.jogador.Esquiva.numeros(comum);
        var comPerk = io.github.dyegotkrd.vaporescama.jogador.Esquiva.numeros(cacador);
        a.assertTrue(comPerk.recarga() < jogador.recarga(), "recarga com o perk " + comPerk.recarga() + ", sem " + jogador.recarga());
        a.assertTrue(io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(cacador, 1, 0) && io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(comum, 1, 0),
                "a primeira esquiva foi recusada");
        a.runAfterDelay(comPerk.recarga(), () -> {
            a.assertTrue(io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(cacador, 1, 0), "o Caçador não esquivou depois da recarga com o perk");
            a.assertFalse(io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(comum, 1, 0), "quem não tem o perk esquivou antes da recarga");
            a.succeed();
        });
    }

    /**
     * folego_esquiva (PLAN-0017): com fôlego cheio e respeitando a recarga, o Caçador no 10 esquiva quatro vezes seguidas e
     * a quinta é recusada; quem não tem o perk, duas. Sem armadura: o fator do custo é só o do perk.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 200)
    public static void folegoDoCacadorDaMaisEsquivas(GameTestHelper a) {
        ServerPlayer cacador = comClasse(a, 2.5, 4.5, "cacador"), comum = Jogadores.sobrevivencia(a, 6.5, 4.5);
        var n = io.github.dyegotkrd.vaporescama.jogador.Esquiva.numeros(cacador);
        a.assertTrue(ProgressoJogador.perk(cacador, "folego_esquiva") > 0, "o Caçador no 10 sem folego_esquiva");
        int recarga = Math.max(n.recarga(), io.github.dyegotkrd.vaporescama.jogador.Esquiva.numeros(comum).recarga()) + 1;
        int[] aceitas = {0, 0};
        var seq = a.startSequence();
        // Intervalo menor que espera_regen: o fôlego não volta entre as tentativas. O comum tenta só três vezes, porque a
        // recusa não reinicia a espera e na quarta ele já teria recuperado.
        a.assertTrue(recarga < n.esperaRegen(), "recarga " + recarga + " não cabe na espera do fôlego: o teste não prova nada");
        for (int i = 0; i < 5; i++) {
            boolean comumTenta = i < 3;
            seq.thenExecute(() -> {
                if (io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(cacador, 1, 0)) aceitas[0]++;
                if (comumTenta && io.github.dyegotkrd.vaporescama.jogador.Esquiva.tentar(comum, 1, 0)) aceitas[1]++;
            }).thenIdle(recarga);
        }
        seq.thenExecute(() -> {
            a.assertValueEqual(aceitas[0], 4, "esquivas do Caçador");
            a.assertValueEqual(aceitas[1], 2, "esquivas de quem não tem o perk");
        }).thenSucceed();
    }

    /** Explosão sem quebrar blocos: o lote de TestesVapor guarda e devolve a config. */
    private static final String LOTE_EXPLOSAO = "vaporescama_explosao_desligada";

    static net.minecraft.world.level.block.entity.BlockEntity be(GameTestHelper a, int x, int y, int z) {
        return a.getLevel().getBlockEntity(a.absolutePos(new BlockPos(x, y, z)));
    }

    static io.github.dyegotkrd.vaporescama.vapor.RedeVapor rede(GameTestHelper a, int x, int y, int z) {
        return io.github.dyegotkrd.vaporescama.vapor.GerenciadorRedes.de(a.getLevel()).rede(a.absolutePos(new BlockPos(x, y, z)));
    }

    /** Colocada pelo jogador: UUID gravado, mantido ao salvar e carregar; por setblock, sem dono. */
    @GameTest(template = "piso_3x3")
    public static void donoGravadoSoComJogador(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        colocar(a, p, new ItemStack(Maquinas.CALDEIRA.get()), new BlockPos(2, 1, 2));
        colocar(a, p, new ItemStack(Maquinas.MANOMETRO.get()), new BlockPos(2, 1, 0));
        a.setBlock(0, 2, 2, Maquinas.CALDEIRA.get());
        var caldeira = (io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE) be(a, 2, 2, 2);
        a.assertValueEqual(caldeira.dono(), p.getUUID(), "dono da caldeira colocada");
        a.assertValueEqual(((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 2, 2, 0)).dono(), p.getUUID(), "dono do manômetro colocado");
        a.assertTrue(((io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE) be(a, 0, 2, 2)).dono() == null, "a caldeira do setblock ganhou dono");
        var nbt = caldeira.saveWithoutMetadata(a.getLevel().registryAccess());
        var outra = new io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE(caldeira.getBlockPos(), caldeira.getBlockState());
        outra.loadWithComponents(nbt, a.getLevel().registryAccess());
        a.assertValueEqual(outra.dono(), p.getUUID(), "dono depois de salvar e carregar");
        a.succeed();
    }

    /** Dados da máquina {@code id} (para volume e faixa do JSON). */
    static io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.ComFaixa dadosMaquina(String id) {
        return io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de(id, io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.ComFaixa.class).orElseThrow();
    }

    /**
     * Rede única entre o estouro (12) e o estouro + pressao_extra: caldeira, triturador e fornalha do Engenheiro ficam,
     * o triturador de outro jogador na mesma rede estoura (PLAN-0017: o perk vale em toda máquina do dono, e só nela).
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 40, batch = LOTE_EXPLOSAO)
    public static void maquinasDoEngenheiroAguentamMais(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 8.5, "engenheiro"), outro = Jogadores.sobrevivencia(a, 8.5, 8.5);
        double extra = ProgressoJogador.perk(eng, "pressao_extra"), pressao = dadosMaquina("triturador").faixa().estouro() + extra / 2;
        a.assertTrue(extra > 0, "o Engenheiro no 10 sem pressao_extra");
        var blocos = List.of(Maquinas.CALDEIRA.get(), Maquinas.TRITURADOR.get(), Maquinas.FORNALHA.get(), Maquinas.TRITURADOR.get());
        for (int x = 0; x < 4; x++) {
            a.setBlock(2 + x, 1, 4, blocos.get(x));
            ((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 2 + x, 1, 4)).definirDono(x < 3 ? eng : outro);
        }
        var r = rede(a, 2, 1, 4);
        a.assertTrue(r == rede(a, 5, 1, 4), "as quatro máquinas não estão na mesma rede");
        r.adicionar(pressao * r.volume());
        a.startSequence()
                .thenWaitUntil(() -> a.assertBlockNotPresent(Maquinas.TRITURADOR.get(), new BlockPos(5, 1, 4)))
                .thenIdle(5)
                .thenExecute(() -> {
                    for (int x = 0; x < 3; x++) {
                        a.assertBlockPresent(blocos.get(x), new BlockPos(2 + x, 1, 4));
                    }
                })
                .thenSucceed();
    }

    /** Rede entre a máxima (9) e a máxima + pressao_extra: o triturador do Engenheiro trabalha, o de outro na mesma rede vaza. */
    @GameTest(template = "piso_9x9", timeoutTicks = 40)
    public static void maquinaDoEngenheiroNaoVazaAcimaDaMaxima(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 8.5, "engenheiro"), outro = Jogadores.sobrevivencia(a, 8.5, 8.5);
        double pressao = dadosMaquina("triturador").faixa().maxima() + ProgressoJogador.perk(eng, "pressao_extra") / 2;
        for (int x = 3; x <= 4; x++) {
            a.setBlock(x, 1, 4, Maquinas.TRITURADOR.get());
            TrituradorBE t = (TrituradorBE) be(a, x, 1, 4);
            t.definirDono(x == 3 ? eng : outro);
            t.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE, 4), false);
        }
        var r = rede(a, 3, 1, 4);
        a.onEachTick(() -> r.adicionar(pressao * r.volume() - r.vapor()));
        a.succeedWhen(() -> {
            a.assertBlockProperty(new BlockPos(3, 1, 4), io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE,
                    io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.FUNCIONANDO);
            a.assertBlockProperty(new BlockPos(4, 1, 4), io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PROPRIEDADE,
                    io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina.PERIGO);
        });
    }

    /**
     * Dono fora do servidor, rede na pressão do perk por mais que o refresco de 20 ticks: o perk gravado vale, nem a
     * caldeira nem o triturador dele estouram.
     */
    @GameTest(template = "piso_3x3", timeoutTicks = 60, batch = LOTE_EXPLOSAO)
    public static void perkValeComODonoOffline(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 0.5, "engenheiro");
        double pressao = dadosMaquina("caldeira").faixa().estouro() + ProgressoJogador.perk(eng, "pressao_extra") / 2;
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        a.setBlock(1, 1, 2, Maquinas.TRITURADOR.get());
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 1, 1, 1)).definirDono(eng);
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 1, 1, 2)).definirDono(eng);
        a.getLevel().getServer().getPlayerList().remove(eng);
        rede(a, 1, 1, 1).adicionar(pressao * rede(a, 1, 1, 1).volume());
        a.runAfterDelay(45, () -> {
            a.assertBlockPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 1, 1));
            a.assertBlockPresent(Maquinas.TRITURADOR.get(), new BlockPos(1, 1, 2));
            a.succeed();
        });
    }

    /** A mesma receita: o triturador do Engenheiro tira menos vapor da rede no mesmo tempo. */
    @GameTest(template = "piso_9x9", timeoutTicks = 40)
    public static void trituradorDoEngenheiroGastaMenos(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 8.5, "engenheiro"), outro = Jogadores.sobrevivencia(a, 8.5, 8.5);
        a.assertTrue(ProgressoJogador.perk(eng, "economia_vapor") > 0, "o Engenheiro no 10 sem economia_vapor");
        a.setBlock(1, 1, 1, Maquinas.TRITURADOR.get());
        a.setBlock(7, 1, 7, Maquinas.TRITURADOR.get());
        for (int[] c : new int[][] {{1, 1}, {7, 7}}) {
            TrituradorBE t = (TrituradorBE) be(a, c[0], 1, c[1]);
            t.definirDono(c[0] == 1 ? eng : outro);
            t.itens().insertItem(TrituradorBE.ENTRADA, new ItemStack(Items.COBBLESTONE, 4), false);
            rede(a, c[0], 1, c[1]).adicionar(16); // volume 2: pressão 8, na faixa
        }
        a.runAfterDelay(6, () -> {
            double doEng = rede(a, 1, 1, 1).vapor(), doOutro = rede(a, 7, 1, 7).vapor();
            a.assertTrue(doOutro < 16, "o triturador comum não gastou vapor");
            a.assertTrue(doEng > doOutro, "o triturador do Engenheiro não gastou menos: sobrou " + doEng + ", e ao outro " + doOutro);
            a.succeed();
        });
    }

    /** Manômetro: o dono com manometro_exato lê o número; outro Engenheiro, e o dono sem o perk, leem a faixa. */
    @GameTest(template = "piso_9x9")
    public static void manometroNumeroSoParaODonoComPerk(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 8.5, "engenheiro"), eng2 = comClasse(a, 4.5, 8.5, "engenheiro"),
                comum = Jogadores.sobrevivencia(a, 8.5, 8.5);
        a.setBlock(1, 1, 1, Maquinas.MANOMETRO.get());
        a.setBlock(7, 1, 7, Maquinas.MANOMETRO.get());
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 1, 1, 1)).definirDono(eng);
        ((io.github.dyegotkrd.vaporescama.maquina.ComDono) be(a, 7, 1, 7)).definirDono(comum);
        rede(a, 1, 1, 1).adicionar(10); // volume 1: pressão 10, acima da faixa alta
        rede(a, 7, 1, 7).adicionar(10);
        java.util.function.BiFunction<ServerPlayer, int[], String> chave = (p, c) -> ((net.minecraft.network.chat.contents.TranslatableContents)
                io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.leitura(a.getLevel(), a.absolutePos(new BlockPos(c[0], 1, c[1])), p).getContents()).getKey();
        a.assertValueEqual(chave.apply(eng, new int[] {1, 1}), "vaporescama.manometro.leitura", "o dono Engenheiro");
        a.assertValueEqual(chave.apply(eng2, new int[] {1, 1}), "vaporescama.manometro.faixa.alta", "outro Engenheiro");
        a.assertValueEqual(chave.apply(comum, new int[] {7, 7}), "vaporescama.manometro.faixa.alta", "o dono sem o perk");
        a.succeed();
    }

    /** Tela da máquina (pergunta 7): o número só para o dono com o perk; para os outros, a tela mostra a faixa. */
    @GameTest(template = "piso_3x3")
    public static void telaNumeroSoParaODonoComPerk(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 0.5, "engenheiro"), eng2 = comClasse(a, 2.5, 2.5, "engenheiro");
        a.setBlock(1, 1, 1, Maquinas.CALDEIRA.get());
        var caldeira = (io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE) be(a, 1, 1, 1);
        caldeira.definirDono(eng);
        // O menu do servidor lê o bloco-entidade na hora, para o jogador dono do inventário.
        a.assertValueEqual(menu(a, eng, new BlockPos(1, 1, 1)).numero(MenuMaquina.NUMERO), 1, "o dono com o perk vê o número");
        a.assertValueEqual(menu(a, eng2, new BlockPos(1, 1, 1)).numero(MenuMaquina.NUMERO), 0, "outro Engenheiro vê o número");
        // Acima da máxima (a da caldeira do dono, com o perk): ao outro vai só a faixa, sem pressão nem limites.
        var d = io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.de("caldeira", io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas.Caldeira.class).orElseThrow();
        double pressao = menu(a, eng, new BlockPos(1, 1, 1)).numero(MenuMaquina.MAXIMA) / 100.0 + 0.5;
        rede(a, 1, 1, 1).adicionar(pressao * d.volume());
        var doDono = menu(a, eng, new BlockPos(1, 1, 1)); var doOutro = menu(a, eng2, new BlockPos(1, 1, 1));
        a.assertValueEqual(doDono.numero(MenuMaquina.PRESSAO), (int) Math.round(pressao * 100), "pressão para o dono");
        a.assertValueEqual(doOutro.numero(MenuMaquina.PRESSAO), io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.Faixa.ALTA.ordinal(), "pressão para o outro (só a faixa)");
        for (int i : new int[] {MenuMaquina.MINIMA, MenuMaquina.MAXIMA, MenuMaquina.ESTOURO}) {
            a.assertValueEqual(doOutro.numero(i), 0, "limite " + i + " para o outro");
        }
        a.succeed();
    }

    /** Máquina sem dono (mundo de antes do PLAN-0011, ou setblock): número para qualquer um, na tela e no manômetro. */
    @GameTest(template = "piso_3x3")
    public static void semDonoNumeroParaTodos(GameTestHelper a) {
        ServerPlayer comum = Jogadores.sobrevivencia(a, 1.5, 1.5);
        a.setBlock(0, 1, 0, Maquinas.CALDEIRA.get());
        a.setBlock(2, 1, 2, Maquinas.MANOMETRO.get());
        a.assertValueEqual(menu(a, comum, new BlockPos(0, 1, 0)).numero(MenuMaquina.NUMERO), 1, "tela da caldeira sem dono");
        var leitura = io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.leitura(a.getLevel(), a.absolutePos(new BlockPos(2, 1, 2)), comum);
        a.assertValueEqual(((net.minecraft.network.chat.contents.TranslatableContents) leitura.getContents()).getKey(),
                "vaporescama.manometro.leitura", "manômetro sem dono");
        a.succeed();
    }

    /** FakePlayer (deployer do Create e afins): não vira dono da máquina que põe, não ganha XP de máquina nem de parte. */
    @GameTest(template = "piso_9x9")
    public static void fakePlayerNaoViraDonoNemGanhaXp(GameTestHelper a) {
        ServerPlayer falso = net.neoforged.neoforge.common.util.FakePlayerFactory.get(a.getLevel(),
                new com.mojang.authlib.GameProfile(java.util.UUID.randomUUID(), "[vaporescama-teste]"));
        Vec3 pos = a.absoluteVec(new Vec3(0.5, 1, 0.5));
        falso.moveTo(pos.x, pos.y, pos.z, 0, 0);
        colocar(a, falso, new ItemStack(Maquinas.CALDEIRA.get()), new BlockPos(1, 1, 1));
        a.assertBlockPresent(Maquinas.CALDEIRA.get(), new BlockPos(1, 2, 1));
        a.assertTrue(((io.github.dyegotkrd.vaporescama.maquina.CaldeiraBE) be(a, 1, 2, 1)).dono() == null, "o FakePlayer virou dono");
        Caldrax c = caldrax(a);
        quebrarChifre(c, de(a, falso));
        a.assertTrue(c.quebrada("chifre"), "o chifre não quebrou");
        io.github.dyegotkrd.vaporescama.rpg.RedeRpg.enviarEstado(falso); // nenhum pacote, nenhuma exceção
        a.assertValueEqual(pr(falso).xp(), 0, "XP do FakePlayer");
        a.assertValueEqual(pr(falso).chaves(), List.of(), "chaves do FakePlayer");
        c.discard();
        a.succeed();
    }

    // PLAN-0018: página do diário por drop

    /** Engrenagem posta no inventário (a mesma via de baú e troca): {@code drop:engrenagem} uma vez, com o XP do JSON. */
    @GameTest(template = "piso_3x3")
    public static void dropNoInventarioDaXpUmaVez(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.getInventory().add(new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get()));
        io.github.dyegotkrd.vaporescama.rpg.EventosRpg.conferirDrops(p);
        a.assertValueEqual(pr(p).chaves(), List.of("drop:engrenagem"), "chaves");
        a.assertTrue(xp("drop") > 0, "drop sem XP no progressao.json");
        a.assertValueEqual(pr(p).xp(), xp("drop"), "XP da primeira engrenagem");
        p.getInventory().add(new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get()));
        io.github.dyegotkrd.vaporescama.rpg.EventosRpg.conferirDrops(p);
        a.assertValueEqual(pr(p).xp(), xp("drop"), "XP depois da segunda engrenagem");
        // a varredura já pula a chave gasta; a "uma vez" tem de valer também em ganhar, que é o caminho de toda descoberta
        a.assertValueEqual(ProgressoJogador.ganhar(p, "drop:engrenagem"), 0, "XP de ganhar com a chave já gasta");
        a.assertValueEqual(pr(p).xp(), xp("drop"), "XP depois de ganhar de novo");
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void itemForaDaTagNaoDa(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.getInventory().add(new ItemStack(Items.DIRT));
        p.getInventory().add(new ItemStack(Minerios.TODOS.get(0).bruto().get())); // item do mod, mas fora da tag
        io.github.dyegotkrd.vaporescama.rpg.EventosRpg.conferirDrops(p);
        a.assertValueEqual(pr(p).chaves(), List.of(), "chaves");
        a.succeed();
    }

    /** Prova o ouvinte do tick, não só a função: 20 ticks do jogador com a engrenagem no inventário. */
    @GameTest(template = "piso_3x3")
    public static void ouvinteDoTickConfereDrops(GameTestHelper a) {
        ServerPlayer p = Jogadores.sobrevivencia(a, 1.5, 1.5);
        p.getInventory().add(new ItemStack(io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get()));
        for (int i = 0; i < 20; i++) {
            p.doTick();
        }
        a.assertValueEqual(pr(p).chaves(), List.of("drop:engrenagem"), "chaves depois de 20 ticks");
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void nomeDaDescobertaDeDrop(GameTestHelper a) {
        a.assertValueEqual(ProgressoJogador.nome("drop:engrenagem"), io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGRENAGEM.get().getDescription(), "nome");
        a.succeed();
    }

    /**
     * PLAN-0022: o manômetro reforçado posto por um Engenheiro guarda o dono; o dono com {@code manometro_exato} lê o
     * número e outro jogador, a faixa. O retorno ao colocar aponta o mesmo perk do manômetro do tier 1.
     */
    @GameTest(template = "piso_9x9")
    public static void manometroReforcadoNumeroSoParaODonoComPerk(GameTestHelper a) {
        ServerPlayer eng = comClasse(a, 0.5, 8.5, "engenheiro"), comum = Jogadores.sobrevivencia(a, 8.5, 8.5);
        a.setBlock(4, 1, 4, Blocks.STONE);
        colocar(a, eng, new ItemStack(Maquinas.MANOMETRO_REFORCADO.get()), new BlockPos(4, 1, 4));
        a.assertBlockPresent(Maquinas.MANOMETRO_REFORCADO.get(), new BlockPos(4, 2, 4));
        rede(a, 4, 2, 4).adicionar(30); // volume 1: pressão 30, acima da faixa alta (24)
        java.util.function.Function<ServerPlayer, String> chave = p -> ((net.minecraft.network.chat.contents.TranslatableContents)
                io.github.dyegotkrd.vaporescama.maquina.ManometroBlock.leitura(a.getLevel(), a.absolutePos(new BlockPos(4, 2, 4)), p).getContents()).getKey();
        a.assertValueEqual(chave.apply(eng), "vaporescama.manometro.leitura", "o dono Engenheiro");
        a.assertValueEqual(chave.apply(comum), "vaporescama.manometro.faixa.alta", "outro jogador");
        a.assertValueEqual(io.github.dyegotkrd.vaporescama.rpg.EventosRpg.perkDaMaquina("manometro_reforcado", be(a, 4, 2, 4)),
                "manometro_exato", "perk do retorno ao colocar");
        a.succeed();
    }

    /**
     * PLAN-0022: o triturador médio dá a mesma chave de processado do comum (o tipo do bloco-entidade), para o mesmo pó
     * não valer XP duas vezes; e o retorno ao colocar aponta a economia de vapor, como no comum.
     */
    @GameTest(template = "piso_3x3")
    public static void trituradorMedioDaAChaveDoComum(GameTestHelper a) {
        BlockPos pos = new BlockPos(1, 1, 1);
        a.setBlock(pos, Maquinas.TRITURADOR_MEDIO.get());
        TrituradorBE be = a.getBlockEntity(pos);
        ServerPlayer p = Jogadores.sobrevivencia(a, 0.5, 0.5);
        ((net.neoforged.neoforge.items.IItemHandlerModifiable) be.itensDaTela()).setStackInSlot(MaquinaProcessoBE.SAIDA,
                new ItemStack(Minerios.ORICALCO.po().get(), 2));
        menu(a, p, pos).clicked(MaquinaProcessoBE.SAIDA, 0, ClickType.PICKUP, p);
        a.assertValueEqual(pr(p).chaves(), List.of("processado:triturador/" + Minerios.ORICALCO.po().getId().getPath()), "chaves");
        a.assertValueEqual(io.github.dyegotkrd.vaporescama.rpg.EventosRpg.perkDaMaquina("triturador_medio", be), "economia_vapor",
                "perk do retorno ao colocar");
        a.succeed();
    }
}
