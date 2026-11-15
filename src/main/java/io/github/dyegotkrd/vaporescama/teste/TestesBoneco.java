package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.BonecoTeste;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesBoneco {
    private TestesBoneco() {}

    /** O boneco nasce no servidor com o controlador de animação registrado. */
    @GameTest(template = "piso_3x3")
    public static void bonecoNasceComControlador(GameTestHelper ajudante) {
        BonecoTeste boneco = ajudante.spawn(VaporEscama.BONECO_TESTE.get(), 1, 2, 1);
        var controladores = boneco.getAnimatableInstanceCache().getManagerForId(boneco.getId()).getAnimationControllers();
        ajudante.assertTrue(controladores.containsKey(BonecoTeste.CONTROLADOR), "controlador de animação ausente");
        ajudante.succeed();
    }

    /** Dano no servidor baixa a vida e dispara a animação de dano (Arquitetura, invariante 1). */
    @GameTest(template = "piso_3x3")
    public static void danoDisparaAnimacaoNoServidor(GameTestHelper ajudante) {
        BonecoTeste boneco = ajudante.spawn(VaporEscama.BONECO_TESTE.get(), 1, 2, 1);
        boolean ferido = boneco.hurt(ajudante.getLevel().damageSources().generic(), 1.0f);
        ajudante.assertTrue(ferido, "hurt devolveu false");
        ajudante.assertTrue(boneco.getHealth() < boneco.getMaxHealth(), "a vida não caiu");
        ajudante.assertValueEqual(boneco.ultimaDisparada(), BonecoTeste.ANIM_DANO, "animação disparada pelo servidor");
        ajudante.succeed();
    }
}
