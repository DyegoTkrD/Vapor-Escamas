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

    /** Entrega as glândulas da primeira morte a quem ainda não recebeu; quantas, do JSON (0 desliga). */
    public static void entregar(Player jogador, int quantas) {
        if (quantas <= 0 || recebeu(jogador)) {
            return;
        }
        ItemStack g = new ItemStack(Maquinas.GLANDULA_DE_PRESSAO.get(), quantas);
        if (!jogador.getInventory().add(g)) {
            jogador.drop(g, false);
        }
        jogador.setData(RECEBIDA, true);
    }
}
