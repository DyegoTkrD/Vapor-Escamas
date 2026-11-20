package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Forma;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Atirador de rebites (PLAN-0028): o "soldado atirador" que o PLAN-0010 deixou para a Fase 2; escolta do operário de
 * forja. O {@code tiro} é um golpe em linha longa, sem projétil: no aviso ele mira (um fio de vapor mostra a direção) e,
 * nos últimos {@code tiro_travar_aviso} ticks, a mira trava; quem sai da linha aí escapa, e parede e escudo seguram o
 * tiro (não é pesado). Mantém {@code distancia_preferida} do alvo e recua abaixo de {@code distancia_recuo};
 * encurralado, dá a {@code coronhada}.
 */
public class AtiradorDeRebites extends Monstro implements Enemy {
    public static final String ID = "atirador_de_rebites";
    public static final List<String> ATAQUES = List.of("tiro", "coronhada");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());
    /** Altura do cano da rebitadeira, do modelo (tools/arte/modelos/atirador_de_rebites.py): onde o fio e o tiro aparecem. */
    private static final double ALTURA_CANO = 1.3;
    private boolean recuando;

    public AtiradorDeRebites(EntityType<? extends AtiradorDeRebites> tipo, Level nivel) {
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

    /** Mira o alvo até a trava; o fio de vapor mostra para onde vai o tiro. */
    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        getNavigation().stop();
        RegistroAtaque a = maquina.ataque();
        boolean tiro = a.nome().equals("tiro");
        boolean travada = tiro && a.aviso() - maquina.ticksNoEstado() <= d.numero("tiro_travar_aviso");
        if (alvo != null && !travada) {
            yawGolpe = direcao(alvo);
        }
        virar(yawGolpe);
        if (tiro && tickCount % 4 == 0 && a.forma() instanceof Forma.Linha l) {
            rastro(ParticleTypes.WHITE_SMOKE, l.comprimento(), ALTURA_CANO);
        }
    }

    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        super.aoMudar(anim, antes, ataqueAntes, d);
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE && maquina.ataque().nome().equals("tiro")
                && maquina.ataque().forma() instanceof Forma.Linha l) {
            rastro(ParticleTypes.CRIT, l.comprimento(), ALTURA_CANO);
        }
    }

    /** Longe demais, chega perto; perto demais, recua até a distância preferida; na faixa, fica e atira. */
    @Override
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        double dist = distanceTo(alvo);
        if (dist > d.numero("distancia_preferida")) {
            recuando = false;
            super.perseguir(alvo, d);
        } else if (dist < d.numero("distancia_recuo")) {
            recuando = true;
            if (vezDeCaminho()) {
                // Reto para longe do alvo até a distância preferida; sem caminho para lá (parede atrás), um ponto ao acaso longe dele.
                Vec3 fuga = position().subtract(alvo.position()).multiply(1, 0, 1).normalize().scale(d.numero("distancia_preferida") - dist);
                Vec3 longe = position().add(fuga);
                if (!getNavigation().moveTo(longe.x, longe.y, longe.z, 1.0)) {
                    longe = DefaultRandomPos.getPosAway(this, (int) Math.ceil(d.numero("distancia_preferida")), 4, alvo.position());
                    if (longe != null) {
                        getNavigation().moveTo(longe.x, longe.y, longe.z, 1.0);
                    }
                }
            }
        } else if (!recuando || getNavigation().isDone()) {
            recuando = false; // o recuo vai até o fim do caminho; parar ao cruzar a distância de recuo o deixaria indo e voltando nela
            getNavigation().stop();
        }
    }
}
