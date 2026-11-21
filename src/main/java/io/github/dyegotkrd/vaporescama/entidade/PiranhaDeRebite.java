package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Piranha de rebite (PLAN-0029): peixe pequeno de chapa rebitada, em cardume de rio e pântano. O primeiro
 * {@link MonstroAquatico}. Ensina o volume: o cardume cerca por todos os lados, inclusive por baixo; encostar no fundo ou
 * numa parede, ou sair da água. Ataques {@code mordida} (caixa à frente, alta) e {@code investida} (linha curta).
 */
public class PiranhaDeRebite extends MonstroAquatico implements Enemy {
    public static final String ID = "piranha_de_rebite";
    public static final List<String> ATAQUES = List.of("mordida", "investida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public PiranhaDeRebite(EntityType<? extends PiranhaDeRebite> tipo, Level nivel) {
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
}
