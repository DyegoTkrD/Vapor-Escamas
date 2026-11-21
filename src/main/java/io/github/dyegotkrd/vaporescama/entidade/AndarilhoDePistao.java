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

    /** O pé de latão no chão, no lugar do passo do bloco. */
    @Override
    protected void playStepSound(net.minecraft.core.BlockPos pos, net.minecraft.world.level.block.state.BlockState bloco) {
        var som = io.github.dyegotkrd.vaporescama.som.Sons.de(ID + ".passo");
        if (som != null) {
            playSound(som, 0.5f, 1f);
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
