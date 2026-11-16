package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Lagarto de fuligem (PLAN-0010): caça fácil, em bando, perto de lava; aparece de dia (resposta do Dyego à pergunta 4).
 * Sem parte. Ataque {@code mordida} (arco pequeno). Números em {@code monstro/lagarto_de_fuligem.json}.
 */
public class LagartoDeFuligem extends Monstro implements Enemy {
    public static final String ID = "lagarto_de_fuligem";
    public static final List<String> ATAQUES = List.of("mordida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public LagartoDeFuligem(EntityType<? extends LagartoDeFuligem> tipo, Level nivel) {
        super(tipo, nivel);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    // shortcut: sons do jogo base, provisórios; o som próprio vem no PLAN-0012
    @Override
    public net.minecraft.sounds.SoundEvent somAviso(String ataque) {
        return net.minecraft.sounds.SoundEvents.SILVERFISH_AMBIENT;
    }

    @Override
    public net.minecraft.sounds.SoundEvent somGolpe(String ataque) {
        return net.minecraft.sounds.SoundEvents.EVOKER_FANGS_ATTACK;
    }
}
