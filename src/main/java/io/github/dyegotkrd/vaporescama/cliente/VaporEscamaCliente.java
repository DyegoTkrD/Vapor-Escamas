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
    public VaporEscamaCliente(IEventBus modBus) {
        modBus.addListener(VaporEscamaCliente::renderizadores);
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(io.github.dyegotkrd.vaporescama.maquina.Maquinas.MENU.get(), TelaMaquina::new));
        modBus.addListener(EsquivaCliente::teclas);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EsquivaCliente::tick);
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(EsquivaCliente::camera);
    }

    private static void renderizadores(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(VaporEscama.BONECO_TESTE.get(), ctx -> new GeoEntityRenderer<BonecoTeste>(ctx,
                new DefaultedEntityGeoModel<>(VaporEscama.BONECO_TESTE.getId())));
        event.registerEntityRenderer(VaporEscama.CALDRAX.get(), RenderizadorCaldrax::new);
    }
}
