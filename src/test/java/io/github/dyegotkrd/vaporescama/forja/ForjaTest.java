package io.github.dyegotkrd.vaporescama.forja;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Forja a vapor (PLAN-0041): a escolha da receita e as receitas do mod. */
class ForjaTest {
    // Itens do jogo base no papel de moldes e lingote: a escolha não depende de quais são.
    private static final ReceitaForja CHASSI = new ReceitaForja(Ingredient.of(Items.BRICK), Ingredient.of(Items.IRON_INGOT), 4,
            new ItemStack(Items.IRON_BLOCK));
    private static final ReceitaForja POMO = new ReceitaForja(Ingredient.of(Items.NETHER_BRICK), Ingredient.of(Items.IRON_INGOT), 1,
            new ItemStack(Items.IRON_NUGGET));
    private static final List<ReceitaForja> RECEITAS = List.of(CHASSI, POMO);

    private static Optional<ReceitaForja> escolher(net.minecraft.world.item.Item molde, int lingotes) {
        return ReceitaForja.escolher(RECEITAS, new ItemStack(molde), new ItemStack(Items.IRON_INGOT, lingotes));
    }

    @Test
    void escolhePeloMoldeESoComLingotesBastantes() {
        assertEquals(Optional.of(CHASSI), escolher(Items.BRICK, 4), "molde de chassi + 4");
        assertEquals(Optional.empty(), escolher(Items.BRICK, 3), "molde de chassi + 3 não basta");
        assertEquals(Optional.of(POMO), escolher(Items.NETHER_BRICK, 4), "molde de pomo + as mesmas 4");
        assertEquals(Optional.empty(), escolher(Items.STICK, 4), "sem molde de receita");
        assertEquals(Optional.empty(), ReceitaForja.escolher(RECEITAS, ItemStack.EMPTY, new ItemStack(Items.IRON_INGOT, 4)), "sem molde");
    }

    static JsonObject json(Path p) throws Exception {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    static Path recurso(String caminho) throws Exception {
        var url = ForjaTest.class.getResource(caminho);
        assertNotNull(url, caminho + " não está no classpath");
        return Path.of(url.toURI());
    }

    /** Toda receita da forja faz uma parte de arma do data map {@code parte_arma}: a forja não faz outra coisa. */
    @Test
    void receitasDaForjaFazemPartes() throws Exception {
        var partes = json(recurso("/data/vaporescama/data_maps/item/parte_arma.json")).getAsJsonObject("values");
        List<Path> receitas;
        try (var l = Files.list(recurso("/data/vaporescama/recipe/forja"))) {
            receitas = l.filter(p -> p.toString().endsWith(".json")).toList();
        }
        assertEquals(7, receitas.size(), "receitas da forja");
        for (Path r : receitas) {
            var j = json(r);
            assertEquals("vaporescama:forja", j.get("type").getAsString(), r.toString());
            String resultado = j.getAsJsonObject("resultado").get("id").getAsString();
            assertTrue(partes.has(resultado), r.getFileName() + ": " + resultado + " não está em parte_arma.json");
        }
    }
}
