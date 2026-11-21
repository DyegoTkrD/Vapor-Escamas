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
import net.neoforged.neoforge.common.util.FakePlayer;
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
        bus.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            // ritmo de verificação, não balanceamento (regra 2): até 1 s entre pegar o drop e a página
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) {
                conferirDrops(p);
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
            p.setData(ProgressoJogador.TIPO, pr.com(pr.principal(), pr.secundaria(), true));
        }
    }

    /**
     * Que perk do Engenheiro vale em cada máquina, para o retorno ao colocar; máquina com faixa fora daqui mostra o
     * {@code pressao_extra} (PLAN-0017).
     */
    private static final java.util.Map<String, String> PERK_DA_MAQUINA = java.util.Map.of(
            "triturador", "economia_vapor", "triturador_medio", "economia_vapor",
            "manometro", "manometro_exato", "manometro_reforcado", "manometro_exato", "torreta_de_rebites", "torretas");

    /** O perk do Engenheiro que vale na máquina {@code id} (bloco-entidade {@code be}), ou nulo. */
    public static String perkDaMaquina(String id, net.minecraft.world.level.block.entity.BlockEntity be) {
        return PERK_DA_MAQUINA.getOrDefault(id, be instanceof io.github.dyegotkrd.vaporescama.maquina.MaquinaBE<?> ? "pressao_extra" : null);
    }

    /**
     * Máquina colocada por jogador: a descoberta, o dono gravado no bloco-entidade e, se ele tem perk que vale nela, o
     * retorno na barra de ação (quando a descoberta não ocupa a barra). Colocada sem jogador (comando, estrutura, ou
     * {@link FakePlayer} de outro mod, como o deployer do Create), nada.
     */
    static void aoColocar(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || !e.getPlacedBlock().is(Maquinas.TAG)) {
            return;
        }
        String id = BuiltInRegistries.BLOCK.getKey(e.getPlacedBlock().getBlock()).getPath();
        int xp = ProgressoJogador.ganhar(p, "maquina:" + id);
        String perk = perkDaMaquina(id, e.getLevel().getBlockEntity(e.getPos()));
        double valor = perk == null ? 0 : ProgressoJogador.perk(p, perk);
        if (xp == 0 && valor > 0) {
            var pr = ProgressoJogador.de(p);
            var regras = DadosRpg.regras();
            String classe = regras != null && regras.classes().containsKey(pr.principal())
                    && regras.classes().get(pr.principal()).perks().containsKey(perk) ? pr.principal() : pr.secundaria();
            p.displayClientMessage(Component.translatable("vaporescama.perk.retorno", e.getPlacedBlock().getBlock().getName(),
                    Component.translatable("vaporescama.perk." + perk, valorPerk(perk, valor)), Component.translatable("vaporescama.classe." + classe)), true);
        }
        // Depois do retorno: o aviso da torreta parada (PLAN-0040, revisão) é o que fica na barra
        if (e.getLevel().getBlockEntity(e.getPos()) instanceof io.github.dyegotkrd.vaporescama.maquina.ComDono d) {
            d.definirDono(p);
        }
    }

    /** Fração em por cento, pressão, corte e torretas em número, os que só ligam (manômetro exato, recarga rolando, drone) sem valor (o mesmo da aba Classe). */
    public static String valorPerk(String perk, double v) {
        if (perk.equals("manometro_exato") || perk.equals("recarga_rolando") || perk.equals("drone_chamariz")) {
            return "";
        }
        return Perks.FRACOES.contains(perk) ? Math.round(v * 100) + "%" : (v == Math.floor(v) ? String.valueOf((long) v) : String.valueOf(v));
    }

    /**
     * Página do diário por drop (PLAN-0018): cada item da tag {@code drops_de_monstro} no inventário, venha de onde vier
     * (chão, saída de máquina, baú, troca), registra {@code drop:<item>} na primeira vez.
     */
    public static void conferirDrops(ServerPlayer p) {
        var chaves = ProgressoJogador.de(p).chaves();
        var inv = p.getInventory(); // os 41 espaços: bolsa, armadura e mão secundária
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack pilha = inv.getItem(i);
            if (pilha.is(io.github.dyegotkrd.vaporescama.entidade.Mobs.TAG_DROPS)) {
                Descobertas.chaveDrop(BuiltInRegistries.ITEM.getKey(pilha.getItem()))
                        .filter(k -> !chaves.contains(k)).ifPresent(k -> ProgressoJogador.ganhar(p, k));
            }
        }
    }

    /**
     * O jogador tirou {@code item} da saída de uma máquina, à mão (clique ou shift-clique): {@code processado:<máquina>/<item>}
     * só para item do mod (a fornalha a vapor funde tudo o que a comum funde). A máquina é o tipo do bloco-entidade, não o
     * bloco: o triturador médio dá a mesma chave do comum (PLAN-0022), senão o mesmo pó valeria XP duas vezes. Na bancada de ajuste,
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
            ProgressoJogador.ganhar(p, "processado:" + BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(b.getType()).getPath() + "/" + id.getPath());
        }
    }
}
