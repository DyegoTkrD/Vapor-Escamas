package io.github.dyegotkrd.vaporescama.entidade;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.LeitorJson;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Números de cada montaria (PLAN-0037; Regras Invioláveis, regra 2) em {@code data/vaporescama/montaria/<id>.json}, no
 * molde de {@code DadosMonstro}: todo campo obrigatório, erro com arquivo e campo, arquivo inválido mantém o anterior.
 * A {@link Montaria} aplica os números como atributos da entidade, que o jogo sincroniza com o cliente do piloto (quem
 * simula a montaria controlada).
 */
public final class DadosMontaria extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String PASTA = "montaria";
    /** As montarias que o código registra: sem o arquivo, é erro no log e a montaria fica parada. */
    static final Set<String> MONTARIAS = Set.of("andarilho_de_pistao", "arraia_de_cobre");

    /**
     * {@code velocidade}: atributo de movimento (o andarilho anda como o cavalo; a arraia empurra por tick na água).
     * {@code fatorRe}/{@code fatorLado}: fração da velocidade de ré e de lado. {@code salto}, {@code degrau} e
     * {@code quedaSegura} viram atributos. {@code dimensoes}: onde ela pode estar; vazia libera todas.
     */
    public record Montaria(double vida, double velocidade, double fatorRe, double fatorLado, double salto, double degrau,
                           double quedaSegura, int ticksAtordoada, boolean arDoPiloto, List<String> dimensoes) {
        public boolean permite(String dimensao) {
            return dimensoes.isEmpty() || dimensoes.contains(dimensao);
        }
    }

    private static volatile Map<String, Montaria> atuais = Map.of();

    public DadosMontaria() {
        super(new Gson(), PASTA);
    }

    public static Optional<Montaria> de(String id) {
        return Optional.ofNullable(atuais.get(id));
    }

    /** Troca os números de uma montaria (testes; o {@code @AfterBatch} devolve os anteriores). */
    public static void trocar(String id, Montaria m) {
        Map<String, Montaria> novos = new HashMap<>(atuais);
        novos.put(id, m);
        atuais = Map.copyOf(novos);
    }

    public static void limpar() {
        atuais = Map.of();
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        Map<String, Montaria> novos = new HashMap<>(atuais);
        novos.keySet().removeIf(id -> !arquivos.containsKey(ResourceLocation.fromNamespaceAndPath("vaporescama", id)));
        arquivos.forEach((id, json) -> {
            if (!id.getNamespace().equals("vaporescama")) {
                return;
            }
            try {
                novos.put(id.getPath(), ler(id.getPath(), json));
            } catch (IllegalArgumentException e) {
                LOGGER.error("Vapor & Escama: {}", e.getMessage());
            }
        });
        MONTARIAS.stream().sorted().filter(id -> !novos.containsKey(id))
                .forEach(id -> LOGGER.error("Vapor & Escama: falta data/vaporescama/{}/{}.json; a montaria fica parada", PASTA, id));
        atuais = Map.copyOf(novos);
    }

    /** Lê o arquivo; o erro começa pelo caminho do arquivo e diz o campo. */
    public static Montaria ler(String id, JsonElement json) {
        String arquivo = "data/vaporescama/" + PASTA + "/" + id + ".json: ";
        try {
            if (!MONTARIAS.contains(id)) {
                throw new IllegalArgumentException("montaria desconhecida: '" + id + "' (conhecidas: " + new java.util.TreeSet<>(MONTARIAS) + ")");
            }
            LeitorJson l = LeitorJson.de(json);
            return new Montaria(l.positivo("vida"), l.numero("velocidade"), l.fracao("fator_re"), l.fracao("fator_lado"),
                    l.numero("salto"), l.numero("degrau"), l.numero("queda_segura"), l.inteiro("ticks_atordoada", 0),
                    l.booleano("ar_do_piloto"), l.textos("dimensoes"));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(arquivo + e.getMessage(), e);
        }
    }
}
