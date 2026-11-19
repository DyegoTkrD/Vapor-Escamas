package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.entidade.Chefe;
import io.github.dyegotkrd.vaporescama.entidade.Chefes;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * O covil no tempo (PLAN-0007, Fase 4a): o chefão chamado pela isca nasce na hora marcada, com fumaça no centro
 * enquanto vem; o chefão morto há {@code dias_retorno} dias nasce de novo quando um jogador entra no covil.
 */
public final class Covis {
    private Covis() {}

    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    /** A cada quantos ticks o retorno sozinho é conferido (custo de servidor, não balanceamento). */
    private static final int INTERVALO = 20;

    /** Raio do covil do chefão, do JSON dele; sem dado, 0 (o covil não alcança ninguém e o erro já está no log). */
    public static double raio(String chefe) {
        return DadosMonstro.de(chefe).map(d -> d.numero("raio_covil")).orElse(0.0);
    }

    public static boolean jogadorPerto(ServerLevel nivel, BlockPos centro, double raio) {
        return nivel.players().stream().anyMatch(p -> p.isAlive() && !p.isSpectator()
                && p.distanceToSqr(centro.getX() + 0.5, centro.getY(), centro.getZ() + 0.5) <= raio * raio);
    }

    /** Quem está no raio do covil passa a tê-lo como visitado: a bússola de vapor aponta para o próximo (PLAN-0014). */
    static void marcarVisitados(ServerLevel nivel, BlockPos centro, double raio, String chefe) {
        for (var p : nivel.players()) {
            if (p.isAlive() && !p.isSpectator() && p.distanceToSqr(centro.getX() + 0.5, centro.getY(), centro.getZ() + 0.5) <= raio * raio) {
                BussolaItem.marcarVisitado(p, centro);
                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.ganhar(p, "covil:covil_" + chefe); // só a primeira vale XP (PLAN-0011)
            }
        }
    }

    public static void aoTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel nivel)) {
            return;
        }
        long agora = nivel.getGameTime();
        RegistroCovis registro = RegistroCovis.de(nivel);
        for (RegistroCovis.Covil c : registro.todos()) {
            var dados = DadosMonstro.de(c.chefe);
            if (dados.isEmpty()) {
                continue;
            }
            if (agora % INTERVALO == 0) {
                marcarVisitados(nivel, c.centro, raio(c.chefe), c.chefe);
            }
            if (c.estado() == RegraCovil.Estado.CHAMADO) {
                if (agora % 5 == 0) {
                    nivel.sendParticles(ParticleTypes.LARGE_SMOKE, c.centro.getX() + 0.5, c.centro.getY() + 0.5, c.centro.getZ() + 0.5,
                            6, 1.0, 0.3, 1.0, 0.02);
                }
                if (agora >= c.nasceEm() && nivel.isLoaded(c.centro)) {
                    nascer(nivel, registro, c);
                }
            } else if (agora % INTERVALO == 0 && RegraCovil.retorno(c.estado(), c.tickMorte(), agora,
                    dados.get().numero("dias_retorno"), jogadorPerto(nivel, c.centro, raio(c.chefe))) == RegraCovil.Retorno.NASCE) {
                nascer(nivel, registro, c);
            }
        }
    }

    /**
     * O chefão do covil ({@code c.chefe}, pelo cadastro de {@link Chefes}) nasce no centro e passa a ser o vivo dele.
     * Id sem cadastro (datapack, chefão removido): erro no log e o covil volta a morto, sem derrubar o tick.
     */
    public static Chefe nascer(ServerLevel nivel, RegistroCovis registro, RegistroCovis.Covil c) {
        if (Chefes.tipo(c.chefe) == null) {
            LOGGER.error("Vapor & Escama: covil em {} pede o chefão '{}', que não está cadastrado; não nasce", c.centro.toShortString(), c.chefe);
        }
        Chefe chefe = Chefes.nascer(nivel, c.chefe, c.centro, MobSpawnType.EVENT);
        if (chefe == null) {
            registro.naoNasceu(c.centro); // o covil nunca fica "vivo" sem chefão
            return null;
        }
        chefe.definirCovil(c.centro);
        registro.nasceu(c.centro, chefe.getUUID());
        nivel.playSound(null, c.centro, Sons.NASCER.get(), SoundSource.HOSTILE, 1f, 1f);
        return chefe;
    }
}
