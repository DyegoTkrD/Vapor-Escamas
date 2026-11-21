package io.github.dyegotkrd.vaporescama.entidade;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * O item que coloca a montaria no mundo (PLAN-0037), como o barco: mira um bloco ou a água, confere o espaço livre e
 * grava o dono. Fora de uma dimensão permitida pelo JSON é recusado, com aviso na barra de ação.
 */
public class ItemMontaria extends Item {
    private final Supplier<? extends EntityType<? extends Montaria>> tipo;

    public ItemMontaria(Supplier<? extends EntityType<? extends Montaria>> tipo, Properties propriedades) {
        super(propriedades);
        this.tipo = tipo;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level nivel, Player p, InteractionHand mao) {
        ItemStack item = p.getItemInHand(mao);
        HitResult alvo = getPlayerPOVHitResult(nivel, p, ClipContext.Fluid.ANY);
        if (alvo.getType() != HitResult.Type.BLOCK) {
            return InteractionResultHolder.pass(item);
        }
        if (nivel instanceof ServerLevel s) {
            if (colocar(s, p, alvo.getLocation()) == null) {
                return InteractionResultHolder.fail(item);
            }
            item.consume(1, p);
        }
        return InteractionResultHolder.sidedSuccess(item, nivel.isClientSide());
    }

    /** Coloca a montaria em {@code onde}, com o dono {@code p}; nulo se recusou (dimensão, sem espaço). Público para os testes. */
    public Montaria colocar(ServerLevel nivel, Player p, Vec3 onde) {
        Montaria m = tipo.get().create(nivel);
        if (m == null) {
            return null;
        }
        var dados = m.dados();
        if (dados.isPresent() && !dados.get().permite(nivel.dimension().location().toString())) {
            p.displayClientMessage(Component.translatable("vaporescama.montaria.dimensao", getDescription()), true);
            return null;
        }
        m.moveTo(onde.x, onde.y, onde.z, p.getYRot(), 0);
        if (!nivel.noCollision(m, m.getBoundingBox())) {
            return null;
        }
        m.definirDono(p.getUUID());
        dados.ifPresent(m::aplicarDados);
        m.setHealth(m.getMaxHealth());
        nivel.addFreshEntity(m);
        nivel.gameEvent(p, GameEvent.ENTITY_PLACE, onde);
        return m;
    }
}
