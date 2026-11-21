package io.github.dyegotkrd.vaporescama.teste;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.equipamento.ParteArma;
import io.github.dyegotkrd.vaporescama.equipamento.Reforco;
import io.github.dyegotkrd.vaporescama.equipamento.Usos;
import io.github.dyegotkrd.vaporescama.equipamento.Usos.Uso;
import io.github.dyegotkrd.vaporescama.dissecacao.ReceitaDissecacao;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.maquina.ReceitaTriturador;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.stream.Stream;

/** Onde cada drop é usado (PLAN-0015). Os valores esperados vêm do data map e da receita, não de constante aqui. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesUsos {
    private TestesUsos() {}

    private static List<Uso> usos(GameTestHelper a, ItemLike item) {
        return Usos.de(new ItemStack(item), a.getLevel());
    }

    private static <T extends Uso> List<T> doTipo(List<Uso> usos, Class<T> tipo) {
        return usos.stream().filter(tipo::isInstance).map(tipo::cast).toList();
    }

    private static List<Uso.Receita> naEstacao(List<Uso> usos, ItemLike estacao) {
        return doTipo(usos, Uso.Receita.class).stream().filter(r -> r.estacao().is(estacao.asItem())).toList();
    }

    /** Resultado da receita do mod pelo id ({@code triturador/placa_rebitada}). */
    private static ItemStack resultado(GameTestHelper a, String receita) {
        return a.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, receita)).orElseThrow()
                .value().getResultItem(a.getLevel().registryAccess());
    }

    @GameTest(template = "piso_3x3")
    public static void todoDropTemUso(GameTestHelper a) {
        var naTag = BuiltInRegistries.ITEM.getTag(Mobs.TAG_DROPS).orElseThrow().stream().map(h -> h.value()).toList();
        Stream.concat(Mobs.DROPS.stream().map(d -> (Item) d.get()), Stream.of(VaporEscama.CARCACA_DE_CALDRAX.get(), VaporEscama.ESCAMA_TERMICA.get(),
                        Maquinas.GLANDULA_DE_PRESSAO.get(), VaporEscama.OLEO_DE_CALDRAX.get(), VaporEscama.CHIFRE_INCANDESCENTE.get(), VaporEscama.PONTA_DE_CAUDA.get(),
                        VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get(), Maquinas.CORACAO_DE_PRESSAO.get(), VaporEscama.FIANDEIRA.get(), // PLAN-0025
                        VaporEscama.CARCACA_DE_COLOSSO.get(), VaporEscama.NUCLEO_DA_FORNALHA.get(), VaporEscama.ESCORIA_DE_FORNALHA.get(), // PLAN-0033
                        VaporEscama.BRACO_PISTAO.get(), VaporEscama.PORTA_DA_FORNALHA.get(),
                        io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.CARCACA.get(), io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.SEBO.get(), // PLAN-0036
                        io.github.dyegotkrd.vaporescama.entidade.Leviatas.CARCACA_DE_LEVIATA.get(), io.github.dyegotkrd.vaporescama.entidade.Leviatas.OLEO_DE_LEVIATA.get(), // PLAN-0034
                        VaporEscama.CARCACA_DE_VESPA_RAINHA.get(), VaporEscama.CERA_DE_LATAO.get(), VaporEscama.ASA_DE_LATAO.get(), VaporEscama.FERRAO_DE_LATAO.get())) // PLAN-0035
                .forEach(d -> a.assertTrue(naTag.contains(d), "fora da tag drops_de_monstro: " + BuiltInRegistries.ITEM.getKey(d)));
        a.assertTrue(naTag.size() == 39, "tag drops_de_monstro com " + naTag.size() + " itens, esperados 39");
        for (Item d : naTag) {
            a.assertFalse(usos(a, d).isEmpty(), "drop sem uso: " + BuiltInRegistries.ITEM.getKey(d));
        }
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void usosDaPlaca(GameTestHelper a) {
        var usos = usos(a, Mobs.PLACA_REBITADA.get());
        Reforco dado = Reforco.de(new ItemStack(Mobs.PLACA_REBITADA.get())).orElseThrow();
        var reforcos = doTipo(usos, Uso.Reforco.class);
        a.assertTrue(reforcos.size() == 1, "esperado um reforço, veio " + reforcos);
        var r = reforcos.get(0);
        a.assertTrue(r.nome().equals("vaporescama.reforco.rebitada") && r.nome().equals(dado.nome()), "nome do reforço: " + r.nome());
        a.assertTrue(r.lado().equals("armadura"), "lado do reforço: " + r.lado());
        a.assertTrue(r.numeros().equals(dado.armadura().orElseThrow()), "números do reforço " + r.numeros() + " ≠ data map " + dado.armadura());
        var tritura = naEstacao(usos, Maquinas.TRITURADOR.get());
        a.assertTrue(tritura.size() == 1 && ItemStack.matches(tritura.get(0).resultado(), resultado(a, "triturador/placa_rebitada")),
                "triturador da placa: " + tritura);
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void usosDaEngrenagem(GameTestHelper a) {
        var usos = usos(a, Mobs.ENGRENAGEM.get());
        var mesa = naEstacao(usos, Items.CRAFTING_TABLE);
        a.assertTrue(mesa.stream().anyMatch(r -> r.resultado().is(io.github.dyegotkrd.vaporescama.equipamento.Equipamentos.CHASSI_ENGRENADO.get())
                && ParteArma.de(r.resultado()).map(p -> p.parte() == ParteArma.Tipo.CHASSI).orElse(false)), "mesa da engrenagem sem o chassi engrenado: " + mesa);
        var tritura = naEstacao(usos, Maquinas.TRITURADOR.get());
        a.assertTrue(tritura.size() == 1 && ItemStack.matches(tritura.get(0).resultado(), resultado(a, "triturador/engrenagem")),
                "triturador da engrenagem: " + tritura);
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void usosDaGlandula(GameTestHelper a) {
        var usos = usos(a, Mobs.GLANDULA_DE_OLEO.get());
        var reforcos = doTipo(usos, Uso.Reforco.class);
        a.assertTrue(reforcos.size() == 1 && reforcos.get(0).lado().equals("armadura") && reforcos.get(0).nome().equals("vaporescama.reforco.engraxada"),
                "reforço da glândula: " + reforcos);
        var queima = doTipo(usos, Uso.Combustivel.class);
        int esperado = new ItemStack(Mobs.GLANDULA_DE_OLEO.get()).getBurnTime(RecipeType.SMELTING);
        a.assertTrue(esperado > 0 && queima.size() == 1 && queima.get(0).ticks() == esperado, "combustível da glândula: " + queima + ", esperado " + esperado);
        a.succeed();
    }

    /** PLAN-0018 (reverte a decisão d do PLAN-0015): a mandíbula é reforço de arma "Dentada" e ainda vai ao triturador. */
    @GameTest(template = "piso_3x3")
    public static void usosDaMandibula(GameTestHelper a) {
        var usos = usos(a, Mobs.MANDIBULA_MECANICA.get());
        Reforco dado = Reforco.de(new ItemStack(Mobs.MANDIBULA_MECANICA.get())).orElseThrow();
        a.assertTrue(usos.size() == 2 && usos.get(0) instanceof Uso.Reforco r && r.lado().equals("arma") && r.nome().equals(dado.nome())
                && r.numeros().equals(dado.arma().orElseThrow()), "reforço da mandíbula: " + usos);
        a.assertTrue(naEstacao(usos, Maquinas.TRITURADOR.get()).size() == 1
                && ItemStack.matches(((Uso.Receita) usos.get(1)).resultado(), resultado(a, "triturador/mandibula_mecanica")), "usos da mandíbula: " + usos);
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void usosDoOleo(GameTestHelper a) {
        var usos = usos(a, VaporEscama.OLEO_DE_CALDRAX.get());
        Reforco dado = Reforco.de(new ItemStack(VaporEscama.OLEO_DE_CALDRAX.get())).orElseThrow();
        var reforcos = doTipo(usos, Uso.Reforco.class);
        a.assertTrue(reforcos.size() == 2 && reforcos.get(0).lado().equals("arma") && reforcos.get(0).numeros().equals(dado.arma().orElseThrow())
                && reforcos.get(1).lado().equals("armadura") && reforcos.get(1).numeros().equals(dado.armadura().orElseThrow()), "reforços do óleo: " + reforcos);
        var tritura = naEstacao(usos, Maquinas.TRITURADOR.get());
        a.assertTrue(tritura.size() == 1 && tritura.get(0).resultado().is(VaporEscama.ISCA_DE_CALDRAX.get()), "triturador do óleo: " + tritura);
        var isca = (ReceitaTriturador) a.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "triturador/isca_de_caldrax")).orElseThrow().value();
        a.assertTrue(isca.quantidade() > 1 && tritura.get(0).quantidade() == isca.quantidade(), "quantidade do óleo na isca: " + tritura.get(0).quantidade() + ", receita pede " + isca.quantidade());
        var q = traduzivel(Usos.texto(tritura.get(0)), "vaporescama.uso.quantidade");
        a.assertTrue(q != null && String.valueOf(isca.quantidade()).equals(String.valueOf(q.getArgs()[1])),
                "linha da isca sem a quantidade: " + (q == null ? "sem a chave" : List.of(q.getArgs())));
        a.succeed();
    }

    /** Revisão rodada 1: a dissecação rende vários itens, e cada um vira uma linha. */
    @GameTest(template = "piso_3x3")
    public static void usosDaCarcaca(GameTestHelper a) {
        var receita = (ReceitaDissecacao) a.getLevel().getRecipeManager().byKey(ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, "dissecacao/caldrax")).orElseThrow().value();
        var bancada = naEstacao(usos(a, VaporEscama.CARCACA_DE_CALDRAX.get()), Maquinas.BANCADA.get());
        a.assertTrue(receita.resultados().size() == 3 && bancada.size() == receita.resultados().size(), "dissecação da carcaça: " + bancada + ", receita " + receita.resultados());
        for (int i = 0; i < bancada.size(); i++) {
            a.assertTrue(ItemStack.matches(bancada.get(i).resultado(), receita.resultados().get(i)), "resultado " + i + ": " + bancada.get(i).resultado() + " ≠ " + receita.resultados().get(i));
        }
        a.succeed();
    }

    /** Revisão do PLAN-0030: a carcaça do sapo (receita de tier 2) aponta para a bancada do tier 2, nunca para a do tier 1. */
    @GameTest(template = "piso_3x3")
    public static void carcacaDoSapoApontaParaABancadaT2(GameTestHelper a) {
        var usos = usos(a, Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get());
        a.assertTrue(naEstacao(usos, Maquinas.BANCADA.get()).isEmpty(), "a dica manda a carcaça do sapo para a bancada do tier 1: " + usos);
        a.assertTrue(naEstacao(usos, Maquinas.BANCADA_MEDIA.get()).stream().anyMatch(r -> r.resultado().is(Maquinas.REAGENTE.get())),
                "sem o reagente na bancada do tier 2: " + usos);
        a.succeed();
    }

    /** Revisão rodada 1: o texto montado, não só o número (placa com "+", glândula com fator de custo negativo). */
    @GameTest(template = "piso_3x3")
    public static void textoDosReforcos(GameTestHelper a) {
        var placa = doTipo(usos(a, Mobs.PLACA_REBITADA.get()), Uso.Reforco.class).get(0);
        double armadura = Reforco.de(new ItemStack(Mobs.PLACA_REBITADA.get())).orElseThrow().armadura().orElseThrow().armadura();
        String esperadoPlaca = "+" + net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(armadura);
        var tp = traduzivel(Usos.texto(placa), "vaporescama.efeito.armadura");
        a.assertTrue(armadura > 0 && tp != null && esperadoPlaca.equals(String.valueOf(tp.getArgs()[0])),
                "armadura da placa na linha: " + (tp == null ? "sem a chave" : List.of(tp.getArgs())) + ", esperado " + esperadoPlaca);
        var glandula = doTipo(usos(a, Mobs.GLANDULA_DE_OLEO.get()), Uso.Reforco.class).get(0);
        double custo = glandula.numeros().habilidades().mapa().get("folego").get("fator_custo");
        String esperadoGlandula = "-" + Math.round((1 - custo) * 100);
        var tg = traduzivel(Usos.texto(glandula), "vaporescama.efeito.folego.fator_custo");
        a.assertTrue(custo < 1 && tg != null && esperadoGlandula.equals(String.valueOf(tg.getArgs()[0])),
                "custo do fôlego da glândula na linha: " + (tg == null ? "sem a chave" : List.of(tg.getArgs())) + ", esperado " + esperadoGlandula);
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void itemSemUso(GameTestHelper a) {
        var usos = usos(a, VaporEscama.DIARIO_DE_CAMPO.get());
        a.assertTrue(usos.isEmpty(), "diário com usos: " + usos);
        a.succeed();
    }

    @GameTest(template = "piso_3x3")
    public static void textoDoFolego(GameTestHelper a) {
        var r = doTipo(usos(a, Mobs.MEMBRANA_DE_FOLE.get()), Uso.Reforco.class);
        a.assertTrue(r.size() == 1, "reforços da membrana: " + r);
        double fator = r.get(0).numeros().habilidades().mapa().get("folego").get("fator_regen");
        String esperado = "+" + Math.round((fator - 1) * 100);
        var achado = traduzivel(Usos.texto(r.get(0)), "vaporescama.efeito.folego.fator_regen");
        a.assertTrue(achado != null && achado.getArgs().length == 1 && esperado.equals(String.valueOf(achado.getArgs()[0])),
                "efeito do fôlego na linha: " + (achado == null ? "sem a chave" : List.of(achado.getArgs())) + ", esperado " + esperado);
        a.assertTrue(traduzivel(Usos.texto(r.get(0)), "vaporescama.efeito.folego.fator_custo") == null, "fator neutro (1) apareceu na linha");
        a.succeed();
    }

    /**
     * PLAN-0021: cada uso de cada drop da tag tem rótulo de até 4 palavras nas duas línguas (o texto resolvido pelo lang
     * gerado), e o rótulo da Dentada traz o dano do {@code reforco.json}.
     */
    @GameTest(template = "piso_3x3")
    public static void rotuloDeCadaDrop(GameTestHelper a) {
        var langs = List.of(lang("pt_br"), lang("en_us"));
        var naTag = BuiltInRegistries.ITEM.getTag(Mobs.TAG_DROPS).orElseThrow().stream().map(h -> h.value()).toList();
        int usosVistos = 0;
        for (Item d : naTag) {
            for (Uso u : usos(a, d)) {
                usosVistos++;
                for (var lang : langs) {
                    String texto = resolver(Usos.rotulo(u), lang);
                    long palavras = java.util.regex.Pattern.compile("\\p{L}+").matcher(texto).results().count();
                    a.assertTrue(palavras <= 4, "rótulo de " + BuiltInRegistries.ITEM.getKey(d) + " com " + palavras + " palavras: '" + texto + "'");
                }
            }
        }
        a.assertTrue(usosVistos >= naTag.size(), "usos lidos: " + usosVistos);
        var mandibula = doTipo(usos(a, Mobs.MANDIBULA_MECANICA.get()), Uso.Reforco.class).get(0);
        double dano = Reforco.de(new ItemStack(Mobs.MANDIBULA_MECANICA.get())).orElseThrow().arma().orElseThrow().dano();
        String esperado = "+" + net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(dano);
        var t = traduzivel(Usos.rotulo(mandibula), "vaporescama.efeito.dano");
        a.assertTrue(dano > 0 && t != null && esperado.equals(String.valueOf(t.getArgs()[0])),
                "rótulo da mandíbula sem o dano: " + (t == null ? "sem a chave" : List.of(t.getArgs())) + ", esperado " + esperado);
        // receita: quantos o triturador rende, lido da receita (rodada 1 da revisão)
        int rende = resultado(a, "triturador/mandibula_mecanica").getCount();
        var tritura = naEstacao(usos(a, Mobs.MANDIBULA_MECANICA.get()), Maquinas.TRITURADOR.get()).get(0);
        String rotuloTritura = Usos.rotulo(tritura).getString();
        a.assertTrue(rende > 1 && rotuloTritura.contains("×" + rende), "rótulo do triturador da mandíbula: '" + rotuloTritura + "', esperado ×" + rende);
        // combustível: os segundos do tempo de queima do item
        int ticks = new ItemStack(Mobs.GLANDULA_DE_OLEO.get()).getBurnTime(RecipeType.SMELTING);
        var queima = doTipo(usos(a, Mobs.GLANDULA_DE_OLEO.get()), Uso.Combustivel.class).get(0);
        String segundos = net.minecraft.world.item.component.ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(ticks / 20.0) + " s";
        String rotuloQueima = Usos.rotulo(queima).getString();
        a.assertTrue(ticks > 0 && rotuloQueima.equals(segundos), "rótulo do combustível da glândula: '" + rotuloQueima + "', esperado '" + segundos + "'");
        a.succeed();
    }

    private static com.google.gson.JsonObject lang(String l) {
        try (var leitor = new java.io.InputStreamReader(TestesUsos.class.getResourceAsStream("/assets/vaporescama/lang/" + l + ".json"), java.nio.charset.StandardCharsets.UTF_8)) {
            return com.google.gson.JsonParser.parseReader(leitor).getAsJsonObject();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    /** O texto do componente pelo lang dado (o servidor de teste não tem o idioma do cliente); chave sem texto é erro. */
    private static String resolver(Component c, com.google.gson.JsonObject lang) {
        StringBuilder sb = new StringBuilder();
        if (c.getContents() instanceof TranslatableContents t) {
            if (!lang.has(t.getKey())) {
                throw new net.minecraft.gametest.framework.GameTestAssertException("sem texto no lang: " + t.getKey());
            }
            String formato = lang.get(t.getKey()).getAsString().replace("%%", "%");
            int arg = 0;
            for (String pedaco : formato.split("%s", -1)) {
                if (arg > 0) {
                    Object v = t.getArgs()[arg - 1];
                    sb.append(v instanceof Component filho ? resolver(filho, lang) : String.valueOf(v));
                }
                sb.append(pedaco);
                arg++;
            }
        } else if (c.getContents() instanceof net.minecraft.network.chat.contents.PlainTextContents p) {
            sb.append(p.text());
        }
        c.getSiblings().forEach(f -> sb.append(resolver(f, lang)));
        return sb.toString();
    }

    private static TranslatableContents traduzivel(Component c, String chave) {
        if (c.getContents() instanceof TranslatableContents t) {
            if (t.getKey().equals(chave)) {
                return t;
            }
            for (Object arg : t.getArgs()) {
                if (arg instanceof Component filho && traduzivel(filho, chave) instanceof TranslatableContents achado) {
                    return achado;
                }
            }
        }
        for (Component filho : c.getSiblings()) {
            if (traduzivel(filho, chave) instanceof TranslatableContents achado) {
                return achado;
            }
        }
        return null;
    }
}
