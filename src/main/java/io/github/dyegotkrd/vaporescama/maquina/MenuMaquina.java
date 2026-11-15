package io.github.dyegotkrd.vaporescama.maquina;

import io.github.dyegotkrd.vaporescama.vapor.DadosMaquinas;
import io.github.dyegotkrd.vaporescama.vapor.RedeVapor;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

/**
 * Tela de máquina (PLAN-0004, Fase 6): os compartimentos da máquina mais o inventário do jogador, e os números
 * que a tela desenha, sincronizados pelo jogo. Um menu para as três máquinas; o tipo vem junto na abertura.
 */
public class MenuMaquina extends AbstractContainerMenu {
    /** Índices dos números sincronizados. Pressão e faixa vão multiplicadas por 100 (o jogo sincroniza inteiros). */
    public static final int PRESSAO = 0, MINIMA = 1, MAXIMA = 2, ESTOURO = 3, CALOR = 4, CALOR_MAX = 5,
            COMBUSTIVEL = 6, PROGRESSO = 7, DURACAO = 8, FE = 9, FE_MAX = 10, TOTAL = 11;

    /** Compartimento da máquina na tela; {@code saida} não aceita item posto pelo jogador. */
    public record Compartimento(int x, int y, boolean saida) {}

    public enum Tipo {
        CALDEIRA("caldeira", new Compartimento(80, 53, false)),
        TRITURADOR("triturador", new Compartimento(56, 35, false), new Compartimento(116, 35, true)),
        CONVERSOR("conversor");

        public final String maquina;
        public final Compartimento[] slots;

        Tipo(String maquina, Compartimento... slots) {
            this.maquina = maquina;
            this.slots = slots;
        }
    }

    /** Bloco-entidade que tem tela. */
    public interface ComTela {
        Tipo tipoTela();

        /** Os compartimentos vistos pela tela (o jogador pode tirar a entrada de volta). */
        IItemHandler itensDaTela();

        int numero(int indice);
    }

    public final Tipo tipo;
    private final ContainerData dados;
    private final ContainerLevelAccess acesso;
    private final int compartimentos;
    /** Só no servidor: a tela vale enquanto o bloco-entidade na posição for este (outro no lugar perderia itens). */
    private final ComTela be;

    /** Lado do servidor. */
    public MenuMaquina(int id, Inventory inventario, ComTela be, BlockPos pos, Level nivel) {
        this(id, inventario, be.tipoTela(), be.itensDaTela(), new ContainerData() {
            public int get(int i) { return be.numero(i); }
            public void set(int i, int v) {}
            public int getCount() { return TOTAL; }
        }, ContainerLevelAccess.create(nivel, pos), be);
    }

    /** Lado do cliente: os itens e números chegam pela sincronização. */
    public static MenuMaquina doCliente(int id, Inventory inventario, RegistryFriendlyByteBuf buf) {
        Tipo tipo = buf.readEnum(Tipo.class);
        return new MenuMaquina(id, inventario, tipo, new ItemStackHandler(tipo.slots.length), new SimpleContainerData(TOTAL),
                ContainerLevelAccess.NULL, null);
    }

    private MenuMaquina(int id, Inventory inventario, Tipo tipo, IItemHandler itens, ContainerData dados, ContainerLevelAccess acesso, ComTela be) {
        super(Maquinas.MENU.get(), id);
        this.tipo = tipo;
        this.dados = dados;
        this.acesso = acesso;
        this.be = be;
        this.compartimentos = tipo.slots.length;
        for (int i = 0; i < compartimentos; i++) {
            Compartimento c = tipo.slots[i];
            boolean saida = c.saida();
            addSlot(new SlotItemHandler(itens, i, c.x(), c.y()) {
                @Override
                public boolean mayPlace(ItemStack item) {
                    return !saida && super.mayPlace(item);
                }
            });
        }
        for (int linha = 0; linha < 3; linha++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new net.minecraft.world.inventory.Slot(inventario, col + linha * 9 + 9, 8 + col * 18, 84 + linha * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new net.minecraft.world.inventory.Slot(inventario, col, 8 + col * 18, 142));
        }
        addDataSlots(dados);
    }

    public int numero(int indice) {
        return dados.get(indice);
    }

    /** Pressão e faixa da rede, comuns às três máquinas. */
    public static int comum(Level nivel, BlockPos pos, String maquina, int indice) {
        RedeVapor rede = BlocoVapor.rede(nivel, pos);
        var faixa = DadosMaquinas.de(maquina, DadosMaquinas.ComFaixa.class).map(DadosMaquinas.ComFaixa::faixa);
        return switch (indice) {
            case PRESSAO -> rede == null ? 0 : (int) Math.round(rede.pressao() * 100);
            case MINIMA -> faixa.map(f -> (int) Math.round(f.minima() * 100)).orElse(0);
            case MAXIMA -> faixa.map(f -> (int) Math.round(f.maxima() * 100)).orElse(0);
            case ESTOURO -> faixa.map(f -> (int) Math.round(f.estouro() * 100)).orElse(0);
            default -> 0;
        };
    }

    @Override
    public ItemStack quickMoveStack(Player jogador, int indice) {
        var slot = slots.get(indice);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack pilha = slot.getItem();
        ItemStack copia = pilha.copy();
        boolean daMaquina = indice < compartimentos;
        boolean moveu = false;
        if (daMaquina) {
            moveu = moveItemStackTo(pilha, compartimentos, slots.size(), true);
        } else {
            // Um compartimento por vez, pulando a saída: moveItemStackTo empilha sem consultar mayPlace.
            for (int i = 0; i < compartimentos && !pilha.isEmpty(); i++) {
                if (!tipo.slots[i].saida() && slots.get(i).mayPlace(pilha)) {
                    moveu |= moveItemStackTo(pilha, i, i + 1, false);
                }
            }
        }
        if (!moveu) {
            return ItemStack.EMPTY;
        }
        if (pilha.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return copia;
    }

    @Override
    public boolean stillValid(Player jogador) {
        return acesso.evaluate((nivel, pos) -> nivel.getBlockEntity(pos) == be
                && jogador.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64, true);
    }
}
