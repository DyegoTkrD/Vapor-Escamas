package io.github.dyegotkrd.vaporescama.combate;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Números de cada chefão, em {@code data/vaporescama/chefe/<chefe>.json} (Regras Invioláveis, regra 2).
 * Recarrega com /reload. Inválido: erro no log com arquivo e campo; o chefão mantém os números anteriores.
 */
public final class DadosChefe extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** Números soltos obrigatórios, além de vida, ataques, escolha e partes. */
    static final List<String> NUMEROS = List.of("fator_por_jogador", "velocidade", "velocidade_investida", "distancia_pausa",
            "tombo_dano_cabeca", "tombo_duracao", "tombo_curto", "superaquecimento_vida", "escudo_desativado", "fracao_ricochete",
            "jato_sem_chifre", "cauda_sem_cauda", "alto_altura", "entocado_dureza_max", "longe_distancia", "longe_ticks", "longe_cura",
            "janela_alvo", "pausa_entre_ataques", "escamas_quebra_cauda");

    public record Parte(double vida, int dureza, boolean exigeLamina, int estagios) {}

    public record Chefe(double vida, Map<String, RegistroAtaque> ataques, List<Regras.Opcao> escolha,
                        Map<String, Parte> partes, Map<String, Double> numeros) {
        public double numero(String campo) {
            Double v = numeros.get(campo);
            if (v == null) {
                throw new IllegalStateException("campo não declarado em DadosChefe.NUMEROS: " + campo);
            }
            return v;
        }
    }

    /** Ataques e partes que a classe Java de cada chefão chama pelo nome: faltando no JSON, o tick quebraria. */
    static final Map<String, List<String>> ATAQUES_DO_CODIGO = Map.of("caldrax", List.of("investida", "jato", "cauda", "superaquecimento"));
    static final Map<String, List<String>> PARTES_DO_CODIGO = Map.of("caldrax", List.of("chifre", "cauda"));

    private static volatile Map<String, Chefe> atuais = Map.of();

    public DadosChefe() {
        super(new Gson(), "chefe");
    }

    public static Optional<Chefe> de(String chefe) {
        return Optional.ofNullable(atuais.get(chefe));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        Map<String, Chefe> novos = new HashMap<>(atuais);
        arquivos.forEach((id, json) -> {
            if (!id.getNamespace().equals("vaporescama")) {
                return;
            }
            try {
                Chefe c = ler(json.getAsJsonObject());
                exigirDoCodigo(id.getPath(), c);
                novos.put(id.getPath(), c);
            } catch (RuntimeException e) {
                // NPE e ClassCastException vêm sem mensagem útil: o tipo da exceção ao menos diz que falta campo ou tipo
                LOGGER.error("Vapor & Escama: data/vaporescama/chefe/{}.json inválido: {}", id.getPath(),
                        e instanceof IllegalArgumentException ? e.getMessage() : "campo faltando ou de tipo errado (" + e + ")");
            }
        });
        atuais = Map.copyOf(novos);
    }

    static void exigirDoCodigo(String chefe, Chefe c) {
        for (String a : ATAQUES_DO_CODIGO.getOrDefault(chefe, List.of())) {
            if (!c.ataques().containsKey(a)) {
                throw new IllegalArgumentException("ataques." + a + ": obrigatório para " + chefe);
            }
        }
        for (String p : PARTES_DO_CODIGO.getOrDefault(chefe, List.of())) {
            if (!c.partes().containsKey(p)) {
                throw new IllegalArgumentException("partes." + p + ": obrigatória para " + chefe);
            }
        }
    }

    public static Chefe ler(JsonObject json) {
        Map<String, RegistroAtaque> ataques = new HashMap<>();
        JsonObject ja = objeto(json, "ataques");
        for (String nome : ja.keySet()) {
            JsonObject a = ja.getAsJsonObject(nome);
            JsonArray janela = a.getAsJsonArray("janela");
            if (janela == null || janela.size() != 2) {
                throw new IllegalArgumentException("ataques." + nome + ".janela: precisa de [início, fim]");
            }
            ataques.put(nome, new RegistroAtaque(nome, inteiro(a, "aviso"), inteiro(a, "golpe"), inteiro(a, "recuperacao"),
                    janela.get(0).getAsInt(), janela.get(1).getAsInt(), forma(nome, objeto(a, "forma")), numero(a, "dano"),
                    a.has("pesado") && a.get("pesado").getAsBoolean()));
        }
        List<Regras.Opcao> escolha = new ArrayList<>();
        for (JsonElement e : json.getAsJsonArray("escolha")) {
            JsonObject o = e.getAsJsonObject();
            String ataque = o.get("ataque").getAsString();
            if (!ataques.containsKey(ataque)) {
                throw new IllegalArgumentException("escolha: ataque desconhecido '" + ataque + "'");
            }
            escolha.add(new Regras.Opcao(ataque, numero(o, "dist_min"), numero(o, "dist_max"), numero(o, "peso")));
        }
        Map<String, Parte> partes = new HashMap<>();
        JsonObject jp = objeto(json, "partes");
        for (String nome : jp.keySet()) {
            JsonObject p = jp.getAsJsonObject(nome);
            partes.put(nome, new Parte(numero(p, "vida"), inteiro(p, "dureza"), p.get("exige_lamina").getAsBoolean(), inteiro(p, "estagios")));
        }
        Map<String, Double> numeros = new HashMap<>();
        for (String campo : NUMEROS) {
            numeros.put(campo, numero(json, campo));
        }
        return new Chefe(numero(json, "vida"), Map.copyOf(ataques), List.copyOf(escolha), Map.copyOf(partes), Map.copyOf(numeros));
    }

    private static Forma forma(String ataque, JsonObject f) {
        String tipo = f.has("tipo") ? f.get("tipo").getAsString() : "";
        return switch (tipo) {
            case "cone" -> new Forma.Cone(numero(f, "alcance"), numero(f, "abertura"), f.get("altura_min").getAsDouble(), numero(f, "altura_max"));
            case "arco" -> new Forma.Arco(numero(f, "raio_interno"), numero(f, "raio_externo"), f.get("direcao").getAsDouble(),
                    numero(f, "abertura"), numero(f, "altura"));
            case "linha" -> new Forma.Linha(numero(f, "comprimento"), numero(f, "largura"), numero(f, "altura"));
            case "caixa" -> new Forma.Caixa(f.get("frente").getAsDouble(), f.get("cima").getAsDouble(), f.get("direita").getAsDouble(),
                    numero(f, "meia_frente"), numero(f, "meia_altura"), numero(f, "meia_lado"));
            default -> throw new IllegalArgumentException("ataques." + ataque + ".forma.tipo: '" + tipo + "' (cone, arco, linha ou caixa)");
        };
    }

    private static JsonObject objeto(JsonObject json, String campo) {
        if (!json.has(campo) || !json.get(campo).isJsonObject()) {
            throw new IllegalArgumentException("campo '" + campo + "' faltando ou não é objeto");
        }
        return json.getAsJsonObject(campo);
    }

    private static int inteiro(JsonObject json, String campo) {
        double v = numero(json, campo);
        if (v != Math.floor(v)) {
            throw new IllegalArgumentException("campo '" + campo + "' precisa ser inteiro (ticks)");
        }
        return (int) v;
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
