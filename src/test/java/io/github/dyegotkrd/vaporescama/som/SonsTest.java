package io.github.dyegotkrd.vaporescama.som;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Ataque, evento, legenda e tradução casam (PLAN-0012; todo monstro no PLAN-0016): som esquecido não dá erro em jogo, só silêncio. */
class SonsTest {
    private static JsonObject ler(String caminho) throws Exception {
        var recurso = SonsTest.class.getResourceAsStream(caminho);
        assertNotNull(recurso, caminho);
        try (var leitor = new InputStreamReader(recurso, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    private static JsonObject sons() throws Exception {
        return ler("/assets/vaporescama/sounds.json");
    }

    /**
     * Todo monstro de {@code data/vaporescama/monstro/} tem os sons pelo nome que o {@code Monstro} procura (PLAN-0016):
     * aviso de cada ataque, dano e morte; os mobs também golpe de cada ataque e ambiente (o Caldrax não tem golpe nem
     * ambiente). Ataque novo no JSON sem som falha aqui, em vez de ficar mudo no jogo.
     */
    @Test
    void todoMonstroTemSeusSons() throws Exception {
        JsonObject sons = sons();
        Set<String> registrados = new TreeSet<>();
        Sons.LEGENDAS.forEach(l -> registrados.add(l.nome()));
        Set<String> exigidos = new TreeSet<>(List.of("covil.isca", "covil.nascer"));
        Path pasta = Path.of(SonsTest.class.getResource("/data/vaporescama/monstro").toURI());
        try (var arquivos = Files.list(pasta)) {
            for (Path arquivo : arquivos.toList()) {
                String id = arquivo.getFileName().toString().replace(".json", "");
                boolean mob = !id.equals("caldrax");
                exigidos.add(id + ".dano");
                exigidos.add(id + ".morte");
                if (mob) {
                    exigidos.add(id + ".ambiente");
                }
                for (String ataque : ler("/data/vaporescama/monstro/" + arquivo.getFileName()).getAsJsonObject("ataques").keySet()) {
                    exigidos.add(id + ".aviso." + ataque);
                    if (mob) {
                        exigidos.add(id + ".golpe." + ataque);
                    }
                }
            }
        }
        assertTrue(exigidos.contains("caldrax.aviso.jato") && exigidos.contains("lagarto_de_fuligem.golpe.mordida"), "monstros não lidos: " + exigidos);
        for (String nome : exigidos) {
            assertTrue(registrados.contains(nome), "sem evento '" + nome + "' em Sons");
            assertTrue(sons.has(nome), "sem '" + nome + "' no sounds.json");
        }
    }

    @Test
    void eventosDoCodigoEDoSoundsJsonSaoOsMesmos() throws Exception {
        Set<String> codigo = new TreeSet<>();
        Sons.LEGENDAS.forEach(l -> codigo.add(l.nome()));
        assertEquals(codigo, new TreeSet<>(sons().keySet()), "eventos em Sons (esquerda) e no sounds.json (direita)");
    }

    @Test
    void todoSomTemLegendaTraduzida() throws Exception {
        JsonObject pt = ler("/assets/vaporescama/lang/pt_br.json"), en = ler("/assets/vaporescama/lang/en_us.json");
        for (var e : sons().entrySet()) {
            JsonElement legenda = e.getValue().getAsJsonObject().get("subtitle");
            String chave = "subtitles.vaporescama." + e.getKey();
            assertNotNull(legenda, e.getKey() + ": sem subtitle");
            assertEquals(chave, legenda.getAsString(), e.getKey() + ": subtitle fora do padrão");
            assertTrue(pt.has(chave), chave + " sem tradução em pt_br (rodar runData)");
            assertTrue(en.has(chave), chave + " sem tradução em en_us (rodar runData)");
        }
    }

    /**
     * Os avisos do Caldrax e os sons do covil são de alcance fixo ({@link Sons#ALCANCE_AVISO}): o cliente precisa atenuar na
     * mesma distância. O resto é de alcance variável (16 com volume 1): {@code attenuation_distance} maior que 16 seria
     * promessa que o servidor não cumpre. Só nas entradas de arquivo: a de {@code "type": "event"} usa o alcance do som do
     * jogo base e ignora o campo.
     */
    @Test
    void avisoTemOAlcanceDoServidor() throws Exception {
        for (var e : sons().entrySet()) {
            boolean fixo = e.getKey().startsWith("caldrax.aviso.") || e.getKey().startsWith("covil.");
            for (JsonElement s : e.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                if (evento(s.getAsJsonObject())) {
                    continue;
                }
                JsonElement d = s.getAsJsonObject().get("attenuation_distance");
                if (fixo) {
                    assertNotNull(d, e.getKey() + ": sem attenuation_distance");
                    assertEquals(Sons.ALCANCE_AVISO, d.getAsFloat(), e.getKey() + ": attenuation_distance");
                } else {
                    assertTrue(d == null || d.getAsFloat() <= 16, e.getKey() + ": attenuation_distance " + d + ", mas o servidor só manda a 16");
                }
            }
        }
    }

    private static boolean evento(JsonObject som) {
        return som.has("type") && som.get("type").getAsString().equals("event");
    }

    /** Máquina parada fica calada; a caldeira em perigo crepita (é quando vai estourar), as outras não. */
    @Test
    void maquinaTocaSoFuncionandoEACaldeiraTambemEmPerigo() {
        for (EstadoMaquina e : EstadoMaquina.values()) {
            assertEquals(e == EstadoMaquina.FUNCIONANDO, Sons.maquinaToca(e, false), "máquina " + e);
            assertEquals(e != EstadoMaquina.PARADA, Sons.maquinaToca(e, true), "caldeira " + e);
        }
    }

    /** Arquivo citado no sounds.json existe (o jogo só avisa no log e toca silêncio). */
    @Test
    void todoArquivoCitadoExiste() throws Exception {
        for (var e : sons().entrySet()) {
            for (JsonElement s : e.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                JsonObject o = s.getAsJsonObject();
                if (evento(o)) {
                    continue; // provisório do jogo base
                }
                String nome = o.get("name").getAsString();
                String caminho = "/assets/vaporescama/sounds/" + nome.substring(nome.indexOf(':') + 1) + ".ogg";
                assertNotNull(SonsTest.class.getResource(caminho), e.getKey() + ": arquivo " + caminho + " não existe");
            }
        }
    }
}
