package io.github.dyegotkrd.vaporescama.equipamento;

import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ReceitaTriturador;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ItemLike;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Onde um item é usado (PLAN-0015), lido dos data maps {@code reforco} e {@code parte_arma}, das receitas de mesa,
 * triturador e dissecação e do tempo de queima. Nenhum texto à mão por item: o número fica no JSON (regra 2).
 * Código comum: a dica do cliente e os GameTests leem daqui.
 */
public final class Usos {
    private Usos() {}

    public sealed interface Uso {
        /** {@code lado}: "arma" ou "armadura", o sufixo da chave {@code vaporescama.lado.*}. */
        record Reforco(String nome, String lado, io.github.dyegotkrd.vaporescama.equipamento.Reforco.Lado numeros) implements Uso {}
        record Parte(ParteArma.Tipo tipo) implements Uso {}
        /** {@code quantidade}: quantos do item a receita gasta; {@code chanceExtra}: a do triturador (0 sem). */
        record Receita(ItemStack estacao, int quantidade, ItemStack resultado, float chanceExtra) implements Uso {}
        record Combustivel(int ticks) implements Uso {}
    }

    /** Ordem fixa: reforço, parte, receitas (mesa, triturador, dissecação), combustível. Receita repetida (mesma estação e resultado) sai uma vez. */
    public static List<Uso> de(ItemStack item, Level nivel) {
        List<Uso> usos = new ArrayList<>();
        io.github.dyegotkrd.vaporescama.equipamento.Reforco.de(item).ifPresent(r -> {
            r.arma().ifPresent(l -> usos.add(new Uso.Reforco(r.nome(), "arma", l)));
            r.armadura().ifPresent(l -> usos.add(new Uso.Reforco(r.nome(), "armadura", l)));
        });
        ParteArma.de(item).ifPresent(p -> usos.add(new Uso.Parte(p.parte())));
        // shortcut: percorre as receitas a cada quadro da dica (só itens da tag, só com o mouse em cima); cache por item se um modpack grande pesar
        Set<String> vistas = new HashSet<>();
        receitas(usos, vistas, item, nivel, RecipeType.CRAFTING, Items.CRAFTING_TABLE);
        receitas(usos, vistas, item, nivel, Maquinas.TIPO_TRITURADOR.get(), Maquinas.TRITURADOR.get());
        receitas(usos, vistas, item, nivel, Maquinas.TIPO_DISSECACAO.get(), Maquinas.BANCADA.get());
        int queima = item.getBurnTime(RecipeType.SMELTING);
        if (queima > 0) {
            usos.add(new Uso.Combustivel(queima));
        }
        return usos;
    }

    private static <I extends net.minecraft.world.item.crafting.RecipeInput, R extends Recipe<I>> void receitas(List<Uso> usos, Set<String> vistas, ItemStack item, Level nivel, RecipeType<R> tipo, ItemLike estacao) {
        for (var h : nivel.getRecipeManager().getAllRecipesFor(tipo)) {
            Recipe<I> receita = h.value();
            int quantidade = (int) receita.getIngredients().stream().filter(i -> i.test(item)).count();
            if (quantidade == 0) {
                continue;
            }
            float chance = 0;
            if (receita instanceof ReceitaTriturador t) {
                quantidade = t.quantidade();
                chance = t.chanceExtra();
            }
            // a receita de tier 2 (PLAN-0030) só anda na bancada do tier 2: a dica aponta para ela, não para a do tier 1
            ItemLike onde = receita instanceof ReceitaDissecacao d && d.tierMinimo() >= 2 ? Maquinas.BANCADA_MEDIA.get() : estacao;
            // a dissecação rende vários itens: um uso por resultado
            List<ItemStack> resultados = receita instanceof ReceitaDissecacao d ? d.resultados() : List.of(receita.getResultItem(nivel.registryAccess()));
            for (ItemStack resultado : resultados) {
                if (!resultado.isEmpty() && vistas.add(tipo + " " + quantidade + " " + resultado.getItemHolder().getRegisteredName() + " " + resultado.getCount() + " " + chance)) {
                    usos.add(new Uso.Receita(new ItemStack(onde), quantidade, resultado.copy(), chance));
                }
            }
        }
    }

    /** A linha da dica. Fatores (habilidade que multiplica) viram percentual com sinal; o resto, o número com sinal. */
    public static Component texto(Uso uso) {
        return switch (uso) {
            case Uso.Reforco r -> Component.translatable("vaporescama.uso.reforco", Component.translatable(r.nome()),
                    Component.translatable("vaporescama.lado." + r.lado()), efeitos(r.numeros()), nome(Maquinas.AJUSTE.get()));
            case Uso.Parte p -> Component.translatable("vaporescama.uso.parte",
                    Component.translatable("vaporescama.parte." + p.tipo().getSerializedName()), nome(Maquinas.MONTADORA.get()));
            case Uso.Receita r -> {
                Component resultado = r.resultado().getCount() > 1
                        ? Component.literal(r.resultado().getCount() + " ").append(r.resultado().getHoverName()) : r.resultado().getHoverName();
                if (r.chanceExtra() > 0) {
                    resultado = Component.translatable("vaporescama.uso.chance", resultado, numero(r.chanceExtra() * 100.0));
                }
                Component estacao = r.quantidade() > 1
                        ? Component.translatable("vaporescama.uso.quantidade", r.estacao().getHoverName(), String.valueOf(r.quantidade())) : r.estacao().getHoverName();
                ParteArma parte = r.resultado().getItemHolder().getData(ParteArma.TIPO);
                yield parte == null ? Component.translatable("vaporescama.uso.receita", estacao, resultado)
                        : Component.translatable("vaporescama.uso.receita.parte", estacao, resultado,
                        Component.translatable("vaporescama.parte." + parte.parte().getSerializedName()));
            }
            case Uso.Combustivel c -> Component.translatable("vaporescama.uso.combustivel", numero(c.ticks() / 20.0));
        };
    }

    /**
     * O rótulo curto da linha de uso na página do drop (PLAN-0021), até 4 palavras: os mesmos números de {@link #texto},
     * sem a frase. Reforço: os efeitos com sinal; parte: o nome da parte; receita: "×N" (rende mais de um) e "N%" (chance
     * extra), vazio sem nenhum dos dois; combustível: os segundos.
     */
    public static Component rotulo(Uso uso) {
        return switch (uso) {
            case Uso.Reforco r -> efeitos(r.numeros());
            case Uso.Parte p -> Component.translatable("vaporescama.parte." + p.tipo().getSerializedName());
            case Uso.Receita r -> {
                List<String> partes = new ArrayList<>();
                if (r.resultado().getCount() > 1) {
                    partes.add("×" + r.resultado().getCount());
                }
                if (r.chanceExtra() > 0) {
                    partes.add(numero(r.chanceExtra() * 100.0) + "%");
                }
                yield Component.literal(String.join(" · ", partes));
            }
            case Uso.Combustivel c -> Component.literal(numero(c.ticks() / 20.0) + " s");
        };
    }

    private static Component nome(ItemLike item) {
        return new ItemStack(item).getHoverName();
    }

    /** Os efeitos não neutros de um lado, separados por vírgula. */
    static MutableComponent efeitos(io.github.dyegotkrd.vaporescama.equipamento.Reforco.Lado l) {
        List<Component> partes = new ArrayList<>();
        efeito(partes, "dano", l.dano());
        efeito(partes, "velocidade_ataque", l.velocidadeAtaque());
        efeito(partes, "armadura", l.armadura());
        efeito(partes, "resistencia", l.resistencia());
        for (Map.Entry<String, Map<String, Double>> h : l.habilidades().mapa().entrySet()) {
            if (h.getValue().isEmpty()) { // habilidade sem parâmetro (apaga_fogo): só o nome
                partes.add(Component.translatable("vaporescama.efeito." + h.getKey()));
            }
            for (Map.Entry<String, Double> p : h.getValue().entrySet()) {
                Habilidades.Param param = Habilidades.TIPOS.get(h.getKey()).get(p.getKey());
                String chave = h.getKey() + "." + p.getKey();
                if (param.produto()) {
                    if (p.getValue() != 1) {
                        partes.add(Component.translatable("vaporescama.efeito." + chave, sinal((p.getValue() - 1) * 100)));
                    }
                } else {
                    efeito(partes, chave, p.getValue());
                }
            }
        }
        MutableComponent saida = Component.empty();
        for (int i = 0; i < partes.size(); i++) {
            if (i > 0) {
                saida.append(", ");
            }
            saida.append(partes.get(i));
        }
        return saida;
    }

    private static void efeito(List<Component> partes, String chave, double valor) {
        if (valor != 0) {
            partes.add(Component.translatable("vaporescama.efeito." + chave, sinal(valor)));
        }
    }

    static String sinal(double v) {
        return (v > 0 ? "+" : "") + numero(v);
    }

    private static String numero(double v) {
        return ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(v);
    }
}
