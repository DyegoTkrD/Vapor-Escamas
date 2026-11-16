package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

/**
 * Música da luta com o Caldrax (PLAN-0019). Quem está na luta o servidor já decide, por jogador, ao mandar a barra; a
 * barra do Caldrax liga o sinal de música ({@code setPlayBossMusic}) e aqui só se lê esse sinal. Toca por instância
 * própria em laço (o {@code Music} do jogo base recomeça a faixa com buraco), com fade por volume, e cala a música do
 * jogo base enquanto toca.
 */
public final class MusicaLuta {
    private MusicaLuta() {}

    /** Ticks de fade: apresentação, não balanceamento (regra 2), como {@code Sons.CHANCE_MAQUINA}. */
    static final int ENTRADA = 40, SAIDA = 60;

    private static Instancia atual;

    /** Toca só com uma barra pedindo música, o jogador vivo e fora do End (lá o jogo base toca a do dragão pelo mesmo sinal). */
    static boolean deveTocar(boolean barraPedeMusica, boolean vivo, boolean noFim) {
        return barraPedeMusica && vivo && !noFim;
    }

    /** Volume no tick seguinte: sobe 1/{@link #ENTRADA} até 1, desce 1/{@link #SAIDA} até 0, sempre de onde está. */
    static float volume(float atual, boolean deve) {
        return deve ? Math.min(1f, atual + 1f / ENTRADA) : Math.max(0f, atual - 1f / SAIDA);
    }

    private static boolean deveAgora() {
        var mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null
                && deveTocar(mc.gui.getBossOverlay().shouldPlayMusic(), mc.player.isAlive(), mc.level.dimension() == Level.END);
    }

    /** A instância da música: nenhuma, parada (saiu no fade) ou viva (não parada; o motor pode ainda não a contar como ativa). */
    enum Estado { AUSENTE, PARADA, VIVA }

    /** Ticks entre duas criações: o {@code play} pode falhar (canais cheios, motor carregando) e não se tenta a cada tick. */
    static final int ESPERA_TENTATIVA = 20;

    private static long ticks, ultimaTentativa = -ESPERA_TENTATIVA;

    /**
     * Cria a instância? Só na luta, sem outra viva e com "Música" e o volume mestre acima de 0 (o motor descarta o canal
     * em volume 0 e a instância seria recriada sem parar: revisão, rodada 1). Viva conta pelo {@code isStopped}, não pelo
     * {@code isActive} do motor, que fica falso por até 20 ticks quando o canal cai (volume 0).
     */
    static boolean criar(Estado e, boolean ativaNoMotor, boolean luta, float musica, float mestre, long agora, long ultima) {
        return luta && e != Estado.VIVA && musica > 0 && mestre > 0 && agora - ultima >= ESPERA_TENTATIVA;
    }

    /** Cala a música do jogo base? Só com a nossa viva e de fato ativa no motor: sem isso, sair do mundo calaria o jogo para sempre. */
    static boolean calar(Estado e, boolean ativaNoMotor) {
        return e == Estado.VIVA && ativaNoMotor;
    }

    private static Estado estado() {
        return atual == null ? Estado.AUSENTE : atual.isStopped() ? Estado.PARADA : Estado.VIVA;
    }

    static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        var sons = mc.getSoundManager();
        ticks++;
        // instância que ainda está saindo volta a subir no tick() dela; só cria se não há nenhuma viva
        if (criar(estado(), atual != null && sons.isActive(atual), deveAgora(), mc.options.getSoundSourceVolume(SoundSource.MUSIC),
                mc.options.getSoundSourceVolume(SoundSource.MASTER), ticks, ultimaTentativa)) {
            ultimaTentativa = ticks;
            atual = new Instancia();
            sons.play(atual);
            if (!sons.isActive(atual)) {
                atual = null; // o play falhou: tenta de novo daqui a ESPERA_TENTATIVA ticks
            }
        }
    }

    static void musicaDoJogo(SelectMusicEvent event) {
        if (calar(estado(), atual != null && Minecraft.getInstance().getSoundManager().isActive(atual))) {
            event.setMusic(null);
        }
    }

    /** Sair do mundo e recarregar o motor de som param os canais sem parar a instância: esquece a nossa. */
    static void esquecer() {
        atual = null;
    }

    private static final class Instancia extends AbstractTickableSoundInstance {
        Instancia() {
            super(Sons.MUSICA_CALDRAX.get(), SoundSource.MUSIC, RandomSource.create());
            looping = true;
            delay = 0;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            volume = 0f;
        }

        @Override
        public boolean canStartSilent() {
            return true; // começa em 0 e sobe no fade; sem isto o motor descarta o som de volume zero
        }

        @Override
        public void tick() {
            boolean deve = deveAgora();
            volume = MusicaLuta.volume(volume, deve);
            if (volume == 0f && !deve) {
                stop();
            }
        }
    }
}
