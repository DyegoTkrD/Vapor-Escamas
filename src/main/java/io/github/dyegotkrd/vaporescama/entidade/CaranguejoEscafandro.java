package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;

import java.util.List;

/**
 * Caranguejo-escafandro (PLAN-0029): caranguejo de ferro com um casco de escafandro nas costas, no fundo de rio e de
 * mar e na praia. Ensina que sair da água não salva: {@link Monstro} direto (não nada), com a navegação anfíbia da
 * tartaruga e do sapo e sem {@code FloatGoal}, então afunda, anda no fundo e sobe à margem atrás do jogador; respira
 * na água pela tag {@code minecraft:can_breathe_under_water}. A {@code pinca} pesada prende ({@code pinca_lentidao_*}:
 * preso dentro d'água, o ar corre); a {@code estocada} é o golpe curto. A {@code carapaca} é a parte, com dureza no JSON
 * (corte 3, como a porta do operário): quebrada, solta {@code placas_quebra_carapaca} placas de escafandro.
 */
public class CaranguejoEscafandro extends Monstro implements Enemy {
    public static final String ID = "caranguejo_escafandro";
    public static final List<String> ATAQUES = List.of("pinca", "estocada");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of("carapaca"));
    private static final EntityDataAccessor<Integer> ESTAGIO_CARAPACA = SynchedEntityData.defineId(CaranguejoEscafandro.class, EntityDataSerializers.INT);

    private final ParteMonstro carapaca = new ParteMonstro(this, "carapaca", 0.7f, 0.5f);

    public CaranguejoEscafandro(EntityType<? extends CaranguejoEscafandro> tipo, Level nivel) {
        super(tipo, nivel);
        setPathfindingMalus(PathType.WATER, 0f);
        moveControl = new Controle(this);
        definirPartes(carapaca);
    }

    /**
     * Fora d'água, o controle do jogo base. Dentro d'água, anda para o ponto do caminho e, se ele está acima, nada para
     * cima com o impulso de nado do jogo base (0,04 por tick, o do jogador segurando o pulo); para baixo, afunda sozinho.
     * Sem isso o caranguejo, que não nada, ficava no fundo com a margem acima dele. Não usa o pulo (revisão do PLAN-0029):
     * mob cuja navegação não boia ganha 0,3 por tick de pulo na água ({@code Mob.jumpInFluid}) e saía da água como
     * foguete, 6 blocos acima da margem; e o estado JUMPING do controle base só termina no chão, então, pulando a meia
     * água, o caranguejo ficava até 60 ticks sem andar, afundava e repetia (a falha intermitente do teste do anfíbio).
     */
    static final class Controle extends net.minecraft.world.entity.ai.control.MoveControl {
        Controle(net.minecraft.world.entity.Mob mob) {
            super(mob);
        }

        @Override
        public void tick() {
            if (!mob.isInWater() || operation != Operation.MOVE_TO && operation != Operation.JUMPING) {
                super.tick();
                return;
            }
            operation = Operation.WAIT;
            double dx = wantedX - mob.getX(), dy = wantedY - mob.getY(), dz = wantedZ - mob.getZ();
            if (dx * dx + dy * dy + dz * dz < MIN_SPEED_SQR) {
                mob.setZza(0);
                return;
            }
            mob.setYRot(rotlerp(mob.getYRot(), (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90f, MAX_TURN));
            mob.setSpeed((float) (speedModifier * mob.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)));
            if (dy > 0.1) {
                mob.setDeltaMovement(mob.getDeltaMovement().add(0, 0.04, 0));
            }
        }
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> disparaveis() {
        return DISPARAVEIS;
    }

    /** As metas de {@link Monstro} sem o {@code FloatGoal} (afunda) e com o passeio que não evita a água. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(5, new RandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected PathNavigation createNavigation(Level nivel) {
        return new AmphibiousPathNavigation(this, nivel);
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(ESTAGIO_CARAPACA, 0);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        if (!parte.equals("carapaca")) {
            throw new IllegalArgumentException(parte);
        }
        return ESTAGIO_CARAPACA;
    }

    /**
     * Medidas do modelo (tools/arte/modelos/caranguejo_escafandro.py): o casco vai de 0,44 a 0,84 de altura (a válvula,
     * até 0,9), centrado no meio do corpo. A caixa sobe acima da caixa do corpo (0,8): de cima se acerta o casco; de
     * frente e de lado, o corpo largo.
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        colocar(carapaca, -Mth.sin(yaw), Mth.cos(yaw), 0, 0.44);
    }

    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        soltar(parte, new ItemStack(Mobs.PLACA_DE_ESCAFANDRO.get(), (int) d.numero("placas_quebra_carapaca")));
    }

    @Override
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("pinca")) {
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) d.numero("pinca_lentidao_ticks"), (int) d.numero("pinca_lentidao_nivel")), this);
        }
    }
}
