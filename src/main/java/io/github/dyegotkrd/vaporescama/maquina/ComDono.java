package io.github.dyegotkrd.vaporescama.maquina;

import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

/**
 * Bloco-entidade que guarda quem o colocou (PLAN-0011): os perks do Engenheiro valem nas máquinas dele. Gravado por
 * {@code EventosRpg} no {@code EntityPlaceEvent}; colocado sem jogador (comando, estrutura), fica sem dono.
 */
public interface ComDono {
    void definirDono(ServerPlayer jogador);

    UUID dono();
}
