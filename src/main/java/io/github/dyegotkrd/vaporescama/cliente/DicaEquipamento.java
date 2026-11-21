package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.equipamento.ArmaMontadaTipo;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamento;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.equipamento.Reforco;
import io.github.dyegotkrd.vaporescama.equipamento.Usos;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

import java.util.List;

/** Dica do equipamento (PLAN-0009): partes da arma montada, corte, encaixes usados e reforços; nos drops de monstro, onde são usados (PLAN-0015). Tudo lido dos data maps e receitas sincronizados. */
public final class DicaEquipamento {
    private DicaEquipamento() {}

    public static void aoDica(ItemTooltipEvent event) {
        ItemStack pilha = event.getItemStack();
        List<Component> dica = event.getToolTip();
        List<Holder<Item>> partes = pilha.get(Componentes.PARTES.get());
        if (partes != null) {
            dica.add(Component.translatable("vaporescama.dica.partes").withStyle(ChatFormatting.GRAY));
            for (Holder<Item> h : partes) {
                ParteArma p = h.getData(ParteArma.TIPO);
                Component tipo = p == null ? Component.literal("?") : Component.translatable("vaporescama.parte." + p.parte().getSerializedName());
                dica.add(Component.translatable("vaporescama.dica.parte", tipo, h.value().getDescription()).withStyle(ChatFormatting.DARK_GRAY));
            }
            dica.add(Component.translatable("vaporescama.dica.trocar").withStyle(ChatFormatting.DARK_GRAY)); // PLAN-0031
        } else if (pilha.getItemHolder().getData(ArmaMontadaTipo.TIPO) != null) {
            dica.add(Component.translatable("vaporescama.dica.sem_partes").withStyle(ChatFormatting.RED));
        }
        Equipamento.de(pilha).ifPresent(e -> {
            e.corte().filter(c -> c > 0).ifPresent(c -> dica.add(Component.translatable("vaporescama.dica.corte", c).withStyle(ChatFormatting.GRAY)));
            e.encaixes().filter(n -> n > 0).ifPresent(n -> {
                List<Holder<Item>> reforcos = pilha.getOrDefault(Componentes.REFORCOS.get(), List.of());
                dica.add(Component.translatable("vaporescama.dica.encaixes", reforcos.size(), n).withStyle(ChatFormatting.GRAY));
                for (Holder<Item> r : reforcos) {
                    Reforco rf = r.getData(Reforco.TIPO);
                    dica.add(Component.translatable("vaporescama.dica.reforco", rf == null ? r.value().getDescription()
                            : Component.translatable(rf.nome())).withStyle(ChatFormatting.GOLD));
                }
                if (!reforcos.isEmpty()) {
                    dica.add(Component.translatable("vaporescama.dica.tirar").withStyle(ChatFormatting.DARK_GRAY)); // PLAN-0031
                }
            });
        });
        var nivel = net.minecraft.client.Minecraft.getInstance().level;
        if (nivel != null && pilha.is(io.github.dyegotkrd.vaporescama.entidade.Mobs.TAG_DROPS)) {
            List<Usos.Uso> usos = Usos.de(pilha, nivel);
            if (!usos.isEmpty()) {
                dica.add(Component.translatable("vaporescama.uso.titulo").withStyle(ChatFormatting.GRAY));
                usos.forEach(u -> dica.add(Usos.texto(u).copy().withStyle(ChatFormatting.DARK_GRAY)));
            }
        }
    }

}
