package io.github.dyegotkrd.vaporescama.teste;

import com.google.gson.JsonParser;
import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.rpg.Guia;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/** O {@code guia.json} do diário (PLAN-0021) contra o jogo: os ids que a tela desenha existem. */
@GameTestHolder(VaporEscama.MODID)
@PrefixGameTestTemplate(false)
public final class TestesDiario {
    private TestesDiario() {}

    /** O {@code guia.json} do jar, como o JUnit lê (o servidor não tem o gerenciador de recursos do cliente). */
    static List<Guia.Pagina> paginas() {
        try (var leitor = new InputStreamReader(TestesDiario.class.getResourceAsStream("/assets/" + VaporEscama.MODID + "/diario/guia.json"), StandardCharsets.UTF_8)) {
            return Guia.ler(JsonParser.parseReader(leitor));
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean recurso(String id, String pasta, String extensao) {
        var rl = ResourceLocation.tryParse(id);
        return rl != null && TestesDiario.class.getResource("/assets/" + rl.getNamespace() + "/" + pasta + rl.getPath() + extensao) != null;
    }

    /** Todo item e fluxo no registro, toda receita no {@code RecipeManager} do servidor, toda imagem e pictograma no jar. */
    @GameTest(template = "piso_3x3")
    public static void idsDoGuiaExistem(GameTestHelper a) {
        List<String> faltando = new ArrayList<>();
        for (var p : paginas()) {
            List<String> itens = new ArrayList<>(p.fluxo());
            p.item().ifPresent(itens::add);
            p.rotulos().forEach(r -> itens.add(r.item()));
            for (String id : itens) {
                var rl = ResourceLocation.tryParse(id);
                if (rl == null || !BuiltInRegistries.ITEM.containsKey(rl)) {
                    faltando.add(p.id() + ": item " + id);
                }
            }
            java.util.stream.Stream.concat(p.receita().stream(), p.mesa().stream()).forEach(id -> {
                var rl = ResourceLocation.tryParse(id);
                if (rl == null || a.getLevel().getRecipeManager().byKey(rl).isEmpty()) {
                    faltando.add(p.id() + ": receita " + id);
                }
            });
            java.util.stream.Stream.concat(p.imagem().stream(), p.detalhe().stream()).filter(id -> !recurso(id, "", ""))
                    .forEach(id -> faltando.add(p.id() + ": imagem " + id));
            for (String aviso : p.avisos()) {
                if (!recurso(VaporEscama.MODID + ":" + aviso, "textures/gui/diario/aviso/", ".png")) {
                    faltando.add(p.id() + ": pictograma do aviso " + aviso);
                }
            }
        }
        a.assertTrue(faltando.isEmpty(), "guia.json com id que não existe: " + faltando);
        a.succeed();
    }
}
