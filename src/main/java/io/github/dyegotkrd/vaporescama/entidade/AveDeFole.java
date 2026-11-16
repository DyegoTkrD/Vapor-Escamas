package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * Ave de fole (PLAN-0010): voa (decisão "Voo da ave de fole": {@link FlyingMoveControl} e {@link FlyingPathNavigation}
 * sobre {@link Monstro}, como o papagaio e a abelha), paira {@code altura_voo} blocos acima do alvo e sopra a
 * {@code rajada} de ar quente para baixo, com dano de vapor. Números em {@code monstro/ave_de_fole.json}.
 */
public class AveDeFole extends Monstro implements Enemy {
    public static final String ID = "ave_de_fole";
    public static final List<String> ATAQUES = List.of("rajada");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    public AveDeFole(EntityType<? extends AveDeFole> tipo, Level nivel) {
        super(tipo, nivel);
        moveControl = new FlyingMoveControl(this, 20, true);
    }

    /** O voo exige o atributo; o valor de verdade vem do JSON ({@code velocidade}) no primeiro tick. */
    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes().add(Attributes.FLYING_SPEED);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    @Override
    protected PathNavigation createNavigation(Level nivel) {
        FlyingPathNavigation nav = new FlyingPathNavigation(this, nivel);
        nav.setCanOpenDoors(false);
        nav.setCanFloat(true);
        nav.setCanPassDoors(true);
        return nav;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new WaterAvoidingRandomFlyingGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void aplicarDados(DadosMonstro.Criatura d) {
        super.aplicarDados(d);
        getAttribute(Attributes.FLYING_SPEED).setBaseValue(d.velocidade());
    }

    /** Paira acima do alvo: a rajada sopra para baixo. */
    @Override
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        getMoveControl().setWantedPosition(alvo.getX(), alvo.getY() + d.numero("altura_voo"), alvo.getZ(), 1.0);
    }

    /** Ataca quando está em cima do alvo: a escolha lê a distância horizontal. */
    @Override
    protected double distanciaDeEscolha(Player alvo) {
        return Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
    }

    /** Ar quente: dano de vapor (PLAN-0009), que a proteção térmica reduz. */
    @Override
    protected DamageSource fonteDano(RegistroAtaque a) {
        return damageSources().source(io.github.dyegotkrd.vaporescama.equipamento.Habilidades.VAPOR, this);
    }

    @Override
    public boolean causeFallDamage(float distancia, float multiplicador, DamageSource fonte) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean noChao, BlockState estado, BlockPos pos) {}

    // shortcut: sons do jogo base, provisórios; o som próprio vem no PLAN-0012
    @Override
    public net.minecraft.sounds.SoundEvent somAviso(String ataque) {
        return net.minecraft.sounds.SoundEvents.PHANTOM_SWOOP;
    }

    @Override
    public net.minecraft.sounds.SoundEvent somGolpe(String ataque) {
        return net.minecraft.sounds.SoundEvents.BLAZE_SHOOT;
    }
}
