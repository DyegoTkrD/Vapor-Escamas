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
 * Números de cada criatura do mod, chefão ou mob, em {@code data/vaporescama/monstro/<criatura>.json} (Regras
 * Invioláveis, regra 2; PLAN-0010). Campos comuns obrigatórios: vida, velocidade, pausa entre ataques, ataques, escolha e
 * partes ({@code {}} sem parte). Os números exclusivos de cada criatura estão em {@link #CRIATURAS} e são validados na
 * carga. Recarrega com /reload. Inválido: erro no log com arquivo e campo; a criatura mantém os números anteriores.
 */
public final class DadosMonstro extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final String PASTA = "monstro";

    /**
     * O que o código Java de uma criatura lê pelo nome: números soltos (e quais deles são fração entre 0 e 1, e quais são
     * ticks, inteiros), ataques e partes. Faltando no JSON, o tick quebraria; a carga recusa antes.
     */
    record Declaracao(List<String> numeros, List<String> fracoes, List<String> ataques, List<String> partes, List<String> ticks) {
        Declaracao(List<String> numeros, List<String> fracoes, List<String> ataques, List<String> partes) {
            this(numeros, fracoes, ataques, partes, List.of());
        }

        /** A declaração de um chefão: a própria mais a comum, {@link #CHEFE} (PLAN-0024). */
        Declaracao comChefe() {
            return new Declaracao(juntar(CHEFE.numeros, numeros), juntar(CHEFE.fracoes, fracoes), ataques, partes, juntar(CHEFE.ticks, ticks));
        }

        private static List<String> juntar(List<String> a, List<String> b) {
            List<String> l = new ArrayList<>(a);
            l.addAll(b);
            return List.copyOf(l);
        }
    }

    /**
     * Os números que a base {@code entidade.Chefe} lê de todo chefão (PLAN-0024): vida em grupo, alvo, respostas
     * obrigatórias, covil, tombo e barra. Ticks são inteiros: fração seria truncada sem aviso.
     */
    static final Declaracao CHEFE = new Declaracao(
            List.of("fator_por_jogador", "vida_recontagem", "distancia_pausa", "janela_alvo", "alto_altura", "entocado_dureza_max",
                    "longe_distancia", "longe_ticks", "longe_cura", "raio_covil", "dias_retorno", "isca_aviso", "fora_ticks", "fora_cura",
                    "tombo_duracao", "tombo_imunidade", "barra_distancia", "barra_histerese"),
            List.of("longe_cura", "fora_cura"), List.of(), List.of(),
            List.of("vida_recontagem", "janela_alvo", "longe_ticks", "isca_aviso", "fora_ticks", "tombo_duracao", "tombo_imunidade"));

    /** Criaturas que o código registra: sem o arquivo, é erro no log e a criatura não age. */
    static final Map<String, Declaracao> CRIATURAS = Map.ofEntries(
            Map.entry("caldrax", new Declaracao(
                    List.of("velocidade_investida", "tombo_dano_cabeca", "tombo_curto", "superaquecimento_vida", "escudo_desativado", "fracao_ricochete",
                            "jato_sem_chifre", "cauda_sem_cauda", "cauda_desvio_aviso", "cauda_travar_aviso",
                            "escamas_quebra_cauda", "pontas_quebra_cauda", "glandula_primeira_morte", "isca_primeira_morte",
                            "bussola_raio", "bussola_intervalo", "bussola_recarga"),
                    List.of("superaquecimento_vida", "fracao_ricochete", "jato_sem_chifre", "cauda_sem_cauda"),
                    List.of("investida", "jato", "cauda", "superaquecimento"),
                    List.of("chifre", "cauda"),
                    List.of("tombo_curto", "cauda_travar_aviso", "escudo_desativado")).comChefe()),
            Map.entry("aranha_caldeira", new Declaracao(
                    List.of("tombo_dano_pernas", "tombo_quebra_perna", "tombo_curto", "sobrepressao_vida", "escudo_desativado", "fracao_ricochete",
                            "perna_lentidao", "estocada_sem_perna", "bote_sem_perna", "bote_recuperacao_sem_perna", "bote_travar_aviso",
                            "varrida_travar_aviso", "teia_travar_aviso", "teia_preso", "teia_puxao", "bote_alcance",
                            "coracao_primeira_morte", "isca_primeira_morte", "garras_quebra_perna", "valvulas_quebra_valvula",
                            "bussola_raio", "bussola_intervalo", "bussola_recarga"),
                    List.of("sobrepressao_vida", "fracao_ricochete", "perna_lentidao", "estocada_sem_perna", "bote_sem_perna"),
                    List.of("estocada", "varrida", "teia", "bote", "sobrepressao"),
                    List.of("perna_de", "perna_dd", "perna_te", "perna_td", "valvula"),
                    List.of("tombo_quebra_perna", "tombo_curto", "escudo_desativado", "bote_recuperacao_sem_perna", "bote_travar_aviso",
                            "varrida_travar_aviso", "teia_travar_aviso", "teia_preso")).comChefe()),
            Map.entry("colosso", new Declaracao( // PLAN-0033
                    List.of("tombo_dano_pernas", "escudo_desativado", "fracao_ricochete", "soco_travar_aviso", "sopro_travar_aviso",
                            "soco_toco_comprimento", "soco_toco_dano", "varredura_abertura_sem_braco", "sopro_alcance_sem_porta",
                            "nucleo_exposto_fator", "reforco_vida_1", "reforco_vida_2", "reforco_quantidade", "reforco_por_jogador",
                            "reforco_teto", "reforco_distancia", "nucleo_primeira_morte", "bracos_quebra_braco", "portas_quebra_porta"),
                    List.of("fracao_ricochete", "reforco_vida_1", "reforco_vida_2"),
                    List.of("soco_pistao", "varredura", "pisao", "sopro", "linha_de_montagem"),
                    List.of("braco_pistao", "porta_da_fornalha"),
                    List.of("escudo_desativado", "soco_travar_aviso", "sopro_travar_aviso", "reforco_quantidade", "reforco_por_jogador",
                            "reforco_teto", "nucleo_primeira_morte", "bracos_quebra_braco", "portas_quebra_porta")).comChefe()),
            Map.entry("toupeira_broca", new Declaracao( // PLAN-0036
                    List.of("enterrar_distancia", "velocidade_enterrada", "enterrada_max", "enterrada_max_sem_garras", "mergulho",
                            "emersao_distancia", "emersao_seguir", "emersao_travar_aviso", "emersao_busca", "emersao_impulso",
                            "emersao_aviso_sem_broca", "tunel_travar_aviso", "tunel_impulso", "velocidade_investida", "broca_dano_sem_broca",
                            "patada_abertura_sem_garras", "tombo_quebra_parte", "brocas_quebra_broca", "garras_quebra_garras",
                            "couro_primeira_morte", "escudo_desativado", "fracao_ricochete"),
                    List.of("fracao_ricochete"),
                    List.of("emersao", "broca", "patada", "tunel", "desabamento"),
                    List.of("broca", "garras"),
                    List.of("enterrada_max", "enterrada_max_sem_garras", "mergulho", "emersao_travar_aviso", "emersao_aviso_sem_broca",
                            "tunel_travar_aviso", "tombo_quebra_parte", "escudo_desativado")).comChefe()),
            // Chefão 5 (PLAN-0035): voa; a espada a pega no mergulho errado, a bala na asa
            Map.entry("vespa_rainha", new Declaracao(
                    List.of("altura_voo", "altura_voo_ferida", "distancia_voo", "mergulho_travar_aviso", "mergulho_sem_ferrao_dano",
                            "ferrao_cravado", "tonta", "veneno_ticks", "veneno_nivel", "rajada_travar_aviso", "rasante_travar_aviso",
                            "rasante_recuo", "rasante_altura", "rasante_ferida", "zumbido_empurrao", "entocado_teto",
                            "ferroadas_vida", "ferroadas_quantidade", "escudo_desativado", "fracao_ricochete",
                            "giroscopio_primeira_morte", "asas_quebra_asas", "ferroes_quebra_ferrao"),
                    List.of("ferroadas_vida", "fracao_ricochete"),
                    List.of("mergulho", "rajada", "rasante", "zumbido", "ferroadas"),
                    List.of("asas", "ferrao"),
                    List.of("mergulho_travar_aviso", "ferrao_cravado", "tonta", "veneno_ticks", "veneno_nivel", "rajada_travar_aviso",
                            "rasante_travar_aviso", "entocado_teto", "ferroadas_quantidade", "escudo_desativado",
                            "giroscopio_primeira_morte", "asas_quebra_asas", "ferroes_quebra_ferrao")).comChefe()),
            Map.entry("soldado_automato", new Declaracao(
                    List.of("xp", "escudo_desativado", "pistao_sem_caldeira", "placas_quebra_caldeira", "chance_caes", "caes_min", "caes_max"),
                    List.of("pistao_sem_caldeira", "chance_caes"),
                    List.of("estocada", "pistao"),
                    List.of("caldeira"))),
            Map.entry("besouro_couracado", new Declaracao(
                    List.of("xp", "fracao_ricochete", "altura_max_spawn", "carapacas_quebra"),
                    List.of("fracao_ricochete"),
                    List.of("investida", "mordida"),
                    List.of("carapaca"))),
            Map.entry("lagarto_de_fuligem", new Declaracao(List.of("xp", "raio_lava", "luz_max_spawn"), List.of(), List.of("mordida"), List.of())),
            Map.entry("cao_mecanico", new Declaracao(List.of("xp"), List.of(), List.of("mordida", "bote"), List.of())),
            Map.entry("ave_de_fole", new Declaracao(List.of("xp", "altura_voo"), List.of(), List.of("rajada"), List.of())),
            // Tier 2 (PLAN-0028)
            Map.entry("tecelao_de_cabos", new Declaracao(List.of("xp", "cabo_lentidao_ticks", "cabo_lentidao_nivel", "altura_max_spawn"),
                    List.of(), List.of("cabo", "mordida"), List.of())),
            Map.entry("operario_de_forja", new Declaracao(List.of("xp", "fracao_ricochete", "escudo_desativado", "placas_quebra_porta", "chance_atirador"),
                    List.of("fracao_ricochete", "chance_atirador"), List.of("martelada", "empurrao"), List.of("porta"))),
            Map.entry("atirador_de_rebites", new Declaracao(List.of("xp", "tiro_travar_aviso", "distancia_preferida", "distancia_recuo"),
                    List.of(), List.of("tiro", "coronhada"), List.of())),
            Map.entry("zangao_de_latao", new Declaracao(List.of("xp", "altura_voo", "distancia_voo"), List.of(), List.of("ferroada", "zumbido"), List.of())),
            Map.entry("verme_broca", new Declaracao(List.of("xp", "fracao_enterrado", "ticks_exposto", "escudo_desativado", "altura_max_spawn"),
                    List.of("fracao_enterrado"), List.of("emergir", "chicote"), List.of())),
            Map.entry("sapo_alambique", new Declaracao(List.of("xp", "cuspe_veneno_ticks", "cuspe_veneno_nivel", "raio_agua"),
                    List.of(), List.of("cuspe", "cabecada"), List.of("alambique"))),
            Map.entry("piranha_de_rebite", new Declaracao(List.of("xp", "ticks_seco", "profundidade_min"),
                    List.of(), List.of("mordida", "investida"), List.of())),
            Map.entry("enguia_de_bobina", new Declaracao(List.of("xp", "ticks_seco", "profundidade_min"),
                    List.of(), List.of("descarga", "mordida"), List.of())),
            Map.entry("sanguessuga_de_fole", new Declaracao(List.of("xp", "ar_drenado", "ticks_seco", "profundidade_min"),
                    List.of(), List.of("ventosa", "mordida"), List.of())),
            Map.entry("caranguejo_escafandro", new Declaracao(List.of("xp", "fracao_ricochete", "escudo_desativado", "pinca_lentidao_ticks", "pinca_lentidao_nivel", "placas_quebra_carapaca", "profundidade_min"),
                    List.of("fracao_ricochete"), List.of("pinca", "estocada"), List.of("carapaca"))),
            // Chefão 4 do tier 2 (PLAN-0034)
            Map.entry("leviata", new Declaracao(
                    List.of("escudo_desativado", "fracao_ricochete", "terra_max", "ticks_seco", "velocidade_terra", "agua_recuperacao_fator",
                            "bote_velocidade", "bote_sem_barbatana", "chicote_recuperacao_sem_barbatana", "chicote_puxao", "jato_empurrao",
                            "nuvem_raio", "nuvem_duracao", "nuvem_lentidao_ticks", "nuvem_lentidao_nivel",
                            "barbatanas_quebra", "bolsas_quebra", "bexiga_primeira_morte"),
                    List.of("fracao_ricochete", "agua_recuperacao_fator"),
                    List.of("bote", "chicote", "jato", "mergulho", "nuvem_de_gas"),
                    List.of("barbatana", "bolsa_de_gas"),
                    List.of("escudo_desativado", "ticks_seco", "nuvem_duracao", "nuvem_lentidao_ticks", "nuvem_lentidao_nivel")).comChefe()));
    /** Os ataques que o código de uma criatura dispara pelo nome (vazio se ela não existe): o Guia confere os avisos por aqui. */
    public static List<String> ataquesDeclarados(String criatura) {
        var d = CRIATURAS.get(criatura);
        return d == null ? List.of() : d.ataques();
    }

    /** Teto de {@code bussola_raio}: custo da busca no servidor, não balanceamento (PLAN-0014, rodada 1). */
    static final double BUSSOLA_RAIO_MAX = 3200;

    public record Parte(double vida, int dureza, boolean exigeLamina, int estagios) {}

    public record Criatura(double vida, double velocidade, int pausaEntreAtaques, Map<String, RegistroAtaque> ataques,
                           List<Regras.Opcao> escolha, Map<String, Parte> partes, Map<String, Double> numeros) {
        public double numero(String campo) {
            Double v = numeros.get(campo);
            if (v == null) {
                throw new IllegalStateException("campo não declarado em DadosMonstro.CRIATURAS: " + campo);
            }
            return v;
        }
    }

    private static volatile Map<String, Criatura> atuais = Map.of();

    public DadosMonstro() {
        super(new Gson(), PASTA);
    }

    public static Optional<Criatura> de(String criatura) {
        return Optional.ofNullable(atuais.get(criatura));
    }

    @Override
    public void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        Map<String, Criatura> novos = new HashMap<>(atuais);
        // Arquivo inválido mantém o anterior; arquivo que sumiu leva a criatura junto (ela para de agir, como diz o log).
        novos.keySet().removeIf(c -> !arquivos.containsKey(ResourceLocation.fromNamespaceAndPath("vaporescama", c)));
        arquivos.forEach((id, json) -> {
            if (!id.getNamespace().equals("vaporescama")) {
                return;
            }
            try {
                Criatura c = ler(id.getPath(), LeitorJson.de(json));
                exigirDoCodigo(id.getPath(), c);
                novos.put(id.getPath(), c);
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/{}/{}.json: {}", PASTA, id.getPath(), e.getMessage());
            }
        });
        for (String c : ausentes(arquivos.keySet())) {
            LOGGER.error("Vapor & Escama: falta data/vaporescama/{}/{}.json; a criatura não age", PASTA, c);
        }
        atuais = Map.copyOf(novos);
    }

    /** Criaturas esperadas pelo código sem arquivo entre os carregados. */
    static List<String> ausentes(java.util.Set<ResourceLocation> arquivos) {
        return CRIATURAS.keySet().stream().sorted()
                .filter(c -> !arquivos.contains(ResourceLocation.fromNamespaceAndPath("vaporescama", c))).toList();
    }

    /** Volta a vazio ao parar o servidor: o próximo mundo carrega os seus. */
    public static void limpar() {
        atuais = Map.of();
    }

    /** Ataques e partes que a classe Java da criatura chama pelo nome. */
    static void exigirDoCodigo(String criatura, Criatura c) {
        Declaracao decl = CRIATURAS.get(criatura);
        for (String a : decl.ataques()) {
            if (!c.ataques().containsKey(a)) {
                throw new IllegalArgumentException("campo 'ataques." + a + "' faltando (obrigatório para " + criatura + ")");
            }
        }
        for (String p : decl.partes()) {
            if (!c.partes().containsKey(p)) {
                throw new IllegalArgumentException("campo 'partes." + p + "' faltando (obrigatória para " + criatura + ")");
            }
        }
    }

    public static Criatura ler(String criatura, JsonObject json) {
        return ler(criatura, new LeitorJson(json));
    }

    static Criatura ler(String criatura, LeitorJson json) {
        Declaracao decl = CRIATURAS.get(criatura);
        if (decl == null) {
            throw new IllegalArgumentException("criatura desconhecida: '" + criatura + "' (nenhuma classe a lê; conhecidas: "
                    + new java.util.TreeSet<>(CRIATURAS.keySet()) + ")");
        }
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
        for (String campo : decl.numeros()) {
            numeros.put(campo, decl.fracoes().contains(campo) ? json.fracao(campo)
                    : decl.ticks().contains(campo) ? json.inteiro(campo, 0) : json.numero(campo));
        }
        if (numeros.containsKey("bussola_raio") && numeros.get("bussola_raio") > BUSSOLA_RAIO_MAX) {
            throw json.erro("bussola_raio", "no máximo " + (int) BUSSOLA_RAIO_MAX + " blocos (cada busca da bússola confere as células do covil no raio)");
        }
        // A base de monstro lê estes dois só quando o caso existe (golpe pesado contra escudo; parte com dureza): exigidos
        // aqui para um JSON que liga o caso não derrubar o tick.
        if (ataques.values().stream().anyMatch(RegistroAtaque::pesado) && !numeros.containsKey("escudo_desativado")) {
            throw new IllegalArgumentException("campo 'escudo_desativado' faltando (há ataque pesado; declare-o em DadosMonstro.CRIATURAS)");
        }
        if (partes.values().stream().anyMatch(p -> p.dureza() > 0) && !numeros.containsKey("fracao_ricochete")) {
            throw new IllegalArgumentException("campo 'fracao_ricochete' faltando (há parte com dureza; declare-o em DadosMonstro.CRIATURAS)");
        }
        return new Criatura(json.numero("vida"), json.numero("velocidade"), json.inteiro("pausa_entre_ataques", 0),
                Map.copyOf(ataques), List.copyOf(escolha), Map.copyOf(partes), Map.copyOf(numeros));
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
