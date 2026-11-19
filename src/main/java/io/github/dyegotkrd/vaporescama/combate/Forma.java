package io.github.dyegotkrd.vaporescama.combate;

/**
 * Área que um golpe atinge, relativa ao monstro (posição e para onde olha). O servidor decide o acerto por esta forma,
 * não pela animação (Arquitetura, invariante 1). Medidas em blocos e graus.
 */
public sealed interface Forma {
    boolean contem(Vetor.Local p);

    default boolean contem(Vetor origem, double yaw, Vetor ponto) {
        return contem(ponto.menos(origem).local(yaw));
    }

    /** Até onde, no plano, a forma chega a partir do monstro (a resposta "alvo no alto" só vale dentro disso). */
    double alcance();

    /** Cone para a frente: até {@code alcance}, com {@code abertura} total em graus, entre duas alturas. */
    record Cone(double alcance, double abertura, double alturaMin, double alturaMax) implements Forma {
        public boolean contem(Vetor.Local p) {
            double dist = Math.hypot(p.frente(), p.direita());
            double ang = Math.toDegrees(Math.atan2(Math.abs(p.direita()), p.frente()));
            return dist <= alcance && ang <= abertura / 2 && p.cima() >= alturaMin && p.cima() <= alturaMax;
        }
    }

    /** Anel cortado (varrida de cauda): entre dois raios, numa abertura centrada em {@code direcao} (0 = frente, 180 = trás). */
    record Arco(double raioInterno, double raioExterno, double direcao, double abertura, double altura) implements Forma {
        public double alcance() {
            return raioExterno;
        }

        public boolean contem(Vetor.Local p) {
            double dist = Math.hypot(p.frente(), p.direita());
            double ang = Math.toDegrees(Math.atan2(p.direita(), p.frente()));
            double diff = Math.abs(((ang - direcao) % 360 + 540) % 360 - 180);
            return dist >= raioInterno && dist <= raioExterno && diff <= abertura / 2 && p.cima() >= 0 && p.cima() <= altura;
        }
    }

    /** Faixa reta à frente (investida): {@code comprimento} adiante, {@code largura} total, {@code altura}. */
    record Linha(double comprimento, double largura, double altura) implements Forma {
        public double alcance() {
            return comprimento;
        }

        public boolean contem(Vetor.Local p) {
            return p.frente() >= 0 && p.frente() <= comprimento && Math.abs(p.direita()) <= largura / 2
                    && p.cima() >= 0 && p.cima() <= altura;
        }
    }

    /** Caixa em volta de um centro relativo (explosão do superaquecimento). */
    record Caixa(double frente, double cima, double direita, double meiaFrente, double meiaAltura, double meiaLado) implements Forma {
        public double alcance() {
            return Math.hypot(Math.abs(frente) + meiaFrente, Math.abs(direita) + meiaLado);
        }

        public boolean contem(Vetor.Local p) {
            return Math.abs(p.frente() - frente) <= meiaFrente && Math.abs(p.cima() - cima) <= meiaAltura
                    && Math.abs(p.direita() - direita) <= meiaLado;
        }
    }
}
