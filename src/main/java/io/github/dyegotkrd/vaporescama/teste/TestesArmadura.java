package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.equipamento.Habilidades;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.function.Function;

/** Armadura de adamantino, dano de vapor e proteção térmica (PLAN-0009, Fase 6). */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesArmadura {
    private TestesArmadura() {}

    /** Jogador simulado em (x, 1, z); vestido com a armadura completa, se pedido (com um tick para os atributos). */
    static ServerPlayer jogador(GameTestHelper a, double x, double z, boolean vestido) {
        ServerPlayer p = a.makeMockServerPlayerInLevel();
        p.setGameMode(GameType.SURVIVAL);
        if (vestido) {
            for (var peca : Equipamentos.ARMADURA_DE_ADAMANTINO) {
                ItemStack s = new ItemStack(peca.get());
                p.setItemSlot(((ArmorItem) s.getItem()).getEquipmentSlot(), s);
            }
            p.doTick(); // o servidor não avança o jogador simulado: é o tick que aplica os atributos das peças
        }
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    private static double soma(Function<Equipamento, java.util.Optional<Double>> campo) {
        return Equipamentos.ARMADURA_DE_ADAMANTINO.stream()
                .mapToDouble(peca -> campo.apply(Equipamento.de(new ItemStack(peca.get())).orElseThrow()).orElse(0.0)).sum();
    }

    /** Dano que o jogador leva de verdade (vida cheia, sem invulnerabilidade do golpe anterior). */
    private static float leva(ServerPlayer p, DamageSource fonte, float dano) {
        p.setHealth(p.getMaxHealth());
        p.invulnerableTime = 0;
        p.hurt(fonte, dano);
        return p.getMaxHealth() - p.getHealth();
    }

    /** Vestido, a armadura e a resistência do jogador são as do data map, e ele leva o dano que a conta do jogo dá com elas. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void armaduraDeAdamantinoVemDoDataMap(GameTestHelper a) {
        ServerPlayer vestido = jogador(a, 2.5, 2.5, true), nu = jogador(a, 6.5, 2.5, false);
        double armadura = soma(Equipamento::armadura), resistencia = soma(Equipamento::resistencia);
        a.assertTrue(armadura > 0, "armadura zero no data map: o teste não prova nada");
        a.assertTrue(Math.abs(vestido.getArmorValue() - armadura) < 1e-6, "armadura " + vestido.getArmorValue() + ", data map " + armadura);
        a.assertTrue(Math.abs(vestido.getAttributeValue(Attributes.ARMOR_TOUGHNESS) - resistencia) < 1e-6,
                "resistência " + vestido.getAttributeValue(Attributes.ARMOR_TOUGHNESS) + ", data map " + resistencia);
        var boneco = a.spawn(VaporEscama.BONECO_TESTE.get(), new Vec3(4.5, 1, 6.5));
        a.runAfterDelay(70, () -> { // os 3 s de invulnerabilidade de quem entra no mundo
            DamageSource golpe = a.getLevel().damageSources().mobAttack(boneco);
            float semArmadura = leva(nu, golpe, 10), comArmadura = leva(vestido, golpe, 10);
            float esperado = CombatRules.getDamageAfterAbsorb(vestido, semArmadura, golpe, (float) armadura, (float) resistencia);
            a.assertTrue(comArmadura < semArmadura, "vestido levou " + comArmadura + ", nu " + semArmadura);
            a.assertTrue(Math.abs(comArmadura - esperado) < 1e-3, "vestido levou " + comArmadura + ", a conta dá " + esperado);
            a.succeed();
        });
    }

    /** O jato do Caldrax é dano {@code vaporescama:vapor}, com o Caldrax como causador. */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void jatoEDanoDeVapor(GameTestHelper a) {
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 4.5));
        c.setNoAi(true);
        c.mirar(0); // olha para +Z
        ServerPlayer p = jogador(a, 4.5, 7.5, false);
        a.runAfterDelay(70, () -> {
            c.aplicarGolpe(c.ataqueEfetivo("jato"), DadosMonstro.de(Caldrax.ID).orElseThrow());
            DamageSource ultimo = p.getLastDamageSource();
            a.assertTrue(ultimo != null && ultimo.is(Habilidades.VAPOR), "o jato não foi dano de vapor: " + (ultimo == null ? "nenhum" : ultimo.typeHolder()));
            a.assertTrue(ultimo.getEntity() == c, "o causador do vapor não é o Caldrax");
            a.assertTrue(ultimo.is(Habilidades.TERMICO), "vapor fora da tag termico");
            a.succeed();
        });
    }

    /**
     * {@code protecao_termica}: com a armadura completa, vapor e fogo tiram menos (a soma de {@code reducao}, antes da
     * armadura); o golpe comum fica só com a armadura.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 120)
    public static void protecaoTermicaReduzVaporEFogoENaoGolpe(GameTestHelper a) {
        ServerPlayer vestido = jogador(a, 2.5, 2.5, true), nu = jogador(a, 6.5, 2.5, false);
        double armadura = soma(Equipamento::armadura), resistencia = soma(Equipamento::resistencia);
        double reducao = Habilidades.vestido(vestido, "protecao_termica", "reducao");
        a.assertTrue(reducao > 0, "reducao zero no data map: o teste não prova nada");
        Caldrax c = a.spawn(VaporEscama.CALDRAX.get(), new Vec3(4.5, 1, 6.5));
        c.setNoAi(true);
        a.runAfterDelay(70, () -> {
            var fontes = a.getLevel().damageSources();
            for (DamageSource f : new DamageSource[]{fontes.source(Habilidades.VAPOR, c), fontes.inFire()}) {
                float semArmadura = leva(nu, f, 10), comArmadura = leva(vestido, f, 10);
                float esperado = CombatRules.getDamageAfterAbsorb(vestido, (float) (semArmadura * (1 - reducao)), f, (float) armadura, (float) resistencia);
                a.assertTrue(Math.abs(comArmadura - esperado) < 1e-3, f.getMsgId() + ": vestido levou " + comArmadura + ", a conta dá " + esperado);
            }
            DamageSource golpe = fontes.mobAttack(c);
            float semArmadura = leva(nu, golpe, 10), comArmadura = leva(vestido, golpe, 10);
            float esperado = CombatRules.getDamageAfterAbsorb(vestido, semArmadura, golpe, (float) armadura, (float) resistencia);
            a.assertTrue(Math.abs(comArmadura - esperado) < 1e-3, "golpe comum: vestido levou " + comArmadura + ", só a armadura dá " + esperado);
            a.succeed();
        });
    }

    /**
     * {@code apaga_fogo} (TASK-0131): com a porta da fornalha de reforço no peitoral, o fogo aplicado se apaga e não
     * tira vida; o mesmo peitoral sem ela (só proteção térmica, como a placa de fornalha) continua em chamas e perde vida.
     */
    @GameTest(template = "piso_9x9", timeoutTicks = 160)
    public static void portaDaFornalhaApagaOFogo(GameTestHelper a) {
        ServerPlayer comPorta = jogador(a, 2.5, 2.5, false), semPorta = jogador(a, 6.5, 2.5, false);
        for (ServerPlayer p : new ServerPlayer[]{comPorta, semPorta}) {
            ItemStack peito = new ItemStack(Equipamentos.PEITORAL_DE_ADAMANTINO.get());
            if (p == comPorta) {
                peito.set(Componentes.REFORCOS.get(), java.util.List.of(VaporEscama.PORTA_DA_FORNALHA.get().builtInRegistryHolder()));
            }
            p.setItemSlot(EquipmentSlot.CHEST, peito);
        }
        a.assertTrue(Habilidades.vestidas(comPorta).tem("apaga_fogo"), "a porta não deu apaga_fogo: o teste não prova nada");
        a.assertFalse(Habilidades.vestidas(semPorta).tem("apaga_fogo"), "o peitoral sem reforço já tem apaga_fogo");
        a.runAfterDelay(70, () -> { // os 3 s de invulnerabilidade de quem entra no mundo
            for (ServerPlayer p : new ServerPlayer[]{comPorta, semPorta}) {
                p.setHealth(p.getMaxHealth());
                p.igniteForSeconds(5);
                for (int i = 0; i < 45; i++) { // dois danos de fogo (um a cada 20 ticks)
                    p.invulnerableTime = 0;
                    p.doTick();
                }
            }
            a.assertFalse(comPorta.isOnFire(), "com a porta, o jogador ficou em chamas");
            a.assertTrue(comPorta.getHealth() == comPorta.getMaxHealth(), "com a porta, perdeu vida pelo fogo: " + comPorta.getHealth());
            a.assertTrue(semPorta.isOnFire(), "sem a porta, o fogo se apagou");
            a.assertTrue(semPorta.getHealth() < semPorta.getMaxHealth(), "sem a porta, não perdeu vida pelo fogo");
            a.succeed();
        });
    }
}
