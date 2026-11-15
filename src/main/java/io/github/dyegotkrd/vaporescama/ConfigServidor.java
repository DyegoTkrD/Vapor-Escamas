package io.github.dyegotkrd.vaporescama;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Opções do dono do servidor. Números de balanceamento ficam em JSON, não aqui. */
public final class ConfigServidor {
    private ConfigServidor() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue EXPLOSAO_QUEBRA_BLOCOS = B
            .comment("Caldeira que estoura destrói blocos em volta. Falso: explode e machuca, mas não quebra blocos.")
            .define("explosaoQuebraBlocos", true);

    public static final ModConfigSpec.DoubleValue TETO_DANO_CHEFE = B
            .comment("Teto de dano por golpe num chefão, como fração da vida máxima. Contra arma forte de outro mod pular a luta.")
            .defineInRange("tetoDanoChefe", 0.08, 0.01, 1.0);

    public static final ModConfigSpec.BooleanValue CHEFE_QUEBRA_BLOCOS = B
            .comment("Chefão quebra blocos fracos para chegar a quem se entoca (até a dureza da pedra). Vale junto com a regra mobGriefing.")
            .define("chefeQuebraBlocos", true);

    public static final ModConfigSpec SPEC = B.build();
}
