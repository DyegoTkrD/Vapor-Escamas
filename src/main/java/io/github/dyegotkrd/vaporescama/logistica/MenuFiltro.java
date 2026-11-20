package io.github.dyegotkrd.vaporescama.logistica;

import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Tela do filtro (PLAN-0027): 9 encaixes-fantasma e o inventário do jogador. Clicar num encaixe com item na mão marca
 * uma cópia de 1; com a mão vazia, desmarca. O encaixe nunca recebe nem entrega pilha (shift-clique, arrasto, troca
 * pela barra e duplo clique não passam por ele), então a tela não come nem duplica item. Botão 0 alterna item e tag;
 * botão 1 passa para a próxima tag ({@code clickMenuButton}, sem pacote novo).
 */
public class MenuFiltro extends AbstractContainerMenu {
    public static final int MODO = 0, PROXIMA_TAG = 1;
    /** No cliente o filtro é nulo; o estado chega pelos encaixes e pelos números. */
    private final TuboFiltroBE filtro;
    private final Container fantasmas;
    /** [0] = 1 no modo tag; [1] = índice da tag escolhida na lista do primeiro encaixe ({@link TuboFiltroBE#tags}), -1 sem. */
    private final ContainerData dados;

    /** Lado do cliente. */
    public MenuFiltro(int id, Inventory inventario) {
        this(id, inventario, null, new SimpleContainer(TuboFiltroBE.ENCAIXES), new SimpleContainerData(2));
    }

    /** Lado do servidor. */
    public MenuFiltro(int id, Inventory inventario, TuboFiltroBE filtro) {
        this(id, inventario, filtro, filtro.fantasmas(), new ContainerData() {
            public int get(int i) {
                return i == 0 ? (filtro.modoTag() ? 1 : 0) : TuboFiltroBE.tags(filtro.fantasmas().getItem(0)).indexOf(filtro.tag());
            }
            public void set(int i, int v) {}
            public int getCount() { return 2; }
        });
    }

    private MenuFiltro(int id, Inventory inventario, TuboFiltroBE filtro, Container fantasmas, ContainerData dados) {
        super(Maquinas.MENU_FILTRO.get(), id);
        this.filtro = filtro;
        this.fantasmas = fantasmas;
        this.dados = dados;
        for (int i = 0; i < TuboFiltroBE.ENCAIXES; i++) {
            addSlot(new Slot(fantasmas, i, 8 + i * 18, 20) {
                @Override
                public boolean mayPlace(ItemStack item) {
                    return false;
                }

                @Override
                public boolean mayPickup(Player jogador) {
                    return false;
                }
            });
        }
        for (int linha = 0; linha < 3; linha++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventario, col + linha * 9 + 9, 8 + col * 18, 84 + linha * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventario, col, 8 + col * 18, 142));
        }
        addDataSlots(dados);
    }

    public boolean modoTag() {
        return dados.get(0) == 1;
    }

    /** A tag escolhida, como o cliente a vê: pelo índice na lista do primeiro encaixe; nula sem tag. */
    public net.minecraft.resources.ResourceLocation tag() {
        var lista = TuboFiltroBE.tags(fantasmas.getItem(0));
        int i = dados.get(1);
        return i >= 0 && i < lista.size() ? lista.get(i) : null;
    }

    @Override
    public void clicked(int indice, int botao, ClickType tipo, Player jogador) {
        if (indice >= 0 && indice < TuboFiltroBE.ENCAIXES) {
            if (tipo == ClickType.PICKUP) {
                ItemStack mao = getCarried();
                fantasmas.setItem(indice, mao.isEmpty() ? ItemStack.EMPTY : mao.copyWithCount(1));
                fantasmas.setChanged();
            }
            return; // nenhum outro clique mexe no encaixe-fantasma
        }
        super.clicked(indice, botao, tipo, jogador);
    }

    @Override
    public boolean clickMenuButton(Player jogador, int id) {
        if (filtro == null) {
            return id == MODO || id == PROXIMA_TAG;
        }
        switch (id) {
            case MODO -> filtro.alternarModo();
            case PROXIMA_TAG -> filtro.proximaTag();
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Shift-clique não move nada: nem para os encaixes-fantasma, nem deles. */
    @Override
    public ItemStack quickMoveStack(Player jogador, int indice) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack item, Slot slot) {
        return slot.container != fantasmas && super.canTakeItemForPickAll(item, slot);
    }

    @Override
    public boolean stillValid(Player jogador) {
        return filtro == null || !filtro.isRemoved() && filtro.getLevel() != null
                && filtro.getLevel().getBlockEntity(filtro.getBlockPos()) == filtro
                && jogador.distanceToSqr(filtro.getBlockPos().getCenter()) <= 64;
    }
}
