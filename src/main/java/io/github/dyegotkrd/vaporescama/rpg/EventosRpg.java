package io.github.dyegotkrd.vaporescama.rpg;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.equipamento.Componentes;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.MenuMaquina;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Onde o RPG encosta no jogo (PLAN-0011): fontes de XP que não têm dono melhor e os envios dos pacotes. */
public final class EventosRpg {
    private EventosRpg() {}

    public static void registrar(IEventBus modBus) {
        ProgressoJogador.TIPO.getId(); // carrega a classe, que põe o attachment no registro antes de ele ir ao barramento
        modBus.addListener(RedeRpg::registrar);
        var bus = NeoForge.EVENT_BUS;
        bus.addListener(EventosRpg::aoColocar);
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) {
                boasVindas(p);
                enviarTudo(p);
            }
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> enviarTudo(e.getEntity()));
        bus.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> enviarTudo(e.getEntity()));
        bus.addListener((PlayerEvent.StartTracking e) -> {
            if (e.getTarget() instanceof ServerPlayer alvo && e.getEntity() instanceof ServerPlayer quem) {
                RedeRpg.enviar(quem, RedeRpg.classe(alvo));
            }
        });
        bus.addListener((OnDatapackSyncEvent e) -> e.getRelevantPlayers().forEach(RedeRpg::enviarEstado)); // /reload muda as regras
    }

    private static void enviarTudo(Player jogador) {
        if (jogador instanceof ServerPlayer p) {
            RedeRpg.enviarEstado(p);
            RedeRpg.enviar(p, RedeRpg.classe(p)); // o próprio broche (F5); os outros recebem no StartTracking
        }
    }

    /** Primeiro login: diz a tecla do diário, uma vez. */
    static void boasVindas(ServerPlayer p) {
        var pr = ProgressoJogador.de(p);
        if (!pr.boasVindas()) {
            p.sendSystemMessage(Component.translatable("vaporescama.diario.boas_vindas", Component.keybind("key.vaporescama.diario")));
            p.setData(ProgressoJogador.TIPO, new ProgressoJogador(pr.xp(), pr.chaves(), pr.principal(), pr.secundaria(), true));
        }
    }

    /** Máquina colocada por jogador: a descoberta. Colocada sem jogador (comando, estrutura, funil), nada. */
    static void aoColocar(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getPlacedBlock().is(Maquinas.TAG)) {
            ProgressoJogador.ganhar(p, "maquina:" + BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()).getPath());
        }
    }

    /**
     * O jogador tirou {@code item} da saída de uma máquina, à mão (clique ou shift-clique): {@code processado:<máquina>/<item>}
     * só para item do mod (a fornalha a vapor funde tudo o que a comum funde); na bancada de ajuste,
     * {@code reforco:<material>/<lado>} do último reforço da pilha.
     */
    public static void retirou(Player jogador, MenuMaquina.ComTela be, ItemStack item) {
        if (!(jogador instanceof ServerPlayer p) || !(be instanceof BlockEntity b) || item.isEmpty()) {
            return;
        }
        if (be.tipoTela() == MenuMaquina.Tipo.AJUSTE) {
            var reforcos = item.get(Componentes.REFORCOS.get());
            if (reforcos != null && !reforcos.isEmpty()) {
                var material = reforcos.get(reforcos.size() - 1).unwrapKey().orElseThrow().location();
                ProgressoJogador.ganhar(p, "reforco:" + material.getPath() + "/" + (item.getItem() instanceof ArmorItem ? "armadura" : "arma"));
            }
            return;
        }
        var id = BuiltInRegistries.ITEM.getKey(item.getItem());
        if (id.getNamespace().equals(VaporEscama.MODID)) {
            ProgressoJogador.ganhar(p, "processado:" + BuiltInRegistries.BLOCK.getKey(b.getBlockState().getBlock()).getPath() + "/" + id.getPath());
        }
    }
}
