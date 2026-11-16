package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.LeitorJson;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.slf4j.Logger;

import java.util.HashMap;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Números do RPG (regra 2), de {@code data/vaporescama/rpg/}: {@code progressao.json} (curva, XP por tipo, teto da
 * secundária) e {@code classe/<id>.json} (degraus de cada perk). Recarrega com /reload; carga com erro diz o arquivo e o
 * campo e mantém o anterior, como {@code Esquiva.Dados}.
 */
public final class DadosRpg extends SimpleJsonResourceReloadListener {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String PROGRESSAO = "progressao", CLASSE = "classe/";

    /**
     * {@code parteFatorPorJogador} e {@code partePiso}: XP de parte em grupo (PLAN-0017), ver
     * {@link io.github.dyegotkrd.vaporescama.combate.Regras#repartirParte}.
     */
    public record Regras(Progressao progressao, Map<String, Integer> xpPorTipo, int tetoSecundaria, Map<String, Perks.Classe> classes,
                         double parteFatorPorJogador, double partePiso) {
        public Map<String, Double> perks(int nivel, String principal, String secundaria) {
            return Perks.ativos(nivel, principal, secundaria, tetoSecundaria, classes);
        }
    }

    private static volatile Regras atuais;

    public DadosRpg() {
        super(new Gson(), "rpg");
    }

    /** Nulo sem carga válida (o erro está no log): ninguém ganha XP nem perk. */
    public static Regras regras() {
        return atuais;
    }

    public static void limpar() {
        atuais = null;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
        carregar(arquivos);
    }

    /** Público para os testes que trocam os números num lote próprio. */
    public static void carregar(Map<ResourceLocation, JsonElement> arquivos) {
        try {
            atuais = ler(arquivos);
        } catch (IllegalArgumentException e) {
            LOGGER.error("Vapor & Escama: {}{}", e.getMessage(), atuais == null ? "; RPG desligado" : "; valem os números anteriores");
        }
    }

    public static void definir(Regras regras) {
        atuais = regras;
    }

    public static Regras ler(Map<ResourceLocation, JsonElement> arquivos) {
        JsonElement prog = arquivos.get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, PROGRESSAO));
        if (prog == null) {
            throw new IllegalArgumentException(arquivo(PROGRESSAO) + " não encontrado");
        }
        Map<String, Perks.Classe> classes = new HashMap<>();
        arquivos.forEach((id, json) -> {
            if (id.getNamespace().equals(VaporEscama.MODID) && id.getPath().startsWith(CLASSE)) {
                classes.put(id.getPath().substring(CLASSE.length()), em(id.getPath(), json, DadosRpg::classe));
            }
        });
        return em(PROGRESSAO, prog, l -> {
            Progressao p;
            try {
                p = new Progressao(java.util.Arrays.stream(l.inteiros("curva", Progressao.MAXIMO, 0)).boxed().toList());
            } catch (IllegalArgumentException e) {
                throw e.getMessage().startsWith("campo") ? e : l.erro("curva", e.getMessage());
            }
            LeitorJson xp = l.objeto("xp_por_tipo");
            Map<String, Integer> porTipo = new HashMap<>();
            for (String tipo : Descobertas.TIPOS) {
                porTipo.put(tipo, xp.inteiro(tipo, 0));
            }
            for (String tipo : xp.chaves()) {
                if (!Descobertas.TIPOS.contains(tipo)) {
                    throw xp.erro(tipo, "tipo de descoberta desconhecido");
                }
            }
            int teto = l.inteiro("teto_secundaria", 1);
            if (teto > Progressao.MAXIMO) {
                throw l.erro("teto_secundaria", "passa do nível máximo " + Progressao.MAXIMO);
            }
            return new Regras(p, Map.copyOf(porTipo), teto, Map.copyOf(classes), l.numero("parte_fator_por_jogador"), l.fracao("parte_piso"));
        });
    }

    private static Perks.Classe classe(LeitorJson l) {
        LeitorJson perks = l.objeto("perks");
        Map<String, NavigableMap<Integer, Double>> saida = new HashMap<>();
        for (String perk : perks.chaves()) {
            if (!Perks.CONHECIDOS.contains(perk)) {
                throw perks.erro(perk, "perk desconhecido (conhecidos: " + String.join(", ", new java.util.TreeSet<>(Perks.CONHECIDOS)) + ")");
            }
            LeitorJson degraus = perks.objeto(perk);
            NavigableMap<Integer, Double> d = new TreeMap<>();
            for (String nivel : degraus.chaves()) {
                int n;
                try {
                    n = Integer.parseInt(nivel);
                } catch (NumberFormatException e) {
                    throw degraus.erro(nivel, "não é nível");
                }
                if (n < 1 || n > Progressao.MAXIMO) {
                    throw degraus.erro(nivel, "nível fora de 1 a " + Progressao.MAXIMO);
                }
                d.put(n, Perks.FRACOES.contains(perk) ? degraus.fracao(nivel) : degraus.numero(nivel));
            }
            saida.put(perk, d);
        }
        return new Perks.Classe(saida);
    }

    private static <T> T em(String caminho, JsonElement json, Function<LeitorJson, T> ler) {
        try {
            return ler.apply(LeitorJson.de(json));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(arquivo(caminho) + ": " + e.getMessage(), e);
        }
    }

    private static String arquivo(String caminho) {
        return "data/" + VaporEscama.MODID + "/rpg/" + caminho + ".json";
    }
}
