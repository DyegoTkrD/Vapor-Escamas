package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.equipamento.Chamariz;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Drone-chamariz (PLAN-0040): entidade sem IA, desenhada com o próprio item. Nasce no ponto mirado, distrai na hora todo
 * {@link Monstro} a até {@code raio} ({@link Monstro#distrair}; chefão por {@code distracao_chefe}), paira
 * {@code duracao} ticks e volta ao inventário do dono (sem ele, ou cheio, cai no chão onde estava). Não leva dano, não
 * tira vida e não entra no alvo de ninguém.
 */
public class Drone extends Entity implements ItemSupplier {
    /** Ritmo do zumbido enquanto paira, em ticks: o som tem 0,9 s. Apresentação, não regra. */
    private static final int ZUMBIDO = 18;
    private UUID dono;
    private int idade;
    private int duracao;

    public Drone(EntityType<? extends Drone> tipo, Level nivel) {
        super(tipo, nivel);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Põe o drone no ponto e distrai em volta, já (público para os testes, que passam outro raio). */
    public static Drone lancar(Level nivel, Player dono, Vec3 ponto, Chamariz c) {
        Drone d = new Drone(Mobs.DRONE.get(), nivel);
        d.setPos(ponto);
        d.dono = dono.getUUID();
        d.duracao = c.duracao();
        nivel.addFreshEntity(d);
        double r2 = c.raio() * c.raio();
        for (Monstro m : nivel.getEntitiesOfClass(Monstro.class, d.getBoundingBox().inflate(c.raio()), m -> m.isAlive() && m.distanceToSqr(ponto) <= r2)) {
            m.distrair(ponto, m instanceof Chefe ? c.distracaoChefe() : c.distracao(), c.imunidade());
        }
        return d;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide()) {
            return;
        }
        if (idade % ZUMBIDO == 0) {
            level().playSound(null, getX(), getY(), getZ(), Sons.DRONE.get(), SoundSource.NEUTRAL, 1f, 1f);
        }
        if (++idade >= duracao) {
            devolver();
            discard();
        }
    }

    private void devolver() {
        ItemStack item = getItem();
        Player p = dono == null ? null : level().getPlayerByUUID(dono);
        if (p == null || !p.isAlive() || !p.getInventory().add(item)) {
            spawnAtLocation(item);
        }
    }

    /** Quem lançou (testes). */
    public UUID dono() {
        return dono;
    }

    @Override
    public ItemStack getItem() {
        return new ItemStack(Mobs.DRONE_CHAMARIZ.get());
    }

    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder construtor) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        dono = tag.hasUUID("dono") ? tag.getUUID("dono") : null;
        idade = tag.getInt("idade");
        duracao = tag.getInt("duracao");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (dono != null) {
            tag.putUUID("dono", dono);
        }
        tag.putInt("idade", idade);
        tag.putInt("duracao", duracao);
    }
}
