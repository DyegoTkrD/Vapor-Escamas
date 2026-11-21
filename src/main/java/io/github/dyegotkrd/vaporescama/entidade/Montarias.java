package io.github.dyegotkrd.vaporescama.entidade;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingBreatheEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * As montarias (PLAN-0037): tipos ({@code MISC}, sem spawn), atributos, os itens que as colocam e o leitor dos números.
 * Separado de {@link Mobs}, que é de monstro com spawn.
 */
public final class Montarias {
    private Montarias() {}

    /** Bípede alto: o piloto senta entre as pernas, a 1,55 bloco do chão (medida do modelo, não balanceamento). */
    public static final DeferredHolder<EntityType<?>, EntityType<AndarilhoDePistao>> ANDARILHO_DE_PISTAO = VaporEscama.ENTIDADES.register(
            AndarilhoDePistao.ID, () -> EntityType.Builder.of(AndarilhoDePistao::new, MobCategory.MISC).sized(0.9f, 1.8f)
                    .passengerAttachments(1.55f).clientTrackingRange(10).build(AndarilhoDePistao.ID));
    /** Chata: o piloto vai em cima, colado à chapa. */
    public static final DeferredHolder<EntityType<?>, EntityType<ArraiaDeCobre>> ARRAIA_DE_COBRE = VaporEscama.ENTIDADES.register(
            ArraiaDeCobre.ID, () -> EntityType.Builder.of(ArraiaDeCobre::new, MobCategory.MISC).sized(1.5f, 0.5f)
                    .passengerAttachments(0.45f).clientTrackingRange(10).build(ArraiaDeCobre.ID));

    /** Um por pilha; resiste a fogo, para a montaria que morreu na lava não se perder. */
    public static final DeferredItem<ItemMontaria> ITEM_ANDARILHO = VaporEscama.ITENS.register(AndarilhoDePistao.ID,
            () -> new ItemMontaria(ANDARILHO_DE_PISTAO, new Item.Properties().stacksTo(1).fireResistant()));
    public static final DeferredItem<ItemMontaria> ITEM_ARRAIA = VaporEscama.ITENS.register(ArraiaDeCobre.ID,
            () -> new ItemMontaria(ARRAIA_DE_COBRE, new Item.Properties().stacksTo(1).fireResistant()));

    public static void registrar(IEventBus modBus) {
        modBus.addListener(Montarias::atributos);
        modBus.addListener(Montarias::aba);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new DadosMontaria()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> DadosMontaria.limpar());
        NeoForge.EVENT_BUS.addListener(Montarias::aoRespirar);
    }

    private static void atributos(EntityAttributeCreationEvent event) {
        event.put(ANDARILHO_DE_PISTAO.get(), Mob.createMobAttributes().build());
        event.put(ARRAIA_DE_COBRE.get(), Mob.createMobAttributes().build());
    }

    private static void aba(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() == io.github.dyegotkrd.vaporescama.maquina.Maquinas.ABA.get()) {
            event.accept(ITEM_ANDARILHO);
            event.accept(ITEM_ARRAIA);
        }
    }

    /**
     * Montado numa montaria com {@code ar_do_piloto}, o piloto respira debaixo d'água: o ar volta ao máximo a cada tick. O
     * evento corre também no cliente, por isso lê o dado sincronizado da entidade e não {@code DadosMontaria}.
     */
    public static void aoRespirar(LivingBreatheEvent event) {
        if (event.getEntity().getVehicle() instanceof Montaria m && m.arDoPiloto()) {
            event.setCanBreathe(true);
            event.setRefillAirAmount(event.getEntity().getMaxAirSupply());
        }
    }
}
