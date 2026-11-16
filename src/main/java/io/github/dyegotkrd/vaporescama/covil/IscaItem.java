package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Isca de Caldrax (PLAN-0007, Fase 4a): usada dentro de um covil com o chefão morto, é consumida e o chefão nasce no
 * centro depois de {@code isca_aviso} ticks. Fora de covil, com o chefão vivo ou já chamado: não consome e avisa.
 */
public class IscaItem extends Item {
    public IscaItem(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        ItemStack item = jogador.getItemInHand(mao);
        if (!(nivel instanceof ServerLevel servidor)) {
            return InteractionResultHolder.consume(item); // o cliente não conhece os covis; o servidor decide
        }
        RegistroCovis registro = RegistroCovis.de(servidor);
        var covil = registro.covilEm(jogador.blockPosition(), Covis::raio);
        var decisao = RegraCovil.isca(covil.map(RegistroCovis.Covil::estado).orElse(null));
        jogador.displayClientMessage(Component.translatable("vaporescama.isca." + decisao.name().toLowerCase()), true);
        if (decisao != RegraCovil.Isca.CHAMA) {
            return InteractionResultHolder.fail(item);
        }
        var c = covil.get();
        double aviso = DadosMonstro.de(c.chefe).map(d -> d.numero("isca_aviso")).orElse(0.0);
        registro.chamar(c.centro, servidor.getGameTime() + (long) aviso);
        // shortcut: som provisório do jogo base; som próprio na TASK-0011
        servidor.playSound(null, c.centro, SoundEvents.WARDEN_NEARBY_CLOSER, SoundSource.HOSTILE, 2f, 0.6f);
        item.consume(1, jogador);
        return InteractionResultHolder.success(item);
    }
}
