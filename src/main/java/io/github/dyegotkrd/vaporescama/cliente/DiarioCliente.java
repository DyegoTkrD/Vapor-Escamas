package io.github.dyegotkrd.vaporescama.cliente;

import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.rpg.Guia;
import io.github.dyegotkrd.vaporescama.rpg.RedeRpg;
import net.minecraft.Util;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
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
    /** Guia e drop em avisos separados (TASK-0049): um não apaga o outro. */
    private static final Aviso AVISO_GUIA = new Aviso(), AVISO_DROP = new Aviso();
    /** O {@code guia.json} lido uma vez e relido no recarregamento de recursos (F3+T), não a cada estado (TASK-0040). */
    private static volatile List<Guia.Pagina> paginas = List.of();

    static volatile RedeRpg.EstadoRpg estado;
    /** Classes por id de entidade; limpo ao sair do mundo. */
    static final Map<Integer, RedeRpg.ClasseJogador> CLASSES = new ConcurrentHashMap<>();

    static void iniciar(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(TECLA));
        modBus.addListener((RegisterClientReloadListenersEvent e) -> e.registerReloadListener((ResourceManagerReloadListener) r -> paginas = ler(r)));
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

    static List<Guia.Pagina> paginas() {
        return paginas;
    }

    /** As páginas do {@code guia.json} (recurso do cliente); com erro, nenhuma e o erro no log. */
    private static List<Guia.Pagina> ler(ResourceManager recursos) {
        var recurso = recursos.getResource(GUIA);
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
        var jaAbertas = Guia.abertas(paginas, chaves(antes));
        AVISO_GUIA.somar(Guia.abertas(paginas, chaves(novo)).stream().filter(p -> !jaAbertas.contains(p))
                .map(p -> (Component) Component.translatable("vaporescama.diario.guia." + p.id() + ".titulo")).toList());
        var antigas = chaves(antes);
        AVISO_DROP.somar(novo.chaves().stream().filter(k -> k.startsWith("drop:") && !antigas.contains(k)) // página de drop (PLAN-0018)
                .map(io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador::nome).toList());
    }

    /**
     * Um aviso por tipo de página. Páginas que chegam com o aviso ainda na tela somam ("3 páginas novas"): o servidor
     * manda um estado por drop, e no primeiro login com vários drops os avisos se apagavam no último nome (TASK-0049).
     */
    private static final class Aviso {
        private static final long TEMPO = 5000L;
        private final SystemToast.SystemToastId id = new SystemToast.SystemToastId(TEMPO);
        private int novas;
        private long ate;

        void somar(List<Component> nomes) {
            if (nomes.isEmpty()) {
                return;
            }
            long agora = Util.getMillis();
            novas = agora < ate ? novas + nomes.size() : nomes.size();
            ate = agora + TEMPO;
            SystemToast.addOrUpdate(Minecraft.getInstance().getToasts(), id, Component.translatable("vaporescama.diario.titulo"),
                    novas == 1 ? nomes.get(0) : Component.translatable("vaporescama.diario.paginas_novas", novas));
        }
    }
}
