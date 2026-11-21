package io.github.dyegotkrd.vaporescama.teste;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.UUID;

/**
 * Jogador de teste em sobrevivência de verdade (PLAN-0014). O {@code makeMockServerPlayerInLevel} do jogo devolve
 * {@code isCreative()} sempre verdadeiro, mesmo depois de {@code setGameMode}: não serve para o que conta só sobrevivência
 * (a vida do Caldrax em grupo). Mesma montagem do jogo, sem a sobrescrita.
 */
final class Jogadores {
    private Jogadores() {}

    static ServerPlayer sobrevivencia(GameTestHelper a, double x, double z) {
        return sobrevivencia(a, x, z, null);
    }

    /** O mesmo, guardando em {@code barra} (se não for nula) o que vai para a barra de ação. */
    static ServerPlayer sobrevivencia(GameTestHelper a, double x, double z, List<net.minecraft.network.chat.Component> barra) {
        return sobrevivencia(a, x, z, barra, null);
    }

    /** O mesmo, guardando também em {@code chat} (se não for nula) as mensagens de sistema que vão ao chat (PLAN-0038). */
    static ServerPlayer sobrevivencia(GameTestHelper a, double x, double z, List<net.minecraft.network.chat.Component> barra,
                                      List<net.minecraft.network.chat.Component> chat) {
        var server = a.getLevel().getServer();
        var cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer p = new ServerPlayer(server, a.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public void displayClientMessage(net.minecraft.network.chat.Component msg, boolean naBarra) {
                if (barra != null && naBarra) {
                    barra.add(msg);
                }
                super.displayClientMessage(msg, naBarra);
            }

            @Override
            public void sendSystemMessage(net.minecraft.network.chat.Component msg, boolean naBarra) {
                if (chat != null && !naBarra) {
                    chat.add(msg);
                }
                super.sendSystemMessage(msg, naBarra);
            }
        };
        Connection conexao = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(conexao);
        server.getPlayerList().placeNewPlayer(conexao, p, cookie);
        p.setGameMode(GameType.SURVIVAL);
        Vec3 pos = a.absoluteVec(new Vec3(x, 1, z));
        p.moveTo(pos.x, pos.y, pos.z, 0, 0);
        return p;
    }

    /** Tira todos os jogadores do servidor: antes e depois de lote que conta jogadores (os simulados não saem sozinhos). */
    static void nenhum(ServerLevel nivel) {
        var lista = nivel.getServer().getPlayerList();
        List.copyOf(lista.getPlayers()).forEach(lista::remove);
    }
}
