package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.entidade.Drone;
import io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Drone-chamariz (PLAN-0040): o uso lança o drone até o ponto mirado (até {@code alcance_lancamento}, ou o bloco que
 * estiver antes) e põe o item em recarga. Só voa para quem tem o perk {@code drone_chamariz}; sem ele, o uso é recusado
 * com a mensagem na barra de ação.
 */
public class DroneItem extends Item {
    public DroneItem(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        ItemStack pilha = jogador.getItemInHand(mao);
        if (nivel.isClientSide()) {
            return InteractionResultHolder.success(pilha); // o servidor decide; o cliente só balança a mão
        }
        if (ProgressoJogador.perk(jogador, "drone_chamariz") < 1) {
            jogador.displayClientMessage(Component.translatable("vaporescama.drone.sem_perk"), true);
            return InteractionResultHolder.fail(pilha);
        }
        Chamariz c = pilha.getItemHolder().getData(Chamariz.TIPO);
        if (c == null) {
            return InteractionResultHolder.fail(pilha); // data map com erro: já está no log
        }
        Vec3 olho = jogador.getEyePosition(), direcao = jogador.getLookAngle();
        var mira = nivel.clip(new ClipContext(olho, olho.add(direcao.scale(c.alcanceLancamento())), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, jogador));
        Vec3 ponto = mira.getType() == HitResult.Type.MISS ? mira.getLocation() : mira.getLocation().subtract(direcao.scale(0.5));
        Drone.lancar(nivel, jogador, ponto, c);
        jogador.getCooldowns().addCooldown(this, c.recarga());
        pilha.consume(1, jogador);
        return InteractionResultHolder.consume(pilha);
    }
}
