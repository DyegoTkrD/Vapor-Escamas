package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.Regras;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Operário de forja (PLAN-0028): autômato corpulento, fauna do colosso de fornalha. Carrega a porta de uma fornalha
 * como escudo: a {@code porta} é a parte, com dureza no JSON (3: a arma do tier 1 ricocheteia), e cobre a frente.
 * Ensina o corte 3 (ou contornar: pelas costas o corpo leva o dano cheio). Ataques {@code martelada} (arco, pesado) e
 * {@code empurrao} (a porta à frente, linha curta); sem a porta, o empurrão sai da escolha.
 */
public class OperarioDeForja extends Monstro implements Enemy {
    public static final String ID = "operario_de_forja";
    public static final List<String> ATAQUES = List.of("martelada", "empurrao");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of("porta"));
    private static final EntityDataAccessor<Integer> ESTAGIO_PORTA = SynchedEntityData.defineId(OperarioDeForja.class, EntityDataSerializers.INT);

    private final ParteMonstro porta = new ParteMonstro(this, "porta", 0.9f, 1.45f);

    public OperarioDeForja(EntityType<? extends OperarioDeForja> tipo, Level nivel) {
        super(tipo, nivel);
        definirPartes(porta);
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
        dados.define(ESTAGIO_PORTA, 0);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        if (!parte.equals("porta")) {
            throw new IllegalArgumentException(parte);
        }
        return ESTAGIO_PORTA;
    }

    /**
     * Medidas do modelo (tools/arte/modelos/operario_de_forja.py): a porta vai de 0,25 a 1,65 de altura e fica de 0,44 a
     * 0,56 bloco à frente, 0,9 de largura. A caixa (0,9 de lado) vai de 0,15 a 1,05 à frente: de frente o golpe pega a
     * porta antes do corpo (que chega a 0,5); pelo lado (a caixa vai a 0,45, o corpo a 0,5) e por trás, o corpo.
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        colocar(porta, -Mth.sin(yaw), Mth.cos(yaw), 0.6, 0.2);
    }

    /** Sem a porta, nada para empurrar: o empurrão sai da escolha. */
    @Override
    public List<Regras.Opcao> escolha(DadosMonstro.Criatura d) {
        return quebrada("porta") ? sem(d.escolha(), "empurrao") : d.escolha();
    }

    /**
     * Nascido no mundo (spawn natural ou geração), vem com a escolta: com chance {@code chance_atirador}, um atirador de
     * rebites a até 1,5 bloco, em lugar livre (até 3 tentativas). Ovo e comando vêm sozinhos. Como os cães do soldado.
     */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor nivel, DifficultyInstance dificuldade, MobSpawnType motivo,
                                        @Nullable SpawnGroupData grupo) {
        SpawnGroupData r = super.finalizeSpawn(nivel, dificuldade, motivo, grupo);
        if ((motivo == MobSpawnType.NATURAL || motivo == MobSpawnType.CHUNK_GENERATION)
                && DadosMonstro.de(ID).map(d -> getRandom().nextDouble() < d.numero("chance_atirador")).orElse(false)) {
            AtiradorDeRebites atirador = Mobs.ATIRADOR_DE_REBITES.get().create(nivel.getLevel());
            for (int tentativa = 0; atirador != null && tentativa < 3; tentativa++) {
                atirador.moveTo(getX() + (getRandom().nextDouble() - 0.5) * 3, getY(), getZ() + (getRandom().nextDouble() - 0.5) * 3, getYRot(), 0);
                if (nivel.noCollision(atirador)) {
                    atirador.finalizeSpawn(nivel, dificuldade, MobSpawnType.REINFORCEMENT, null);
                    nivel.addFreshEntityWithPassengers(atirador);
                    break;
                }
            }
        }
        return r;
    }

    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        soltar(parte, new ItemStack(Mobs.PLACA_DE_FORNALHA.get(), (int) d.numero("placas_quebra_porta")));
    }
}
