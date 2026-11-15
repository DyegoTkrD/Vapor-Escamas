package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.FaixaTrabalho;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.state.properties.EnumProperty;

/** Os três estados legíveis de longe (Estilo Visual): parada, funcionando, perigo. */
public enum EstadoMaquina implements StringRepresentable {
    PARADA("parada"), FUNCIONANDO("funcionando"), PERIGO("perigo");

    public static final EnumProperty<EstadoMaquina> PROPRIEDADE = EnumProperty.create("estado", EstadoMaquina.class);

    private final String nome;

    EstadoMaquina(String nome) {
        this.nome = nome;
    }

    public static EstadoMaquina de(FaixaTrabalho.Estado estado) {
        return switch (estado) {
            case PARADA -> PARADA;
            case FUNCIONANDO -> FUNCIONANDO;
            case VAZANDO, ESTOURO -> PERIGO;
        };
    }

    @Override
    public String getSerializedName() {
        return nome;
    }
}
