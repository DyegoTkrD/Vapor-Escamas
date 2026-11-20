package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.MaquinaEstadosChefe;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import software.bernie.geckolib.animation.RawAnimation;

import java.util.List;

/**
 * Verme-broca (PLAN-0028): verme segmentado com broca na cabeça, fauna da toupeira-broca. Enterrado é um estado, não
 * bloco cavado (decisão do plano: mob que quebra bloco estraga base e não se testa): a caixa fica baixa, o dano recebido
 * vale {@code fracao_enterrado} e o único ataque é {@code emergir}, com tremor e terra saltando no aviso. Depois de
 * emergir fica exposto {@code ticks_exposto} ticks, com o {@code chicote}, e se enterra de novo. Sobre bloco fora da tag
 * {@code vaporescama:verme_cava} (pedra, ardósia, terra, cascalho) não se enterra e luta exposto. Ensina a ler o chão.
 */
public class VermeBroca extends Monstro implements Enemy {
    public static final String ID = "verme_broca";
    public static final List<String> ATAQUES = List.of("emergir", "chicote");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of());
    public static final TagKey<Block> CAVA = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "verme_cava"));
    private static final EntityDataAccessor<Boolean> ENTERRADO = SynchedEntityData.defineId(VermeBroca.class, EntityDataSerializers.BOOLEAN);
    private static final RawAnimation IDLE_ENTERRADO = RawAnimation.begin().thenLoop("idle_enterrado");
    private static final RawAnimation WALK_ENTERRADO = RawAnimation.begin().thenLoop("walk_enterrado");
    /** A caixa enterrada: um terço da altura (só o dorso fora do chão). Forma, não balanceamento. */
    private static final float ALTURA_ENTERRADO = 1 / 3f;

    private int ticksExposto;

    public VermeBroca(EntityType<? extends VermeBroca> tipo, Level nivel) {
        super(tipo, nivel);
        refreshDimensions(); // nasce enterrado: o construtor do jogo pôs a caixa do tipo, inteira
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
    protected void defineSynchedData(SynchedEntityData.Builder dados) {
        super.defineSynchedData(dados);
        dados.define(ENTERRADO, true);
    }

    public boolean enterrado() {
        return entityData.get(ENTERRADO);
    }

    private void enterrar(boolean sim) {
        entityData.set(ENTERRADO, sim);
        ticksExposto = 0;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> dado) {
        super.onSyncedDataUpdated(dado);
        if (ENTERRADO.equals(dado)) {
            refreshDimensions();
        }
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions d = super.getDefaultDimensions(pose);
        return enterrado() ? d.scale(1, ALTURA_ENTERRADO) : d;
    }

    /** O chão debaixo dele deixa cavar (tag {@code vaporescama:verme_cava}). */
    public boolean podeCavar() {
        return level().getBlockState(blockPosition().below()).is(CAVA);
    }

    /** Fora de chão cavável não fica enterrado; exposto há {@code ticks_exposto} ticks e parado, enterra-se de novo. */
    @Override
    protected void antesDaLuta(DadosMonstro.Criatura d) {
        if (enterrado()) {
            if (!podeCavar()) {
                enterrar(false);
            }
        } else if (++ticksExposto >= d.numero("ticks_exposto") && maquina.estado() == MaquinaEstadosChefe.Estado.OCIOSO && podeCavar()) {
            enterrar(true);
        }
    }

    /** Enterrado, só emerge; exposto, só o chicote. */
    @Override
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return enterrado() ? d.escolha().stream().filter(o -> o.ataque().equals("emergir")).toList() : sem(d.escolha(), "emergir");
    }

    /** O aviso do emergir se vê no chão: terra do bloco de baixo saltando em volta. */
    @Override
    protected void aviso(Player alvo, DadosMonstro.Criatura d) {
        super.aviso(alvo, d);
        if (maquina.ataque().nome().equals("emergir") && tickCount % 2 == 0 && level() instanceof ServerLevel s) {
            s.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level().getBlockState(blockPosition().below())),
                    getX(), getY() + 0.1, getZ(), 6, 0.6, 0.05, 0.6, 0.1);
        }
    }

    /** Ao golpear com o emergir, sai do chão: começa a contar o tempo exposto. */
    @Override
    protected void aoMudar(String anim, MaquinaEstadosChefe.Estado antes, RegistroAtaque ataqueAntes, DadosMonstro.Criatura d) {
        super.aoMudar(anim, antes, ataqueAntes, d);
        if (maquina.estado() == MaquinaEstadosChefe.Estado.GOLPE && maquina.ataque().nome().equals("emergir")) {
            enterrar(false);
        }
    }

    /** Enterrado, o golpe pega só o dorso: dano × {@code fracao_enterrado}. */
    @Override
    public boolean hurt(DamageSource fonte, float dano) {
        if (enterrado() && !level().isClientSide()) {
            var dados = DadosMonstro.de(ID);
            if (dados.isPresent()) {
                dano *= (float) dados.get().numero("fracao_enterrado");
            }
        }
        return super.hurt(fonte, dano);
    }

    @Override
    protected RawAnimation base(boolean andando) {
        return enterrado() ? (andando ? WALK_ENTERRADO : IDLE_ENTERRADO) : super.base(andando);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("enterrado", enterrado());
        tag.putInt("ticksExposto", ticksExposto);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("enterrado")) {
            entityData.set(ENTERRADO, tag.getBoolean("enterrado"));
        }
        ticksExposto = tag.getInt("ticksExposto");
    }
}
