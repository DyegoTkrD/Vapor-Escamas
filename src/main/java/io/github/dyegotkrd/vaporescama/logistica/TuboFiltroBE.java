package io.github.dyegotkrd.vaporescama.logistica;

import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Comparator;
import java.util.List;

/**
 * Filtro do tubo (PLAN-0027): até 9 itens-fantasma (cópias de 1; nada é consumido) e, no modo tag, uma tag do item do
 * primeiro encaixe. Modo item: passa o que for o mesmo item de um dos encaixes (sem comparar componentes). Modo tag:
 * passa o que tiver a tag. Sem nada marcado, nada passa.
 */
public class TuboFiltroBE extends BlockEntity {
    public static final int ENCAIXES = 9;
    /** Os itens-fantasma. Só o menu escreve, sempre com 1 de cada. */
    private final SimpleContainer fantasmas = new SimpleContainer(ENCAIXES) {
        @Override
        public void setChanged() {
            super.setChanged();
            TuboFiltroBE.this.setChanged();
        }
    };
    private boolean modoTag;
    /** A tag escolhida no modo tag; nula se nenhuma. */
    private ResourceLocation tag;

    public TuboFiltroBE(BlockPos pos, BlockState estado) {
        super(Maquinas.TUBO_FILTRO_BE.get(), pos, estado);
    }

    public SimpleContainer fantasmas() {
        return fantasmas;
    }

    public boolean modoTag() {
        return modoTag;
    }

    public ResourceLocation tag() {
        return tag;
    }

    public void alternarModo() {
        modoTag = !modoTag;
        setChanged();
    }

    public void definirTag(ResourceLocation tag) {
        this.tag = tag;
        setChanged();
    }

    /** As tags do item, em ordem alfabética: o botão percorre esta lista. */
    public static List<ResourceLocation> tags(ItemStack item) {
        return item.getTags().map(TagKey::location).sorted(Comparator.comparing(ResourceLocation::toString)).toList();
    }

    /** Passa para a próxima tag do item do primeiro encaixe (volta ao começo depois da última; sem tag, nenhuma). */
    public void proximaTag() {
        List<ResourceLocation> lista = tags(fantasmas.getItem(0));
        definirTag(lista.isEmpty() ? null : lista.get((lista.indexOf(tag) + 1) % lista.size()));
    }

    public boolean passa(ItemStack item) {
        if (modoTag) {
            if (tag == null) {
                return false;
            }
            // A tag só vale se ainda for do item do primeiro encaixe: é o que a tela mostra (trocar o encaixe 0 mostra "Sem tag").
            TagKey<Item> chave = TagKey.create(net.minecraft.core.registries.Registries.ITEM, tag);
            return fantasmas.getItem(0).is(chave) && item.is(chave);
        }
        for (int i = 0; i < ENCAIXES; i++) {
            ItemStack f = fantasmas.getItem(i);
            if (!f.isEmpty() && ItemStack.isSameItem(f, item)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.saveAdditional(tag, registros);
        NonNullList<ItemStack> itens = NonNullList.withSize(ENCAIXES, ItemStack.EMPTY);
        for (int i = 0; i < ENCAIXES; i++) {
            itens.set(i, fantasmas.getItem(i));
        }
        ContainerHelper.saveAllItems(tag, itens, registros);
        tag.putBoolean("modo_tag", modoTag);
        if (this.tag != null) {
            tag.putString("tag", this.tag.toString());
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registros) {
        super.loadAdditional(tag, registros);
        NonNullList<ItemStack> itens = NonNullList.withSize(ENCAIXES, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(tag, itens, registros);
        for (int i = 0; i < ENCAIXES; i++) {
            fantasmas.setItem(i, itens.get(i));
        }
        modoTag = tag.getBoolean("modo_tag");
        this.tag = tag.contains("tag") ? ResourceLocation.tryParse(tag.getString("tag")) : null;
    }
}
