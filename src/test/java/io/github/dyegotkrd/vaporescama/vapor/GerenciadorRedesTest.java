package io.github.dyegotkrd.vaporescama.vapor;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GerenciadorRedesTest {
    private static final HolderLookup.Provider SEM_REGISTROS = null; // save/carregar não consultam registros
    private static final BlockPos A = new BlockPos(0, 64, 0);

    /** Carrega dados de máquina como o /reload faria (nova versão). Tubo com o volume dado; triturador com 2. */
    private static void dados(double volumeTubo) {
        dados(volumeTubo, 15);
    }

    /** Também com o teto do tubo comum; o reforçado fica com teto 33 (PLAN-0022). */
    private static void dados(double volumeTubo, double tetoTubo) {
        Map<ResourceLocation, JsonElement> arquivos = new HashMap<>();
        arquivos.put(ResourceLocation.fromNamespaceAndPath("vaporescama", "tubo"), JsonParser.parseString(
                "{\"volume\": " + volumeTubo + ", \"teto\": " + tetoTubo + ", \"vazamento\": 0.05, \"ticks_estouro\": 100}"));
        arquivos.put(ResourceLocation.fromNamespaceAndPath("vaporescama", "tubo_reforcado"), JsonParser.parseString(
                "{\"volume\": 1, \"teto\": 33, \"vazamento\": 0.05, \"ticks_estouro\": 100}"));
        arquivos.put(ResourceLocation.fromNamespaceAndPath("vaporescama", "triturador"), JsonParser.parseString(
                "{\"volume\": 2, \"faixa\": {\"minima\": 2, \"maxima\": 9, \"estouro\": 12}, \"consumo\": 1, \"duracao\": 100, \"fator_vazamento\": 2}"));
        new DadosMaquinas().apply(arquivos, null, null);
    }

    @BeforeEach
    void dadosPadrao() {
        DadosMaquinas.limpar();
        dados(1);
    }

    private static GerenciadorRedes salvarECarregar(GerenciadorRedes g) {
        return GerenciadorRedes.carregar(g.save(new CompoundTag(), SEM_REGISTROS), SEM_REGISTROS);
    }

    @Test
    void vaporMexidoDepoisDePorSobreviveASalvarECarregar() {
        GerenciadorRedes g = new GerenciadorRedes();
        BlockPos b = A.east();
        g.colocar(A, "tubo");
        g.colocar(b, "triturador");
        g.rede(A).adicionar(12); // mexido depois do último colocar, como faz a caldeira a cada tick

        GerenciadorRedes lido = salvarECarregar(g);

        assertSame(lido.rede(A), lido.rede(b));
        assertEquals(12, lido.rede(A).vapor(), 1e-9);
        assertEquals(3, lido.rede(A).volume(), 1e-9);
    }

    @Test
    void redesSeparadasContinuamSeparadas() {
        GerenciadorRedes g = new GerenciadorRedes();
        BlockPos c = A.east(2);
        g.colocar(A, "tubo");
        g.colocar(c, "tubo");
        GerenciadorRedes lido = salvarECarregar(g);
        assertNotSame(lido.rede(A), lido.rede(c));
    }

    @Test
    void reloadComVolumeNovoMantemOVapor() {
        GerenciadorRedes g = new GerenciadorRedes();
        g.colocar(A, "tubo");
        g.colocar(A.east(), "tubo");
        g.rede(A).adicionar(10);
        assertEquals(5, g.rede(A).pressao(), 1e-9);
        dados(2);
        assertEquals(4, g.rede(A).volume(), 1e-9);
        assertEquals(10, g.rede(A).vapor(), 1e-9);
        assertEquals(2.5, g.rede(A).pressao(), 1e-9);
        assertEquals(4, salvarECarregar(g).rede(A).volume(), 1e-9);
    }

    @Test
    void blocoPostoSemDadoGanhaOVolumeQuandoODadoChega() {
        DadosMaquinas.limpar();
        GerenciadorRedes g = new GerenciadorRedes();
        g.colocar(A, "tubo");
        assertEquals(0, g.rede(A).volume(), 1e-9);
        dados(1);
        assertEquals(1, g.rede(A).volume(), 1e-9);
    }

    /**
     * Mundo salvo antes do PLAN-0005: só posições e volumes. Abre com a pressão de antes; quando o bloco da posição
     * está carregado, ganha o nome dele e daí o /reload o alcança. Posição com chunk descarregado espera.
     */
    @Test
    void saveAntigoAbreComOsVolumesAntigosEOReloadAlcancaQuemTemBloco() {
        CompoundTag rede = new CompoundTag();
        rede.putDouble("vapor", 30);
        rede.putLongArray("posicoes", List.of(A.asLong(), A.east().asLong()));
        ListTag vols = new ListTag();
        vols.add(DoubleTag.valueOf(1));
        vols.add(DoubleTag.valueOf(4));
        rede.put("volumes", vols);
        ListTag lista = new ListTag();
        lista.add(rede);
        CompoundTag tag = new CompoundTag();
        tag.put("redes", lista);

        GerenciadorRedes lido = GerenciadorRedes.carregar(tag, SEM_REGISTROS);
        assertEquals(5, lido.rede(A).volume(), 1e-9);
        assertEquals(6, lido.rede(A).pressao(), 1e-9);
        // A carregado com um tubo; A.east() num chunk ainda descarregado.
        lido.nomearAntigas(1, p -> p == A.asLong() ? "tubo" : null);
        dados(7);
        assertEquals(7 + 4, lido.rede(A).volume(), 1e-9);
        assertEquals(30, lido.rede(A).vapor(), 1e-9);
        GerenciadorRedes deNovo = salvarECarregar(lido);
        dados(2); // o nome foi salvo: o próximo /reload também alcança A
        assertEquals(2 + 4, deNovo.rede(A).volume(), 1e-9);
        lido.nomearAntigas(2, p -> "tubo"); // o chunk de A.east() carregou
        assertEquals(2 + 2, lido.rede(A).volume(), 1e-9);
    }

    @Test
    void fundirEDividirComoAntes() {
        GerenciadorRedes g = new GerenciadorRedes();
        BlockPos meio = A.east(), fim = A.east(2);
        g.colocar(A, "tubo");
        g.colocar(fim, "tubo");
        g.rede(A).adicionar(4);
        g.colocar(meio, "triturador"); // funde: volume 4, vapor 4
        assertSame(g.rede(A), g.rede(fim));
        assertEquals(1, g.rede(A).pressao(), 1e-9);
        g.remover(meio); // sai o vapor do meio (pressão 1 × volume 2); o resto se reparte pelo volume
        assertNull(g.rede(meio));
        assertNotSame(g.rede(A), g.rede(fim));
        assertEquals(1, g.rede(A).vapor(), 1e-9);
        assertEquals(1, g.rede(fim).vapor(), 1e-9);
    }

    /** PLAN-0022: 9 reforçados e 1 comum, teto 15; tirar o comum devolve 33, e o pedaço só com o comum fica em 15. */
    @Test
    void tuboFracoMandaNoTeto() {
        GerenciadorRedes g = new GerenciadorRedes();
        for (int i = 0; i < 9; i++) {
            g.colocar(A.east(i), "tubo_reforcado");
        }
        assertEquals(33, g.rede(A).teto(), 1e-9);
        BlockPos comum = A.east(9);
        g.colocar(comum, "tubo");
        assertEquals(15, g.rede(A).teto(), 1e-9);
        g.remover(comum);
        assertEquals(33, g.rede(A).teto(), 1e-9);
        g.colocar(comum, "tubo");
        g.remover(A.east(8)); // o comum fica sozinho
        assertEquals(33, g.rede(A).teto(), 1e-9);
        assertEquals(15, g.rede(comum).teto(), 1e-9);
    }

    @Test
    void redeSemTuboNaoTemTeto() {
        GerenciadorRedes g = new GerenciadorRedes();
        g.colocar(A, "triturador");
        g.colocar(A.east(), "triturador");
        g.rede(A).adicionar(1_000);
        assertEquals(Double.POSITIVE_INFINITY, g.rede(A).teto());
        assertTrue(g.tickTetos().isEmpty());
    }

    /** O /reload troca o teto da rede que já existe, como troca o volume. */
    @Test
    void reloadTrocaOTeto() {
        GerenciadorRedes g = new GerenciadorRedes();
        g.colocar(A, "tubo");
        g.colocar(A.east(), "tubo");
        g.rede(A).adicionar(36); // pressão 18
        assertEquals(1, g.tickTetos().size());
        dados(1, 20);
        assertEquals(20, g.rede(A).teto(), 1e-9);
        assertTrue(g.tickTetos().isEmpty());
    }

    /** Tick do teto: a rede acima devolve os tubos de menor teto, e no centésimo tick seguido, o estouro. */
    @Test
    void tickDoTetoApontaOsTubosFracos() {
        GerenciadorRedes g = new GerenciadorRedes();
        g.colocar(A, "tubo_reforcado");
        g.colocar(A.east(), "tubo");
        g.colocar(A.east(2), "tubo_reforcado");
        g.rede(A).adicionar(3 * 40);
        var excesso = g.tickTetos();
        assertEquals(1, excesso.size());
        assertEquals(RedeVapor.Teto.VAZOU, excesso.get(0).resultado());
        assertEquals(List.of(A.east()), excesso.get(0).tubosFracos());
        for (int i = 2; i < 100; i++) {
            g.rede(A).adicionar(100);
            assertEquals(RedeVapor.Teto.VAZOU, g.tickTetos().get(0).resultado(), "tick " + i);
        }
        g.rede(A).adicionar(100);
        assertEquals(RedeVapor.Teto.ESTOUROU, g.tickTetos().get(0).resultado());
    }

    /** Revisão do PLAN-0022: tirar um bloco da ponta ou dar /reload no meio do prazo não recomeça a conta do teto. */
    @Test
    void tirarBlocoOuReloadNaoRecomecaOPrazoDoTeto() {
        GerenciadorRedes g = new GerenciadorRedes();
        for (int i = 0; i < 4; i++) {
            g.colocar(A.east(i), "tubo");
        }
        for (int i = 1; i < 50; i++) {
            g.rede(A).adicionar(100);
            g.tickTetos();
        }
        g.remover(A.east(3)); // a ponta: o resto segue acima do teto
        dados(1); // /reload
        for (int i = 50; i < 100; i++) {
            g.rede(A).adicionar(100);
            assertEquals(RedeVapor.Teto.VAZOU, g.tickTetos().get(0).resultado(), "tick " + i);
        }
        g.rede(A).adicionar(100);
        assertEquals(RedeVapor.Teto.ESTOUROU, g.tickTetos().get(0).resultado());
    }
}
