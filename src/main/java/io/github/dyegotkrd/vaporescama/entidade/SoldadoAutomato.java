package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.combate.RegistroAtaque;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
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

    /** Valores padrão do jogo; vida e velocidade de verdade vêm do JSON no primeiro tick. */
    public static AttributeSupplier.Builder atributos() {
        return Mob.createMobAttributes();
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

    /** A caldeira solta placas rebitadas na hora da quebra, como o chifre do Caldrax. */
    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        soltar(parte, new ItemStack(Mobs.PLACA_REBITADA.get(), (int) d.numero("placas_quebra_caldeira")));
    }
}
