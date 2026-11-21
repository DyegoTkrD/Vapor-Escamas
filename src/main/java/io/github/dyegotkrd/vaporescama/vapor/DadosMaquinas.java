package io.github.dyegotkrd.vaporescama.vapor;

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
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Números das máquinas, em {@code data/vaporescama/maquina/<máquina>.json} (Regras Invioláveis, regra 2), lidos
 * tipados e validados na carga: um record por máquina, cada campo com a sua faixa (PLAN-0005). Recarrega com /reload.
 * Arquivo inválido: erro no log com arquivo e caminho do campo, e a máquina mantém o valor anterior; sem anterior,
 * fica inerte. Nunca valor padrão em silêncio.
 */
public final class DadosMaquinas extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** Dados de uma máquina. O nome do JSON fica em {@code BlocoVapor.maquina()}. */
    public interface Maquina {
        double volume();
    }

    /** Máquina que trabalha numa faixa de pressão. */
    public interface ComFaixa extends Maquina {
        FaixaTrabalho faixa();
    }

    /**
     * {@code teto}: pressão acima da qual a rede vaza {@code vazamento} do excesso por tick e, depois de
     * {@code ticksEstouro} ticks seguidos, um tubo de menor teto estoura (PLAN-0022). O perk do Engenheiro não vale aqui.
     */
    public record Tubo(double volume, double teto, double vazamento, int ticksEstouro) implements Maquina {}

    /**
     * Redutor de pressão (PLAN-0022): fora da rede, sem volume. {@code saida}: pressão até onde enche a rede da frente;
     * {@code vazao}: vapor por tick; {@code intervalo}: ticks entre passagens.
     */
    public record Redutor(double saida, double vazao, int intervalo) implements Maquina {
        @Override
        public double volume() {
            return 0;
        }
    }

    /** Só volume: amortece a pressão da rede (PLAN-0006). */
    public record Tanque(double volume) implements Maquina {}

    /**
     * {@code escala}: pressão que põe o ponteiro no fim; {@code intervalo}: ticks entre leituras; {@code faixaBaixa} e
     * {@code faixaAlta}: limites da leitura em faixa de quem não vê o número (PLAN-0011).
     */
    public record Manometro(double volume, double escala, int intervalo, double faixaBaixa, double faixaAlta) implements Maquina {}

    /** {@code limite}: pressão acima da qual alivia; {@code intervalo}: ticks entre aberturas. */
    public record Valvula(double volume, double limite, int intervalo) implements Maquina {}

    /** Máquina de processo (entrada → receita → saída): consome vapor por tick, mais acima da faixa. */
    public interface Processo extends ComFaixa {
        double consumo();

        double fatorVazamento();
    }

    public record Caldeira(double volume, FaixaTrabalho faixa, double aquecimento, double resfriamento, double calorMaximo,
                           double producao, double potenciaExplosao, int glandulasEstouro) implements ComFaixa {}

    /** {@code tier} (padrão 1; o médio do PLAN-0022 é 2): o maior {@code tier_minimo} de receita que ele faz (PLAN-0032). */
    public record Triturador(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, int tier) implements Processo {}

    /** {@code fatorVelocidade}: a receita de fundição leva o tempo dela dividido por isto. */
    public record Fornalha(double volume, FaixaTrabalho faixa, double consumo, double fatorVelocidade, double fatorVazamento)
            implements Processo {}

    /**
     * Bancada de Dissecação (PLAN-0007): {@code tier} é o maior {@code tier_minimo} de receita que ela faz;
     * {@code tanque}: mB do tanque de saída do fluido da receita (PLAN-0030; 0 = sem tanque, a do tier 1).
     */
    public record Bancada(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, int tier, int tanque)
            implements Processo {}

    /**
     * Estação de equipamento (PLAN-0009): várias entradas, uma saída, {@code duracao} ticks por peça divididos pelo
     * fator da pressão ({@link FaixaTrabalho#fatorPressao}), que chega a {@code fatorMaximo} na máxima da faixa.
     */
    public interface Estacao extends Processo {
        int duracao();

        double fatorMaximo();
    }

    /** Montadora a vapor (PLAN-0009). */
    public record Montadora(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, double fatorMaximo)
            implements Estacao {}

    /** Bancada de ajuste (PLAN-0009). */
    public record Ajuste(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, double fatorMaximo)
            implements Estacao {}

    /** Forja a vapor (PLAN-0041): molde + lingotes → parte de arma. */
    public record Forja(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, double fatorMaximo)
            implements Estacao {}

    public record Conversor(double volume, FaixaTrabalho faixa, double consumo, double fePorVapor, int fePorTick, int bufferFe,
                            double fatorVazamento) implements ComFaixa {}

    /** Tanque de fluido (PLAN-0026): fora da rede de vapor; {@code capacidade} em mB. */
    public record TanqueFluido(int capacidade) implements Maquina {
        @Override
        public double volume() {
            return 0;
        }
    }

    /**
     * Bomba a vapor (PLAN-0026): a cada {@code intervalo} ticks move até {@code vazao × intervalo} mB da origem para os
     * destinos a até {@code alcance} tubos de fluido; gasta {@code consumo × intervalo} de vapor quando move.
     */
    public record Bomba(double volume, FaixaTrabalho faixa, double consumo, int vazao, int intervalo, int alcance, double fatorVazamento)
            implements ComFaixa {}

    /** Lavadora de minério (PLAN-0026): processo com tanque interno de {@code tanque} mB. */
    public record Lavadora(double volume, FaixaTrabalho faixa, double consumo, int duracao, double fatorVazamento, int tanque)
            implements Processo {}

    /**
     * Extrator dos tubos de item (PLAN-0027): a cada {@code intervalo} ticks (divididos pelo fator da pressão, até
     * {@code fatorMaximo} na máxima) tira até {@code itensPorVez} itens e gasta {@code consumo} por entrega feita; a rota
     * passa por até {@code alcance} tubos e é refeita a cada {@code recalculo} ticks.
     */
    public record Extrator(double volume, FaixaTrabalho faixa, double consumo, int intervalo, int itensPorVez, double fatorMaximo,
                           double fatorVazamento, int alcance, int recalculo) implements Processo {}

    /**
     * Torreta de rebites (PLAN-0040): a cada {@code intervalo} ticks, atira {@code dano} no vivo hostil mais perto até
     * {@code alcance}, gastando {@code consumoTiro} de vapor (× {@code fatorVazamento} acima da faixa). Em chefão não tira
     * vida: soma {@code dano × tombo} ao acúmulo de tombo, que só um golpe de jogador dispara.
     */
    public record Torreta(double volume, FaixaTrabalho faixa, int intervalo, double dano, double alcance, double tombo,
                          double consumoTiro, double fatorVazamento) implements ComFaixa {}

    /** Leitor de cada máquina; a chave é o nome do arquivo. */
    static final Map<String, Function<LeitorJson, Maquina>> LEITORES = Map.ofEntries(
            Map.entry("tubo", DadosMaquinas::tubo),
            Map.entry("tubo_reforcado", DadosMaquinas::tubo),
            Map.entry("tanque_vapor", j -> new Tanque(j.numero("volume"))),
            Map.entry("manometro", DadosMaquinas::manometro),
            Map.entry("manometro_reforcado", DadosMaquinas::manometro),
            Map.entry("valvula", DadosMaquinas::valvula),
            Map.entry("valvula_reforcada", DadosMaquinas::valvula),
            Map.entry("redutor", j -> new Redutor(j.numero("saida"), j.numero("vazao"), j.inteiro("intervalo", 1))),
            Map.entry("caldeira", DadosMaquinas::caldeira),
            Map.entry("caldeira_media", DadosMaquinas::caldeira),
            Map.entry("triturador", DadosMaquinas::triturador),
            Map.entry("triturador_medio", DadosMaquinas::triturador),
            Map.entry("fornalha_vapor", DadosMaquinas::fornalha),
            Map.entry("fornalha_media", DadosMaquinas::fornalha),
            Map.entry("bancada", DadosMaquinas::bancada),
            Map.entry("bancada_de_dissecacao_media", DadosMaquinas::bancada),
            Map.entry("conversor", j -> new Conversor(j.numero("volume"), faixa(j), j.numero("consumo"), j.numero("fe_por_vapor"),
                    j.inteiro("fe_por_tick", 1), j.inteiro("buffer_fe", 1), j.numero("fator_vazamento", 1, Double.MAX_VALUE))),
            Map.entry("montadora", j -> new Montadora(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                    j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.numero("fator_maximo", 1, Double.MAX_VALUE))),
            Map.entry("tanque_fluido", j -> new TanqueFluido(j.inteiro("capacidade", 1))),
            Map.entry("bomba", j -> new Bomba(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("vazao", 1), j.inteiro("intervalo", 1),
                    j.inteiro("alcance", 1), j.numero("fator_vazamento", 1, Double.MAX_VALUE))),
            Map.entry("lavadora", j -> new Lavadora(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                    j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.inteiro("tanque", 1))),
            Map.entry("torreta_de_rebites", j -> new Torreta(j.numero("volume"), faixa(j), j.inteiro("intervalo", 1), j.numero("dano"),
                    j.positivo("alcance"), j.fracao("tombo"), j.numero("consumo_tiro"), j.numero("fator_vazamento", 1, Double.MAX_VALUE))),
            Map.entry("bancada_ajuste", j -> new Ajuste(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                    j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.numero("fator_maximo", 1, Double.MAX_VALUE))),
            Map.entry("extrator", j -> new Extrator(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("intervalo", 1),
                    j.inteiro("itens_por_vez", 1), j.numero("fator_maximo", 1, Double.MAX_VALUE), j.numero("fator_vazamento", 1, Double.MAX_VALUE),
                    j.inteiro("alcance", 1), j.inteiro("recalculo", 1))),
            Map.entry("forja_a_vapor", j -> new Forja(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                    j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.numero("fator_maximo", 1, Double.MAX_VALUE))));

    private static volatile Map<String, Maquina> atuais = Map.of();
    /** Muda a cada carga: quem guardou algo calculado dos dados (o volume das redes) sabe que precisa refazer. */
    private static volatile int versao;

    public DadosMaquinas() {
        super(new Gson(), "maquina");
    }

    /** Dados da máquina, ou vazio se o JSON dela nunca carregou sem erro. */
    public static Optional<Maquina> de(String maquina) {
        return Optional.ofNullable(atuais.get(maquina));
    }

    /** Dados tipados da máquina; vazio se nunca carregou ou se o nome não é desse tipo. */
    public static <D extends Maquina> Optional<D> de(String maquina, Class<D> tipo) {
        return de(maquina).filter(tipo::isInstance).map(tipo::cast);
    }

    /** Volta a vazio ao parar o servidor: o próximo mundo carrega os seus. */
    public static void limpar() {
        atuais = Map.of();
        versao++;
    }

    public static int versao() {
        return versao;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        carregar(arquivos);
    }

    /** Carga dos arquivos {@code data/<ns>/maquina/*.json} já lidos; o /reload passa por aqui. */
    public static void carregar(Map<ResourceLocation, JsonElement> arquivos) {
        Map<String, Maquina> novos = new HashMap<>(atuais);
        for (String maquina : LEITORES.keySet()) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("vaporescama", maquina);
            JsonElement json = arquivos.get(id);
            if (json == null) {
                LOGGER.error("Vapor & Escama: falta data/vaporescama/maquina/{}.json", maquina);
                continue;
            }
            try {
                novos.put(maquina, ler(maquina, json));
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/maquina/{}.json: {}", maquina, e.getMessage());
            }
        }
        atuais = Map.copyOf(novos);
        versao++;
    }

    static Maquina ler(String maquina, JsonElement json) {
        return LEITORES.get(maquina).apply(LeitorJson.de(json));
    }

    /** {@code glandulas_estouro}: quantos núcleos o estouro devolve; o item é do bloco (glândula ou coração, PLAN-0022). */
    private static Caldeira caldeira(LeitorJson j) {
        return new Caldeira(j.numero("volume"), faixa(j), j.numero("aquecimento"), j.numero("resfriamento"),
                j.positivo("calor_maximo"), j.numero("producao"), j.numero("potencia_explosao"), j.inteiro("glandulas_estouro", 0));
    }

    private static Bancada bancada(LeitorJson j) {
        return new Bancada(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.inteiro("tier", 1), j.inteiro("tanque", 0));
    }

    private static Triturador triturador(LeitorJson j) {
        return new Triturador(j.numero("volume"), faixa(j), j.numero("consumo"), j.inteiro("duracao", 1),
                j.numero("fator_vazamento", 1, Double.MAX_VALUE), j.tem("tier") ? j.inteiro("tier", 1) : 1);
    }

    private static Fornalha fornalha(LeitorJson j) {
        return new Fornalha(j.numero("volume"), faixa(j), j.numero("consumo"), j.positivo("fator_velocidade"),
                j.numero("fator_vazamento", 1, Double.MAX_VALUE));
    }

    private static Manometro manometro(LeitorJson j) {
        double baixa = j.numero("faixa_baixa"), alta = j.numero("faixa_alta");
        if (baixa >= alta) {
            throw j.erro("faixa_alta", "precisa ser maior que faixa_baixa (" + baixa + ")");
        }
        return new Manometro(j.numero("volume"), j.positivo("escala"), j.inteiro("intervalo", 1), baixa, alta);
    }

    private static Valvula valvula(LeitorJson j) {
        return new Valvula(j.numero("volume"), j.numero("limite"), j.inteiro("intervalo", 1));
    }

    private static Tubo tubo(LeitorJson j) {
        return new Tubo(j.numero("volume"), j.numero("teto"), j.fracao("vazamento"), j.inteiro("ticks_estouro", 1));
    }

    private static FaixaTrabalho faixa(LeitorJson j) {
        LeitorJson f = j.objeto("faixa");
        double minima = f.numero("minima"), maxima = f.numero("maxima"), estouro = f.numero("estouro");
        if (!(minima <= maxima && maxima <= estouro)) {
            throw j.erro("faixa", "precisa de mínima ≤ máxima ≤ estouro");
        }
        return new FaixaTrabalho(minima, maxima, estouro);
    }
}
