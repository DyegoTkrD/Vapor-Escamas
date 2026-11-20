package io.github.dyegotkrd.vaporescama.covil;

import io.github.dyegotkrd.vaporescama.combate.DadosMonstro;
import io.github.dyegotkrd.vaporescama.som.Sons;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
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
 * PLAN-0025: a isca é de um chefão; no covil de outro, responde como fora de covil (a de Caldrax não chama a aranha).
 */
public class IscaItem extends Item {
    private final String chefe;

    public IscaItem(Properties propriedades, String chefe) {
        super(propriedades);
        this.chefe = chefe;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        ItemStack item = jogador.getItemInHand(mao);
        if (!(nivel instanceof ServerLevel servidor)) {
            return InteractionResultHolder.consume(item); // o cliente não conhece os covis; o servidor decide
        }
        RegistroCovis registro = RegistroCovis.de(servidor);
        var covil = registro.covilEm(jogador.blockPosition(), Covis::raio).filter(c -> c.chefe.equals(chefe));
        var decisao = RegraCovil.isca(covil.map(RegistroCovis.Covil::estado).orElse(null));
        jogador.displayClientMessage(Component.translatable("vaporescama.isca." + decisao.name().toLowerCase()), true);
        if (decisao != RegraCovil.Isca.CHAMA) {
            return InteractionResultHolder.fail(item);
        }
        var c = covil.get();
        double aviso = DadosMonstro.de(c.chefe).map(d -> d.numero("isca_aviso")).orElse(0.0);
        registro.chamar(c.centro, servidor.getGameTime() + (long) aviso);
        servidor.playSound(null, c.centro, Sons.ISCA.get(), SoundSource.HOSTILE, 1f, 1f);
        item.consume(1, jogador);
        return InteractionResultHolder.success(item);
    }
}
