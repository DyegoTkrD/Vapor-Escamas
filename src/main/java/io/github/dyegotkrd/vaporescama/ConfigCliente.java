package io.github.dyegotkrd.vaporescama;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Opções de cada jogador, só visuais. */
public final class ConfigCliente {
    private ConfigCliente() {}

    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue BARRA_DE_VIDA = B
            .comment("Mostra a barra de vida dos chefões. Desligada: o estado se lê no monstro (partes rachadas, tombo).")
            .define("barraDeVida", true); // ligada por padrão: decisão do Dyego, 2026-11-15

    public static final ModConfigSpec SPEC = B.build();
}
