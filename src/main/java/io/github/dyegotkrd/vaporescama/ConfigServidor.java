package io.github.dyegotkrd.vaporescama;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Opções do dono do servidor. Números de balanceamento ficam em JSON, não aqui. */
public final class ConfigServidor {
    private ConfigServidor() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue EXPLOSAO_QUEBRA_BLOCOS = B
            .comment("Caldeira que estoura destrói blocos em volta. Falso: explode e machuca, mas não quebra blocos.")
            .define("explosaoQuebraBlocos", true);

    public static final ModConfigSpec SPEC = B.build();
}
