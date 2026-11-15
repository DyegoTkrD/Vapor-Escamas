package io.github.dyegotkrd.vaporescama.dados;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Geração de dados (runData): idiomas e modelos de item. */
public final class Dados {
    private Dados() {}

    public static void gerar(GatherDataEvent event) {
        PackOutput saida = event.getGenerator().getPackOutput();
        ExistingFileHelper existentes = event.getExistingFileHelper();
        event.getGenerator().addProvider(event.includeClient(), new Modelos(saida, existentes));
        event.getGenerator().addProvider(event.includeClient(), new Idioma(saida, "pt_br",
                "Boneco de teste", "Ovo gerador de boneco de teste"));
        event.getGenerator().addProvider(event.includeClient(), new Idioma(saida, "en_us",
                "Test Dummy", "Test Dummy Spawn Egg"));
    }

    private static final class Modelos extends ItemModelProvider {
        Modelos(PackOutput saida, ExistingFileHelper existentes) {
            super(saida, VaporEscama.MODID, existentes);
        }

        @Override
        protected void registerModels() {
            withExistingParent(VaporEscama.OVO_BONECO_TESTE.getId().getPath(), mcLoc("item/template_spawn_egg"));
        }
    }

    private static final class Idioma extends LanguageProvider {
        private final String boneco;
        private final String ovo;

        Idioma(PackOutput saida, String local, String boneco, String ovo) {
            super(saida, VaporEscama.MODID, local);
            this.boneco = boneco;
            this.ovo = ovo;
        }

        @Override
        protected void addTranslations() {
            add(VaporEscama.BONECO_TESTE.get(), boneco);
            add(VaporEscama.OVO_BONECO_TESTE.get(), ovo);
        }
    }
}
