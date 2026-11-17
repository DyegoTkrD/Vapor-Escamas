package io.github.dyegotkrd.vaporescama.rpg;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.dissecacao.MarcaGlandula;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Progresso do jogador no RPG (PLAN-0011): XP, descobertas, classes e a marca da mensagem de boas-vindas. Fica no
 * jogador (attachment com {@code copyOnDeath}); todo campo é opcional no NBT, para campo novo não quebrar save.
 * Classe vazia ({@code ""}) é vaga não escolhida. Nível e perks saem das regras ({@link DadosRpg}), não ficam gravados.
 */
public record ProgressoJogador(int xp, List<String> chaves, String principal, String secundaria, boolean boasVindas,
                               Map<String, Integer> parciais) {
    private static final Logger LOGGER = LogUtils.getLogger();
    public static final ProgressoJogador VAZIO = new ProgressoJogador(0, List.of(), "", "", false);
    public static final int PRINCIPAL = 0, SECUNDARIA = 1;
    /**
     * Teto de sanidade do XP que o comando de operador aceita (PLAN-0020). Não é número de balanceamento: só impede um
     * erro de digitação de levar o XP perto do limite do int; o XP do nível 10 vem da curva em JSON, muito abaixo disto.
     */
    public static final int XP_MAXIMO_COMANDO = 1_000_000;

    public ProgressoJogador {
        chaves = List.copyOf(chaves);
        parciais = Map.copyOf(parciais);
    }

    /** Sem descoberta pela metade (PLAN-0017): o caso de todos os chamadores de antes. */
    public ProgressoJogador(int xp, List<String> chaves, String principal, String secundaria, boolean boasVindas) {
        this(xp, chaves, principal, secundaria, boasVindas, Map.of());
    }

    /** O mesmo progresso com outra principal, secundária e marca de boas-vindas (o resto, inclusive os parciais, fica). */
    public ProgressoJogador com(String principal, String secundaria, boolean boasVindas) {
        return new ProgressoJogador(xp, chaves, principal, secundaria, boasVindas, parciais);
    }

    /** O mesmo progresso com outro XP (o resto fica). */
    public ProgressoJogador comXp(int xp) {
        return new ProgressoJogador(xp, chaves, principal, secundaria, boasVindas, parciais);
    }

    /** Secundária igual à principal (save editado) é corrigida ao carregar: some a secundária, o resto fica. */
    public static final Codec<ProgressoJogador> CODEC = RecordCodecBuilder.<ProgressoJogador>create(i -> i.group(
            Codec.INT.optionalFieldOf("xp", 0).forGetter(ProgressoJogador::xp),
            Codec.STRING.listOf().optionalFieldOf("chaves", List.of()).forGetter(ProgressoJogador::chaves),
            Codec.STRING.optionalFieldOf("principal", "").forGetter(ProgressoJogador::principal),
            Codec.STRING.optionalFieldOf("secundaria", "").forGetter(ProgressoJogador::secundaria),
            Codec.BOOL.optionalFieldOf("boas_vindas", false).forGetter(ProgressoJogador::boasVindas),
            // XP já pago de descoberta que ainda não fechou (parte quebrada em grupo, PLAN-0017)
            Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("parciais", Map.of()).forGetter(ProgressoJogador::parciais)
    ).apply(i, ProgressoJogador::new)).xmap(ProgressoJogador::corrigida, pr -> pr);

    private static ProgressoJogador corrigida(ProgressoJogador pr) {
        if (pr.principal().isEmpty() || !pr.principal().equals(pr.secundaria())) {
            return pr;
        }
        LOGGER.warn("Vapor & Escama: progresso salvo com principal e secundária iguais ('{}'): secundária apagada", pr.principal());
        return pr.com(pr.principal(), "", pr.boasVindas());
    }

    /** Em {@code MarcaGlandula.TIPOS}, o registro de attachments do mod (a marca da glândula continua separada). */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<ProgressoJogador>> TIPO = MarcaGlandula.TIPOS.register("progresso",
            () -> AttachmentType.builder(() -> VAZIO).serialize(CODEC).copyOnDeath().build());

    public static ProgressoJogador de(Player p) {
        return p.getData(TIPO);
    }

    public int nivel(DadosRpg.Regras r) {
        return r == null ? 1 : r.progressao().nivel(xp);
    }

    /** Valor de cada perk ativo do jogador agora; sem regras carregadas, nenhum. */
    public static Map<String, Double> perks(Player p) {
        var r = DadosRpg.regras();
        if (r == null) {
            return Map.of();
        }
        var pr = de(p);
        return r.perks(pr.nivel(r), pr.principal(), pr.secundaria());
    }

    public static double perk(Player p, String nome) {
        return perks(p).getOrDefault(nome, 0.0);
    }

    /**
     * Registra a descoberta: na primeira vez grava, dá o XP do tipo, avisa na barra de ação (e no chat, se subiu de
     * nível) e manda o estado ao cliente. Sem regras carregadas não grava (a descoberta volta a valer depois do /reload).
     * @return o XP ganho
     */
    public static int ganhar(ServerPlayer p, String chave) {
        return ganhar(p, chave, Integer.MAX_VALUE);
    }

    /**
     * Paga até {@code valor} da descoberta (parte quebrada em grupo, PLAN-0017): no máximo o que falta para o XP do tipo.
     * A chave só fecha quando o jogador somou o XP cheio; antes disso o pago fica em {@link #parciais}, e cada jogador
     * recebe na vida inteira exatamente o XP do tipo por chave, como quem joga sozinho.
     * @return o XP ganho
     */
    public static int ganhar(ServerPlayer p, String chave, int valor) {
        var r = DadosRpg.regras();
        var antes = de(p);
        // FakePlayer: deployer e afins de outros mods não são jogadores e não ganham XP
        if (r == null || p instanceof net.neoforged.neoforge.common.util.FakePlayer || antes.chaves().contains(chave)) {
            return 0;
        }
        int cheio = r.xpPorTipo().getOrDefault(Descobertas.tipo(chave), 0), pago = antes.parciais().getOrDefault(chave, 0);
        int xp = Math.max(0, Math.min(valor, cheio - pago));
        Map<String, Integer> parciais = new HashMap<>(antes.parciais());
        List<String> ordem = new ArrayList<>(antes.chaves());
        boolean fechou = pago + xp >= cheio;
        if (fechou) {
            parciais.remove(chave);
            ordem.add(chave);
        } else {
            parciais.put(chave, pago + xp);
        }
        var depois = new ProgressoJogador((int) Math.min((long) antes.xp() + xp, Integer.MAX_VALUE), ordem, antes.principal(), antes.secundaria(), antes.boasVindas(), parciais);
        p.setData(TIPO, depois);
        p.displayClientMessage(fechou ? Component.translatable("vaporescama.descoberta", nome(chave), xp)
                : Component.translatable("vaporescama.descoberta.parcial", nome(chave), xp, pago + xp, cheio), true);
        if (depois.nivel(r) > antes.nivel(r)) {
            p.sendSystemMessage(Component.translatable("vaporescama.nivel.subiu", depois.nivel(r)));
        }
        RedeRpg.enviarEstado(p);
        return xp;
    }

    /**
     * O pedido de classe do cliente (entrada não confiável): só classe conhecida, vaga ainda vazia, a principal antes da
     * secundária e a secundária diferente da principal. Qualquer outro pedido é ignorado, com log DEBUG.
     * @return se gravou
     */
    public static boolean escolher(ServerPlayer p, int vaga, String classe) {
        var r = DadosRpg.regras();
        var pr = de(p);
        String recusa = r == null ? "sem regras carregadas"
                : !r.classes().containsKey(classe) ? "classe desconhecida"
                : vaga == PRINCIPAL ? (pr.principal().isEmpty() ? null : "principal já escolhida")
                : vaga != SECUNDARIA ? "vaga inválida"
                : pr.principal().isEmpty() ? "secundária antes da principal"
                : !pr.secundaria().isEmpty() ? "secundária já escolhida"
                : classe.equals(pr.principal()) ? "secundária igual à principal" : null;
        if (recusa != null) {
            LOGGER.debug("Vapor & Escama: escolha de classe de {} ignorada (vaga {}, '{}'): {}", p.getGameProfile().getName(), vaga, classe, recusa);
            return false;
        }
        p.setData(TIPO, vaga == PRINCIPAL ? pr.com(classe, pr.secundaria(), pr.boasVindas()) : pr.com(pr.principal(), classe, pr.boasVindas()));
        RedeRpg.enviarEstado(p);
        RedeRpg.enviarClasseATodos(p);
        return true;
    }

    /** O "personagem novo" do comando de operador: zera nível, descobertas e classes. A marca da glândula fica. */
    public static void recomecar(ServerPlayer p) {
        p.setData(TIPO, new ProgressoJogador(0, List.of(), "", "", de(p).boasVindas()));
        RedeRpg.enviarEstado(p);
        RedeRpg.enviarClasseATodos(p);
    }

    /** Comando de operador (PLAN-0020): define o XP (só ele), manda o estado ao cliente e registra quem fez. @return o progresso de antes; null se recusou (XP negativo) */
    public static ProgressoJogador definirXp(ServerPlayer p, int xp, String operador) {
        var antes = de(p);
        if (xp < 0) {
            return null;
        }
        var depois = antes.comXp(xp);
        p.setData(TIPO, depois);
        RedeRpg.enviarEstado(p);
        LOGGER.info("Vapor & Escama: {} definiu o XP de {}: {} -> {} (nível {})", operador, p.getGameProfile().getName(),
                antes.xp(), xp, depois.nivel(DadosRpg.regras()));
        return antes;
    }

    /** Nome da descoberta para a barra de ação, em lang no cliente. */
    public static Component nome(String chave) {
        String tipo = Descobertas.tipo(chave), resto = chave.substring(tipo.length() + 1);
        String[] partes = resto.split("/", 2);
        return switch (tipo) {
            case "maquina" -> Component.translatable("block." + VaporEscama.MODID + "." + resto);
            case "chefe" -> Component.translatable("entity." + VaporEscama.MODID + "." + resto);
            case "covil" -> Component.translatable("vaporescama.descoberta.covil." + resto);
            case "parte" -> Component.translatable("vaporescama.descoberta.parte", Component.translatable("vaporescama.parte." + partes[1]),
                    Component.translatable("entity." + VaporEscama.MODID + "." + partes[0]));
            case "processado" -> item(partes[1]);
            case "drop" -> item(resto);
            default -> Component.translatable("vaporescama.descoberta.reforco", item(partes[0]), Component.translatable("vaporescama.lado." + partes[1]));
        };
    }

    private static Component item(String caminho) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, caminho)).getDescription();
    }
}
