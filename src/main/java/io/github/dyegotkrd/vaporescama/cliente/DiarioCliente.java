package io.github.dyegotkrd.vaporescama.cliente;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.rpg.Guia;
import io.github.dyegotkrd.vaporescama.rpg.RedeRpg;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Lado do cliente do diário de campo (PLAN-0011): a tecla e o item abrem a {@link TelaDiario}; guarda o último
 * {@code EstadoRpg} e as classes dos jogadores vistos (para o broche); avisa página nova do Guia e de drop.
 */
public final class DiarioCliente {
    private DiarioCliente() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    static final KeyMapping TECLA = new KeyMapping("key.vaporescama.diario", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_J, "key.categories.vaporescama");
    static final ResourceLocation GUIA = ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "diario/guia.json");
    private static final SystemToast.SystemToastId AVISO = new SystemToast.SystemToastId(5000L);

    static volatile RedeRpg.EstadoRpg estado;
    /** Classes por id de entidade; limpo ao sair do mundo. */
    static final Map<Integer, RedeRpg.ClasseJogador> CLASSES = new ConcurrentHashMap<>();

    static void iniciar(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(TECLA));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (TECLA.consumeClick()) {
                if (Minecraft.getInstance().player != null && Minecraft.getInstance().screen == null) {
                    abrir();
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getLevel().isClientSide() && e.getItemStack().is(VaporEscama.DIARIO_DE_CAMPO.get())) {
                abrir();
            }
        });
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            estado = null;
            CLASSES.clear();
        });
        RedeRpg.aoEstado = DiarioCliente::aoEstado;
        RedeRpg.aoClasse = c -> CLASSES.put(c.entidade(), c);
    }

    static void abrir() {
        Minecraft.getInstance().setScreen(new TelaDiario());
    }

    /** As páginas do {@code guia.json} (recurso do cliente: recarrega com F3+T); com erro, nenhuma e o erro no log. */
    static List<Guia.Pagina> paginas() {
        var recurso = Minecraft.getInstance().getResourceManager().getResource(GUIA);
        if (recurso.isEmpty()) {
            LOGGER.error("Vapor & Escama: assets/{}/diario/guia.json não encontrado", VaporEscama.MODID);
            return List.of();
        }
        try (var leitor = new InputStreamReader(recurso.get().open(), StandardCharsets.UTF_8)) {
            return Guia.ler(JsonParser.parseReader(leitor));
        } catch (Exception e) {
            LOGGER.error("Vapor & Escama: assets/{}/diario/guia.json: {}", VaporEscama.MODID, e.getMessage());
            return List.of();
        }
    }

    static Set<String> chaves(RedeRpg.EstadoRpg e) {
        return e == null ? Set.of() : new HashSet<>(e.chaves());
    }

    /** Novo estado do servidor: página que abriu agora vira aviso (no primeiro estado da sessão, não). */
    private static void aoEstado(RedeRpg.EstadoRpg novo) {
        var antes = estado;
        estado = novo;
        if (antes == null) {
            return;
        }
        var paginas = paginas();
        var jaAbertas = Guia.abertas(paginas, chaves(antes));
        for (var p : Guia.abertas(paginas, chaves(novo))) {
            if (!jaAbertas.contains(p)) {
                SystemToast.addOrUpdate(Minecraft.getInstance().getToasts(), AVISO, Component.translatable("vaporescama.diario.titulo"),
                        Component.translatable("vaporescama.diario.guia." + p.id() + ".titulo"));
            }
        }
        var antigas = chaves(antes);
        for (String k : novo.chaves()) { // página de drop (PLAN-0018): o mesmo aviso, com o nome do item
            if (k.startsWith("drop:") && !antigas.contains(k)) {
                SystemToast.addOrUpdate(Minecraft.getInstance().getToasts(), AVISO, Component.translatable("vaporescama.diario.titulo"),
                        io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.nome(k));
            }
        }
    }
}
