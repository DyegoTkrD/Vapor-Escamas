package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Arraia de cobre (PLAN-0037): rio, lago e mar do Overworld, na superfície e submersa. Na água segue o olhar do piloto
 * em 3D (olhar para baixo mergulha); sem piloto fica parada onde está, sem afundar (as bexigas de ar). Em seco não anda:
 * encalha. Fora das {@code dimensoes} do JSON não entra ({@link Montaria#canChangeDimensions}); com {@code ar_do_piloto},
 * o piloto montado não gasta ar ({@code Montarias.aoRespirar}).
 *
 * <p>{@code velocidade} é o empurrão por tick na água; com o arrasto de {@link #ARRASTO} por tick, a velocidade final é
 * {@code velocidade / (1 − ARRASTO)} blocos por tick (0,04 → 0,4 bloco/tick, 8 blocos/s, a meta do barco).
 */
public class ArraiaDeCobre extends Montaria {
    public static final String ID = "arraia_de_cobre";
    /** Fração da velocidade que fica a cada tick na água, a do golfinho do jogo base: controle de movimento, não balanceamento. */
    static final double ARRASTO = 0.9;

    public ArraiaDeCobre(EntityType<? extends ArraiaDeCobre> tipo, Level nivel) {
        super(tipo, nivel);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Item item() {
        return Montarias.ITEM_ARRAIA.get();
    }

    /** O olhar inteiro, não a metade do cavalo: é ele que decide subir ou mergulhar. */
    @Override
    protected void tickRidden(Player piloto, Vec3 entrada) {
        super.tickRidden(piloto, entrada);
        setXRot(piloto.getXRot());
    }

    /** Em seco, nada: encalha. */
    @Override
    protected Vec3 getRiddenInput(Player piloto, Vec3 entrada) {
        return isInWater() ? super.getRiddenInput(piloto, entrada) : Vec3.ZERO;
    }

    @Override
    public void travel(Vec3 entrada) {
        if (!isControlledByLocalInstance() || !isInWater()) {
            super.travel(entrada);
            return;
        }
        Vec3 frente = Vec3.directionFromRotation(getXRot(), getYRot());
        Vec3 esquerda = Vec3.directionFromRotation(0, getYRot() - 90); // xxa positivo é a tecla A, como no moveRelative
        setDeltaMovement(getDeltaMovement().add(frente.scale(entrada.z).add(esquerda.scale(entrada.x)).scale(getSpeed())));
        move(MoverType.SELF, getDeltaMovement());
        setDeltaMovement(getDeltaMovement().scale(ARRASTO));
        calculateEntityAnimation(true);
    }
}
