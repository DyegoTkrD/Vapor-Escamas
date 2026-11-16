package io.github.dyegotkrd.vaporescama.rpg;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * Pacotes do RPG (PLAN-0011). {@link EstadoRpg} vai ao próprio jogador (nível, chaves, classes e as regras que a aba
 * Classe desenha); {@link ClasseJogador} vai a quem vê o jogador (o broche); {@link EscolherClasse} vem do cliente e
 * o servidor decide ({@link ProgressoJogador#escolher}). O cliente se pendura em {@link #aoEstado} e {@link #aoClasse}:
 * esta classe não importa nada de {@code cliente/} (invariante 7).
 */
public final class RedeRpg {
    private RedeRpg() {}

    private static ResourceLocation id(String nome) {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome);
    }

    /** {@code classes}: classe → perk → nível → valor. {@code proximo} -1 no nível máximo. */
    public record EstadoRpg(int xp, int nivel, int inicio, int proximo, String principal, String secundaria, List<String> chaves,
                            int teto, Map<String, Map<String, Map<Integer, Double>>> classes) implements CustomPacketPayload {
        public static final Type<EstadoRpg> TIPO = new Type<>(id("estado_rpg"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EstadoRpg> CODEC = StreamCodec.of((buf, e) -> {
            buf.writeVarInt(e.xp);
            buf.writeVarInt(e.nivel);
            buf.writeVarInt(e.inicio);
            buf.writeVarInt(e.proximo);
            buf.writeUtf(e.principal);
            buf.writeUtf(e.secundaria);
            buf.writeCollection(e.chaves, FriendlyByteBuf::writeUtf);
            buf.writeVarInt(e.teto);
            buf.writeMap(e.classes, FriendlyByteBuf::writeUtf, (b, perks) -> b.writeMap(perks, FriendlyByteBuf::writeUtf,
                    (b2, degraus) -> b2.writeMap(degraus, FriendlyByteBuf::writeVarInt, FriendlyByteBuf::writeDouble)));
        }, buf -> new EstadoRpg(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readUtf(), buf.readUtf(),
                buf.readList(FriendlyByteBuf::readUtf), buf.readVarInt(), lerClasses(buf)));

        private static Map<String, Map<String, Map<Integer, Double>>> lerClasses(FriendlyByteBuf buf) {
            Map<String, Map<String, Map<Integer, Double>>> classes = new TreeMap<>();
            for (int c = buf.readVarInt(); c > 0; c--) {
                String classe = buf.readUtf();
                Map<String, Map<Integer, Double>> perks = new TreeMap<>();
                for (int p = buf.readVarInt(); p > 0; p--) {
                    String perk = buf.readUtf();
                    Map<Integer, Double> degraus = new TreeMap<>();
                    for (int d = buf.readVarInt(); d > 0; d--) {
                        degraus.put(buf.readVarInt(), buf.readDouble());
                    }
                    perks.put(perk, degraus);
                }
                classes.put(classe, perks);
            }
            return classes;
        }

        @Override
        public Type<EstadoRpg> type() {
            return TIPO;
        }
    }

    /** Classes de um jogador, pelo id da entidade (muda no renascimento e na troca de dimensão). */
    public record ClasseJogador(int entidade, String principal, String secundaria) implements CustomPacketPayload {
        public static final Type<ClasseJogador> TIPO = new Type<>(id("classe_jogador"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ClasseJogador> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, ClasseJogador::entidade, ByteBufCodecs.stringUtf8(64), ClasseJogador::principal,
                ByteBufCodecs.stringUtf8(64), ClasseJogador::secundaria, ClasseJogador::new);

        @Override
        public Type<ClasseJogador> type() {
            return TIPO;
        }
    }

    /** Cliente → servidor: vaga ({@link ProgressoJogador#PRINCIPAL} ou {@link ProgressoJogador#SECUNDARIA}) e classe. */
    public record EscolherClasse(int vaga, String classe) implements CustomPacketPayload {
        public static final Type<EscolherClasse> TIPO = new Type<>(id("escolher_classe"));
        public static final StreamCodec<RegistryFriendlyByteBuf, EscolherClasse> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, EscolherClasse::vaga, ByteBufCodecs.stringUtf8(64), EscolherClasse::classe, EscolherClasse::new);

        @Override
        public Type<EscolherClasse> type() {
            return TIPO;
        }
    }

    /** Ganchos do cliente ({@code cliente/DiarioCliente}); no servidor dedicado ficam sem fazer nada. */
    public static volatile Consumer<EstadoRpg> aoEstado = e -> {};
    public static volatile Consumer<ClasseJogador> aoClasse = c -> {};

    public static void registrar(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToClient(EstadoRpg.TIPO, EstadoRpg.CODEC, (e, ctx) -> aoEstado.accept(e))
                .playToClient(ClasseJogador.TIPO, ClasseJogador.CODEC, (c, ctx) -> aoClasse.accept(c))
                .playToServer(EscolherClasse.TIPO, EscolherClasse.CODEC, (pedido, ctx) -> {
                    if (ctx.player() instanceof ServerPlayer p) {
                        ProgressoJogador.escolher(p, pedido.vaga(), pedido.classe());
                    }
                });
    }

    /** Só a quem negociou o canal: o jogador simulado dos GameTests não negocia (armadilha do repositório); o FakePlayer, nunca. */
    static void enviar(ServerPlayer p, CustomPacketPayload pacote) {
        if (!(p instanceof net.neoforged.neoforge.common.util.FakePlayer) && p.connection != null && p.connection.hasChannel(pacote.type())) {
            PacketDistributor.sendToPlayer(p, pacote);
        }
    }

    public static EstadoRpg estado(ProgressoJogador pr, DadosRpg.Regras r) {
        int nivel = pr.nivel(r);
        Map<String, Map<String, Map<Integer, Double>>> classes = new TreeMap<>();
        if (r != null) {
            r.classes().forEach((c, cl) -> {
                Map<String, Map<Integer, Double>> perks = new TreeMap<>();
                cl.perks().forEach((perk, degraus) -> perks.put(perk, degraus));
                classes.put(c, perks);
            });
        }
        return new EstadoRpg(pr.xp(), nivel, r == null ? 0 : r.progressao().inicio(nivel), r == null ? -1 : r.progressao().proximo(nivel),
                pr.principal(), pr.secundaria(), pr.chaves(), r == null ? 0 : r.tetoSecundaria(), classes);
    }

    public static void enviarEstado(ServerPlayer p) {
        enviar(p, estado(ProgressoJogador.de(p), DadosRpg.regras()));
    }

    public static ClasseJogador classe(ServerPlayer p) {
        var pr = ProgressoJogador.de(p);
        return new ClasseJogador(p.getId(), pr.principal(), pr.secundaria());
    }

    /**
     * A todos da dimensão (e ao próprio), não só a quem rastreia o jogador: o envio do NeoForge para quem rastreia não
     * passa pela guarda de canal. Quem chega depois recebe no {@code StartTracking}.
     */
    public static void enviarClasseATodos(ServerPlayer p) {
        var c = classe(p);
        p.serverLevel().players().forEach(outro -> enviar(outro, c));
    }
}
