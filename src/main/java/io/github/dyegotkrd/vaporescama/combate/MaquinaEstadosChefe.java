package io.github.dyegotkrd.vaporescama.combate;

/**
 * Ciclo de luta do chefão: ocioso → aviso → golpe → recuperação → ocioso; tombo interrompe qualquer estado.
 * Avança um tick por chamada; devolve a animação a disparar quando o estado muda (o servidor a manda ao cliente).
 */
public final class MaquinaEstadosChefe {
    public enum Estado { OCIOSO, AVISO, GOLPE, RECUPERACAO, TOMBO }

    private Estado estado = Estado.OCIOSO;
    private RegistroAtaque ataque;
    private int ticks;
    private int duracaoTombo;

    public Estado estado() {
        return estado;
    }

    public RegistroAtaque ataque() {
        return ataque;
    }

    /** Começa um ataque; só a partir do ocioso. Devolve a animação de aviso, ou null se não pôde. */
    public String iniciar(RegistroAtaque novo) {
        if (estado != Estado.OCIOSO) {
            return null;
        }
        ataque = novo;
        return entrar(novo.aviso() > 0 ? Estado.AVISO : Estado.GOLPE);
    }

    /** Derruba o chefão por {@code duracao} ticks, de qualquer estado. */
    public String tombar(int duracao) {
        ataque = null;
        duracaoTombo = duracao;
        return entrar(Estado.TOMBO);
    }

    /** Avança um tick. Devolve a animação do novo estado, se mudou; null se não. */
    public String tick() {
        ticks++;
        return switch (estado) {
            case OCIOSO -> null;
            case AVISO -> ticks >= ataque.aviso() ? entrar(Estado.GOLPE) : null;
            case GOLPE -> ticks >= ataque.golpe() ? entrar(ataque.recuperacao() > 0 ? Estado.RECUPERACAO : Estado.OCIOSO) : null;
            case RECUPERACAO -> ticks >= ataque.recuperacao() ? entrar(Estado.OCIOSO) : null;
            case TOMBO -> ticks >= duracaoTombo ? entrar(Estado.OCIOSO) : null;
        };
    }

    /** No golpe, dentro da janela de dano. */
    public boolean janelaAtiva() {
        return estado == Estado.GOLPE && ticks >= ataque.janelaInicio() && ticks < ataque.janelaFim();
    }

    /** Duração do último tombo, em ticks (o {@code tombo_longo} do PLAN-0038 a estica). */
    public int duracaoTombo() {
        return duracaoTombo;
    }

    /** Ticks desde a entrada no estado atual. */
    public int ticksNoEstado() {
        return ticks;
    }

    private String entrar(Estado novo) {
        estado = novo;
        ticks = 0;
        return switch (novo) {
            case OCIOSO -> "idle";
            case AVISO -> "telegraph." + ataque.nome();
            case GOLPE -> "attack." + ataque.nome();
            case RECUPERACAO -> "recover." + ataque.nome();
            case TOMBO -> "stagger";
        };
    }
}
