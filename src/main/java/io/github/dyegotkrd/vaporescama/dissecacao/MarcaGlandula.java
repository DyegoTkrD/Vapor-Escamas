package io.github.dyegotkrd.vaporescama.dissecacao;

import com.mojang.serialization.Codec;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A primeira glândula (decisão do Dyego, 2026-11-15): a glândula só sai da dissecação, e a bancada usa vapor, que
 * precisa da caldeira, que precisa da glândula. A primeira morte do Caldrax de cada jogador entrega
 * {@code glandula_primeira_morte} glândulas; a marca fica no jogador e sobrevive à morte dele.
 */
public final class MarcaGlandula {
    private MarcaGlandula() {}

    public static final DeferredRegister<AttachmentType<?>> TIPOS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, VaporEscama.MODID);
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> RECEBIDA = TIPOS.register("glandula_recebida",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    /**
     * Chunks de início dos covis que o jogador já visitou (PLAN-0014, bússola de vapor; marcados em {@code Covis.aoTick}).
     * Aqui porque esta classe carrega no construtor do mod, antes do registro dos attachments.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<java.util.List<Long>>> COVIS_VISITADOS = TIPOS.register("covis_visitados",
            () -> AttachmentType.<java.util.List<Long>>builder(() -> java.util.List.of()).serialize(Codec.LONG.listOf()).copyOnDeath().build());

    public static boolean recebeu(Player jogador) {
        return jogador.getData(RECEBIDA);
    }

    /**
     * Isca grátis na primeira morte do Caldrax de cada jogador (PLAN-0014, pergunta 2, opção b): a receita custa 2
     * óleos, e a primeira revanche sai de graça. Mesma regra da glândula.
     */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<Boolean>> ISCA_RECEBIDA = TIPOS.register("isca_recebida",
            () -> AttachmentType.builder(() -> false).serialize(Codec.BOOL).copyOnDeath().build());

    /** Entrega as glândulas da primeira morte a quem ainda não recebeu; quantas, do JSON (0 desliga). */
    public static void entregar(Player jogador, int quantas) {
        entregarUmaVez(jogador, RECEBIDA.get(), new ItemStack(Maquinas.GLANDULA_DE_PRESSAO.get(), Math.max(0, quantas)));
    }

    /** Entrega {@code item} uma vez por jogador, marcando {@code marca}; vazio não entrega nem marca. */
    public static void entregarUmaVez(Player jogador, AttachmentType<Boolean> marca, ItemStack item) {
        if (item.isEmpty() || jogador.getData(marca)) {
            return;
        }
        if (!jogador.getInventory().add(item)) {
            jogador.drop(item, false);
        }
        jogador.setData(marca, true);
    }
}
