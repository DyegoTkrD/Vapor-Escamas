package io.github.dyegotkrd.vaporescama.cliente;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.BonecoTeste;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

// Só carrega no cliente; servidor dedicado nunca vê esta classe.
@Mod(value = VaporEscama.MODID, dist = Dist.CLIENT)
public class VaporEscamaCliente {
    public VaporEscamaCliente(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.CLIENT, io.github.dyegotkrd.vaporescama.ConfigCliente.SPEC);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(VaporEscamaCliente::barraDeChefe);
        modBus.addListener(VaporEscamaCliente::renderizadores);
        modBus.addListener(VaporEscamaCliente::propriedades);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(io.github.dyegotkrd.vaporescama.maquina.Maquinas.MENU.get(), TelaMaquina::new));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(io.github.dyegotkrd.vaporescama.maquina.Maquinas.MENU_FILTRO.get(), TelaFiltro::new));
        modBus.addListener(EsquivaCliente::teclas);
        modBus.addListener(GasesCliente::registrar);
        DiarioCliente.iniciar(modBus);
        modBus.addListener(CamadaBroche::registrar);
        modBus.addListener(VaporEscamaCliente::armasDeFogo);
        modBus.addListener(EsquivaCliente::camadas);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EsquivaCliente::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EsquivaCliente::camera);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(DicaEquipamento::aoDica);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MusicaLuta::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(MusicaLuta::musicaDoJogo);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut e) -> MusicaLuta.esquecer());
        modBus.addListener((net.neoforged.neoforge.client.event.sound.SoundEngineLoadEvent e) -> MusicaLuta.esquecer());
    }

    /** Sem barra de vida (GDD, D4), a menos que o jogador ligue a opção. */
    private static void barraDeChefe(net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!io.github.dyegotkrd.vaporescama.ConfigCliente.BARRA_DE_VIDA.get()
                && event.getBossEvent().getName().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                && t.getKey().startsWith("entity." + VaporEscama.MODID + ".")) {
            event.setCanceled(true);
        }
    }

    /** Ponteiro da bússola de vapor (PLAN-0014): o mesmo "angle" da bússola do jogo, com o alvo do lodestone_tracker. */
    /** Arma de fogo carregada fica na pose de mira da besta carregada (PLAN-0032); a recarga usa a pose do arco. */
    private static void armasDeFogo(net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent event) {
        event.registerItem(new net.neoforged.neoforge.client.extensions.common.IClientItemExtensions() {
            @Override
            public net.minecraft.client.model.HumanoidModel.ArmPose getArmPose(net.minecraft.world.entity.LivingEntity quem,
                    net.minecraft.world.InteractionHand mao, net.minecraft.world.item.ItemStack arma) {
                return io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.carregada(arma) ? net.minecraft.client.model.HumanoidModel.ArmPose.CROSSBOW_HOLD : null;
            }
        }, io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.PISTOLA_DE_PEDERNEIRA.get(),
                io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.MOSQUETE_A_VAPOR.get());
    }

    private static void propriedades(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
        event.enqueueWork(() -> java.util.stream.Stream.of(VaporEscama.BUSSOLA_DE_VAPOR, VaporEscama.BUSSOLA_DE_PRESSAO) // PLAN-0025: a de pressão também
                .forEach(b -> net.minecraft.client.renderer.item.ItemProperties.register(b.get(),
                net.minecraft.resources.ResourceLocation.withDefaultNamespace("angle"),
                new net.minecraft.client.renderer.item.CompassItemPropertyFunction((nivel, item, dono) -> {
                    var alvo = item.get(net.minecraft.core.component.DataComponents.LODESTONE_TRACKER);
                    return alvo == null ? null : alvo.target().orElse(null); // sem alvo: gira à toa
                }))));
    }

    private static void renderizadores(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VaporEscama.BONECO_TESTE.get(), ctx -> new GeoEntityRenderer<BonecoTeste>(ctx,
                new DefaultedEntityGeoModel<>(VaporEscama.BONECO_TESTE.getId())));
        event.registerEntityRenderer(VaporEscama.CALDRAX.get(), ctx -> new RenderizadorMonstro<>(ctx, VaporEscama.CALDRAX.getId(),
                java.util.List.of("chifre", "cauda"), java.util.Map.of("cauda", "cauda_meio"), 1.5f));
        mob(event, VaporEscama.ARANHA_CALDEIRA, io.github.dyegotkrd.vaporescama.entidade.AranhaCaldeira.PARTES, 2.0f);
        mob(event, VaporEscama.COLOSSO, io.github.dyegotkrd.vaporescama.entidade.Colosso.PARTES, 2.2f); // PLAN-0033
        mob(event, io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.TOUPEIRA_BROCA, io.github.dyegotkrd.vaporescama.entidade.ToupeiraBroca.PARTES, 2.0f); // PLAN-0036
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Leviatas.LEVIATA, io.github.dyegotkrd.vaporescama.entidade.Leviata.PARTES, 1.5f);
        mob(event, VaporEscama.VESPA_RAINHA, io.github.dyegotkrd.vaporescama.entidade.VespaRainha.PARTES, 1.5f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.SOLDADO_AUTOMATO, java.util.List.of("caldeira"), 0.5f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.BESOURO_COURACADO, java.util.List.of("carapaca"), 0.6f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.LAGARTO_DE_FULIGEM, java.util.List.of(), 0.3f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.CAO_MECANICO, java.util.List.of(), 0.4f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.AVE_DE_FOLE, java.util.List.of(), 0.4f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.TECELAO_DE_CABOS, java.util.List.of(), 0.5f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.OPERARIO_DE_FORJA, java.util.List.of("porta"), 0.7f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.ATIRADOR_DE_REBITES, java.util.List.of(), 0.4f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.ZANGAO_DE_LATAO, java.util.List.of(), 0.3f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.VERME_BROCA, java.util.List.of(), 0.5f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.SAPO_ALAMBIQUE, java.util.List.of("alambique"), 0.5f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.PIRANHA_DE_REBITE, java.util.List.of(), 0.3f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.ENGUIA_DE_BOBINA, java.util.List.of(), 0.4f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.SANGUESSUGA_DE_FOLE, java.util.List.of(), 0.3f);
        mob(event, io.github.dyegotkrd.vaporescama.entidade.Mobs.CARANGUEJO_ESCAFANDRO, java.util.List.of("carapaca"), 0.6f);
        event.registerEntityRenderer(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE.get(),
                net.minecraft.client.renderer.entity.ThrownItemRenderer::new); // PLAN-0040: o drone é o próprio item pairando
        // PLAN-0037: montarias
        event.registerEntityRenderer(io.github.dyegotkrd.vaporescama.entidade.Montarias.ANDARILHO_DE_PISTAO.get(), ctx -> new RenderizadorMontaria<>(ctx, io.github.dyegotkrd.vaporescama.entidade.Montarias.ANDARILHO_DE_PISTAO.getId(), 0.6f));
        event.registerEntityRenderer(io.github.dyegotkrd.vaporescama.entidade.Montarias.ARRAIA_DE_COBRE.get(), ctx -> new RenderizadorMontaria<>(ctx, io.github.dyegotkrd.vaporescama.entidade.Montarias.ARRAIA_DE_COBRE.getId(), 0.8f));
    }

    private static <T extends io.github.dyegotkrd.vaporescama.entidade.Monstro> void mob(EntityRenderersEvent.RegisterRenderers event,
            net.neoforged.neoforge.registries.DeferredHolder<net.minecraft.world.entity.EntityType<?>, net.minecraft.world.entity.EntityType<T>> tipo,
            java.util.List<String> partes, float sombra) {
        event.registerEntityRenderer(tipo.get(), ctx -> new RenderizadorMonstro<>(ctx, tipo.getId(), partes, sombra));
    }
}
