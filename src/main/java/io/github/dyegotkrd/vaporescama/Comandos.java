package io.github.dyegotkrd.vaporescama;

import com.mojang.brigadier.arguments.StringArgumentType;
import io.github.dyegotkrd.vaporescama.entidade.Caldrax;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Comandos de depuração, para operador. */
final class Comandos {
    private Comandos() {}

    static void registrar(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(VaporEscama.MODID).requires(fonte -> fonte.hasPermission(2))
                // "Personagem novo" (PLAN-0011): a classe é definitiva; outra só zerando nível, descobertas e classes.
                // Sem "confirmar", só diz o que vai apagar. A marca da primeira glândula não zera (o recomeço viraria fonte de glândula).
                .then(Commands.literal("recomecar").then(Commands.argument("jogador", net.minecraft.commands.arguments.EntityArgument.player())
                        .executes(ctx -> recomecar(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "jogador"), false))
                        .then(Commands.literal("confirmar").executes(ctx ->
                                recomecar(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "jogador"), true)))))
                // PLAN-0020: define (não soma) o XP para testar perk alto; "nivel N" usa o início do nível na curva carregada.
                .then(Commands.literal("xp").requires(fonte -> fonte.hasPermission(2))
                        .then(Commands.argument("jogador", net.minecraft.commands.arguments.EntityArgument.player())
                        .then(Commands.argument("quantidade", com.mojang.brigadier.arguments.IntegerArgumentType.integer(0,
                                io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.XP_MAXIMO_COMANDO)).executes(ctx ->
                                definirXp(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "jogador"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "quantidade"))))
                        .then(Commands.literal("nivel").then(Commands.argument("nivel", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1,
                                io.github.dyegotkrd.vaporescama.rpg.Progressao.MAXIMO)).executes(ctx ->
                                definirNivel(ctx.getSource(), net.minecraft.commands.arguments.EntityArgument.getPlayer(ctx, "jogador"),
                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "nivel")))))))
                .then(Commands.literal("arena").executes(ctx -> {
                    var fonte = ctx.getSource();
                    var centro = net.minecraft.core.BlockPos.containing(fonte.getPosition()).below();
                    io.github.dyegotkrd.vaporescama.mundo.ArenaTeste.construir(fonte.getLevel(), centro,
                            io.github.dyegotkrd.vaporescama.mundo.ArenaTeste.RAIO);
                    fonte.sendSuccess(() -> Component.literal("Arena de teste em " + centro.toShortString() + ", com o Caldrax no centro"), true);
                    return 1;
                }))
                .then(Commands.literal(Caldrax.ID).then(Commands.argument("animacao", StringArgumentType.string())
                        .suggests((ctx, sugestoes) -> SharedSuggestionProvider.suggest(Caldrax.DISPARAVEIS, sugestoes))
                        .executes(ctx -> {
                            String nome = StringArgumentType.getString(ctx, "animacao");
                            if (!Caldrax.DISPARAVEIS.contains(nome)) {
                                ctx.getSource().sendFailure(Component.literal("Animação desconhecida: " + nome));
                                return 0;
                            }
                            var fonte = ctx.getSource();
                            var alvos = fonte.getLevel().getEntitiesOfClass(Caldrax.class,
                                    net.minecraft.world.phys.AABB.ofSize(fonte.getPosition(), 64, 64, 64));
                            alvos.forEach(caldrax -> caldrax.triggerAnim(Caldrax.CONTROLADOR, nome));
                            fonte.sendSuccess(() -> Component.literal(nome + " em " + alvos.size() + " Caldrax"), false);
                            return alvos.size();
                        }))));
    }

    private static int definirXp(net.minecraft.commands.CommandSourceStack fonte, net.minecraft.server.level.ServerPlayer p, int xp) {
        return aplicar(fonte, p, xp);
    }

    private static int definirNivel(net.minecraft.commands.CommandSourceStack fonte, net.minecraft.server.level.ServerPlayer p, int nivel) {
        var r = io.github.dyegotkrd.vaporescama.rpg.DadosRpg.regras();
        return r == null ? aplicar(fonte, p, 0) : aplicar(fonte, p, r.progressao().inicio(nivel));
    }

    /** @return o nível resultante; 0 se recusou (sem regras ou XP negativo), sem gravar nada */
    private static int aplicar(net.minecraft.commands.CommandSourceStack fonte, net.minecraft.server.level.ServerPlayer p, int novo) {
        var r = io.github.dyegotkrd.vaporescama.rpg.DadosRpg.regras();
        if (r == null) {
            fonte.sendFailure(Component.translatable("vaporescama.comando.xp.sem_regras"));
            return 0;
        }
        var antes = io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.definirXp(p, novo, fonte.getTextName());
        if (antes == null) {
            fonte.sendFailure(Component.translatable("vaporescama.comando.xp.negativo"));
            return 0;
        }
        int resultante = r.progressao().nivel(novo);
        fonte.sendSuccess(() -> Component.translatable("vaporescama.comando.xp.definido", p.getGameProfile().getName(),
                antes.xp(), antes.nivel(r), novo, resultante), true);
        return resultante;
    }

    private static int recomecar(net.minecraft.commands.CommandSourceStack fonte, net.minecraft.server.level.ServerPlayer p, boolean confirmar) {
        var pr = io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.de(p);
        String nome = p.getGameProfile().getName();
        if (!confirmar) {
            String classes = pr.principal().isEmpty() ? "nenhuma" : pr.principal() + (pr.secundaria().isEmpty() ? "" : " e " + pr.secundaria());
            fonte.sendSuccess(() -> Component.literal("Recomeçar " + nome + " apaga: nível " + pr.nivel(io.github.dyegotkrd.vaporescama.rpg.DadosRpg.regras())
                    + " (" + pr.xp() + " XP), " + pr.chaves().size() + " descobertas e as classes (" + classes
                    + "). A primeira glândula não volta. Para apagar: /" + VaporEscama.MODID + " recomecar " + nome + " confirmar"), false);
            return 0;
        }
        io.github.dyegotkrd.vaporescama.rpg.ProgressoJogador.recomecar(p);
        fonte.sendSuccess(() -> Component.literal(nome + " recomeçou: nível 1, sem descobertas e sem classe"), true);
        return 1;
    }
}
