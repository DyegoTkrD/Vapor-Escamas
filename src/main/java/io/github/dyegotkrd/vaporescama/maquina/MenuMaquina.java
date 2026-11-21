package io.github.dyegotkrd.vaporescama.maquina;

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

import java.util.function.BiPredicate;

/**
 * Tela de máquina (PLAN-0004, Fase 6): os compartimentos da máquina mais o inventário do jogador, e os números
 * que a tela desenha, sincronizados pelo jogo. Um menu para as três máquinas; o tipo vem junto na abertura.
 */
public class MenuMaquina extends AbstractContainerMenu {
    /**
     * Índices dos números da tela. Pressão e faixa vão multiplicadas por 100 (o jogo sincroniza inteiros). O jogo manda
     * cada valor de {@code ContainerData} como {@code short}: cada número vai em duas metades de 16 bits (2 espaços).
     */
    public static final int PRESSAO = 0, MINIMA = 1, MAXIMA = 2, ESTOURO = 3, CALOR = 4, CALOR_MAX = 5,
            COMBUSTIVEL = 6, PROGRESSO = 7, DURACAO = 8, FE = 9, FE_MAX = 10, NUMERO = 11,
    /** Fluido do tanque da máquina (PLAN-0026): mB, capacidade e o id numérico do fluido no registro. */
            FLUIDO = 12, FLUIDO_MAX = 13, FLUIDO_ID = 14, TOTAL = 15;

    /**
     * Compartimento da máquina na tela; {@code saida} não aceita item posto pelo jogador. {@code aceita} é o que o
     * compartimento guarda: constante na classe da máquina (TASK-0028), que o bloco-entidade usa no servidor; aqui
     * só se aponta para ela, e o menu do cliente a usa para prever o clique.
     */
    public record Compartimento(int x, int y, boolean saida, BiPredicate<Level, ItemStack> aceita) {}

    public enum Tipo {
        CALDEIRA(new Compartimento(80, 53, false, CaldeiraBE.COMBUSTIVEL_ACEITO)),
        TRITURADOR(new Compartimento(56, 35, false, TrituradorBE.ENTRADA_ACEITA),
                new Compartimento(116, 35, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        FORNALHA(new Compartimento(56, 35, false, FornalhaBE.ENTRADA_ACEITA),
                new Compartimento(116, 35, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        /** Bancada de Dissecação (PLAN-0007): uma entrada e três saídas em coluna. */
        BANCADA(new Compartimento(56, 35, false, io.github.dyegotkrd.vaporescama.dissecacao.BancadaBE.ENTRADA_ACEITA),
                new Compartimento(124, 17, true, MaquinaProcessoBE.SAIDA_ACEITA),
                new Compartimento(124, 35, true, MaquinaProcessoBE.SAIDA_ACEITA),
                new Compartimento(124, 53, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        /**
         * Montadora a vapor (PLAN-0009): os cinco compartimentos de parte em linha, da esquerda (cima da arma) para a
         * direita (cabo), e a saída. Em coluna não cabem acima do inventário.
         */
        MONTADORA(new Compartimento(44, 17, false, io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.PARTE_ACEITA),
                new Compartimento(62, 17, false, io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.PARTE_ACEITA),
                new Compartimento(80, 17, false, io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.PARTE_ACEITA),
                new Compartimento(98, 17, false, io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.PARTE_ACEITA),
                new Compartimento(116, 17, false, io.github.dyegotkrd.vaporescama.montagem.MontadoraBE.PARTE_ACEITA),
                new Compartimento(124, 44, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        /** Bancada de ajuste (PLAN-0009): equipamento em cima, material embaixo, saída. */
        AJUSTE(new Compartimento(56, 26, false, io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.EQUIPAMENTO_ACEITO),
                new Compartimento(56, 46, false, io.github.dyegotkrd.vaporescama.ajuste.BancadaAjusteBE.MATERIAL_ACEITO),
                new Compartimento(116, 35, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        CONVERSOR,
        /** Lavadora de minério (PLAN-0026): os compartimentos do triturador, mais a barra do tanque. */
        LAVADORA(new Compartimento(56, 35, false, LavadoraBE.ENTRADA_ACEITA),
                new Compartimento(116, 35, true, MaquinaProcessoBE.SAIDA_ACEITA)),
        /** Bomba a vapor (PLAN-0026): só o manômetro. */
        BOMBA,
        /** Extrator (PLAN-0027): não guarda item; a tela mostra só a pressão. */
        EXTRATOR,
        /** Forja a vapor (PLAN-0041): molde em cima, lingote embaixo, saída; a disposição da bancada de ajuste. */
        FORJA(new Compartimento(56, 26, false, io.github.dyegotkrd.vaporescama.forja.ForjaBE.MOLDE_ACEITO),
                new Compartimento(56, 46, false, io.github.dyegotkrd.vaporescama.forja.ForjaBE.LINGOTE_ACEITO),
                new Compartimento(116, 35, true, MaquinaProcessoBE.SAIDA_ACEITA));

        public final Compartimento[] slots;

        Tipo(Compartimento... slots) {
            this.slots = slots;
        }
    }

    /** Bloco-entidade que tem tela. */
    public interface ComTela {
        Tipo tipoTela();

        /** Os compartimentos vistos pela tela (o jogador pode tirar a entrada de volta). */
        IItemHandler itensDaTela();

        int numero(int indice);

        /** O número como este jogador vê ({@link #NUMERO}: 1 se ele vê a pressão em número). */
        default int numeroPara(int indice, Player jogador) {
            return numero(indice);
        }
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
            public int get(int i) { return metade(be.numeroPara(i / 2, inventario.player), i % 2); }
            public void set(int i, int v) {}
            public int getCount() { return 2 * TOTAL; }
        }, ContainerLevelAccess.create(nivel, pos), be);
    }

    /** Lado do cliente: os itens e números chegam pela sincronização. */
    public static MenuMaquina doCliente(int id, Inventory inventario, RegistryFriendlyByteBuf buf) {
        Tipo tipo = buf.readEnum(Tipo.class);
        Level nivel = inventario.player.level();
        IItemHandler itens = new ItemStackHandler(tipo.slots.length) {
            @Override
            public boolean isItemValid(int slot, ItemStack item) {
                return tipo.slots[slot].aceita().test(nivel, item);
            }
        };
        return new MenuMaquina(id, inventario, tipo, itens, new SimpleContainerData(2 * TOTAL), ContainerLevelAccess.NULL, null);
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

                /** Tirar da saída à mão é descoberta (PLAN-0011). O funil não passa por aqui. */
                @Override
                public void onTake(Player jogador, ItemStack item) {
                    if (saida && be != null) {
                        io.github.dyegotkrd.vaporescama.rpg.EventosRpg.retirou(jogador, be, item);
                    }
                    super.onTake(jogador, item);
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
        return juntar(dados.get(2 * indice), dados.get(2 * indice + 1));
    }

    /** Parte 0: os 16 bits de baixo; parte 1: os de cima. */
    static int metade(int valor, int parte) {
        return parte == 0 ? valor & 0xFFFF : valor >>> 16;
    }

    /** Desfaz {@link #metade}; aceita as metades já estendidas com sinal pela sincronização em {@code short}. */
    static int juntar(int baixa, int alta) {
        return (baixa & 0xFFFF) | (alta << 16);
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
        if (daMaquina && tipo.slots[indice].saida() && be != null) {
            io.github.dyegotkrd.vaporescama.rpg.EventosRpg.retirou(jogador, be, copia); // o shift-clique não chama onTake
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
