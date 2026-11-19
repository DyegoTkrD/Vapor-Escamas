package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Tecelão de cabos (PLAN-0028): aranha pequena de latão, fauna da aranha-caldeira. Cospe um {@code cabo} em linha longa
 * que prende (lentidão por {@code cabo_lentidao_ticks}, nível {@code cabo_lentidao_nivel}); de perto, {@code mordida}.
 * Ensina a sair da linha de um ataque que prende. Nasce no escuro, sem céu, abaixo de {@code altura_max_spawn}.
 */
public class TecelaoDeCabos extends Monstro implements Enemy {
    public static final String ID = "tecelao_de_cabos";
    public static final List<String> ATAQUES = List.of("cabo", "mordida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public TecelaoDeCabos(EntityType<? extends TecelaoDeCabos> tipo, Level nivel) {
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

    /** O cabo se vê sair no golpe: o fio vai até onde a linha alcança. */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        super.aoMudar(anim, antes, ataqueAntes, d);
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE && maquina.ataque().nome().equals("cabo")
                && maquina.ataque().forma() instanceof io.github.dyegotkrd.vaporescama.combate.Forma.Linha l) {
            rastro(ParticleTypes.CRIT, l.comprimento(), 0.4);
        }
    }

    @Override
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("cabo")) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) d.numero("cabo_lentidao_ticks"),
                    (int) d.numero("cabo_lentidao_nivel")), this);
        }
    }
}
