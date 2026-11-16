package io.github.dyegotkrd.vaporescama.combate;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.LeitorJson;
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
    static final List<String> NUMEROS = List.of("fator_por_jogador", "vida_recontagem", "vida_janela_golpe", "velocidade", "velocidade_investida", "distancia_pausa",
            "tombo_dano_cabeca", "tombo_duracao", "tombo_curto", "tombo_imunidade", "superaquecimento_vida", "escudo_desativado", "fracao_ricochete",
            "jato_sem_chifre", "cauda_sem_cauda", "cauda_desvio_aviso", "cauda_travar_aviso", "alto_altura", "entocado_dureza_max", "longe_distancia", "longe_ticks", "longe_cura",
            "janela_alvo", "pausa_entre_ataques", "escamas_quebra_cauda", "pontas_quebra_cauda",
            "raio_covil", "dias_retorno", "isca_aviso", "fora_ticks", "fora_cura", "glandula_primeira_morte", "isca_primeira_morte",
            "bussola_raio", "bussola_intervalo", "bussola_recarga");
    /** Teto de {@code bussola_raio}: custo da busca no servidor, não balanceamento (PLAN-0014, rodada 1). */
    static final double BUSSOLA_RAIO_MAX = 3200;
    /** Dos {@link #NUMEROS}, os que são fração (entre 0 e 1). */
    static final List<String> FRACOES = List.of("superaquecimento_vida", "fracao_ricochete", "jato_sem_chifre", "cauda_sem_cauda", "longe_cura", "fora_cura");
    /** Chefões que o código registra: sem o arquivo, é erro no log e o chefão não age. */
    static final List<String> ESPERADOS = List.of("caldrax");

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
        // Arquivo inválido mantém o anterior; arquivo que sumiu leva o chefão junto (ele para de agir, como diz o log).
        novos.keySet().removeIf(chefe -> !arquivos.containsKey(ResourceLocation.fromNamespaceAndPath("vaporescama", chefe)));
        arquivos.forEach((id, json) -> {
            if (!id.getNamespace().equals("vaporescama")) {
                return;
            }
            try {
                Chefe c = ler(LeitorJson.de(json));
                exigirDoCodigo(id.getPath(), c);
                novos.put(id.getPath(), c);
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/chefe/{}.json: {}", id.getPath(), e.getMessage());
            }
        });
        for (String chefe : ausentes(arquivos.keySet())) {
            LOGGER.error("Vapor & Escama: falta data/vaporescama/chefe/{}.json; o chefão não age", chefe);
        }
        atuais = Map.copyOf(novos);
    }

    /** Chefões esperados pelo código sem arquivo entre os carregados. */
    static List<String> ausentes(java.util.Set<ResourceLocation> arquivos) {
        return ESPERADOS.stream().filter(c -> !arquivos.contains(ResourceLocation.fromNamespaceAndPath("vaporescama", c))).toList();
    }

    /** Volta a vazio ao parar o servidor: o próximo mundo carrega os seus. */
    public static void limpar() {
        atuais = Map.of();
    }

    static void exigirDoCodigo(String chefe, Chefe c) {
        for (String a : ATAQUES_DO_CODIGO.getOrDefault(chefe, List.of())) {
            if (!c.ataques().containsKey(a)) {
                throw new IllegalArgumentException("campo 'ataques." + a + "' faltando (obrigatório para " + chefe + ")");
            }
        }
        for (String p : PARTES_DO_CODIGO.getOrDefault(chefe, List.of())) {
            if (!c.partes().containsKey(p)) {
                throw new IllegalArgumentException("campo 'partes." + p + "' faltando (obrigatória para " + chefe + ")");
            }
        }
    }

    public static Chefe ler(JsonObject json) {
        return ler(new LeitorJson(json));
    }

    static Chefe ler(LeitorJson json) {
        Map<String, RegistroAtaque> ataques = new HashMap<>();
        LeitorJson ja = json.objeto("ataques");
        for (String nome : ja.chaves()) {
            LeitorJson a = ja.objeto(nome);
            int aviso = a.inteiro("aviso", 0), golpe = a.inteiro("golpe", 1), recuperacao = a.inteiro("recuperacao", 0);
            int[] janela = a.inteiros("janela", 2, 0);
            Forma forma = forma(a.objeto("forma"));
            double dano = a.numero("dano");
            boolean pesado = a.booleano("pesado");
            if (janela[1] < janela[0] || janela[1] > golpe) {
                throw a.erro("janela", "precisa caber no golpe: 0 ≤ início ≤ fim ≤ " + golpe);
            }
            ataques.put(nome, new RegistroAtaque(nome, aviso, golpe, recuperacao, janela[0], janela[1], forma, dano, pesado));
        }
        List<Regras.Opcao> escolha = new ArrayList<>();
        for (LeitorJson o : json.lista("escolha")) {
            String ataque = o.texto("ataque");
            if (!ataques.containsKey(ataque)) {
                throw o.erro("ataque", "desconhecido: '" + ataque + "'");
            }
            escolha.add(new Regras.Opcao(ataque, o.numero("dist_min"), o.numero("dist_max"), o.numero("peso")));
        }
        Map<String, Parte> partes = new HashMap<>();
        LeitorJson jp = json.objeto("partes");
        for (String nome : jp.chaves()) {
            LeitorJson p = jp.objeto(nome);
            partes.put(nome, new Parte(p.numero("vida"), p.inteiro("dureza", 0), p.booleano("exige_lamina"), p.inteiro("estagios", 0)));
        }
        Map<String, Double> numeros = new HashMap<>();
        for (String campo : NUMEROS) {
            numeros.put(campo, FRACOES.contains(campo) ? json.fracao(campo) : json.numero(campo));
        }
        if (numeros.get("bussola_raio") > BUSSOLA_RAIO_MAX) {
            throw json.erro("bussola_raio", "no máximo " + (int) BUSSOLA_RAIO_MAX + " blocos (cada busca da bússola confere as células do covil no raio)");
        }
        return new Chefe(json.numero("vida"), Map.copyOf(ataques), List.copyOf(escolha), Map.copyOf(partes), Map.copyOf(numeros));
    }

    private static Forma forma(LeitorJson f) {
        String tipo = f.texto("tipo");
        return switch (tipo) {
            case "cone" -> new Forma.Cone(f.numero("alcance"), f.numero("abertura"), f.real("altura_min"), f.numero("altura_max"));
            case "arco" -> new Forma.Arco(f.numero("raio_interno"), f.numero("raio_externo"), f.real("direcao"),
                    f.numero("abertura"), f.numero("altura"));
            case "linha" -> new Forma.Linha(f.numero("comprimento"), f.numero("largura"), f.numero("altura"));
            case "caixa" -> new Forma.Caixa(f.real("frente"), f.real("cima"), f.real("direita"),
                    f.numero("meia_frente"), f.numero("meia_altura"), f.numero("meia_lado"));
            default -> throw f.erro("tipo", "desconhecido: '" + tipo + "' (cone, arco, linha ou caixa)");
        };
    }
}
