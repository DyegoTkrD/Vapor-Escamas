package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PlayerRideableJumping;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Andarilho de pistão (PLAN-0037): bípede de pernas de pistão para cruzar o Overworld. Anda como o cavalo, sobe um
 * {@code degrau} sem pular e o espaço dá um pulo fixo de {@code salto} (sem carga: o jogo só avisa o pulo da montaria ao
 * soltar a tecla, pelo {@link PlayerRideableJumping}, e a força pedida é ignorada). Na água funda afunda e anda no fundo;
 * o piloto gasta ar.
 */
public class AndarilhoDePistao extends Montaria implements PlayerRideableJumping {
    public static final String ID = "andarilho_de_pistao";
    private boolean puloPedido;

    public AndarilhoDePistao(EntityType<? extends AndarilhoDePistao> tipo, Level nivel) {
        super(tipo, nivel);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Item item() {
        return Montarias.ITEM_ANDARILHO.get();
    }

    /** No chão, com pulo pedido: sobe com o {@code JUMP_STRENGTH} (o {@code salto} do JSON), como o pulo do cavalo. */
    @Override
    protected void tickRidden(Player piloto, Vec3 entrada) {
        super.tickRidden(piloto, entrada);
        if (isControlledByLocalInstance() && onGround()) {
            if (puloPedido) {
                Vec3 v = getDeltaMovement();
                setDeltaMovement(v.x, getJumpPower(), v.z);
                hasImpulse = true;
                net.neoforged.neoforge.common.CommonHooks.onLivingJump(this);
            }
            puloPedido = false;
        }
    }

    @Override
    public void onPlayerJump(int forca) {
        puloPedido = true;
    }

    @Override
    public boolean canJump() {
        return isVehicle();
    }

    @Override
    public void handleStartJump(int forca) {}

    @Override
    public void handleStopJump() {}
}
