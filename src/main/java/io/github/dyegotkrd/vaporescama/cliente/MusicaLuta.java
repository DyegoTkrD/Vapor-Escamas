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

    static void tick(ClientTickEvent.Post event) {
        var sons = Minecraft.getInstance().getSoundManager();
        // instância que ainda está saindo volta a subir no tick() dela; só cria se não há nenhuma tocando
        if (deveAgora() && (atual == null || !sons.isActive(atual))) {
            atual = new Instancia();
            sons.play(atual);
        }
    }

    static void musicaDoJogo(SelectMusicEvent event) {
        if (atual != null && !atual.isStopped()) {
            event.setMusic(null);
        }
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
