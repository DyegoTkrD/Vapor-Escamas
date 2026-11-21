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

    /** Chefões: sem som de ambiente, e os avisos são de alcance fixo (PLAN-0024: a aranha entrou). */
    private static final Set<String> CHEFOES = Set.of("caldrax", "aranha_caldeira", "colosso", "toupeira_broca", "leviata", "vespa_rainha"); // PLAN-0033, 0036, 0034 e 0035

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
                boolean mob = !CHEFOES.contains(id);
                exigidos.add(id + ".dano");
                exigidos.add(id + ".morte");
                if (mob) {
                    exigidos.add(id + ".ambiente");
                }
                for (String ataque : ler("/data/vaporescama/monstro/" + arquivo.getFileName()).getAsJsonObject("ataques").keySet()) {
                    exigidos.add(id + ".aviso." + ataque);
                    if (!id.equals("caldrax")) { // o Caldrax não tem som de golpe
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
     * Os avisos do Caldrax e os sons do covil são de alcance fixo ({@link Sons#ALCANCE_AVISO}); o cliente não pode calar
     * antes de onde o servidor manda. O resto é de alcance variável (16 com volume 1 no Java): o cliente não deve prometer
     * mais que isso. A distância em que o cliente zera é {@code max(volume, 1) × attenuation_distance} ({@code
     * SoundEngine.play} do 1.21.1; ver {@link #ganho}). Só nas entradas de arquivo: a de {@code "type": "event"} usa o
     * alcance do som do jogo base e ignora o campo.
     */
    @Test
    void avisoTemOAlcanceDoServidor() throws Exception {
        for (var e : sons().entrySet()) {
            boolean fixo = CHEFOES.stream().anyMatch(c -> e.getKey().startsWith(c + ".aviso.")) || e.getKey().startsWith("covil.");
            for (JsonElement s : e.getValue().getAsJsonObject().getAsJsonArray("sounds")) {
                JsonObject o = s.getAsJsonObject();
                if (evento(o)) {
                    continue;
                }
                float zera = Math.max(volume(o), 1f) * atenuacao(o);
                if (fixo) {
                    assertTrue(zera >= Sons.ALCANCE_AVISO, e.getKey() + ": o cliente cala a " + zera + ", antes dos " + Sons.ALCANCE_AVISO + " do servidor");
                } else {
                    assertTrue(zera <= 16, e.getKey() + ": o cliente vai até " + zera + ", mas o servidor só manda a 16");
                }
            }
        }
    }

    private static float volume(JsonObject som) {
        return som.has("volume") ? som.get("volume").getAsFloat() : 1f;
    }

    private static float atenuacao(JsonObject som) {
        return som.has("attenuation_distance") ? som.get("attenuation_distance").getAsFloat() : 16f;
    }

    /**
     * Ganho no cliente a {@code d} blocos (1.21.1, {@code SoundEngine.play} e {@code Channel.linearAttenuation}): o volume
     * vai a {@code clamp(volume × categoria, 0, 1)} e cai linear até zero em {@code max(volume, 1) × attenuation_distance}
     * (AL_LINEAR_DISTANCE com referência 0 e rolloff 1). Cópia da conta do jogo: prova a configuração, não o motor.
     */
    static double ganho(double volume, double atenuacao, double categoria, double d) {
        return Math.clamp(volume * categoria, 0, 1) * Math.max(0, 1 - d / (Math.max(volume, 1) * atenuacao));
    }

    /**
     * Revisão, rodada 1: antes do PLAN-0016 a isca tocava {@code entity.warden.nearby_closer} (atenuação 16, a padrão) e o
     * nascer {@code entity.ravager.roar} (atenuação 35 no {@code sounds.json} do jogo), os dois com volume 2 no Java. Os
     * nossos não podem soar mais baixo a 15 e 20 blocos (o jogador chama o Caldrax de até {@code raio_covil}), com
     * qualquer volume da categoria "Criaturas hostis".
     */
    @Test
    void iscaENascerNaoFicamMaisBaixosQueAntes() throws Exception {
        JsonObject sons = sons();
        java.util.Map<String, Double> antes = java.util.Map.of("covil.isca", 16.0, "covil.nascer", 35.0);
        for (var e : antes.entrySet()) {
            JsonObject o = sons.getAsJsonObject(e.getKey()).getAsJsonArray("sounds").get(0).getAsJsonObject();
            for (double categoria : new double[] {0.25, 0.5, 1}) {
                for (double d : new double[] {15, 20}) {
                    double velho = ganho(2, e.getValue(), categoria, d), novo = ganho(volume(o), atenuacao(o), categoria, d);
                    assertTrue(novo >= velho - 1e-9, String.format("%s a %.0f blocos, categoria %.2f: ganho %.3f, antes %.3f", e.getKey(), d, categoria, novo, velho));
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

    /**
     * Música é {@code "stream": true} (PLAN-0019): sem isso o laço não passa pelo {@code LoopingAudioStream} e ~1 min
     * descomprimido fica na memória. O evento da luta existe e tem ao menos uma variante.
     */
    @Test
    void musicaEmStream() throws Exception {
        JsonObject sons = sons();
        assertTrue(sons.has("musica.caldrax"), "sem musica.caldrax no sounds.json");
        for (var e : sons.entrySet()) {
            if (!e.getKey().startsWith("musica.")) {
                continue;
            }
            var lista = e.getValue().getAsJsonObject().getAsJsonArray("sounds");
            assertTrue(lista.size() > 0, e.getKey() + ": sem arquivo");
            for (JsonElement s : lista) {
                JsonObject o = s.getAsJsonObject();
                assertTrue(o.has("stream") && o.get("stream").getAsBoolean(), e.getKey() + ": " + o.get("name").getAsString() + " sem \"stream\": true");
            }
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
