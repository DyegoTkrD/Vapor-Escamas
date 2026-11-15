package io.github.dyegotkrd.vaporescama.vapor;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Números das máquinas, em {@code data/vaporescama/maquina/<máquina>.json} (Regras Invioláveis, regra 2).
 * Recarrega com /reload. Arquivo inválido: erro no log com arquivo e campo, e a máquina mantém o valor anterior;
 * nunca valor padrão em silêncio.
 */
public final class DadosMaquinas extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Campos numéricos obrigatórios de cada máquina, além de {@code volume}. */
    public static final Map<String, List<String>> CAMPOS = Map.of(
            "tubo", List.of(),
            "manometro", List.of("escala", "intervalo"),
            "valvula", List.of("limite", "intervalo"),
            "caldeira", List.of("aquecimento", "resfriamento", "calor_maximo", "producao", "potencia_explosao"),
            "triturador", List.of("consumo", "duracao", "fator_vazamento"),
            "conversor", List.of("consumo", "fe_por_vapor", "fe_por_tick", "buffer_fe", "fator_vazamento"));
    private static final List<String> COM_FAIXA = List.of("caldeira", "triturador", "conversor");

    public record Maquina(double volume, Optional<FaixaTrabalho> faixa, Map<String, Double> numeros) {
        public double numero(String campo) {
            Double v = numeros.get(campo);
            if (v == null) {
                throw new IllegalStateException("campo não declarado em DadosMaquinas.CAMPOS: " + campo);
            }
            return v;
        }
    }

    private static volatile Map<String, Maquina> atuais = Map.of();

    public DadosMaquinas() {
        super(new Gson(), "maquina");
    }

    /** Dados da máquina, ou vazio se o JSON dela nunca carregou sem erro. */
    public static Optional<Maquina> de(String maquina) {
        return Optional.ofNullable(atuais.get(maquina));
    }

    /** Volta a vazio ao parar o servidor: o próximo mundo carrega os seus. */
    public static void limpar() {
        atuais = Map.of();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        Map<String, Maquina> novos = new HashMap<>(atuais);
        for (String maquina : CAMPOS.keySet()) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vaporescama", maquina);
            JsonElement json = arquivos.get(id);
            if (json == null) {
                LOGGER.error("Vapor & Escama: falta data/vaporescama/maquina/{}.json", maquina);
                continue;
            }
            try {
                novos.put(maquina, ler(maquina, json.getAsJsonObject()));
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/maquina/{}.json inválido: {}", maquina, e.getMessage());
            }
        }
        atuais = Map.copyOf(novos);
    }

    static Maquina ler(String maquina, JsonObject json) {
        double volume = numero(json, "volume");
        Optional<FaixaTrabalho> faixa = Optional.empty();
        if (COM_FAIXA.contains(maquina)) {
            if (!json.has("faixa")) {
                throw new IllegalArgumentException("campo 'faixa' faltando");
            }
            JsonObject f = json.getAsJsonObject("faixa");
            faixa = Optional.of(new FaixaTrabalho(numero(f, "minima"), numero(f, "maxima"), numero(f, "estouro")));
        }
        Map<String, Double> numeros = new HashMap<>();
        for (String campo : CAMPOS.get(maquina)) {
            numeros.put(campo, numero(json, campo));
        }
        return new Maquina(volume, faixa, Map.copyOf(numeros));
    }

    private static double numero(JsonObject json, String campo) {
        if (!json.has(campo) || !json.get(campo).isJsonPrimitive() || !json.get(campo).getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("campo '" + campo + "' faltando ou não numérico");
        }
        double v = json.get(campo).getAsDouble();
        if (v < 0) {
            throw new IllegalArgumentException("campo '" + campo + "' negativo");
        }
        return v;
    }
}
