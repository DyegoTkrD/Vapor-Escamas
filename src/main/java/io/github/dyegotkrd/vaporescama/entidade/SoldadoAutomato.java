package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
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
 * Soldado autômato (PLAN-0010): autômato a vapor, corpo a corpo, com a caldeira do peito como parte quebrável. Ataques
 * {@code estocada} (baioneta, linha curta) e {@code pistao} (martelo de cima, arco curto, pesado). Com a caldeira
 * quebrada o pistão perde força ({@code pistao_sem_caldeira}). Números em {@code monstro/soldado_automato.json}.
 */
public class SoldadoAutomato extends Monstro implements Enemy {
    public static final String ID = "soldado_automato";
    public static final List<String> ATAQUES = List.of("estocada", "pistao");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of("caldeira"));
    private static final EntityDataAccessor<Integer> ESTAGIO_CALDEIRA = SynchedEntityData.defineId(SoldadoAutomato.class, EntityDataSerializers.INT);

    private final ParteMonstro caldeira = new ParteMonstro(this, "caldeira", 0.6f, 0.6f);

    public SoldadoAutomato(EntityType<? extends SoldadoAutomato> tipo, Level nivel) {
        super(tipo, nivel);
        definirPartes(caldeira);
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
        dados.define(ESTAGIO_CALDEIRA, 0);
    }

    @Override
    protected EntityDataAccessor<Integer> estagioDe(String parte) {
        if (!parte.equals("caldeira")) {
            throw new IllegalArgumentException(parte);
        }
        return ESTAGIO_CALDEIRA;
    }

    /**
     * Medidas do modelo (tools/arte/modelos/soldado_automato.py): a caldeira vai de 1,0 a 1,5 de altura e sai 0,375 à
     * frente do tronco. A caixa passa um pouco da frente do corpo, para o golpe de frente no peito pegar nela.
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        colocar(caldeira, -Mth.sin(yaw), Mth.cos(yaw), 0.3, 0.95);
    }

    /** Sem a caldeira, o pistão perde a pressão: dano × {@code pistao_sem_caldeira}. */
    @Override
    protected RegistroAtaque efetivo(RegistroAtaque a, DadosMonstro.Criatura d) {
        if (!a.nome().equals("pistao") || !quebrada("caldeira")) {
            return a;
        }
        return new RegistroAtaque(a.nome(), a.aviso(), a.golpe(), a.recuperacao(), a.janelaInicio(), a.janelaFim(), a.forma(),
                a.dano() * d.numero("pistao_sem_caldeira"), a.pesado());
    }

    /**
     * Nascido no mundo (spawn natural ou geração), vem com a matilha: com chance {@code chance_caes}, de {@code caes_min}
     * a {@code caes_max} cães mecânicos em volta. Ovo e comando não trazem cães.
     */
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor nivel, DifficultyInstance dificuldade, MobSpawnType motivo,
                                        @Nullable SpawnGroupData grupo) {
        SpawnGroupData r = super.finalizeSpawn(nivel, dificuldade, motivo, grupo);
        if (motivo == MobSpawnType.NATURAL || motivo == MobSpawnType.CHUNK_GENERATION) {
            DadosMonstro.de(ID).ifPresent(d -> trazerCaes(nivel, dificuldade, d));
        }
        return r;
    }

    /** Quantos cães, pelo JSON (público para os testes). */
    public int caes(DadosMonstro.Criatura d, net.minecraft.util.RandomSource acaso) {
        if (acaso.nextDouble() >= d.numero("chance_caes")) {
            return 0;
        }
        int min = (int) d.numero("caes_min"), max = Math.max(min, (int) d.numero("caes_max"));
        return min + acaso.nextInt(max - min + 1);
    }

    /** Os cães nascem a até 1,5 bloco em volta, em lugar sem bloco (até 3 tentativas cada); sem lugar, o cão não vem. */
    private void trazerCaes(ServerLevelAccessor nivel, DifficultyInstance dificuldade, DadosMonstro.Criatura d) {
        int n = caes(d, getRandom());
        for (int i = 0; i < n; i++) {
            CaoMecanico cao = Mobs.CAO_MECANICO.get().create(nivel.getLevel());
            if (cao == null) {
                continue;
            }
            for (int tentativa = 0; tentativa < 3; tentativa++) {
                cao.moveTo(getX() + (getRandom().nextDouble() - 0.5) * 3, getY(), getZ() + (getRandom().nextDouble() - 0.5) * 3, getYRot(), 0);
                if (nivel.noCollision(cao)) {
                    cao.finalizeSpawn(nivel, dificuldade, MobSpawnType.REINFORCEMENT, null);
                    nivel.addFreshEntityWithPassengers(cao);
                    break;
                }
            }
        }
    }

    /** A caldeira solta placas rebitadas na hora da quebra, como o chifre do Caldrax. */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        soltar(parte, new ItemStack(Mobs.PLACA_REBITADA.get(), (int) d.numero("placas_quebra_caldeira")));
    }

    // shortcut: sons do jogo base, provisórios; o som próprio vem no PLAN-0012
    @Override
    public net.minecraft.sounds.SoundEvent somAviso(String ataque) {
        return ataque.equals("pistao") ? net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH : net.minecraft.sounds.SoundEvents.PISTON_CONTRACT;
    }

    @Override
    public net.minecraft.sounds.SoundEvent somGolpe(String ataque) {
        return ataque.equals("pistao") ? net.minecraft.sounds.SoundEvents.PISTON_EXTEND : net.minecraft.sounds.SoundEvents.IRON_GOLEM_ATTACK;
    }
}
