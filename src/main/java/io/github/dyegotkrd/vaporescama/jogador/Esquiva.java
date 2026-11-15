package io.github.dyegotkrd.vaporescama.jogador;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import org.slf4j.Logger;

import java.util.Map;

/**
 * Esquiva própria (GDD seção 4, D2): o cliente só pede e diz a direção; o servidor decide recarga, fôlego, impulso e
 * os ticks de invulnerabilidade. Números em {@code data/vaporescama/combate/esquiva.json} (regra 2).
 * Fôlego: cada esquiva gasta {@code custo}; volta {@code regen} por tick depois de {@code espera_regen} ticks sem esquivar.
 * Calculado na hora em que se pede, sem trabalho por tick.
 */
public final class Esquiva {
    private Esquiva() {}

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final String ATE = "vaporescama:esquiva_ate";
    private static final String RECARGA_ATE = "vaporescama:esquiva_recarga_ate";
    private static final String FOLEGO = "vaporescama:folego";
    private static final String FOLEGO_EM = "vaporescama:folego_em";

    public record Numeros(int invulneravel, int recarga, double impulso, double folegoMax, double custo, int esperaRegen, double regen) {
        /** Fôlego agora, a partir do que sobrou na última esquiva e de quanto tempo passou. */
        public double folego(double guardado, long desde, long agora) {
            long recuperando = agora - desde - esperaRegen;
            return Math.min(folegoMax, guardado + (recuperando > 0 ? recuperando * regen : 0));
        }
    }

    /** Fôlego que o servidor mandou, para a barra na tela. Só o cliente escreve aqui. */
    public record FolegoVisto(Pedido.Folego estado, long recebidoEm) {}

    public static volatile FolegoVisto folegoVisto;

    private static volatile Numeros numeros;

    /** Pedido do cliente: direção desejada no plano (x, z), em coordenadas do mundo. */
    public record Pedido(float x, float z) implements CustomPacketPayload {
        public static final Type<Pedido> TIPO = new Type<>(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "esquiva"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Pedido> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, Pedido::x, ByteBufCodecs.FLOAT, Pedido::z, Pedido::new);

        @Override
        public Type<Pedido> type() {
            return TIPO;
        }

        /** Servidor → cliente: fôlego depois da esquiva, com o que o cliente precisa para desenhar a recuperação. */
        public record Folego(float valor, float max, int espera, float regen) implements CustomPacketPayload {
            public static final Type<Folego> TIPO = new Type<>(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "folego"));
            public static final StreamCodec<RegistryFriendlyByteBuf, Folego> CODEC = StreamCodec.composite(
                    ByteBufCodecs.FLOAT, Folego::valor, ByteBufCodecs.FLOAT, Folego::max,
                    ByteBufCodecs.VAR_INT, Folego::espera, ByteBufCodecs.FLOAT, Folego::regen, Folego::new);

            @Override
            public Type<Folego> type() {
                return TIPO;
            }
        }
    }

    public static void registrar(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToServer(Pedido.TIPO, Pedido.CODEC, (pedido, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) {
                tentar(p, pedido.x(), pedido.z());
            }
        }).playToClient(Pedido.Folego.TIPO, Pedido.Folego.CODEC,
                (f, ctx) -> folegoVisto = new FolegoVisto(f, ctx.player().level().getGameTime()));
    }

    /** Esquiva se a recarga deixar. Direção nula: para trás de onde o jogador olha. */
    public static boolean tentar(ServerPlayer p, double x, double z) {
        Numeros n = numeros;
        long agora = p.level().getGameTime();
        if (n == null || !p.isAlive() || p.isSpectator() || agora < p.getPersistentData().getLong(RECARGA_ATE)) {
            return false;
        }
        double folego = folego(p, n, agora);
        if (folego < n.custo()) {
            return false;
        }
        Vec3 dir = new Vec3(x, 0, z);
        if (!Double.isFinite(dir.lengthSqr()) || dir.lengthSqr() < 1e-6) {
            dir = p.getLookAngle().multiply(-1, 0, -1);
        }
        dir = dir.normalize().scale(n.impulso());
        p.setDeltaMovement(dir.x, Math.max(p.getDeltaMovement().y, 0.1), dir.z);
        p.hurtMarked = true; // manda a velocidade ao cliente, que é quem move o jogador
        p.getPersistentData().putLong(ATE, agora + n.invulneravel());
        p.getPersistentData().putLong(RECARGA_ATE, agora + n.recarga());
        p.getPersistentData().putDouble(FOLEGO, folego - n.custo());
        p.getPersistentData().putLong(FOLEGO_EM, agora);
        if (p.connection != null && p.connection.hasChannel(Pedido.Folego.TIPO)) { // o jogador simulado dos testes não negocia canal
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,
                    new Pedido.Folego((float) (folego - n.custo()), (float) n.folegoMax(), n.esperaRegen(), (float) n.regen()));
        }
        return true;
    }

    /** Fôlego atual; quem nunca esquivou está cheio. */
    public static double folego(Player p, Numeros n, long agora) {
        var dados = p.getPersistentData();
        return dados.contains(FOLEGO) ? n.folego(dados.getDouble(FOLEGO), dados.getLong(FOLEGO_EM), agora) : n.folegoMax();
    }

    public static Numeros numeros() {
        return numeros;
    }

    public static boolean ativa(Player p) {
        return p.level().getGameTime() < p.getPersistentData().getLong(ATE);
    }

    /** Durante a esquiva nada machuca, menos o que passa por cima de invulnerabilidade (vazio, /kill). */
    public static void aoReceberDano(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player p && ativa(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
        }
    }

    public static final class Dados extends SimpleJsonResourceReloadListener {
        public Dados() {
            super(new Gson(), "combate");
        }

        @Override
        protected void apply(Map<ResourceLocation, JsonElement> arquivos, ResourceManager recursos, ProfilerFiller perfil) {
            JsonElement json = arquivos.get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "esquiva"));
            if (json == null) {
                LOGGER.error("Vapor & Escama: data/vaporescama/combate/esquiva.json não encontrado; esquiva desligada");
                return;
            }
            try {
                numeros = ler(json.getAsJsonObject());
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/combate/esquiva.json inválido: {}", e.getMessage());
            }
        }
    }

    public static Numeros ler(JsonObject json) {
        int inv = inteiro(json, "invulneravel"), rec = inteiro(json, "recarga"), espera = inteiro(json, "espera_regen");
        double imp = numero(json, "impulso"), max = numero(json, "folego_max"), custo = numero(json, "custo"), regen = numero(json, "regen");
        if (inv < 1 || rec < inv || imp <= 0) {
            throw new IllegalArgumentException("precisa de invulneravel ≥ 1, recarga ≥ invulneravel e impulso > 0");
        }
        if (custo <= 0 || custo > max || regen <= 0 || espera < 0) {
            throw new IllegalArgumentException("precisa de 0 < custo ≤ folego_max, regen > 0 e espera_regen ≥ 0");
        }
        return new Numeros(inv, rec, imp, max, custo, espera, regen);
    }

    private static double numero(JsonObject json, String campo) {
        if (!json.has(campo) || !json.get(campo).isJsonPrimitive()) {
            throw new IllegalArgumentException(campo + ": campo faltando ou não é número");
        }
        return json.get(campo).getAsDouble();
    }

    private static int inteiro(JsonObject json, String campo) {
        if (!json.has(campo) || !json.get(campo).isJsonPrimitive()) {
            throw new IllegalArgumentException(campo + ": campo faltando ou não é número");
        }
        return json.get(campo).getAsInt();
    }
}
