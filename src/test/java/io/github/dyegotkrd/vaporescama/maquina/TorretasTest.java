package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.combate.Distracao;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Limite de torretas por dono e distração com imunidade (PLAN-0040, Fase 1). */
class TorretasTest {
    @Test
    void soAsMaisAntigasDoDonoTrabalham() {
        Torretas t = new Torretas();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        t.entrar(a, 30, 300); // a mais nova entra primeiro: a ordem é o tempo gravado, não a de chegada
        t.entrar(a, 10, 100);
        t.entrar(a, 20, 200);
        t.entrar(b, 40, 400);
        assertTrue(t.ativa(a, 10, 2), "a mais antiga parada");
        assertTrue(t.ativa(a, 20, 2), "a segunda parada");
        assertFalse(t.ativa(a, 30, 2), "a terceira trabalhando com limite 2");
        assertTrue(t.ativa(b, 40, 2), "a do outro dono entrou na conta do primeiro");
        assertFalse(t.ativa(b, 10, 2), "posição de outro dono ativa");
        t.sair(a, 10);
        assertTrue(t.ativa(a, 30, 2), "sair de uma ativa não ativou a terceira");
        assertFalse(t.ativa(a, 30, 0), "limite 0 ativo");
        t.entrar(a, 20, 500); // recolocada: entra de novo, agora a mais nova
        assertTrue(t.ativa(a, 30, 1), "a recolocada continuou na frente");
    }

    @Test
    void distracaoPegaUmaVezENaoDentroDaImunidade() {
        Distracao d = new Distracao();
        assertFalse(d.ativa(0), "distraído sem distração");
        assertTrue(d.tentar(100, 80, 200), "não pegou da primeira vez");
        assertTrue(d.ativa(179) && !d.ativa(180), "durou outra coisa que 80 ticks");
        assertFalse(d.tentar(150, 80, 200), "pegou de novo durante a distração");
        assertFalse(d.tentar(379, 80, 200), "pegou dentro da imunidade");
        assertFalse(d.ativa(379), "a tentativa recusada estendeu a distração");
        assertTrue(d.tentar(380, 40, 200), "não pegou depois da imunidade");
    }
}
