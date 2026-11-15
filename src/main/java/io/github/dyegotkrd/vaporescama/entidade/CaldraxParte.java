package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.entity.PartEntity;

/** Caixa de acerto de uma parte do Caldrax (cabeça, chifre, cauda), como as do Ender Dragon. O golpe vai para o Caldrax. */
public class CaldraxParte extends PartEntity<Caldrax> {
    public final String nome;
    private final EntityDimensions dimensoes;

    public CaldraxParte(Caldrax pai, String nome, float largura, float altura) {
        super(pai);
        this.nome = nome;
        this.dimensoes = EntityDimensions.scalable(largura, altura);
        refreshDimensions();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder dados) {}

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        return !isInvulnerableTo(fonte) && getParent().hurtParte(this, fonte, dano);
    }

    @Override
    public boolean is(Entity outra) {
        return this == outra || getParent() == outra;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        return dimensoes;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }
}
