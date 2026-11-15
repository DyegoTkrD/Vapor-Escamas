package io.github.dyegotkrd.vaporescama.combate;

/** Vetor em blocos, sem classe do Minecraft (Arquitetura, invariante 4). */
public record Vetor(double x, double y, double z) {
    public Vetor menos(Vetor o) {
        return new Vetor(x - o.x, y - o.y, z - o.z);
    }

    /** Converte para o referencial de quem olha em {@code yaw} (graus, convenção do Minecraft: 0 olha para +Z). */
    public Local local(double yaw) {
        double r = Math.toRadians(yaw);
        double fx = -Math.sin(r), fz = Math.cos(r); // frente
        double frente = x * fx + z * fz;
        double direita = x * -fz + z * fx;
        return new Local(frente, y, direita);
    }

    /** Coordenadas relativas: {@code frente} adiante, {@code cima}, {@code direita}. */
    public record Local(double frente, double cima, double direita) {}
}
