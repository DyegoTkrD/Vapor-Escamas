package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Enguia de bobina (PLAN-0029): enguia longa com bobinas de cobre ao longo do corpo, em água funda de pântano, rio e mar.
 * Ensina a área na água: a {@code descarga} pega tudo no raio, em cima e embaixo, mas só quem está dentro d'água
 * ({@link #atinge}); afastar no aviso ou sair da água. De perto, {@code mordida}.
 */
public class EnguiaDeBobina extends MonstroAquatico implements Enemy {
    public static final String ID = "enguia_de_bobina";
    public static final List<String> ATAQUES = List.of("descarga", "mordida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public EnguiaDeBobina(EntityType<? extends EnguiaDeBobina> tipo, Level nivel) {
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

    /** A descarga corre pela água: quem está fora dela (na margem, num barco) não leva. */
    @Override
    protected boolean atinge(Player p, RegistroAtaque a) {
        return !a.nome().equals("descarga") || p.isInWater();
    }
}
