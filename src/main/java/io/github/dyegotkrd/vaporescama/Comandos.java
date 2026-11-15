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
}
