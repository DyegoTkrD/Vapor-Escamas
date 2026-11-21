package io.github.dyegotkrd.vaporescama.jogador;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import io.github.dyegotkrd.vaporescama.LeitorJson;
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
import io.github.dyegotkrd.vaporescama.equipamento.Habilidades;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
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
    /** Recuperação em vigor desde {@link #FOLEGO_EM}: a armadura trocada depois não muda o que já se recuperou. */
    private static final String FOLEGO_REGEN = "vaporescama:folego_regen";
    /** Até quando o próximo golpe ganha o {@code contra_golpe} (PLAN-0038). */
    private static final String CONTRA_ATE = "vaporescama:contra_golpe_ate";

    /** {@code janelaContraGolpe}: ticks depois de atravessar um ataque em que o próximo golpe ganha o {@code contra_golpe} (PLAN-0038). */
    public record Numeros(int invulneravel, int recarga, double impulso, double folegoMax, double custo, int esperaRegen, double regen,
                          int janelaContraGolpe) {
        /**
         * Com os fatores da habilidade {@code folego} da armadura vestida (PLAN-0009): custo vezes {@code fatorCusto},
         * recuperação vezes {@code fatorRegen}. Pública para o PLAN-0011 somar a classe aos mesmos números.
         */
        public Numeros comFatores(double fatorCusto, double fatorRegen) {
            return new Numeros(invulneravel, recarga, impulso, folegoMax, custo * fatorCusto, esperaRegen, regen * fatorRegen, janelaContraGolpe);
        }

        /**
         * Recarga vezes {@code fator} (o perk {@code recarga_esquiva} do Caçador, PLAN-0011), arredondada para baixo e nunca
         * abaixo da invulnerabilidade: recarga menor que ela deixaria encadear esquivas sem intervalo vulnerável.
         */
        public Numeros comRecarga(double fator) {
            return new Numeros(invulneravel, Math.max(invulneravel, (int) Math.floor(recarga * fator)), impulso, folegoMax, custo, esperaRegen, regen, janelaContraGolpe);
        }

        Numeros comRegen(double r) {
            return new Numeros(invulneravel, recarga, impulso, folegoMax, custo, esperaRegen, r, janelaContraGolpe);
        }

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

    /**
     * Os números do jogador: os do JSON com os fatores de {@code folego} da armadura vestida, cada produto entre o piso
     * e o teto de {@code combate/habilidades.json}; nulo sem o JSON.
     */
    public static Numeros numeros(Player p) {
        Numeros n = numeros;
        return n == null ? null : n.comFatores(fatorCusto(Habilidades.vestido(p, "folego", "fator_custo"),
                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "folego_esquiva"), Habilidades.pisoFolego(), Habilidades.tetoFolego()),
                Habilidades.limitarFolego(Habilidades.vestido(p, "folego", "fator_regen")))
                .comRecarga(1 - io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "recarga_esquiva"));
    }

    /**
     * Fator do custo da esquiva: o da armadura vezes (1 − {@code folego_esquiva}), dentro do piso e do teto do fôlego
     * (PLAN-0017: o perk não fura o piso).
     */
    public static double fatorCusto(double armadura, double perk, double piso, double teto) {
        return Habilidades.limitarFolego(armadura * (1 - perk), piso, teto);
    }

    /** Esquiva se a recarga deixar. Direção nula: para trás de onde o jogador olha. */
    public static boolean tentar(ServerPlayer p, double x, double z) {
        Numeros n = numeros(p);
        long agora = p.level().getGameTime();
        // Montado não esquiva, e não gasta fôlego (PLAN-0037): sem esquiva, lutar montado é pior que a pé.
        if (n == null || !p.isAlive() || p.isSpectator() || p.isPassenger() || agora < p.getPersistentData().getLong(RECARGA_ATE)) {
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
        p.removeEffect(Efeitos.PRESO); // a esquiva solta da teia da aranha (PLAN-0024)
        p.getPersistentData().putLong(ATE, agora + n.invulneravel());
        p.getPersistentData().putLong(RECARGA_ATE, agora + n.recarga());
        p.getPersistentData().putDouble(FOLEGO, folego - n.custo());
        p.getPersistentData().putLong(FOLEGO_EM, agora);
        p.getPersistentData().putDouble(FOLEGO_REGEN, n.regen());
        enviar(p, folego - n.custo(), n, n.esperaRegen());
        if (io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "recarga_rolando") < 1) {
            io.github.dyegotkrd.vaporescama.equipamento.ArmaDeFogo.interromper(p); // esquivar perde a recarga (PLAN-0032), menos com o perk
        }
        return true;
    }

    private static void enviar(ServerPlayer p, double valor, Numeros n, int espera) {
        if (p.connection != null && p.connection.hasChannel(Pedido.Folego.TIPO)) { // o jogador simulado dos testes não negocia canal
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(p,
                    new Pedido.Folego((float) valor, (float) n.folegoMax(), espera, (float) n.regen()));
        }
    }

    /**
     * Devolve {@code fracao} do fôlego máximo (perk {@code folego_golpe}, PLAN-0038), sem passar do máximo. Soma ao que
     * ficou guardado na última esquiva: a espera e a recuperação em curso seguem iguais. Quem nunca esquivou está cheio.
     */
    public static void devolverFolego(ServerPlayer p, double fracao) {
        Numeros n = numeros(p);
        var dados = p.getPersistentData();
        if (n == null || !dados.contains(FOLEGO)) {
            return;
        }
        long agora = p.level().getGameTime();
        double atual = folego(p, n, agora), novo = Math.min(n.folegoMax(), atual + fracao * n.folegoMax());
        dados.putDouble(FOLEGO, dados.getDouble(FOLEGO) + (novo - atual));
        long em = dados.getLong(FOLEGO_EM);
        enviar(p, novo, n, (int) Math.max(0, em + n.esperaRegen() - agora));
    }

    /** Fôlego atual, com a recuperação gravada na última esquiva ou troca de armadura; quem nunca esquivou está cheio. */
    public static double folego(Player p, Numeros n, long agora) {
        var dados = p.getPersistentData();
        if (!dados.contains(FOLEGO)) {
            return n.folegoMax();
        }
        Numeros vigente = dados.contains(FOLEGO_REGEN) ? n.comRegen(dados.getDouble(FOLEGO_REGEN)) : n;
        return vigente.folego(dados.getDouble(FOLEGO), dados.getLong(FOLEGO_EM), agora);
    }

    /**
     * Troca de peça de armadura (revisão do PLAN-0009, rodada 1): fecha o que se recuperou até agora com a recuperação
     * antiga, passa a valer a nova daqui em diante e manda o estado à barra do cliente.
     */
    public static void aoTrocarEquipamento(LivingEquipmentChangeEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !event.getSlot().isArmor() || !p.getPersistentData().contains(FOLEGO)) {
            return;
        }
        Numeros n = numeros(p);
        if (n == null) {
            return;
        }
        var dados = p.getPersistentData();
        long agora = p.level().getGameTime(), em = dados.getLong(FOLEGO_EM);
        double atual = folego(p, n, agora);
        if (agora - em >= n.esperaRegen()) {
            em = agora - n.esperaRegen(); // já recuperando: segue de agora, com a recuperação nova
            dados.putDouble(FOLEGO, atual);
            dados.putLong(FOLEGO_EM, em);
        }
        dados.putDouble(FOLEGO_REGEN, n.regen());
        enviar(p, dados.getDouble(FOLEGO), n, (int) Math.max(0, em + n.esperaRegen() - agora));
    }

    public static Numeros numeros() {
        return numeros;
    }

    public static boolean ativa(Player p) {
        return p.level().getGameTime() < p.getPersistentData().getLong(ATE);
    }

    /**
     * Durante a esquiva nada machuca, menos o que passa por cima de invulnerabilidade (vazio, /kill). Ataque de alguém
     * atravessado assim abre o {@code contra_golpe} (PLAN-0038) por {@code janela_contra_golpe} ticks.
     */
    public static void aoReceberDano(LivingIncomingDamageEvent event) {
        if (event.getEntity() instanceof Player p && ativa(p) && !event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            event.setCanceled(true);
            Numeros n = numeros;
            if (n != null && event.getSource().getEntity() != null && event.getSource().getEntity() != p
                    && io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "contra_golpe") > 0) {
                p.getPersistentData().putLong(CONTRA_ATE, p.level().getGameTime() + n.janelaContraGolpe());
            }
        }
    }

    /**
     * O {@code contra_golpe} do jogador, se a janela está aberta: gasta a janela e devolve o perk; 0 sem ela. Quem chama
     * é o golpe que acumula tombo (PLAN-0038).
     */
    public static double gastarContraGolpe(Player p) {
        var dados = p.getPersistentData();
        if (!dados.contains(CONTRA_ATE)) {
            return 0;
        }
        boolean aberta = p.level().getGameTime() <= dados.getLong(CONTRA_ATE);
        dados.remove(CONTRA_ATE);
        return aberta ? io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.perk(p, "contra_golpe") : 0;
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
                numeros = null;
                return;
            }
            try {
                numeros = ler(LeitorJson.de(json));
            } catch (RuntimeException e) {
                LOGGER.error("Vapor & Escama: data/vaporescama/combate/esquiva.json: {}", e.getMessage());
            }
        }
    }

    /** Volta a vazio ao parar o servidor: o próximo mundo carrega os seus. */
    public static void limpar() {
        numeros = null;
    }

    public static Numeros ler(JsonObject json) {
        return ler(new LeitorJson(json));
    }

    static Numeros ler(LeitorJson l) {
        int inv = l.inteiro("invulneravel", 1), rec = l.inteiro("recarga", 1), espera = l.inteiro("espera_regen", 0),
                janela = l.inteiro("janela_contra_golpe", 1);
        double imp = l.positivo("impulso"), max = l.positivo("folego_max"), custo = l.positivo("custo"), regen = l.positivo("regen");
        if (rec < inv) {
            throw l.erro("recarga", "precisa ser ≥ invulneravel (" + inv + ")");
        }
        if (custo > max) {
            throw l.erro("custo", "precisa ser ≤ folego_max (" + max + ")");
        }
        return new Numeros(inv, rec, imp, max, custo, espera, regen, janela);
    }
}
