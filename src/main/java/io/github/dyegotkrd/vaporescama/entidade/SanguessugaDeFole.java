package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Sanguessuga de fole (PLAN-0029): sanguessuga gorda de couro com um fole nas costas, em pântano. Ensina que o ar é o
 * recurso: cada {@code ventosa} que acerta tira {@code ar_drenado} do ar do jogador (piso em 0; quem esquiva ou bloqueia
 * não perde). Dano baixo: o perigo é o relógio. De perto, {@code mordida}.
 */
public class SanguessugaDeFole extends MonstroAquatico implements Enemy {
    public static final String ID = "sanguessuga_de_fole";
    public static final List<String> ATAQUES = List.of("ventosa", "mordida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public SanguessugaDeFole(EntityType<? extends SanguessugaDeFole> tipo, Level nivel) {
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

    @Override
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("ventosa")) {
            p.setAirSupply(Math.max(0, p.getAirSupply() - (int) d.numero("ar_drenado")));
        }
    }
}
