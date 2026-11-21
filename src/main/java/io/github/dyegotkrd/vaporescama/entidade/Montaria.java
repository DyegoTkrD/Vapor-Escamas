package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * Montaria construída (PLAN-0037): máquina sem IA que só anda com o dono montado. O que é igual no andarilho e na arraia
 * fica aqui: dono, montar, recolher, controle pelo piloto, números do JSON como atributos, atordoamento, dimensões
 * permitidas e a morte que devolve o item. A diferença é o movimento ({@code travel}) e o que cada uma faz com o piloto.
 *
 * <p>O jogo simula a montaria controlada no cliente do piloto ({@code LivingEntity.travelRidden}): no servidor ela fica
 * parada, e por isso todo número de movimento vira atributo (sincronizado) e os dois fatores de direção vão em dado
 * sincronizado da entidade. Sem pacote próprio.
 */
public abstract class Montaria extends PathfinderMob implements GeoEntity, OwnableEntity {
    public static final String CONTROLADOR = "principal";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final EntityDataAccessor<Optional<UUID>> DONO = SynchedEntityData.defineId(Montaria.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Float> FATOR_RE = SynchedEntityData.defineId(Montaria.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> FATOR_LADO = SynchedEntityData.defineId(Montaria.class, EntityDataSerializers.FLOAT);
    /** {@code ar_do_piloto} na entidade: o ar do piloto também corre no cliente, que não tem os dados do servidor (revisão). */
    private static final EntityDataAccessor<Boolean> AR_DO_PILOTO = SynchedEntityData.defineId(Montaria.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    /** Tempo de jogo até quando não aceita piloto, depois de derrubada. */
    private long atordoadaAte;

    protected Montaria(EntityType<? extends Montaria> tipo, Level nivel) {
        super(tipo, nivel);
        setPersistenceRequired();
    }

    /** Nome do arquivo em {@code montaria/}, do modelo, das animações e dos sons. */
    public abstract String id();

    /** O item que a coloca no mundo e que ela vira ao ser recolhida ou destruída. */
    public abstract Item item();

    public Optional<DadosMontaria.Montaria> dados() {
        return DadosMontaria.de(id());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(DONO, Optional.empty());
        dados.define(FATOR_RE, 0f);
        dados.define(FATOR_LADO, 0f);
        dados.define(AR_DO_PILOTO, false);
    }

    // ------------------------------------------------------------------ dono

    @Override
    public UUID getOwnerUUID() {
        return entityData.get(DONO).orElse(null);
    }

    public void definirDono(UUID dono) {
        entityData.set(DONO, Optional.ofNullable(dono));
    }

    public boolean dono(Player p) {
        return p.getUUID().equals(getOwnerUUID());
    }

    // ------------------------------------------------------------------ números

    /** Vida (mantendo a fração), movimento, salto, degrau e queda segura do JSON; a cada tick, para o /reload valer. */
    public void aplicarDados(DadosMontaria.Montaria d) {
        var vida = getAttribute(Attributes.MAX_HEALTH);
        if (vida.getBaseValue() != d.vida()) {
            float fracao = getHealth() / getMaxHealth();
            vida.setBaseValue(d.vida());
            setHealth(getMaxHealth() * fracao);
        }
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(d.velocidade());
        getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(d.salto());
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(d.degrau());
        getAttribute(Attributes.SAFE_FALL_DISTANCE).setBaseValue(d.quedaSegura());
        entityData.set(FATOR_RE, (float) d.fatorRe());
        entityData.set(FATOR_LADO, (float) d.fatorLado());
        entityData.set(AR_DO_PILOTO, d.arDoPiloto());
    }

    /** Se o piloto montado não gasta ar; lido do dado sincronizado, igual no servidor e no cliente do piloto. */
    public boolean arDoPiloto() {
        return entityData.get(AR_DO_PILOTO);
    }

    @Override
    public void aiStep() {
        if (!level().isClientSide()) {
            dados().ifPresent(this::aplicarDados);
        }
        super.aiStep();
    }

    // ------------------------------------------------------------------ controle pelo piloto

    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p ? p : null;
    }

    /** O corpo segue o olhar do piloto, como o cavalo. */
    @Override
    protected void tickRidden(Player piloto, Vec3 entrada) {
        super.tickRidden(piloto, entrada);
        setRot(piloto.getYRot(), piloto.getXRot() * 0.5f);
        yRotO = yBodyRot = yHeadRot = getYRot();
    }

    /** W para a frente; ré e lados pelos fatores do JSON. */
    @Override
    protected Vec3 getRiddenInput(Player piloto, Vec3 entrada) {
        float frente = piloto.zza <= 0 ? piloto.zza * entityData.get(FATOR_RE) : piloto.zza;
        return new Vec3(piloto.xxa * entityData.get(FATOR_LADO), 0, frente);
    }

    @Override
    protected float getRiddenSpeed(Player piloto) {
        return (float) getAttributeValue(Attributes.MOVEMENT_SPEED);
    }

    // ------------------------------------------------------------------ montar, recolher, atordoar

    /**
     * Só o dono: clique monta; agachado e com a mão vazia, recolhe (a entidade some e o item volta). Atordoada, recusa o
     * piloto e o recolher. Outro jogador não faz nada.
     */
    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand mao) {
        if (!dono(p)) {
            return InteractionResult.PASS;
        }
        boolean recolher = p.isSecondaryUseActive();
        if (recolher && !p.getItemInHand(mao).isEmpty() || !recolher && isVehicle()) {
            return InteractionResult.PASS;
        }
        if (!level().isClientSide()) {
            // Atordoada, também não se recolhe: recolher e recolocar apagava o atordoamento (revisão).
            if (atordoada()) {
                p.displayClientMessage(net.minecraft.network.chat.Component.translatable("vaporescama.montaria.atordoada"), true);
                return InteractionResult.FAIL;
            }
            if (recolher) {
                recolher(p);
            } else if (p.startRiding(this)) {
                tocar(Sons.de(id() + ".montar"));
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide());
    }

    /** A entidade some e o dono recebe o item (no chão, se o inventário estiver cheio). */
    public void recolher(Player p) {
        ejectPassengers();
        discard();
        ItemStack item = new ItemStack(item());
        if (!p.addItem(item)) {
            p.drop(item, false);
        }
    }

    @Override
    protected boolean canAddPassenger(Entity passageiro) {
        return super.canAddPassenger(passageiro) && !atordoada();
    }

    public boolean atordoada() {
        return level().getGameTime() < atordoadaAte;
    }

    /** Golpe que derruba (PLAN-0037, combate): o piloto desce e ela recusa piloto por {@code ticks_atordoada}. */
    public void derrubar(Player piloto) {
        if (piloto.getVehicle() != this) {
            return;
        }
        piloto.stopRiding();
        atordoadaAte = level().getGameTime() + dados().map(DadosMontaria.Montaria::ticksAtordoada).orElse(0);
        triggerAnim(CONTROLADOR, "atordoada");
        tocar(Sons.de(id() + ".atordoada"));
    }

    // ------------------------------------------------------------------ dano, morte e dimensões

    /** Golpe de jogador não a fere (nem o do dono): ela só perde vida para o ambiente. */
    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        if (fonte.getEntity() instanceof Player) {
            return false;
        }
        return super.hurt(fonte, dano);
    }

    /**
     * Vida zerada: vira o item no chão, inteira (o item resiste a fogo). Só o dono o pega, e ele não some com o tempo:
     * senão quem não pode recolher a montaria a empurrava para a morte e levava o item (revisão).
     */
    @Override
    public void die(DamageSource fonte) {
        super.die(fonte);
        if (dead && !level().isClientSide()) { // morte cancelada por evento (outro mod) não solta o item: seria duplicação
            var item = spawnAtLocation(new ItemStack(item()));
            if (item != null && getOwnerUUID() != null) {
                item.setTarget(getOwnerUUID());
                item.setUnlimitedLifetime();
            }
        }
    }

    /** Laço não prende: com ele, qualquer jogador arrastava a montaria alheia (revisão). */
    @Override
    public boolean canBeLeashed() {
        return false;
    }

    @Override
    protected void tickDeath() {
        if (!level().isClientSide() && !isRemoved()) {
            remove(RemovalReason.KILLED);
        }
    }

    @Override
    protected boolean shouldDropLoot() {
        return false;
    }

    /** Portal para uma dimensão fora da lista do JSON não leva (a arraia não desce ao Abismo). */
    @Override
    public boolean canChangeDimensions(Level de, Level para) {
        return dados().map(d -> d.permite(para.dimension().location().toString())).orElse(true) && super.canChangeDimensions(de, para);
    }

    @Override
    public boolean removeWhenFarAway(double distancia) {
        return false;
    }

    protected void tocar(SoundEvent som) {
        if (som != null) {
            level().playSound(null, getX(), getY(), getZ(), som, SoundSource.NEUTRAL, 1f, 1f);
        }
    }

    @Override
    public SoundEvent getAmbientSound() {
        return Sons.de(id() + ".motor");
    }

    @Override
    public SoundSource getSoundSource() {
        return SoundSource.NEUTRAL;
    }

    // ------------------------------------------------------------------ salvar

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (getOwnerUUID() != null) {
            tag.putUUID("dono", getOwnerUUID());
        }
        tag.putLong("atordoadaAte", atordoadaAte);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        definirDono(tag.hasUUID("dono") ? tag.getUUID("dono") : null);
        atordoadaAte = tag.getLong("atordoadaAte");
    }

    // ------------------------------------------------------------------ animação

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controladores) {
        controladores.add(new AnimationController<>(this, CONTROLADOR, 4, estado -> estado.setAndContinue(estado.isMoving() ? WALK : IDLE))
                .triggerableAnim("atordoada", RawAnimation.begin().then("atordoada", Animation.LoopType.DEFAULT)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
