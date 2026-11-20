package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.core.BlockPos;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.control.FlyingMoveControl;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomFlyingGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Zangão de latão (PLAN-0028): inseto voador de engrenagens, fauna da vespa-rainha. Voa como a {@link AveDeFole}
 * ({@link FlyingMoveControl} e {@link FlyingPathNavigation} sobre {@link Monstro}; dois voadores ainda não pedem classe
 * base), mas paira {@code altura_voo} blocos acima do alvo, fora do alcance da lâmina, e {@code distancia_voo} de lado.
 * Ensina o alvo alto: só desce na {@code ferroada}, um mergulho até a altura do alvo, e fica lá durante a recuperação
 * (é a janela de quem não tem arma de fogo). Com o alvo bem embaixo, o {@code zumbido} (caixa para baixo).
 */
public class ZangaoDeLatao extends Monstro implements Enemy {
    public static final String ID = "zangao_de_latao";
    public static final List<String> ATAQUES = List.of("ferroada", "zumbido");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());

    /** A altura em que a ferroada desceu; o zangão fica nela até a recuperação acabar. */
    private double alturaMergulho;

    public ZangaoDeLatao(EntityType<? extends ZangaoDeLatao> tipo, Level nivel) {
        super(tipo, nivel);
        moveControl = new FlyingMoveControl(this, 20, true);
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

    /** Paira acima do alvo e de lado (do lado em que já está): a ferroada tem para onde ir. */
    @Override
    protected void perseguir(Player alvo, DadosMonstro.Criatura d) {
        Vec3 lado = position().subtract(alvo.position()).multiply(1, 0, 1);
        lado = lado.lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : lado.normalize();
        Vec3 alvoVoo = alvo.position().add(lado.scale(d.numero("distancia_voo"))).add(0, d.numero("altura_voo"), 0);
        getMoveControl().setWantedPosition(alvoVoo.x, alvoVoo.y, alvoVoo.z, 1.0);
    }

    /** Ataca de cima: a escolha lê a distância horizontal. */
    @Override
    protected double distanciaDeEscolha(Player alvo) {
        return Math.hypot(alvo.getX() - getX(), alvo.getZ() - getZ());
    }

    /** O mergulho: ao entrar no golpe da ferroada desce de uma vez à altura do alvo, se cabe lá. */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        super.aoMudar(anim, antes, ataqueAntes, d);
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE && maquina.ataque().nome().equals("ferroada")) {
            alturaMergulho = getTarget() != null ? getTarget().getY() : getY();
            if (level().noCollision(this, getBoundingBox().move(0, alturaMergulho - getY(), 0))) {
                setPos(getX(), alturaMergulho, getZ());
                setDeltaMovement(Vec3.ZERO); // sem o embalo do voo: para na altura do alvo, não passa nem volta a subir
            } else {
                alturaMergulho = getY(); // sem espaço embaixo, a ferroada sai de onde está
            }
        }
    }

    /** No aviso, paira onde está: o voo só segura a altura com um destino, e sem ele o zangão cairia durante o aviso. */
    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        super.aviso(alvo, d);
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 1.0);
    }

    /** No golpe e na recuperação da ferroada, fica na altura do mergulho: não volta a subir até a janela acabar. */
    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        var estado = maquina.estado();
        if ((estado == MaquinaEstadosChefe.Estado.GOLPE || estado == MaquinaEstadosChefe.Estado.RECUPERACAO)
                && maquina.ataque() != null && maquina.ataque().nome().equals("ferroada")) {
            getMoveControl().setWantedPosition(getX(), alturaMergulho, getZ(), 1.0);
        }
    }

    @Override
    public boolean causeFallDamage(float distancia, float multiplicador, DamageSource fonte) {
        return false;
    }

    @Override
    protected void checkFallDamage(double y, boolean noChao, BlockState estado, BlockPos pos) {}
}
