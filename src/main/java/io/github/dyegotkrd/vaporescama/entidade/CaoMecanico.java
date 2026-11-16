package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Cão de caça mecânico (PLAN-0010): anda em matilha com o soldado autômato, que o faz nascer junto
 * ({@link SoldadoAutomato#finalizeSpawn}); não tem spawn próprio. Sem parte. Ataques {@code mordida} (arco) e
 * {@code bote} (linha curta). Números em {@code monstro/cao_mecanico.json}.
 */
public class CaoMecanico extends Monstro implements Enemy {
    public static final String ID = "cao_mecanico";
    public static final List<String> ATAQUES = List.of("mordida", "bote");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public CaoMecanico(EntityType<? extends CaoMecanico> tipo, Level nivel) {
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
        return net.minecraft.sounds.SoundEvents.WOLF_GROWL;
    }

    @Override
    public net.minecraft.sounds.SoundEvent somGolpe(String ataque) {
        return net.minecraft.sounds.SoundEvents.EVOKER_FANGS_ATTACK;
    }
}
