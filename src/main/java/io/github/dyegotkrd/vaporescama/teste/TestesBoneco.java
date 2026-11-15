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
        ajudante.succeedWhen(() -> ajudante.assertEntityPresent(VaporEscama.BONECO_TESTE.get()));
    }
}
