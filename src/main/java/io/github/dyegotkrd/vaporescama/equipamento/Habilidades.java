package io.github.dyegotkrd.vaporescama.equipamento;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.Dynamic;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.LeitorJson;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.slf4j.Logger;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * Habilidades de uma peça (PLAN-0009): campo {@code habilidades} dos data maps de equipamento, parte e reforço, um
 * mapa nome → parâmetros. Nome desconhecido, parâmetro desconhecido, faltando ou fora da faixa: erro na carga, com o
 * campo. Os números são dado (regra 2); o efeito de cada habilidade é código (o evento dela).
 * Juntar duas peças soma o parâmetro, menos os fatores, que multiplicam.
 */
public record Habilidades(Map<String, Map<String, Double>> mapa) {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final Habilidades NENHUMA = new Habilidades(Map.of());

    /** {@code padrao} nulo: obrigatório. {@code produto}: fator, que multiplica ao juntar (neutro 1); o resto soma (neutro 0). */
    record Param(double min, double max, Double padrao, boolean produto) {}

    /** As habilidades e os parâmetros de cada uma: as do tier 1 e, do PLAN-0029, as da água (atributos do jogo base). */
    static final Map<String, Map<String, Param>> TIPOS = Map.of(
            "incendiar", Map.of("segundos", new Param(0, 600, null, false)),
            "atordoar", Map.of("fator", new Param(0, 100, null, true)),
            "protecao_termica", Map.of("reducao", new Param(0, 1, null, false)),
            "apaga_fogo", Map.of(),
            "folego", Map.of("fator_custo", new Param(0, 100, 1.0, true), "fator_regen", new Param(0, 100, 1.0, true)),
            "nado", Map.of("eficiencia", new Param(0, 1, null, false)),
            "folego_agua", Map.of("bonus", new Param(0, 100, null, false)));

    public static final Codec<Habilidades> CODEC = Codec.unboundedMap(Codec.STRING, Codec.unboundedMap(Codec.STRING, Codec.PASSTHROUGH))
            .comapFlatMap(Habilidades::validar, h -> {
                Map<String, Map<String, Dynamic<?>>> saida = new HashMap<>();
                h.mapa.forEach((n, ps) -> {
                    Map<String, Dynamic<?>> m = new HashMap<>();
                    ps.forEach((p, v) -> m.put(p, new Dynamic<>(com.mojang.serialization.JsonOps.INSTANCE, new com.google.gson.JsonPrimitive(v))));
                    saida.put(n, m);
                });
                return saida;
            });

    private static DataResult<Habilidades> validar(Map<String, Map<String, Dynamic<?>>> lido) {
        Map<String, Map<String, Double>> mapa = new TreeMap<>();
        for (var h : lido.entrySet()) {
            Map<String, Param> params = TIPOS.get(h.getKey());
            if (params == null) {
                return DataResult.error(() -> "campo '" + h.getKey() + "': habilidade desconhecida (conhecidas: " + new TreeMap<>(TIPOS).keySet() + ")");
            }
            for (String p : h.getValue().keySet()) {
                if (!params.containsKey(p)) {
                    return DataResult.error(() -> "campo '" + h.getKey() + "." + p + "': parâmetro desconhecido (conhecidos: " + params.keySet() + ")");
                }
            }
            Map<String, Double> valores = new TreeMap<>();
            for (var p : params.entrySet()) {
                String campo = h.getKey() + "." + p.getKey();
                Dynamic<?> v = h.getValue().get(p.getKey());
                double valor;
                if (v == null) {
                    if (p.getValue().padrao() == null) {
                        return DataResult.error(() -> "campo '" + campo + "' faltando");
                    }
                    valor = p.getValue().padrao();
                } else {
                    var n = v.asNumber();
                    if (n.error().isPresent()) {
                        return DataResult.error(() -> "campo '" + campo + "': " + n.error().get().message());
                    }
                    valor = n.getOrThrow().doubleValue();
                }
                if (valor < p.getValue().min() || valor > p.getValue().max()) {
                    double v2 = valor;
                    return DataResult.error(() -> "campo '" + campo + "' fora da faixa [" + p.getValue().min() + ", " + p.getValue().max() + "]: " + v2);
                }
                valores.put(p.getKey(), valor);
            }
            mapa.put(h.getKey(), Map.copyOf(valores));
        }
        return DataResult.success(new Habilidades(Map.copyOf(mapa)));
    }

    public boolean tem(String habilidade) {
        return mapa.containsKey(habilidade);
    }

    /** Parâmetro da habilidade; sem a habilidade, o neutro (1 para fator, 0 para o resto). */
    public double valor(String habilidade, String parametro) {
        Map<String, Double> ps = mapa.get(habilidade);
        if (ps != null && ps.containsKey(parametro)) {
            return ps.get(parametro);
        }
        return TIPOS.get(habilidade).get(parametro).produto() ? 1 : 0;
    }

    /** As duas juntas: mesma habilidade nas duas soma o parâmetro (fator multiplica). */
    public Habilidades mais(Habilidades outra) {
        if (outra.mapa.isEmpty()) {
            return this;
        }
        if (mapa.isEmpty()) {
            return outra;
        }
        Map<String, Map<String, Double>> soma = new TreeMap<>(mapa);
        outra.mapa.forEach((nome, ps) -> soma.merge(nome, ps, (a, b) -> {
            Map<String, Double> m = new LinkedHashMap<>(a);
            b.forEach((p, v) -> m.merge(p, v, (x, y) -> TIPOS.get(nome).get(p).produto() ? x * y : x + y));
            return Map.copyOf(m);
        }));
        return new Habilidades(Map.copyOf(soma));
    }

    // ------------------------------------------------------------ efeitos

    /** {@code incendiar}: golpe corpo a corpo de jogador com arma que tem a habilidade põe fogo no alvo. */
    public static void aoCausarDano(LivingDamageEvent.Post event) {
        // O tiro (direto = jogador) não é golpe corpo a corpo: a lâmina da principal não acende a bala (revisão do PLAN-0032)
        if (event.getSource().getEntity() instanceof Player p && event.getSource().getDirectEntity() == p && !ArmaDeFogo.ehBala(event.getSource())) {
            double segundos = Equipamento.de(p.getMainHandItem()).map(e -> e.habilidades().valor("incendiar", "segundos")).orElse(0.0);
            if (segundos > 0) {
                event.getEntity().igniteForSeconds((float) segundos);
            }
        }
    }

    /** Dano do jato de vapor (PLAN-0009): {@code data/vaporescama/damage_type/vapor.json}. */
    public static final ResourceKey<DamageType> VAPOR = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "vapor"));
    /** Fogo e vapor: o que {@code protecao_termica} reduz. */
    public static final TagKey<DamageType> TERMICO = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "termico"));

    /** Teto da soma de {@code protecao_termica.reducao} das peças vestidas, de {@code combate/habilidades.json}; sem o arquivo, 0. */
    private static volatile double tetoProtecao;
    /** Tetos da soma de {@code nado.eficiencia} e de {@code folego_agua.bonus} nas peças vestidas; sem o arquivo, 0 (desligadas). */
    private static volatile double tetoNado, tetoFolegoAgua;
    /** Piso e teto de cada fator combinado de {@code folego} (custo, recuperação); sem o arquivo, sem limite. */
    private static volatile double pisoFolego = 0, tetoFolego = Double.MAX_VALUE;

    public static double pisoFolego() {
        return pisoFolego;
    }

    public static double tetoFolego() {
        return tetoFolego;
    }

    /** O fator combinado de {@code folego} entre o piso e o teto de {@code combate/habilidades.json}. */
    public static double limitarFolego(double fator) {
        return limitarFolego(fator, pisoFolego, tetoFolego);
    }

    /** O mesmo, com piso e teto dados (Java puro, para o JUnit). */
    public static double limitarFolego(double fator, double piso, double teto) {
        return Math.min(Math.max(fator, piso), teto);
    }

    /** Soma de um parâmetro de habilidade nas peças vestidas (o fator multiplica, o resto soma). */
    public static double vestido(LivingEntity quem, String habilidade, String parametro) {
        return vestidas(quem).valor(habilidade, parametro);
    }

    /** As habilidades das peças vestidas, juntas. */
    public static Habilidades vestidas(LivingEntity quem) {
        Habilidades h = NENHUMA;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.isArmor()) {
                h = h.mais(Equipamento.de(quem.getItemBySlot(slot)).map(Equipamento::habilidades).orElse(NENHUMA));
            }
        }
        return h;
    }

    /**
     * {@code apaga_fogo} (TASK-0131): quem veste não fica em chamas. No início do tick do jogador, antes do dano de fogo
     * e da chama na tela, o fogo aplicado se apaga. Roda nos dois lados (o cliente também acende o fogo localmente).
     */
    public static void aoTickJogador(PlayerTickEvent.Pre event) {
        Player p = event.getEntity();
        if (p.getRemainingFireTicks() > 0 && vestidas(p).tem("apaga_fogo")) {
            p.clearFire();
        }
    }

    /** {@code protecao_termica}: dano térmico (fogo, vapor) reduzido pela soma das peças vestidas, até o teto do JSON. */
    public static void aoReceberDano(LivingIncomingDamageEvent event) {
        if (event.getSource().is(TERMICO)) {
            double reducao = Math.min(vestido(event.getEntity(), "protecao_termica", "reducao"), tetoProtecao);
            if (reducao > 0) {
                event.setAmount((float) (event.getAmount() * (1 - reducao)));
            }
        }
    }

    /** A soma das peças cortada no teto do JSON (Java puro, para o JUnit). */
    public static double comTeto(double soma, double teto) {
        return Math.min(soma, teto);
    }

    private static final ResourceLocation NADO = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "nado");
    private static final ResourceLocation FOLEGO_AGUA = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "folego_agua");

    /**
     * {@code nado} e {@code folego_agua} (PLAN-0029): a soma das peças vestidas, até o teto, vira um modificador do
     * jogador nos atributos que o jogo base já aplica: {@code water_movement_efficiency} (o de Passos Profundos) e
     * {@code oxygen_bonus} (o de Respiração: com bônus n, o ar só é gasto 1 vez em n + 1). Refeito a cada troca de peça
     * de armadura, inclusive a primeira depois de entrar no mundo.
     * shortcut: /reload que muda o reforço ou o teto só vale na próxima troca de peça; refazer no DataMapsUpdatedEvent se incomodar.
     */
    public static void aoTrocarEquipamento(net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent event) {
        if (event.getSlot().isArmor() && event.getEntity() instanceof Player p && !p.level().isClientSide()) {
            aplicarAgua(p);
        }
    }

    public static void aplicarAgua(LivingEntity quem) {
        modificar(quem, net.minecraft.world.entity.ai.attributes.Attributes.WATER_MOVEMENT_EFFICIENCY, NADO, comTeto(vestido(quem, "nado", "eficiencia"), tetoNado));
        modificar(quem, net.minecraft.world.entity.ai.attributes.Attributes.OXYGEN_BONUS, FOLEGO_AGUA, comTeto(vestido(quem, "folego_agua", "bonus"), tetoFolegoAgua));
    }

    private static void modificar(LivingEntity quem, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> atributo, ResourceLocation id, double valor) {
        var instancia = quem.getAttribute(atributo);
        if (instancia == null) {
            return;
        }
        instancia.removeModifier(id);
        if (valor > 0) {
            instancia.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(id, valor,
                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
        }
    }

    public static void limpar() {
        tetoProtecao = 0;
        tetoNado = 0;
        tetoFolegoAgua = 0;
        pisoFolego = 0;
        tetoFolego = Double.MAX_VALUE;
    }

    public static final class Dados extends SimpleJsonResourceReloadListener {
        public Dados() {
            super(new Gson(), "combate");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
            JsonElement json = arquivos.get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "habilidades"));
            if (json == null) {
                LOGGER.error("Vapor & Escama: data/vaporescama/combate/habilidades.json não encontrado; proteção térmica desligada");
                limpar();
                return;
            }
            try {
                LeitorJson l = LeitorJson.de(json);
                double teto = l.numero("protecao_termica_teto", 0, 1);
                double piso = l.numero("folego_fator_piso", 0, 1), tetoF = l.numero("folego_fator_teto", 1, 100);
                double nado = l.numero("nado_teto", 0, 1), folegoAgua = l.numero("folego_agua_teto", 0, 100);
                tetoProtecao = teto;
                tetoNado = nado;
                tetoFolegoAgua = folegoAgua;
                pisoFolego = piso;
                tetoFolego = tetoF;
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/combate/habilidades.json: {}", e.getMessage());
            }
        }
    }
}
