package io.github.dyegotkrd.vaporescama.rpg;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Diário de campo (PLAN-0011): usar abre a tela do diário. Quem abre é o cliente ({@code cliente/DiarioCliente}, pelo
 * {@code RightClickItem}); o item não tem código de cliente (invariante 7). A tecla abre a mesma tela sem o item.
 */
public class DiarioItem extends Item {
    public static final String ID = "diario_de_campo";

    public DiarioItem(Properties propriedades) {
        super(propriedades);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player jogador, InteractionHand mao) {
        return InteractionResultHolder.sidedSuccess(jogador.getItemInHand(mao), nivel.isClientSide());
    }
}
