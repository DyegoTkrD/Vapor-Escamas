package io.github.dyegotkrd.vaporescama.rpg;

import com.google.gson.JsonElement;
import io.github.dyegotkrd.vaporescama.LeitorJson;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Páginas do Guia do diário de campo (PLAN-0011): {@code assets/vaporescama/diario/guia.json}, na ordem do arquivo;
 * cada página abre com qualquer uma das chaves de {@code abre_com}, ou sempre, com a lista vazia. Texto em lang.
 * PLAN-0021: cada página declara um {@code tipo} e os dados da gravura; o código desenha (como os livros da Mantle).
 * <ul>
 * <li>{@code maquina}: {@code item} em 3× e, se houver, a {@code receita} de mesa em grade</li>
 * <li>{@code estacao}: {@code item} em 3× e a {@code receita} da estação em linha (entrada → estação → saídas)</li>
 * <li>{@code fluxo}: os itens de {@code fluxo} em fila, com setas e vapor</li>
 * <li>{@code chefe}: a {@code imagem} (silhueta) e os pictogramas de {@code avisos}, ataques do {@code chefe}</li>
 * </ul>
 * Rodada 2 (pedidos do Dyego): {@code maquina} sem receita aceita {@code rotulos} (ícone + texto curto, até 4);
 * {@code estacao} aceita {@code mesa}, a receita de mesa da estação, desenhada no lugar do ícone grande; {@code chefe}
 * aceita {@code detalhe}, uma segunda gravura (104×48) embaixo do texto.
 */
public final class Guia {
    private Guia() {}

    public static final Set<String> TIPOS = Set.of("maquina", "estacao", "fluxo", "chefe");
    /** O fluxo desenha um item a cada 30 px na página de 138: cabem 5. */
    public static final int FLUXO_PASSO = 30, FLUXO_MAXIMO = 5;
    /** Rótulos em linhas de 18 px embaixo do ícone grande (que ocupa 58 dos 138): cabem 4. */
    public static final int ROTULOS_MAXIMO = 4;

    /** Um rótulo com ícone: o item e a chave do texto ({@code vaporescama.diario.rotulo.<chave>}). */
    public record Rotulo(String item, String chave) {}

    /** Ids como texto ({@code vaporescama:caldeira}); quem desenha resolve no registro e no {@code RecipeManager}. */
    public record Pagina(String id, List<String> abreCom, String tipo, Optional<String> item, Optional<String> receita,
                         List<String> fluxo, Optional<String> imagem, Optional<String> chefe, List<String> avisos,
                         Optional<String> mesa, List<Rotulo> rotulos, Optional<String> detalhe) {
        /** O ícone da página no índice: o item, ou o primeiro do fluxo. */
        public Optional<String> icone() {
            return item.or(() -> fluxo.stream().findFirst());
        }
    }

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
            var bruta = brutas.get(i).getAsJsonObject();
            List<String> abreCom = textos(p, bruta.get("abre_com"), "abre_com");
            String tipo = p.texto("tipo");
            if (!TIPOS.contains(tipo)) {
                throw p.erro("tipo", "desconhecido: '" + tipo + "' (aceitos: maquina, estacao, fluxo, chefe)");
            }
            Optional<String> item = opcional(p, "item"), receita = opcional(p, "receita"), imagem = opcional(p, "imagem"), chefe = opcional(p, "chefe");
            List<String> fluxo = p.tem("fluxo") ? textos(p, bruta.get("fluxo"), "fluxo") : List.of();
            if (item.isEmpty() && fluxo.isEmpty() && imagem.isEmpty()) {
                throw new IllegalArgumentException("paginas[" + i + "]: precisa de item, fluxo ou imagem");
            }
            List<String> avisos = List.of();
            switch (tipo) {
                case "maquina" -> p.texto("item");
                case "estacao" -> {
                    p.texto("item");
                    p.texto("receita");
                }
                case "fluxo" -> {
                    if (fluxo.size() < 2 || fluxo.size() > FLUXO_MAXIMO) {
                        throw p.erro("fluxo", "precisa de 2 a " + FLUXO_MAXIMO + " itens, tem " + fluxo.size());
                    }
                }
                default -> { // chefe
                    p.texto("imagem");
                    var ataques = DadosMonstro.ataquesDeclarados(p.texto("chefe"));
                    if (ataques.isEmpty()) {
                        throw p.erro("chefe", "desconhecido: '" + chefe.get() + "'");
                    }
                    avisos = textos(p, bruta.get("avisos"), "avisos");
                    for (int a = 0; a < avisos.size(); a++) {
                        if (!ataques.contains(avisos.get(a))) {
                            throw p.erro("avisos[" + a + "]", "'" + avisos.get(a) + "' não é ataque do " + chefe.get() + " (há: " + String.join(", ", ataques) + ")");
                        }
                    }
                }
            }
            Optional<String> mesa = opcional(p, "mesa"), detalhe = opcional(p, "detalhe");
            so(p, mesa.isPresent(), "mesa", tipo, "estacao");
            so(p, detalhe.isPresent(), "detalhe", tipo, "chefe");
            List<Rotulo> rotulos = new ArrayList<>();
            if (p.tem("rotulos")) {
                so(p, true, "rotulos", tipo, "maquina");
                if (receita.isPresent()) {
                    throw p.erro("rotulos", "não cabem com a receita: use um ou outro");
                }
                for (LeitorJson r : p.lista("rotulos")) {
                    rotulos.add(new Rotulo(r.texto("item"), r.texto("chave")));
                }
                if (rotulos.isEmpty() || rotulos.size() > ROTULOS_MAXIMO) {
                    throw p.erro("rotulos", "precisa de 1 a " + ROTULOS_MAXIMO + " rótulos, tem " + rotulos.size());
                }
            }
            saida.add(new Pagina(p.texto("id"), abreCom, tipo, item, receita, fluxo, imagem, chefe, avisos, mesa, List.copyOf(rotulos), detalhe));
        }
        return List.copyOf(saida);
    }

    /** Campo que só um tipo de página desenha: em outro tipo, é erro (o desenho o ignoraria em silêncio). */
    private static void so(LeitorJson p, boolean tem, String campo, String tipo, String aceito) {
        if (tem && !tipo.equals(aceito)) {
            throw p.erro(campo, "só vale no tipo " + aceito + ", não em " + tipo);
        }
    }

    private static Optional<String> opcional(LeitorJson p, String campo) {
        return p.tem(campo) ? Optional.of(p.texto(campo)) : Optional.empty();
    }

    private static List<String> textos(LeitorJson p, JsonElement lista, String campo) {
        if (lista == null || !lista.isJsonArray()) {
            throw p.erro(campo, "precisa ser lista de textos");
        }
        List<String> saida = new ArrayList<>();
        lista.getAsJsonArray().forEach(c -> saida.add(c.getAsString()));
        return List.copyOf(saida);
    }
}
