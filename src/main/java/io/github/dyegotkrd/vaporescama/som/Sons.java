package io.github.dyegotkrd.vaporescama.som;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sons próprios do mod (PLAN-0012). O arquivo, o volume e o alcance de cada um ficam em {@code assets/vaporescama/sounds.json};
 * aqui, só o evento e a legenda. Evento novo: uma linha aqui e a entrada no {@code sounds.json} ({@code SonsTest} confere).
 */
public final class Sons {
    private Sons() {}

    public static final DeferredRegister<SoundEvent> REGISTRO = DeferredRegister.create(Registries.SOUND_EVENT, VaporEscama.MODID);

    /**
     * Alcance do aviso dos ataques, em blocos: ouvido fora da tela. O servidor só manda o som a quem está dentro deste raio
     * (o evento de alcance variável cortaria em 16), e o {@code attenuation_distance} do {@code sounds.json} tem de ser o mesmo.
     */
    public static final float ALCANCE_AVISO = 32f;

    /** Chance, por chamada de {@code animateTick}, de a máquina funcionando tocar o som: a da fornalha do jogo base. */
    public static final double CHANCE_MAQUINA = 0.1;

    /**
     * Ritmo do apito da válvula aberta, em ticks: um apito por janela, sem sorteio. É apresentação (não muda vapor nem
     * pressão), por isso fica aqui como {@link #CHANCE_MAQUINA}; com o {@code intervalo} de 5, é o mesmo 1 em 4 de antes.
     */
    public static final int APITO_VALVULA = 20;

    /** Nome do evento (sem o domínio) e a legenda nas duas línguas: {@code Dados} gera os idiomas daqui. */
    public record Legenda(String nome, String pt, String en) {
        public String chave() {
            return "subtitles." + VaporEscama.MODID + "." + nome;
        }
    }

    private static final List<Legenda> LISTA = new ArrayList<>();
    public static final List<Legenda> LEGENDAS = Collections.unmodifiableList(LISTA);
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> POR_NOME = new LinkedHashMap<>();

    static {
        aviso("investida", "Caldrax ruge para investir", "Caldrax roars to charge");
        aviso("cauda", "Caldrax arma a cauda", "Caldrax coils its tail");
        aviso("jato", "Caldrax assobia", "Caldrax whistles");
        aviso("superaquecimento", "Caldeira do Caldrax ferve", "Caldrax's boiler seethes");
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> RICOCHETE = som("combate.ricochete", "Golpe ricocheteia", "Hit glances off");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUEBRA_PARTE = som("combate.quebra_parte", "Parte quebra", "Part breaks");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALDEIRA = som("maquina.caldeira", "Caldeira crepita", "Boiler crackles");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRITURADOR = som("maquina.triturador", "Triturador mói", "Crusher grinds");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONVERSOR = som("maquina.conversor", "Conversor zumbe", "Converter hums");
    public static final DeferredHolder<SoundEvent, SoundEvent> VALVULA = som("maquina.valvula", "Válvula apita", "Valve whistles");

    private static void aviso(String ataque, String pt, String en) {
        String nome = "caldrax.aviso." + ataque;
        LISTA.add(new Legenda(nome, pt, en));
        POR_NOME.put(nome, REGISTRO.register(nome, () -> SoundEvent.createFixedRangeEvent(id(nome), ALCANCE_AVISO)));
    }

    private static DeferredHolder<SoundEvent, SoundEvent> som(String nome, String pt, String en) {
        LISTA.add(new Legenda(nome, pt, en));
        var h = REGISTRO.register(nome, () -> SoundEvent.createVariableRangeEvent(id(nome)));
        POR_NOME.put(nome, h);
        return h;
    }

    private static ResourceLocation id(String nome) {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome);
    }

    /** O aviso do ataque do Caldrax; nulo se o ataque não tem som (o {@code SonsTest} não deixa isso chegar ao jogo). */
    public static SoundEvent aviso(String ataque) {
        var h = POR_NOME.get("caldrax.aviso." + ataque);
        return h == null ? null : h.get();
    }

    /** A máquina neste estado faz som? Só funcionando; a caldeira também em perigo, que é quando ela vai estourar. */
    public static boolean maquinaToca(EstadoMaquina estado, boolean tocaEmPerigo) {
        return estado == EstadoMaquina.FUNCIONANDO || tocaEmPerigo && estado == EstadoMaquina.PERIGO;
    }

    /** Som de máquina funcionando, sorteado no {@code animateTick} (só cliente), como a fornalha do jogo base. */
    public static void maquina(Level nivel, BlockPos pos, RandomSource aleatorio, DeferredHolder<SoundEvent, SoundEvent> som) {
        if (aleatorio.nextDouble() < CHANCE_MAQUINA) {
            nivel.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, som.get(), SoundSource.BLOCKS, 1f, 1f, false);
        }
    }
}
