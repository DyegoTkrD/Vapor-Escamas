package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Vetor;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.control.SmoothSwimmingLookControl;
import net.minecraft.world.entity.ai.control.SmoothSwimmingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomSwimmingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

/**
 * Base dos monstros que nadam (PLAN-0029): a piranha, a enguia, a sanguessuga e, depois, o leviatã de rio (PLAN-0034). O
 * laço de telegraph, as partes e os dados são os de {@link Monstro}; aqui só muda o corpo na água, como o golfinho:
 * navegação que não sai da água, controle de nado suave, passeio nadando (sem {@code FloatGoal}) e não é empurrado pela
 * correnteza. Respirar submerso é a tag {@code minecraft:can_breathe_under_water} (o método do jogo é final).
 *
 * <p>Em seco (balde, bomba, lago drenado) conta {@code ticks_seco} e morre de ressecamento: sem jogador na morte, sem drop
 * ({@code killed_by_player}), e drenar o lago não vira farm. O nadador só começa o ataque quando o alvo já está na forma
 * dele ({@link #alcanca}): chegando por cima ou por baixo, persegue até a altura certa.
 */
public abstract class MonstroAquatico extends Monstro {
    private int seco;

    protected MonstroAquatico(EntityType<? extends MonstroAquatico> tipo, Level nivel) {
        super(tipo, nivel);
        moveControl = new SmoothSwimmingMoveControl(this, 85, 10, 0.02f, 0.1f, true);
        lookControl = new SmoothSwimmingLookControl(this, 10);
        setPathfindingMalus(PathType.WATER, 0f);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new RandomSwimmingGoal(this, 1.0, 10));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level nivel) {
        return new WaterBoundPathNavigation(this, nivel);
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** Nasce dentro d'água: a conferência de {@code Mob} recusaria o líquido. */
    @Override
    public boolean checkSpawnObstruction(LevelReader nivel) {
        return nivel.isUnobstructed(this);
    }

    /**
     * Nado do golfinho: acelera pela velocidade do controle e a água freia 10% por tick; sem alvo, desce 0,005 por tick,
     * o que anula o 0,005 que o {@code SmoothSwimmingMoveControl} soma para cima (sem isso, todo nadador ocioso subia à
     * superfície a quase 1 bloco por segundo; revisão do PLAN-0029).
     */
    @Override
    public void travel(Vec3 vetor) {
        if (isEffectiveAi() && isInWater()) {
            moveRelative(getSpeed(), vetor);
            move(MoverType.SELF, getDeltaMovement());
            setDeltaMovement(getDeltaMovement().scale(0.9));
            if (getTarget() == null) {
                setDeltaMovement(getDeltaMovement().add(0, -0.005, 0));
            }
        } else {
            super.travel(vetor);
        }
    }

    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        seco = isInWaterOrBubble() ? 0 : seco + 1;
        if (seco >= d.numero("ticks_seco")) {
            hurt(damageSources().dryOut(), Float.MAX_VALUE);
        }
    }

    /** Ticks seguidos fora d'água (testes). */
    public int seco() {
        return seco;
    }

    @Override
    protected boolean alcanca(RegistroAtaque a, Player alvo) {
        return a.forma().contem(new Vetor(getX(), getY(), getZ()), direcao(alvo), new Vetor(alvo.getX(), alvo.getY() + 0.1, alvo.getZ()));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("seco", seco);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        seco = tag.getInt("seco");
    }
}
