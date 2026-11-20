package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.fluido.Gases;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Aparência do gás (PLAN-0030) na tela da máquina, no JEI e em tanque de outro mod: textura cinza, cor pela tinta (a
 * tela da máquina pinta a coluna com a tinta, PLAN-0026).
 */
final class GasesCliente {
    private GasesCliente() {}

    private static final ResourceLocation TEXTURA = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "block/gas_reagente");

    static void registrar(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public int getTintColor() {
                return 0xFFB5C26A; // azinhavre amarelado, da paleta do Estilo Visual
            }

            @Override
            public ResourceLocation getStillTexture() {
                return TEXTURA;
            }

            @Override
            public ResourceLocation getFlowingTexture() {
                return TEXTURA;
            }
        }, Gases.TIPO_REAGENTE.get());
    }
}
