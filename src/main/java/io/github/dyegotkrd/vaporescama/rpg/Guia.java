package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.JsonElement;
import io.github.dyegotkrd.vaporescama.LeitorJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Páginas do Guia do diário de campo (PLAN-0011): {@code assets/vaporescama/diario/guia.json}, na ordem do arquivo;
 * cada página abre com qualquer uma das chaves de {@code abre_com}, ou sempre, com a lista vazia. Texto em lang.
 */
public final class Guia {
    private Guia() {}

    public record Pagina(String id, List<String> abreCom) {}

    public static List<Pagina> abertas(List<Pagina> paginas, Set<String> chaves) {
        return paginas.stream().filter(p -> p.abreCom().isEmpty() || p.abreCom().stream().anyMatch(chaves::contains)).toList();
    }

    /** Erro com o caminho do campo, como os outros JSON do mod. */
    public static List<Pagina> ler(JsonElement json) {
        List<Pagina> saida = new ArrayList<>();
        var paginas = LeitorJson.de(json).lista("paginas");
        var brutas = json.getAsJsonObject().getAsJsonArray("paginas");
        for (int i = 0; i < paginas.size(); i++) {
            LeitorJson p = paginas.get(i);
            JsonElement lista = brutas.get(i).getAsJsonObject().get("abre_com");
            if (lista == null || !lista.isJsonArray()) {
                throw p.erro("abre_com", "precisa ser lista de chaves");
            }
            List<String> chaves = new ArrayList<>();
            lista.getAsJsonArray().forEach(c -> chaves.add(c.getAsString()));
            saida.add(new Pagina(p.texto("id"), List.copyOf(chaves)));
        }
        return List.copyOf(saida);
    }
}
