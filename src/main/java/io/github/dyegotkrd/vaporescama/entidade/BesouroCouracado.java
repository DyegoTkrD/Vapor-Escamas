package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Besouro couraçado de caverna (PLAN-0010): a carapaça é a parte, com dureza no JSON, e ensina o ricochete antes do
 * próximo chefão: arma de corte abaixo da dureza ricocheteia nela; a cabeça, de frente, não tem carapaça. Ataques
 * {@code investida} (linha curta) e {@code mordida} (arco pequeno). Nasce no escuro, abaixo de {@code altura_max_spawn}.
 */
public class BesouroCouracado extends Monstro implements Enemy {
    public static final String ID = "besouro_couracado";
    public static final List<String> ATAQUES = List.of("investida", "mordida");
    public static final List<String> DISPARAVEIS = animacoesDeLuta(ATAQUES, List.of("carapaca"));
    private static final EntityDataAccessor<Integer> ESTAGIO_CARAPACA = SynchedEntityData.defineId(BesouroCouracado.class, EntityDataSerializers.INT);

    private final ParteMonstro carapaca = new ParteMonstro(this, "carapaca", 0.95f, 0.4f);

    public BesouroCouracado(EntityType<? extends BesouroCouracado> tipo, Level nivel) {
        super(tipo, nivel);
        definirPartes(carapaca);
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
     * Medidas do modelo (tools/arte/modelos/besouro_couracado.py): o casco vai de 0,44 a 0,69 de altura (a quilha e os
     * respiros, até 0,81), de 0,31 à frente a 0,56 atrás. A caixa fica sobre o dorso e não chega à frente do corpo: de
     * frente se acerta a cabeça; de cima e de trás, a carapaça.
     */
    @Override
    protected void posicionarPartes() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        colocar(carapaca, -Mth.sin(yaw), Mth.cos(yaw), -0.12, 0.4);
    }

    @Override
    protected void aoQuebrar(ParteMonstro parte, DadosMonstro.Criatura d) {
        soltar(parte, new ItemStack(Mobs.CARAPACA_DE_BESOURO.get(), (int) d.numero("carapacas_quebra")));
    }

    // shortcut: sons do jogo base, provisórios; o som próprio vem no PLAN-0012
    @Override
    public net.minecraft.sounds.SoundEvent somAviso(String ataque) {
        return net.minecraft.sounds.SoundEvents.SPIDER_AMBIENT;
    }

    @Override
    public net.minecraft.sounds.SoundEvent somGolpe(String ataque) {
        return ataque.equals("investida") ? net.minecraft.sounds.SoundEvents.SPIDER_STEP : net.minecraft.sounds.SoundEvents.EVOKER_FANGS_ATTACK;
    }
}
