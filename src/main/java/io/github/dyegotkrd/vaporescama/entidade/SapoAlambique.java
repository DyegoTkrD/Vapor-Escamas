package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Sapo-alambique (PLAN-0028): sapo de cobre com um alambique de vidro nas costas, fauna do leviatã de rio. O
 * {@code alambique} é a parte (pouca vida, sem dureza): quebrado, o sapo perde o {@code cuspe} venenoso e a carcaça
 * estraga. A loot table só solta a {@code carcaca_de_sapo_alambique} com {@code alambique_inteiro} no NBT da morte e
 * com jogador matando: a caça limpa ("não bata nas costas"), o inverso do tier 1. A receita de dissecação e o reagente
 * são do PLAN-0030. Nasce perto d'água ({@code raio_agua}), em pântano.
 */
public class SapoAlambique extends Monstro implements Enemy {
    public static final String ID = "sapo_alambique";
    public static final List<String> ATAQUES = List.of("cuspe", "cabecada");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of("alambique"));
    /** Chave do NBT que a loot table confere ({@code minecraft:entity_properties}); mecânica, não número. */
    public static final String NBT_INTEIRO = "alambique_inteiro";
    private static final EntityDataAccessor<Integer> ESTAGIO_ALAMBIQUE = SynchedEntityData.defineId(SapoAlambique.class, EntityDataSerializers.INT);

    private final ParteMonstro alambique = new ParteMonstro(this, "alambique", 0.6f, 0.6f);

    public SapoAlambique(EntityType<? extends SapoAlambique> tipo, Level nivel) {
        super(tipo, nivel);
        definirPartes(alambique);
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
        dados.define(ESTAGIO_ALAMBIQUE, 0);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        if (!parte.equals("alambique")) {
            throw new IllegalArgumentException(parte);
        }
        return ESTAGIO_ALAMBIQUE;
    }

    /**
     * Medidas do modelo (tools/arte/modelos/sapo_alambique.py): o alambique fica nas costas, de 0,55 a 1,15 de altura e
     * centrado 0,15 atrás do meio do corpo. De cima e de trás o golpe pega o alambique; de frente, a cabeça (o corpo).
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        colocar(alambique, -Mth.sin(yaw), Mth.cos(yaw), -0.15, 0.55);
    }

    /** Sem o alambique, sem veneno: o cuspe sai da escolha. */
    @Override
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return quebrada("alambique") ? sem(d.escolha(), "cuspe") : d.escolha();
    }

    @Override
    protected void aoAcertar(Player p, RegistroAtaque a, DadosMonstro.Criatura d) {
        if (a.nome().equals("cuspe")) {
            p.addEffect(new MobEffectInstance(MobEffects.POISON, (int) d.numero("cuspe_veneno_ticks"), (int) d.numero("cuspe_veneno_nivel")), this);
        }
    }

    /** O estado que a loot table lê na morte (o NBT de quem morre é o que o {@code entity_properties} confere). */
    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        // Carregado e morto sem um tick, as partes ainda não existem: vale a vida lida do NBT (como em Monstro).
        boolean semPartes = partes.isEmpty() && partesSalvas != null && partesSalvas.contains("alambique");
        tag.putBoolean(NBT_INTEIRO, semPartes ? partesSalvas.getDouble("alambique") > 0 : !quebrada("alambique"));
    }
}
