package io.github.dyegotkrd.vaporescama.combate;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class DadosMonstroTest {
    private static JsonObject json(String caminho) throws Exception {
        var r = DadosMonstroTest.class.getResourceAsStream(caminho);
        assertNotNull(r, caminho);
        try (var leitor = new InputStreamReader(r, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(leitor).getAsJsonObject();
        }
    }

    /**
     * O servidor decide pelo registro; a animação só acompanha. Se um lado mudar sozinho, o golpe deixa de bater com o que
     * se vê. Vale para toda criatura de {@code monstro/} (PLAN-0010), contra {@code animations/entity/<criatura>.animation.json}.
     */
    @Test
    void duracaoDeCadaAnimacaoBateComORegistroDoAtaque() throws Exception {
        var pasta = java.nio.file.Path.of(DadosMonstroTest.class.getResource("/data/vaporescama/monstro").toURI());
        java.util.List<String> criaturas;
        try (var arquivos = java.nio.file.Files.list(pasta)) {
            criaturas = arquivos.map(f -> f.getFileName().toString()).filter(n -> n.endsWith(".json"))
                    .map(n -> n.substring(0, n.length() - 5)).sorted().toList();
        }
        assertEquals(new java.util.TreeSet<>(DadosMonstro.CRIATURAS.keySet()), new java.util.TreeSet<>(criaturas),
                "toda criatura do código tem arquivo, e todo arquivo tem criatura");
        for (String criatura : criaturas) {
            DadosMonstro.Criatura c = DadosMonstro.ler(criatura, json("/data/vaporescama/monstro/" + criatura + ".json"));
            JsonObject anims = json("/assets/vaporescama/animations/entity/" + criatura + ".animation.json").getAsJsonObject("animations");
            assertFalse(c.ataques().isEmpty(), criatura);
            for (RegistroAtaque a : c.ataques().values()) {
                assertEquals(a.aviso(), ticks(anims, "telegraph." + a.nome()), criatura + ": telegraph." + a.nome());
                assertEquals(a.golpe(), ticks(anims, "attack." + a.nome()), criatura + ": attack." + a.nome());
                assertEquals(a.recuperacao(), ticks(anims, "recover." + a.nome()), criatura + ": recover." + a.nome());
            }
        }
    }

    /** PLAN-0028: a mira do atirador trava dentro do aviso do tiro (trava 0 ou do tamanho do aviso não deixa ninguém escapar). */
    @Test
    void travaDoTiroCabeNoAviso() throws Exception {
        var c = DadosMonstro.ler("atirador_de_rebites", json("/data/vaporescama/monstro/atirador_de_rebites.json"));
        double trava = c.numero("tiro_travar_aviso");
        assertTrue(trava > 0 && trava < c.ataques().get("tiro").aviso(), "tiro_travar_aviso " + trava + " fora de (0, " + c.ataques().get("tiro").aviso() + ")");
    }

    /**
     * PLAN-0028 (caso "JSON incompleto"): o operário sem {@code fracao_ricochete} é recusado na carga com o campo; e cada
     * número declarado dos seis mobs do tier 2, faltando, também.
     */
    @Test
    void numeroDoTier2FaltandoERecusado() throws Exception {
        JsonObject operario = json("/data/vaporescama/monstro/operario_de_forja.json");
        operario.remove("fracao_ricochete");
        recusa("operario_de_forja", operario, "fracao_ricochete");
        for (String criatura : java.util.List.of("tecelao_de_cabos", "operario_de_forja", "atirador_de_rebites", "zangao_de_latao", "verme_broca", "sapo_alambique")) {
            for (String numero : DadosMonstro.CRIATURAS.get(criatura).numeros()) {
                JsonObject j = json("/data/vaporescama/monstro/" + criatura + ".json");
                j.remove(numero);
                recusa(criatura, j, numero);
            }
        }
    }

    /**
     * PLAN-0033: todo número do {@code colosso.json} é lido pelo código (declarado): tirar qualquer um é erro com o nome do
     * campo; tirar um ataque ou uma parte que o Java chama pelo nome também.
     */
    @Test
    void colossoSemCadaCampoDizOCampo() throws Exception {
        JsonObject base = json("/data/vaporescama/monstro/colosso.json");
        java.util.Set<String> comuns = java.util.Set.of("vida", "velocidade", "pausa_entre_ataques", "ataques", "escolha", "partes");
        int numeros = 0;
        for (String campo : base.keySet()) {
            if (comuns.contains(campo)) {
                continue;
            }
            JsonObject j = json("/data/vaporescama/monstro/colosso.json");
            j.remove(campo);
            recusa("colosso", j, campo);
            numeros++;
        }
        assertTrue(numeros > 30, "colosso.json com só " + numeros + " números: o teste não prova nada");
        DadosMonstro.Criatura c = DadosMonstro.ler("colosso", base);
        for (String a : java.util.List.of("soco_pistao", "varredura", "pisao", "sopro", "linha_de_montagem")) {
            JsonObject j = json("/data/vaporescama/monstro/colosso.json");
            j.getAsJsonObject("ataques").remove(a);
            j.getAsJsonArray("escolha").asList().removeIf(o -> o.getAsJsonObject().get("ataque").getAsString().equals(a));
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("colosso", DadosMonstro.ler("colosso", j)));
            assertTrue(e.getMessage().contains("ataques." + a), e.getMessage());
        }
        for (String p : java.util.List.of("braco_pistao", "porta_da_fornalha")) {
            JsonObject j = json("/data/vaporescama/monstro/colosso.json");
            j.getAsJsonObject("partes").remove(p);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("colosso", DadosMonstro.ler("colosso", j)));
            assertTrue(e.getMessage().contains("partes." + p), e.getMessage());
        }
        DadosMonstro.exigirDoCodigo("colosso", c);
    }

    /** PLAN-0010: número exclusivo da criatura faltando é erro com o campo na carga, e a carga mantém o anterior. */
    @Test
    void numeroExclusivoFaltandoEErroNaCarga() throws Exception {
        JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
        j.remove("jato_sem_chifre");
        recusa(j, "jato_sem_chifre");
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", "caldrax");
        DadosMonstro dados = new DadosMonstro();
        dados.apply(java.util.Map.of(id, json("/data/vaporescama/monstro/caldrax.json")), null, null);
        var bom = DadosMonstro.de("caldrax").orElseThrow();
        dados.apply(java.util.Map.of(id, j), null, null); // não lança: loga e mantém
        assertSame(bom, DadosMonstro.de("caldrax").orElseThrow());
        DadosMonstro.limpar();
    }

    /**
     * A base lê {@code escudo_desativado} no golpe pesado e {@code fracao_ricochete} no ricochete: o JSON que liga o caso
     * sem declarar o número é recusado na carga, não no tick (PLAN-0010).
     */
    @Test
    void numeroDoCasoLigadoEExigido() throws Exception {
        JsonObject pesado = json("/data/vaporescama/monstro/lagarto_de_fuligem.json");
        pesado.getAsJsonObject("ataques").getAsJsonObject("mordida").addProperty("pesado", true);
        recusa("lagarto_de_fuligem", pesado, "escudo_desativado");
        JsonObject duro = json("/data/vaporescama/monstro/lagarto_de_fuligem.json");
        duro.getAsJsonObject("partes").add("couro", JsonParser.parseString("{\"vida\": 5, \"dureza\": 1, \"exige_lamina\": false, \"estagios\": 0}"));
        recusa("lagarto_de_fuligem", duro, "fracao_ricochete");
        DadosMonstro.ler("lagarto_de_fuligem", json("/data/vaporescama/monstro/lagarto_de_fuligem.json"));
    }

    /** PLAN-0029: os números da água que o Java lê (o dreno da ventosa, a morte em seco, a profundidade do spawn) são exigidos na carga. */
    @Test
    void numerosDaAguaSaoExigidos() throws Exception {
        for (String campo : java.util.List.of("ar_drenado", "ticks_seco", "profundidade_min")) {
            JsonObject j = json("/data/vaporescama/monstro/sanguessuga_de_fole.json");
            j.remove(campo);
            recusa("sanguessuga_de_fole", j, campo);
        }
    }

    /**
     * PLAN-0034: a Leviatã sem cada número que o Java lê (os dela e os comuns de chefão) é recusada com o campo; sem
     * cada ataque e parte que o código chama, também; o fator da água é fração.
     */
    @Test
    void leviataSemCadaCampoERecusada() throws Exception {
        String arq = "/data/vaporescama/monstro/leviata.json";
        DadosMonstro.Declaracao decl = DadosMonstro.CRIATURAS.get("leviata");
        assertTrue(decl.numeros().containsAll(DadosMonstro.CHEFE.numeros()), "a Leviatã não leva os números comuns de chefão");
        for (String numero : decl.numeros()) {
            JsonObject j = json(arq);
            j.remove(numero);
            recusa("leviata", j, numero);
        }
        for (String ataque : decl.ataques()) {
            JsonObject j = json(arq);
            j.getAsJsonObject("ataques").remove(ataque);
            j.getAsJsonArray("escolha").asList().removeIf(o -> o.getAsJsonObject().get("ataque").getAsString().equals(ataque));
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("leviata", DadosMonstro.ler("leviata", j)));
            assertTrue(e.getMessage().startsWith("campo 'ataques." + ataque + "'"), e.getMessage());
        }
        for (String parte : decl.partes()) {
            JsonObject j = json(arq);
            j.getAsJsonObject("partes").remove(parte);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("leviata", DadosMonstro.ler("leviata", j)));
            assertTrue(e.getMessage().startsWith("campo 'partes." + parte + "'"), e.getMessage());
        }
        JsonObject fracao = json(arq);
        fracao.addProperty("agua_recuperacao_fator", 1.5);
        recusa("leviata", fracao, "agua_recuperacao_fator");
        DadosMonstro.exigirDoCodigo("leviata", DadosMonstro.ler("leviata", json(arq)));
    }

    /** Arquivo de criatura que nenhuma classe lê é recusado (um erro de digitação no nome não vira criatura muda). */
    @Test
    void criaturaDesconhecidaERecusada() throws Exception {
        var e = assertThrows(IllegalArgumentException.class,
                () -> DadosMonstro.ler("caldrx", json("/data/vaporescama/monstro/caldrax.json")));
        assertTrue(e.getMessage().contains("caldrx"), e.getMessage());
    }

    private static int ticks(JsonObject anims, String nome) {
        if (!anims.has(nome)) {
            return 0; // sem animação: duração zero (ex.: superaquecimento não tem recuperação própria)
        }
        return (int) Math.round(anims.getAsJsonObject(nome).get("animation_length").getAsDouble() * 20);
    }

    @Test
    void campoFaltandoDizQualCampo() throws Exception {
        JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
        j.remove("tombo_duracao");
        var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", j));
        assertTrue(e.getMessage().contains("tombo_duracao"), e.getMessage());
        JsonObject g = json("/data/vaporescama/monstro/caldrax.json");
        g.remove("vida_recontagem");
        var eg = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", g));
        assertTrue(eg.getMessage().contains("vida_recontagem"), eg.getMessage());
        JsonObject b = json("/data/vaporescama/monstro/caldrax.json");
        b.remove("bussola_raio");
        var eb = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", b));
        assertTrue(eb.getMessage().contains("bussola_raio"), eb.getMessage());
        JsonObject r = json("/data/vaporescama/monstro/caldrax.json");
        r.remove("bussola_recarga");
        var er = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", r));
        assertTrue(er.getMessage().contains("bussola_recarga"), er.getMessage());
    }

    @Test
    void formaDesconhecidaEEscolhaComAtaqueInexistenteSaoRecusadas() throws Exception {
        JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
        j.getAsJsonObject("ataques").getAsJsonObject("cauda").getAsJsonObject("forma").addProperty("tipo", "estrela");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", j)).getMessage().contains("cauda.forma"));
        JsonObject k = json("/data/vaporescama/monstro/caldrax.json");
        k.getAsJsonArray("escolha").get(0).getAsJsonObject().addProperty("ataque", "mordida");
        assertTrue(assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", k)).getMessage().contains("mordida"));
    }

    /** Revisão rodada 1: sem um ataque que a classe Java chama pelo nome, o tick quebraria; a carga recusa antes. */
    @Test
    void ataqueQueOCodigoUsaEObrigatorio() throws Exception {
        JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
        j.getAsJsonObject("ataques").remove("superaquecimento");
        DadosMonstro.Criatura c = DadosMonstro.ler("caldrax", j);
        var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("caldrax", c));
        assertTrue(e.getMessage().contains("superaquecimento"), e.getMessage());
        DadosMonstro.exigirDoCodigo("caldrax", DadosMonstro.ler("caldrax", json("/data/vaporescama/monstro/caldrax.json")));
    }

    private static void recusa(JsonObject j, String campo) {
        recusa("caldrax", j, campo);
    }

    private static void recusa(String criatura, JsonObject j, String campo) {
        var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler(criatura, j));
        assertTrue(e.getMessage().startsWith("campo '" + campo + "'"), e.getMessage());
    }

    /** Cada recusa nova diz o caminho do campo (TASK-0007). */
    @Test
    void recusasNovasDizemOCaminho() throws Exception {
        JsonObject a = json("/data/vaporescama/monstro/caldrax.json");
        a.getAsJsonObject("partes").getAsJsonObject("cauda").remove("exige_lamina");
        recusa(a, "partes.cauda.exige_lamina");
        JsonObject b = json("/data/vaporescama/monstro/caldrax.json");
        b.getAsJsonObject("ataques").getAsJsonObject("jato").remove("pesado");
        recusa(b, "ataques.jato.pesado");
        JsonObject c = json("/data/vaporescama/monstro/caldrax.json");
        c.getAsJsonObject("ataques").getAsJsonObject("cauda").remove("janela");
        recusa(c, "ataques.cauda.janela");
        JsonObject d = json("/data/vaporescama/monstro/caldrax.json");
        d.getAsJsonArray("escolha").get(2).getAsJsonObject().remove("ataque");
        recusa(d, "escolha[2].ataque");
        JsonObject e = json("/data/vaporescama/monstro/caldrax.json");
        e.getAsJsonObject("ataques").getAsJsonObject("jato").getAsJsonObject("forma").remove("alcance");
        recusa(e, "ataques.jato.forma.alcance");
        JsonObject f = json("/data/vaporescama/monstro/caldrax.json");
        f.addProperty("fracao_ricochete", 2);
        recusa(f, "fracao_ricochete");
        JsonObject g = json("/data/vaporescama/monstro/caldrax.json");
        g.getAsJsonObject("ataques").getAsJsonObject("cauda").add("janela", JsonParser.parseString("[1, 9]"));
        recusa(g, "ataques.cauda.janela");
        JsonObject h = json("/data/vaporescama/monstro/caldrax.json");
        h.addProperty("bussola_raio", DadosMonstro.BUSSOLA_RAIO_MAX + 1); // a busca gera células demais (PLAN-0014, rodada 1)
        recusa(h, "bussola_raio");
        JsonObject k = json("/data/vaporescama/monstro/caldrax.json");
        k.addProperty("bussola_raio", DadosMonstro.BUSSOLA_RAIO_MAX);
        assertEquals(DadosMonstro.BUSSOLA_RAIO_MAX, DadosMonstro.ler("caldrax", k).numero("bussola_raio"));
    }

    @Test
    void cargaComErroMantemOAnteriorELimparZera() throws Exception {
        var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", "caldrax");
        DadosMonstro dados = new DadosMonstro();
        dados.apply(java.util.Map.of(id, json("/data/vaporescama/monstro/caldrax.json")), null, null);
        var bom = DadosMonstro.de("caldrax").orElseThrow();
        JsonObject quebrado = json("/data/vaporescama/monstro/caldrax.json");
        quebrado.remove("vida");
        dados.apply(java.util.Map.of(id, quebrado), null, null);
        assertSame(bom, DadosMonstro.de("caldrax").orElseThrow(), "o erro devia manter o anterior");
        DadosMonstro.limpar();
        assertTrue(DadosMonstro.de("caldrax").isEmpty());
        dados.apply(java.util.Map.of(id, json("/data/vaporescama/monstro/caldrax.json")), null, null);
        dados.apply(java.util.Map.of(), null, null); // o arquivo sumiu num /reload: o chefão para de agir, como diz o log
        assertTrue(DadosMonstro.de("caldrax").isEmpty(), "arquivo sumido devia levar o dado junto");
    }

    /** O erro "falta caldrax.json" sai desta lista: sem o arquivo, o Caldrax aparece; com ele, nada. */
    @Test
    void chefaoEsperadoSemArquivoEApontado() {
        var outros = DadosMonstro.CRIATURAS.keySet().stream().filter(c -> !c.equals("caldrax"))
                .map(c -> net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", c)).collect(java.util.stream.Collectors.toSet());
        assertEquals(java.util.List.of("caldrax"), DadosMonstro.ausentes(outros));
        var todos = new java.util.HashSet<>(outros);
        todos.add(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("vaporescama", "caldrax"));
        assertEquals(java.util.List.of(), DadosMonstro.ausentes(todos));
    }

    /**
     * PLAN-0024: os números comuns de chefão vêm da declaração {@code CHEFE}, e os ticks dela recusam fração (antes o
     * Caldrax truncava {@code 50.5} para 50 sem aviso). A carga (apply) põe o arquivo no log; aqui, o campo.
     */
    @Test
    void numeroComumDeChefeEObrigatorioETickEInteiro() throws Exception {
        JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
        j.remove("longe_ticks");
        recusa(j, "longe_ticks");
        JsonObject t = json("/data/vaporescama/monstro/caldrax.json");
        t.addProperty("tombo_duracao", 50.5);
        var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.ler("caldrax", t));
        assertEquals("campo 'tombo_duracao' precisa ser inteiro: 50.5", e.getMessage());
        for (String campo : DadosMonstro.CHEFE.numeros()) {
            assertTrue(DadosMonstro.CRIATURAS.get("caldrax").numeros().contains(campo), "caldrax sem o comum " + campo);
        }
    }

    /**
     * PLAN-0035: a vespa sem qualquer número (o dela e o comum de chefão) é recusada com o nome do campo; sem um dos
     * cinco ataques ou das duas partes que o Java chama, também.
     */
    @Test
    void vespaSemCadaCampoDizOCampo() throws Exception {
        for (String numero : DadosMonstro.CRIATURAS.get("vespa_rainha").numeros()) {
            JsonObject j = json("/data/vaporescama/monstro/vespa_rainha.json");
            j.remove(numero);
            recusa("vespa_rainha", j, numero);
        }
        for (String ataque : java.util.List.of("mergulho", "rajada", "rasante", "zumbido", "ferroadas")) {
            JsonObject j = json("/data/vaporescama/monstro/vespa_rainha.json");
            j.getAsJsonObject("ataques").remove(ataque);
            j.getAsJsonArray("escolha").asList().removeIf(o -> o.getAsJsonObject().get("ataque").getAsString().equals(ataque));
            var c = DadosMonstro.ler("vespa_rainha", j);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("vespa_rainha", c));
            assertTrue(e.getMessage().contains("ataques." + ataque), e.getMessage());
        }
        for (String parte : java.util.List.of("asas", "ferrao")) {
            JsonObject j = json("/data/vaporescama/monstro/vespa_rainha.json");
            j.getAsJsonObject("partes").remove(parte);
            var c = DadosMonstro.ler("vespa_rainha", j);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("vespa_rainha", c));
            assertTrue(e.getMessage().contains("partes." + parte), e.getMessage());
        }
        DadosMonstro.exigirDoCodigo("vespa_rainha", DadosMonstro.ler("vespa_rainha", json("/data/vaporescama/monstro/vespa_rainha.json")));
    }

    /** PLAN-0007: os números do covil são obrigatórios; faltando um, o erro diz qual. */
    @Test
    void camposDoCovilSaoObrigatorios() throws Exception {
        for (String campo : java.util.List.of("raio_covil", "dias_retorno", "isca_aviso", "fora_ticks", "fora_cura", "glandula_primeira_morte")) {
            JsonObject j = json("/data/vaporescama/monstro/caldrax.json");
            j.remove(campo);
            recusa(j, campo);
        }
        JsonObject f = json("/data/vaporescama/monstro/caldrax.json");
        f.addProperty("fora_cura", 1.5);
        recusa(f, "fora_cura");
    }

    /**
     * PLAN-0036: cada número, ataque e parte que a Toupeira-broca lê, tirado do JSON, é erro com o nome do campo (e não
     * um tick que quebra no meio da luta). Os ticks recusam fração.
     */
    @Test
    void toupeiraSemCadaCampoDizQualCampo() throws Exception {
        var decl = DadosMonstro.CRIATURAS.get("toupeira_broca");
        DadosMonstro.exigirDoCodigo("toupeira_broca", DadosMonstro.ler("toupeira_broca", json("/data/vaporescama/monstro/toupeira_broca.json")));
        for (String campo : decl.numeros()) {
            JsonObject j = json("/data/vaporescama/monstro/toupeira_broca.json");
            assertNotNull(j.remove(campo), "o JSON não tem " + campo);
            recusa("toupeira_broca", j, campo);
        }
        for (String ataque : decl.ataques()) {
            JsonObject j = json("/data/vaporescama/monstro/toupeira_broca.json");
            j.getAsJsonObject("ataques").remove(ataque);
            j.add("escolha", new com.google.gson.JsonArray()); // senão a escolha acusa o ataque antes
            var c = DadosMonstro.ler("toupeira_broca", j);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("toupeira_broca", c));
            assertEquals("campo 'ataques." + ataque + "' faltando (obrigatório para toupeira_broca)", e.getMessage());
        }
        for (String parte : decl.partes()) {
            JsonObject j = json("/data/vaporescama/monstro/toupeira_broca.json");
            j.getAsJsonObject("partes").remove(parte);
            var c = DadosMonstro.ler("toupeira_broca", j);
            var e = assertThrows(IllegalArgumentException.class, () -> DadosMonstro.exigirDoCodigo("toupeira_broca", c));
            assertEquals("campo 'partes." + parte + "' faltando (obrigatória para toupeira_broca)", e.getMessage());
        }
        for (String tick : decl.ticks()) {
            JsonObject t = json("/data/vaporescama/monstro/toupeira_broca.json");
            t.addProperty(tick, 10.5);
            recusa("toupeira_broca", t, tick);
        }
    }
}
