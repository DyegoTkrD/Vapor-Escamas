package io.github.dyegotkrd.vaporescama.covil;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static io.github.dyegotkrd.vaporescama.covil.RegraCovil.Estado.*;
import static io.github.dyegotkrd.vaporescama.covil.RegraCovil.Retorno.*;
import static org.junit.jupiter.api.Assertions.*;

class CovilTest {
    private static final long DIA = RegraCovil.TICKS_POR_DIA;

    @Test
    void retornoEsperaOPrazoEAlguemPerto() {
        assertEquals(ESPERA, RegraCovil.retorno(MORTO, 0, 3 * DIA - 1, 3, true), "morto há menos de dias_retorno");
        assertEquals(NASCE, RegraCovil.retorno(MORTO, 0, 3 * DIA, 3, true), "prazo vencido, com jogador perto");
        assertEquals(ESPERA, RegraCovil.retorno(MORTO, 0, 30 * DIA, 3, false), "prazo vencido, sem ninguém perto");
        assertEquals(NADA, RegraCovil.retorno(VIVO, 0, 30 * DIA, 3, true), "vivo");
        assertEquals(NADA, RegraCovil.retorno(CHAMADO, 0, 30 * DIA, 3, true), "já chamado pela isca");
        assertEquals(NASCE, RegraCovil.retorno(MORTO, 100, 100 + DIA / 2, 0.5, true), "dias fracionados");
    }

    @Test
    void foraDemaisSoNoLimite() {
        assertFalse(RegraCovil.foraDemais(99, 100));
        assertTrue(RegraCovil.foraDemais(100, 100));
    }

    @Test
    void iscaSoConsomeEmCovilMorto() {
        assertEquals(RegraCovil.Isca.CHAMA, RegraCovil.isca(MORTO));
        assertEquals(RegraCovil.Isca.CHEFAO_VIVO, RegraCovil.isca(VIVO));
        assertEquals(RegraCovil.Isca.JA_CHAMADO, RegraCovil.isca(CHAMADO));
        assertEquals(RegraCovil.Isca.FORA_DE_COVIL, RegraCovil.isca(null));
    }

    /** Registrar, salvar e carregar mantém o estado (fechar e abrir o mundo); registrar de novo não zera. */
    @Test
    void registroSalvaECarrega() {
        RegistroCovis r = new RegistroCovis();
        BlockPos a = new BlockPos(10, -40, 10), b = new BlockPos(500, -40, 500);
        UUID id = UUID.randomUUID();
        r.registrar(a, "caldrax");
        r.nasceu(a, id);
        r.registrar(b, "caldrax");
        r.morreu(b, 1234);
        r.registrar(b, "caldrax"); // o núcleo do covil registra de novo ao recarregar: nada muda
        RegistroCovis lido = RegistroCovis.carregar(r.save(new CompoundTag(), null), null);
        var ca = lido.de(a).orElseThrow();
        assertEquals(VIVO, ca.estado());
        assertEquals(id, ca.vivo());
        var cb = lido.de(b).orElseThrow();
        assertEquals(MORTO, cb.estado());
        assertEquals(1234, cb.tickMorte());
        assertNull(cb.vivo());
        lido.chamar(b, 99);
        var cc = RegistroCovis.carregar(lido.save(new CompoundTag(), null), null).de(b).orElseThrow();
        assertEquals(CHAMADO, cc.estado());
        assertEquals(99, cc.nasceEm());
    }

    @Test
    void covilEmEscolheOMaisPertoDentroDoRaio() {
        RegistroCovis r = new RegistroCovis();
        BlockPos a = new BlockPos(0, 0, 0), b = new BlockPos(30, 0, 0);
        r.registrar(a, "caldrax");
        r.registrar(b, "caldrax");
        assertEquals(b, r.covilEm(new BlockPos(20, 0, 0), c -> 20).orElseThrow().centro);
        assertEquals(a, r.covilEm(new BlockPos(5, 0, 0), c -> 20).orElseThrow().centro);
        assertTrue(r.covilEm(new BlockPos(0, 0, 100), c -> 20).isEmpty());
    }

    /** Revisão, rodada 1: estado desconhecido volta como morto (tick 0), sem derrubar os outros covis. */
    @Test
    void estadoDesconhecidoVoltaMorto() {
        RegistroCovis r = new RegistroCovis();
        BlockPos a = new BlockPos(0, 0, 0), b = new BlockPos(40, 0, 0);
        r.registrar(a, "caldrax");
        r.nasceu(a, UUID.randomUUID());
        r.registrar(b, "caldrax");
        r.morreu(b, 77);
        CompoundTag tag = r.save(new CompoundTag(), null);
        for (var t : tag.getList("covis", 10)) {
            CompoundTag c = (CompoundTag) t;
            if (c.getLong("centro") == a.asLong()) {
                c.putString("estado", "ADORMECIDO");
                c.putLong("tickMorte", 555);
            }
        }
        RegistroCovis lido = RegistroCovis.carregar(tag, null);
        assertEquals(MORTO, lido.de(a).orElseThrow().estado());
        assertEquals(0, lido.de(a).orElseThrow().tickMorte());
        assertEquals(77, lido.de(b).orElseThrow().tickMorte());
    }

    /** A morte só conta para o chefão vivo do covil, uma vez: a remoção depois da morte não muda o tick. */
    @Test
    void morteDeOutroChefaoNaoContaEARepeticaoNaoMuda() {
        RegistroCovis r = new RegistroCovis();
        BlockPos a = new BlockPos(0, 0, 0);
        UUID atual = UUID.randomUUID();
        r.registrar(a, "caldrax");
        r.nasceu(a, atual);
        r.morreu(a, 10, UUID.randomUUID());
        assertEquals(VIVO, r.de(a).orElseThrow().estado(), "um Caldrax antigo derrubou o atual");
        r.morreu(a, 20, atual);
        r.morreu(a, 60, atual);
        assertEquals(20, r.de(a).orElseThrow().tickMorte());
    }

    /** Bússola de vapor (PLAN-0014): a mais perto não visitada, dentro do raio; empate fica com a primeira dada. */
    @Test
    void buscaGuardadaRefazSoQuandoPrecisa() {
        long t = 10_000;
        assertFalse(BuscaCovil.refazer(t + 1, t, 10, true, true, false), "alvo não visitado, perto: vale");
        assertTrue(BuscaCovil.refazer(t + 1, t, 10, true, true, true), "alvo visitado");
        assertTrue(BuscaCovil.refazer(t + 1, t, BuscaCovil.ANDOU_REFAZ + 1, true, true, false), "andou");
        assertFalse(BuscaCovil.refazer(t + 1, t, BuscaCovil.ANDOU_REFAZ, true, true, false), "andou só o limite");
        assertTrue(BuscaCovil.refazer(t + 1, t, 0, false, true, false), "outra dimensão");
        assertFalse(BuscaCovil.refazer(t + BuscaCovil.VAZIA_VALE - 1, t, 0, true, false, false), "vazia, ainda no prazo");
        assertTrue(BuscaCovil.refazer(t + BuscaCovil.VAZIA_VALE, t, 0, true, false, false), "vazia, prazo vencido");
        assertFalse(BuscaCovil.refazer(t + BuscaCovil.VAZIA_VALE * 10, t, 0, true, true, false), "com alvo, o prazo não vence");
    }

    @Test
    void buscaPulaVisitadoRespeitaRaioEEmpate() {
        var perto = new BuscaCovil.Candidata(1, 0);      // centro a (24, 8)
        var meio = new BuscaCovil.Candidata(-3, 0);      // (−40, 8)
        var longe = new BuscaCovil.Candidata(10, 10);    // (168, 168)
        var empate = new BuscaCovil.Candidata(-2, 0);    // (−24, 8): mesma distância que "perto"
        var todas = java.util.List.of(longe, meio, perto, empate);
        assertEquals(java.util.List.of(perto, empate, meio, longe), BuscaCovil.ordenadas(0, 8, todas, java.util.Set.of(), 1000));
        assertEquals(java.util.List.of(empate, meio, longe), BuscaCovil.ordenadas(0, 8, todas, java.util.Set.of(perto.chave()), 1000));
        assertEquals(java.util.List.of(perto, empate, meio), BuscaCovil.ordenadas(0, 8, todas, java.util.Set.of(), 100));
        assertTrue(BuscaCovil.ordenadas(0, 8, todas, java.util.Set.of(), 10).isEmpty());
        // a chave é a mesma do ChunkPos do jogo (é o que Covis grava ao marcar)
        assertEquals(new net.minecraft.world.level.ChunkPos(-3, 7).toLong(), new BuscaCovil.Candidata(-3, 7).chave());
    }
}
