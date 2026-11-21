package io.github.dyegotkrd.vaporescama.dados;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.entidade.Mobs;
import io.github.dyegotkrd.vaporescama.equipamento.Equipamentos;
import io.github.dyegotkrd.vaporescama.maquina.Maquinas;
import io.github.dyegotkrd.vaporescama.mundo.Minerios;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.client.model.generators.ItemModelProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

/** Geração de dados (runData): idiomas e modelos de item. Entrada nova: uma linha em cada idioma. */
public final class Dados {
    private Dados() {}

    public static void gerar(GatherDataEvent event) {
        PackOutput saida = event.getGenerator().getPackOutput();
        ExistingFileHelper existentes = event.getExistingFileHelper();
        event.getGenerator().addProvider(event.includeClient(), new Modelos(saida, existentes));
        event.getGenerator().addProvider(event.includeClient(), new PtBr(saida));
        event.getGenerator().addProvider(event.includeClient(), new EnUs(saida));
        DadosVapor.gerar(event);
    }

    private static final class Modelos extends ItemModelProvider {
        Modelos(PackOutput saida, ExistingFileHelper existentes) {
            super(saida, VaporEscama.MODID, existentes);
        }

        @Override
        protected void registerModels() {
            ovo(VaporEscama.OVO_BONECO_TESTE.getId().getPath());
            ovo(VaporEscama.OVO_CALDRAX.getId().getPath());
            ovo(VaporEscama.OVO_ARANHA_CALDEIRA.getId().getPath());
            ovo(VaporEscama.OVO_COLOSSO.getId().getPath());
            ovo(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.OVO.getId().getPath()); // PLAN-0036
            io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.ITENS.forEach(i -> basicItem(i.get()));
            ovo(io.github.dyegotkrd.vaporescama.entidade.Leviatas.OVO_LEVIATA.getId().getPath());
            io.github.dyegotkrd.vaporescama.entidade.Leviatas.ITENS.forEach(i -> basicItem(i.get()));
            ovo(VaporEscama.OVO_VESPA_RAINHA.getId().getPath());
            for (var o : java.util.List.of(Mobs.OVO_SOLDADO_AUTOMATO, Mobs.OVO_BESOURO_COURACADO, Mobs.OVO_LAGARTO_DE_FULIGEM,
                    Mobs.OVO_CAO_MECANICO, Mobs.OVO_AVE_DE_FOLE, Mobs.OVO_TECELAO_DE_CABOS, Mobs.OVO_OPERARIO_DE_FORJA, Mobs.OVO_ATIRADOR_DE_REBITES, Mobs.OVO_ZANGAO_DE_LATAO, Mobs.OVO_VERME_BROCA, Mobs.OVO_SAPO_ALAMBIQUE, Mobs.OVO_PIRANHA_DE_REBITE, Mobs.OVO_ENGUIA_DE_BOBINA, Mobs.OVO_SANGUESSUGA_DE_FOLE, Mobs.OVO_CARANGUEJO_ESCAFANDRO)) {
                ovo(o.getId().getPath());
            }
            Mobs.DROPS.forEach(d -> basicItem(d.get()));
            basicItem(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ANDARILHO.get()); // PLAN-0037
            basicItem(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ARRAIA.get());
            basicItem(Equipamentos.CHASSI_ENGRENADO.get());
            basicItem(Equipamentos.EMPUNHADURA_DE_MOLA.get());
            handheldItem(Equipamentos.PISTOLA_DE_PEDERNEIRA.get());
            handheldItem(Equipamentos.MOSQUETE_A_VAPOR.get());
            basicItem(Equipamentos.BALA_DE_PRATA_LUNAR.get());
            basicItem(Equipamentos.BALA_DE_REBITE.get());
            basicItem(Equipamentos.CARTUCHO_DE_VAPOR.get());
            basicItem(VaporEscama.ESCAMA_TERMICA.get());
            basicItem(VaporEscama.CHIFRE_INCANDESCENTE.get());
            basicItem(VaporEscama.OLEO_DE_CALDRAX.get());
            basicItem(VaporEscama.ISCA_DE_CALDRAX.get());
            basicItem(VaporEscama.DIARIO_DE_CAMPO.get());
            basicItem(VaporEscama.CARCACA_DE_CALDRAX.get());
            for (var i : java.util.List.of(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA, VaporEscama.CABO_DE_ARANHA, VaporEscama.FIANDEIRA,
                    VaporEscama.GARRA_DE_ARANHA, VaporEscama.VALVULA_DE_SOBREPRESSAO, VaporEscama.ISCA_DE_ARANHA_CALDEIRA)) {
                basicItem(i.get());
            }
            for (var i : java.util.List.of(VaporEscama.BRACO_PISTAO, VaporEscama.PORTA_DA_FORNALHA, VaporEscama.CARCACA_DE_COLOSSO,
                    VaporEscama.NUCLEO_DA_FORNALHA, VaporEscama.ESCORIA_DE_FORNALHA, VaporEscama.ISCA_DE_COLOSSO)) { // PLAN-0033
                basicItem(i.get());
            }
            for (var i : java.util.List.of(VaporEscama.ASA_DE_LATAO, VaporEscama.FERRAO_DE_LATAO, VaporEscama.CARCACA_DE_VESPA_RAINHA,
                    VaporEscama.GIROSCOPIO_DA_RAINHA, VaporEscama.CERA_DE_LATAO, VaporEscama.ISCA_DE_VESPA_RAINHA)) { // PLAN-0035
                basicItem(i.get());
            }
            basicItem(Equipamentos.CHASSI.get());
            handheldItem(Equipamentos.LAMINA_DE_CHIFRE.get());
            handheldItem(Equipamentos.LAMINA.get());
            handheldItem(Equipamentos.MARTELO.get());
            basicItem(VaporEscama.PONTA_DE_CAUDA.get());
            basicItem(Equipamentos.CHASSI_DE_ORICALCO.get());
            basicItem(Equipamentos.EMPUNHADURA_DE_ORICALCO.get());
            Equipamentos.ARMADURA_DE_ADAMANTINO.forEach(p -> basicItem(p.get()));
            handheldItem(Equipamentos.PICARETA_DE_ORICALCO.get());
            handheldItem(Equipamentos.MACHADO_DE_ORICALCO.get());
            handheldItem(Equipamentos.PA_DE_ORICALCO.get());
            handheldItem(Equipamentos.ENXADA_DE_ORICALCO.get());
            // PLAN-0031: armas e ferramentas na mão; partes e armadura como ícone.
            handheldItem(Equipamentos.MONTANTE.get());
            handheldItem(Equipamentos.MARRETA.get());
            Equipamentos.FERRAMENTAS_DE_PRATA_LUNAR.forEach(f -> handheldItem(f.get()));
            Equipamentos.PARTES_DE_PRATA_LUNAR.forEach(p -> basicItem(p.get()));
            Equipamentos.ARMADURA_DE_PRATA_LUNAR.forEach(p -> basicItem(p.get()));
            Equipamentos.MOLDES.forEach(p -> basicItem(p.get())); // PLAN-0041
        }

        private void ovo(String nome) {
            withExistingParent(nome, mcLoc("item/template_spawn_egg"));
        }
    }

    private static final class PtBr extends LanguageProvider {
        PtBr(PackOutput saida) {
            super(saida, VaporEscama.MODID, "pt_br");
        }

        @Override
        protected void addTranslations() {
            add(VaporEscama.BONECO_TESTE.get(), "Boneco de teste");
            add(VaporEscama.OVO_BONECO_TESTE.get(), "Ovo gerador de boneco de teste");
            add(VaporEscama.CALDRAX.get(), "Caldrax");
            add(VaporEscama.OVO_CALDRAX.get(), "Ovo gerador de Caldrax");
            add(VaporEscama.ARANHA_CALDEIRA.get(), "Aranha-caldeira");
            add(VaporEscama.OVO_ARANHA_CALDEIRA.get(), "Ovo gerador de Aranha-caldeira");
            add(VaporEscama.COLOSSO.get(), "Colosso de fornalha");
            add(VaporEscama.OVO_COLOSSO.get(), "Ovo gerador de Colosso de fornalha");
            add(VaporEscama.BRACO_PISTAO.get(), "Braço-pistão");
            add(VaporEscama.PORTA_DA_FORNALHA.get(), "Porta da fornalha");
            add(VaporEscama.CARCACA_DE_COLOSSO.get(), "Carcaça de colosso");
            add(VaporEscama.NUCLEO_DA_FORNALHA.get(), "Núcleo da fornalha");
            add(VaporEscama.ESCORIA_DE_FORNALHA.get(), "Escória de fornalha");
            add(VaporEscama.ISCA_DE_COLOSSO.get(), "Isca de colosso");
            add("vaporescama.reforco.refrataria", "Refratária");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.TOUPEIRA_BROCA.get(), "Toupeira-broca"); // PLAN-0036
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.OVO.get(), "Ovo gerador de Toupeira-broca");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.BROCA_DE_TOUPEIRA.get(), "Broca de toupeira");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.GARRA_ESCAVADORA.get(), "Garra escavadora");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.CARCACA.get(), "Carcaça de toupeira-broca");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.COURO_BLINDADO.get(), "Couro blindado");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.SEBO.get(), "Sebo de toupeira");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.ISCA.get(), "Isca de toupeira-broca");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.LEVIATA.get(), "Leviatã de rio");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.OVO_LEVIATA.get(), "Ovo gerador de Leviatã de rio");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.CARCACA_DE_LEVIATA.get(), "Carcaça de leviatã");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BARBATANA_DE_LEVIATA.get(), "Barbatana de leviatã");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BOLSA_DE_GAS.get(), "Bolsa de gás");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BEXIGA_DE_PRESSAO.get(), "Bexiga de pressão");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.OLEO_DE_LEVIATA.get(), "Óleo de leviatã");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.ISCA_DE_LEVIATA.get(), "Isca de leviatã");
            add(VaporEscama.VESPA_RAINHA.get(), "Vespa-rainha de latão");
            add(VaporEscama.OVO_VESPA_RAINHA.get(), "Ovo gerador de Vespa-rainha de latão");
            add(io.github.dyegotkrd.vaporescama.jogador.Efeitos.PRESO.get(), "Preso");
            add(Mobs.SOLDADO_AUTOMATO.get(), "Soldado autômato");
            add(Mobs.OVO_SOLDADO_AUTOMATO.get(), "Ovo gerador de soldado autômato");
            add(Mobs.ENGRENAGEM.get(), "Engrenagem");
            add(Mobs.PLACA_REBITADA.get(), "Placa rebitada");
            add(Mobs.BESOURO_COURACADO.get(), "Besouro couraçado");
            add(Mobs.OVO_BESOURO_COURACADO.get(), "Ovo gerador de besouro couraçado");
            add(Mobs.LAGARTO_DE_FULIGEM.get(), "Lagarto de fuligem");
            add(Mobs.OVO_LAGARTO_DE_FULIGEM.get(), "Ovo gerador de lagarto de fuligem");
            add(Mobs.CAO_MECANICO.get(), "Cão de caça mecânico");
            add(Mobs.OVO_CAO_MECANICO.get(), "Ovo gerador de cão de caça mecânico");
            add(Mobs.AVE_DE_FOLE.get(), "Ave de fole");
            add(Mobs.OVO_AVE_DE_FOLE.get(), "Ovo gerador de ave de fole");
            add(Mobs.CARAPACA_DE_BESOURO.get(), "Carapaça de besouro");
            add(Mobs.GLANDULA_DE_OLEO.get(), "Glândula de óleo");
            add(Mobs.MOLA.get(), "Mola");
            add(Mobs.MANDIBULA_MECANICA.get(), "Mandíbula mecânica");
            add(Mobs.MEMBRANA_DE_FOLE.get(), "Membrana de fole");
            add(Mobs.CARANGUEJO_ESCAFANDRO.get(), "Caranguejo-escafandro");
            add(Mobs.OVO_CARANGUEJO_ESCAFANDRO.get(), "Ovo gerador de caranguejo-escafandro");
            add(Mobs.PLACA_DE_ESCAFANDRO.get(), "Placa de escafandro");
            // PLAN-0037: montarias (entidade e item com o mesmo nome)
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ANDARILHO_DE_PISTAO.get(), "Andarilho de pistão");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ANDARILHO.get(), "Andarilho de pistão");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ARRAIA_DE_COBRE.get(), "Arraia de cobre");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ARRAIA.get(), "Arraia de cobre");
            add("vaporescama.montaria.atordoada", "A montaria está atordoada");
            add("vaporescama.montaria.dimensao", "%s não funciona nesta dimensão");
            add(Mobs.SANGUESSUGA_DE_FOLE.get(), "Sanguessuga de fole");
            add(Mobs.OVO_SANGUESSUGA_DE_FOLE.get(), "Ovo gerador de sanguessuga de fole");
            add(Mobs.BEXIGA_DE_AR.get(), "Bexiga de ar");
            add(Mobs.ENGUIA_DE_BOBINA.get(), "Enguia de bobina");
            add(Mobs.OVO_ENGUIA_DE_BOBINA.get(), "Ovo gerador de enguia de bobina");
            add(Mobs.BOBINA_DE_ENGUIA.get(), "Bobina de enguia");
            add(Mobs.PIRANHA_DE_REBITE.get(), "Piranha de rebite");
            add(Mobs.OVO_PIRANHA_DE_REBITE.get(), "Ovo gerador de piranha de rebite");
            add(Mobs.NADADEIRA_DE_LATAO.get(), "Nadadeira de latão");
            add(Mobs.SAPO_ALAMBIQUE.get(), "Sapo-alambique");
            add(Mobs.OVO_SAPO_ALAMBIQUE.get(), "Ovo gerador de sapo-alambique");
            add(Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get(), "Carcaça de sapo-alambique");
            add(Mobs.VERME_BROCA.get(), "Verme-broca");
            add(Mobs.OVO_VERME_BROCA.get(), "Ovo gerador de verme-broca");
            add(Mobs.PONTA_DE_BROCA.get(), "Ponta de broca");
            add(Mobs.ZANGAO_DE_LATAO.get(), "Zangão de latão");
            add(Mobs.OVO_ZANGAO_DE_LATAO.get(), "Ovo gerador de zangão de latão");
            add(Mobs.FAVO_DE_OLEO.get(), "Favo de óleo");
            add(Mobs.ATIRADOR_DE_REBITES.get(), "Atirador de rebites");
            add(Mobs.OVO_ATIRADOR_DE_REBITES.get(), "Ovo gerador de atirador de rebites");
            add(Mobs.REBITE.get(), "Rebite");
            add(Mobs.OPERARIO_DE_FORJA.get(), "Operário de forja");
            add(Mobs.OVO_OPERARIO_DE_FORJA.get(), "Ovo gerador de operário de forja");
            add(Mobs.PLACA_DE_FORNALHA.get(), "Placa de fornalha");
            add(Mobs.TECELAO_DE_CABOS.get(), "Tecelão de cabos");
            add(Mobs.OVO_TECELAO_DE_CABOS.get(), "Ovo gerador de tecelão de cabos");
            add(Mobs.CABO_TRANCADO.get(), "Cabo trançado");
            add(VaporEscama.ESCAMA_TERMICA.get(), "Escama térmica");
            add(VaporEscama.CHIFRE_INCANDESCENTE.get(), "Chifre incandescente");
            add(VaporEscama.OLEO_DE_CALDRAX.get(), "Óleo de Caldrax");
            add(VaporEscama.ISCA_DE_CALDRAX.get(), "Isca de Caldrax");
            add(VaporEscama.BUSSOLA_DE_VAPOR.get(), "Bússola de vapor");
            add("item.vaporescama.bussola_de_vapor.dica", "Aponta para o covil que você ainda não visitou");
            add(VaporEscama.CARCACA_DE_CALDRAX.get(), "Carcaça de Caldrax");
            add(Maquinas.BANCADA.get(), "Bancada de Dissecação");
            add(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get(), "Respiradouro");
            add(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get(), "Núcleo do covil");
            add("advancements.vaporescama.raiz.title", "Vapor & Escama");
            add("advancements.vaporescama.raiz.description", "Monstros viram máquinas");
            add("advancements.vaporescama.respiradouros.title", "Vapor que sobe da terra");
            add("advancements.vaporescama.respiradouros.description", "Procure colunas de vapor subindo do chão: embaixo delas fica o covil do Caldrax");
            add("advancements.vaporescama.caldeira.title", "Pressão tem limite");
            add("advancements.vaporescama.caldeira.description", "Caldeira sem válvula estoura: ponha uma válvula na rede antes de acender");
            add("vaporescama.jei.dissecacao", "Dissecação");
            add("vaporescama.jei.tier", "Tier %s");
            add("vaporescama.isca.chama", "O chão treme. Algo sobe das profundezas...");
            add("vaporescama.isca.fora_de_covil", "Nada aqui sente o cheiro da isca. Use-a num covil.");
            add("vaporescama.isca.chefao_vivo", "O dono deste covil ainda está vivo.");
            add("vaporescama.isca.ja_chamado", "Ele já está a caminho.");
            add(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get(), "Carcaça de aranha-caldeira");
            add(VaporEscama.CABO_DE_ARANHA.get(), "Cabo de aranha");
            add(VaporEscama.FIANDEIRA.get(), "Fiandeira");
            add(VaporEscama.GARRA_DE_ARANHA.get(), "Garra de aranha");
            add(VaporEscama.VALVULA_DE_SOBREPRESSAO.get(), "Válvula de sobrepressão");
            add(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get(), "Isca de aranha-caldeira");
            add(VaporEscama.ASA_DE_LATAO.get(), "Asa de latão");
            add(VaporEscama.FERRAO_DE_LATAO.get(), "Ferrão de latão");
            add(VaporEscama.CARCACA_DE_VESPA_RAINHA.get(), "Carcaça de vespa-rainha");
            add(VaporEscama.GIROSCOPIO_DA_RAINHA.get(), "Giroscópio da rainha");
            add(VaporEscama.CERA_DE_LATAO.get(), "Cera de latão");
            add(VaporEscama.ISCA_DE_VESPA_RAINHA.get(), "Isca de vespa-rainha");
            add(VaporEscama.BUSSOLA_DE_PRESSAO.get(), "Bússola de pressão");
            add("item.vaporescama.bussola_de_pressao.dica", "Aponta para a mina da aranha que você ainda não visitou");
            add("advancements.vaporescama.mina.title", "Algo maior nas minas");
            add("advancements.vaporescama.mina.description", "Há algo maior nas minas: procure um castelete de madeira sobre um poço");
            add("advancements.vaporescama.aranha.title", "A mina da aranha");
            add("advancements.vaporescama.aranha.description", "Desça o poço e atravesse a galeria: a Aranha-caldeira mora no fundo");
            add(Equipamentos.CHASSI.get(), "Chassi");
            add(Equipamentos.LAMINA_DE_CHIFRE.get(), "Lâmina de chifre");
            add(Equipamentos.LAMINA.get(), "Lâmina");
            add(Equipamentos.MARTELO.get(), "Martelo");
            add(VaporEscama.PONTA_DE_CAUDA.get(), "Ponta de cauda");
            add(Equipamentos.CAPACETE_DE_ADAMANTINO.get(), "Capacete de adamantino");
            add(Equipamentos.PEITORAL_DE_ADAMANTINO.get(), "Peitoral de adamantino");
            add(Equipamentos.CALCAS_DE_ADAMANTINO.get(), "Calças de adamantino");
            add(Equipamentos.BOTAS_DE_ADAMANTINO.get(), "Botas de adamantino");
            add("death.attack.vaporescama.vapor", "%1$s foi cozido no vapor de %2$s");
            add(Equipamentos.CHASSI_DE_ORICALCO.get(), "Chassi de oricalco");
            add(Equipamentos.EMPUNHADURA_DE_ORICALCO.get(), "Empunhadura de oricalco");
            add(Equipamentos.PICARETA_DE_ORICALCO.get(), "Picareta de oricalco");
            add(Equipamentos.MACHADO_DE_ORICALCO.get(), "Machado de oricalco");
            add(Equipamentos.PA_DE_ORICALCO.get(), "Pá de oricalco");
            add(Equipamentos.ENXADA_DE_ORICALCO.get(), "Enxada de oricalco");
            // PLAN-0031
            add(Equipamentos.MONTANTE.get(), "Montante");
            add(Equipamentos.MARRETA.get(), "Marreta");
            add(Equipamentos.CHASSI_DE_PRATA_LUNAR.get(), "Chassi de prata lunar");
            add(Equipamentos.EMPUNHADURA_DE_PRATA_LUNAR.get(), "Empunhadura de prata lunar");
            add(Equipamentos.GUARDA_DE_PRATA_LUNAR.get(), "Guarda de prata lunar");
            add(Equipamentos.POMO_DE_PRATA_LUNAR.get(), "Pomo de prata lunar");
            add(Equipamentos.PICARETA_DE_PRATA_LUNAR.get(), "Picareta de prata lunar");
            add(Equipamentos.MACHADO_DE_PRATA_LUNAR.get(), "Machado de prata lunar");
            add(Equipamentos.PA_DE_PRATA_LUNAR.get(), "Pá de prata lunar");
            add(Equipamentos.ENXADA_DE_PRATA_LUNAR.get(), "Enxada de prata lunar");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(0).get(), "Capacete de prata lunar");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(1).get(), "Peitoral de prata lunar");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(2).get(), "Calças de prata lunar");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(3).get(), "Botas de prata lunar");
            add(Maquinas.MONTADORA.get(), "Montadora a vapor");
            add(Maquinas.AJUSTE.get(), "Bancada de ajuste");
            add("vaporescama.jei.ajuste", "Ajuste");
            add("vaporescama.reforco.engraxada", "Engraxada");
            add("vaporescama.reforco.forrada", "Forrada");
            add("vaporescama.reforco.rebitada", "Rebitada");
            add("vaporescama.reforco.couracada", "Couraçada");
            add("vaporescama.reforco.foleada", "Foleada");
            add("vaporescama.reforco.dentada", "Dentada");
            add("vaporescama.reforco.fornalhada", "Fornalhada");
            add("vaporescama.reforco.brocada", "Brocada");
            add("vaporescama.reforco.escafandrada", "Escafandrada");
            add("vaporescama.reforco.arejada", "Arejada");
            add("vaporescama.reforco.nadadeira", "Nadadeira");
            add("vaporescama.reforco.alada", "Alada");
            add(Equipamentos.CHASSI_ENGRENADO.get(), "Chassi engrenado");
            add(Equipamentos.EMPUNHADURA_DE_MOLA.get(), "Empunhadura de mola");
            add(Equipamentos.PISTOLA_DE_PEDERNEIRA.get(), "Pistola de pederneira");
            add(Equipamentos.MOSQUETE_A_VAPOR.get(), "Mosquete a vapor");
            add(Equipamentos.BALA_DE_PRATA_LUNAR.get(), "Bala de prata lunar");
            add(Equipamentos.BALA_DE_REBITE.get(), "Bala de rebite");
            add(Equipamentos.CARTUCHO_DE_VAPOR.get(), "Cartucho de vapor");
            add("death.attack.vaporescama.bala", "%1$s foi baleado por %2$s");
            add("death.attack.vaporescama.bala.item", "%1$s foi baleado por %2$s com %3$s");
            add("vaporescama.jei.montagem", "Montagem");
            add(Maquinas.FORJA.get(), "Forja a vapor");
            add("vaporescama.jei.forja", "Forja");
            add(Equipamentos.MOLDE_DE_CHASSI.get(), "Molde de chassi");
            add(Equipamentos.MOLDE_DE_EMPUNHADURA.get(), "Molde de empunhadura");
            add(Equipamentos.MOLDE_DE_GUARDA.get(), "Molde de guarda");
            add(Equipamentos.MOLDE_DE_POMO.get(), "Molde de pomo");
            add("vaporescama.dica.partes", "Partes:");
            add("vaporescama.dica.parte", " %s: %s");
            add("vaporescama.parte.cabeca", "Cabeça");
            add("vaporescama.parte.chassi", "Chassi");
            add("vaporescama.parte.empunhadura", "Empunhadura");
            add("vaporescama.parte.guarda", "Guarda");
            add("vaporescama.parte.pomo", "Pomo");
            add("vaporescama.dica.corte", "Corte %s");
            add("vaporescama.dica.encaixes", "Encaixes %s/%s");
            add("vaporescama.dica.reforco", " %s");
            add("vaporescama.dica.sem_partes", "Sem partes: monte na montadora a vapor");
            add("vaporescama.dica.trocar", " Parte nova na bancada de ajuste: troca a do mesmo tipo");
            add("vaporescama.dica.tirar", " Tesoura na bancada de ajuste: tira o último reforço");
            add("vaporescama.uso.titulo", "Usado em:");
            add("vaporescama.uso.reforco", " Reforço %s na %s: %s (%s)");
            add("vaporescama.uso.parte", " Parte de arma: %s (%s)");
            add("vaporescama.uso.receita", " %s → %s");
            add("vaporescama.uso.receita.parte", " %s → %s (%s de arma)");
            add("vaporescama.uso.combustivel", " Combustível: %s s");
            add("vaporescama.uso.quantidade", "%s (gasta %s)");
            add("vaporescama.uso.chance", "%s (+1 com %s%% de chance)");
            add("vaporescama.efeito.dano", "%s de dano");
            add("vaporescama.efeito.velocidade_ataque", "%s de velocidade de ataque");
            add("vaporescama.efeito.armadura", "%s de armadura");
            add("vaporescama.efeito.resistencia", "%s de resistência");
            add("vaporescama.efeito.folego.fator_custo", "%s%% no custo do fôlego");
            add("vaporescama.efeito.folego.fator_regen", "%s%% na recuperação do fôlego");
            add("vaporescama.efeito.incendiar.segundos", "incendeia por %s s");
            add("vaporescama.efeito.atordoar.fator", "%s%% no atordoamento");
            add("vaporescama.efeito.protecao_termica.reducao", "%s de proteção térmica");
            add("vaporescama.efeito.nado.eficiencia", "%s de eficiência de nado");
            add("vaporescama.efeito.folego_agua.bonus", "%s de fôlego na água");
            add("vaporescama.efeito.apaga_fogo", "antichama");
            add(Maquinas.TUBO.get(), "Tubo de vapor");
            add(Maquinas.MANOMETRO.get(), "Manômetro");
            add(Maquinas.VALVULA.get(), "Válvula de alívio");
            add(Maquinas.CALDEIRA.get(), "Caldeira");
            add(Maquinas.TRITURADOR.get(), "Triturador a vapor");
            add(Maquinas.CONVERSOR.get(), "Conversor de vapor");
            add(Maquinas.FORNALHA.get(), "Fornalha a vapor");
            add(Maquinas.TANQUE.get(), "Tanque de vapor");
            add(Maquinas.TUBO_REFORCADO.get(), "Tubo reforçado");
            add(Maquinas.VALVULA_REFORCADA.get(), "Válvula de alívio reforçada");
            add(Maquinas.MANOMETRO_REFORCADO.get(), "Manômetro reforçado");
            add(Maquinas.REDUTOR.get(), "Redutor de pressão");
            add(Maquinas.CALDEIRA_MEDIA.get(), "Caldeira de média pressão");
            add(Maquinas.CORACAO_DE_PRESSAO.get(), "Coração de pressão");
            add(Maquinas.TRITURADOR_MEDIO.get(), "Triturador de média pressão");
            add(Maquinas.FORNALHA_MEDIA.get(), "Fornalha de média pressão");
            add(Maquinas.TANQUE_FLUIDO.get(), "Tanque de fluido");
            add(Maquinas.TUBO_FLUIDO.get(), "Tubo de fluido");
            add(Maquinas.BOMBA.get(), "Bomba a vapor");
            add(Maquinas.LAVADORA.get(), "Lavadora de minério");
            add(Maquinas.BANCADA_MEDIA.get(), "Bancada de dissecação de média pressão");
            add(Maquinas.REAGENTE.get(), "Bolsa de reagente");
            add(io.github.dyegotkrd.vaporescama.fluido.Gases.TIPO_REAGENTE.get().getDescriptionId(), "Gás reagente");
            add("vaporescama.dica.perde_fluido", "Quebrar perde o fluido de dentro");
            add(Maquinas.TUBO_ITEM.get(), "Tubo de itens");
            add(Maquinas.TUBO_FILTRO.get(), "Tubo de filtro");
            add(Maquinas.EXTRATOR.get(), "Extrator a vapor");
            add("vaporescama.filtro.modo.item", "Item");
            add("vaporescama.filtro.modo.tag", "Tag");
            add("vaporescama.filtro.sem_tag", "Sem tag");
            add(Maquinas.TORRETA.get(), "Torreta de rebites");
            add(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE_CHAMARIZ.get(), "Drone-chamariz");
            add(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE.get(), "Drone-chamariz");
            add("death.attack.vaporescama.torreta", "%1$s levou um rebite de torreta");
            add(Maquinas.GLANDULA_DE_PRESSAO.get(), "Glândula de pressão");
            Minerios.TODOS.forEach(m -> minerio(this, m));
            Minerios.POS_DO_JOGO_BASE.forEach(p -> add(p.po().get(), "Pó de " + p.nomePt()));
            add("itemGroup.vaporescama", "Vapor & Escama");
            add("vaporescama.manometro.leitura", "Pressão %s (vapor na rede: %s)");
            add("key.vaporescama.esquiva", "Esquiva");
            LangRpg.pt(this::add);
            io.github.dyegotkrd.vaporescama.som.Sons.LEGENDAS.forEach(l -> add(l.chave(), l.pt()));
            add("key.categories.vaporescama", "Vapor & Escama");
        }
    }

    /** Nomes em pt_br: o nome do minério minúsculo no meio da frase, com maiúscula no começo. */
    private static void minerio(LanguageProvider p, Minerios.Minerio m) {
        String nome = m.nomePt(), Nome = Character.toUpperCase(nome.charAt(0)) + nome.substring(1);
        p.add(m.pedra().get(), "Minério de " + nome);
        p.add(m.ardosia().get(), "Minério de " + nome + " de ardósia");
        // shortcut: gênero pela primeira palavra ("prata" → bruta); minério com nome que fuja disso pede campo no record
        p.add(m.bruto().get(), Nome + (nome.split(" ")[0].endsWith("a") ? " bruta" : " bruto"));
        p.add(m.po().get(), "Pó de " + nome);
        p.add(m.lingote().get(), "Lingote de " + nome);
    }

    private static void minerioEn(LanguageProvider p, Minerios.Minerio m) {
        String nome = m.nomeEn();
        p.add(m.pedra().get(), nome + " Ore");
        p.add(m.ardosia().get(), "Deepslate " + nome + " Ore");
        p.add(m.bruto().get(), "Raw " + nome);
        p.add(m.po().get(), nome + " Dust");
        p.add(m.lingote().get(), nome + " Ingot");
    }

    private static final class EnUs extends LanguageProvider {
        EnUs(PackOutput saida) {
            super(saida, VaporEscama.MODID, "en_us");
        }

        @Override
        protected void addTranslations() {
            add("key.vaporescama.esquiva", "Dodge");
            LangRpg.en(this::add);
            io.github.dyegotkrd.vaporescama.som.Sons.LEGENDAS.forEach(l -> add(l.chave(), l.en()));
            add("key.categories.vaporescama", "Vapor & Escama");
            add(VaporEscama.BONECO_TESTE.get(), "Test Dummy");
            add(VaporEscama.OVO_BONECO_TESTE.get(), "Test Dummy Spawn Egg");
            add(VaporEscama.CALDRAX.get(), "Caldrax");
            add(VaporEscama.OVO_CALDRAX.get(), "Caldrax Spawn Egg");
            add(VaporEscama.ARANHA_CALDEIRA.get(), "Boiler Spider");
            add(VaporEscama.OVO_ARANHA_CALDEIRA.get(), "Boiler Spider Spawn Egg");
            add(VaporEscama.COLOSSO.get(), "Furnace Colossus");
            add(VaporEscama.OVO_COLOSSO.get(), "Furnace Colossus Spawn Egg");
            add(VaporEscama.BRACO_PISTAO.get(), "Piston Arm");
            add(VaporEscama.PORTA_DA_FORNALHA.get(), "Furnace Door");
            add(VaporEscama.CARCACA_DE_COLOSSO.get(), "Colossus Carcass");
            add(VaporEscama.NUCLEO_DA_FORNALHA.get(), "Furnace Core");
            add(VaporEscama.ESCORIA_DE_FORNALHA.get(), "Furnace Slag");
            add(VaporEscama.ISCA_DE_COLOSSO.get(), "Colossus Bait");
            add("vaporescama.reforco.refrataria", "Fireproofed");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.TOUPEIRA_BROCA.get(), "Drill Mole"); // PLAN-0036
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.OVO.get(), "Drill Mole Spawn Egg");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.BROCA_DE_TOUPEIRA.get(), "Mole Drill");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.GARRA_ESCAVADORA.get(), "Digging Claw");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.CARCACA.get(), "Drill Mole Carcass");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.COURO_BLINDADO.get(), "Armored Hide");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.SEBO.get(), "Mole Tallow");
            add(io.github.dyegotkrd.vaporescama.entidade.RegistroToupeira.ISCA.get(), "Drill Mole Bait");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.LEVIATA.get(), "River Leviathan");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.OVO_LEVIATA.get(), "River Leviathan Spawn Egg");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.CARCACA_DE_LEVIATA.get(), "Leviathan Carcass");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BARBATANA_DE_LEVIATA.get(), "Leviathan Fin");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BOLSA_DE_GAS.get(), "Gas Sac");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.BEXIGA_DE_PRESSAO.get(), "Pressure Bladder");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.OLEO_DE_LEVIATA.get(), "Leviathan Oil");
            add(io.github.dyegotkrd.vaporescama.entidade.Leviatas.ISCA_DE_LEVIATA.get(), "Leviathan Bait");
            add(VaporEscama.VESPA_RAINHA.get(), "Brass Queen Wasp");
            add(VaporEscama.OVO_VESPA_RAINHA.get(), "Brass Queen Wasp Spawn Egg");
            add(io.github.dyegotkrd.vaporescama.jogador.Efeitos.PRESO.get(), "Snared");
            add(Mobs.SOLDADO_AUTOMATO.get(), "Automaton Soldier");
            add(Mobs.OVO_SOLDADO_AUTOMATO.get(), "Automaton Soldier Spawn Egg");
            add(Mobs.ENGRENAGEM.get(), "Gear");
            add(Mobs.PLACA_REBITADA.get(), "Riveted Plate");
            add(Mobs.BESOURO_COURACADO.get(), "Armored Beetle");
            add(Mobs.OVO_BESOURO_COURACADO.get(), "Armored Beetle Spawn Egg");
            add(Mobs.LAGARTO_DE_FULIGEM.get(), "Soot Lizard");
            add(Mobs.OVO_LAGARTO_DE_FULIGEM.get(), "Soot Lizard Spawn Egg");
            add(Mobs.CAO_MECANICO.get(), "Mechanical Hound");
            add(Mobs.OVO_CAO_MECANICO.get(), "Mechanical Hound Spawn Egg");
            add(Mobs.AVE_DE_FOLE.get(), "Bellows Bird");
            add(Mobs.OVO_AVE_DE_FOLE.get(), "Bellows Bird Spawn Egg");
            add(Mobs.CARAPACA_DE_BESOURO.get(), "Beetle Carapace");
            add(Mobs.GLANDULA_DE_OLEO.get(), "Oil Gland");
            add(Mobs.MOLA.get(), "Spring");
            add(Mobs.MANDIBULA_MECANICA.get(), "Mechanical Jaw");
            add(Mobs.MEMBRANA_DE_FOLE.get(), "Bellows Membrane");
            add(Mobs.CARANGUEJO_ESCAFANDRO.get(), "Diving Crab");
            add(Mobs.OVO_CARANGUEJO_ESCAFANDRO.get(), "Diving Crab Spawn Egg");
            add(Mobs.PLACA_DE_ESCAFANDRO.get(), "Diving Plate");
            // PLAN-0037: mounts
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ANDARILHO_DE_PISTAO.get(), "Piston Strider");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ANDARILHO.get(), "Piston Strider");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ARRAIA_DE_COBRE.get(), "Copper Ray");
            add(io.github.dyegotkrd.vaporescama.entidade.Montarias.ITEM_ARRAIA.get(), "Copper Ray");
            add("vaporescama.montaria.atordoada", "The mount is stunned");
            add("vaporescama.montaria.dimensao", "%s does not work in this dimension");
            add(Mobs.SANGUESSUGA_DE_FOLE.get(), "Bellows Leech");
            add(Mobs.OVO_SANGUESSUGA_DE_FOLE.get(), "Bellows Leech Spawn Egg");
            add(Mobs.BEXIGA_DE_AR.get(), "Air Bladder");
            add(Mobs.ENGUIA_DE_BOBINA.get(), "Coil Eel");
            add(Mobs.OVO_ENGUIA_DE_BOBINA.get(), "Coil Eel Spawn Egg");
            add(Mobs.BOBINA_DE_ENGUIA.get(), "Eel Coil");
            add(Mobs.PIRANHA_DE_REBITE.get(), "Rivet Piranha");
            add(Mobs.OVO_PIRANHA_DE_REBITE.get(), "Rivet Piranha Spawn Egg");
            add(Mobs.NADADEIRA_DE_LATAO.get(), "Brass Fin");
            add(Mobs.SAPO_ALAMBIQUE.get(), "Alembic Toad");
            add(Mobs.OVO_SAPO_ALAMBIQUE.get(), "Alembic Toad Spawn Egg");
            add(Mobs.CARCACA_DE_SAPO_ALAMBIQUE.get(), "Alembic Toad Carcass");
            add(Mobs.VERME_BROCA.get(), "Drill Worm");
            add(Mobs.OVO_VERME_BROCA.get(), "Drill Worm Spawn Egg");
            add(Mobs.PONTA_DE_BROCA.get(), "Drill Tip");
            add(Mobs.ZANGAO_DE_LATAO.get(), "Brass Drone");
            add(Mobs.OVO_ZANGAO_DE_LATAO.get(), "Brass Drone Spawn Egg");
            add(Mobs.FAVO_DE_OLEO.get(), "Oil Comb");
            add(Mobs.ATIRADOR_DE_REBITES.get(), "Rivet Gunner");
            add(Mobs.OVO_ATIRADOR_DE_REBITES.get(), "Rivet Gunner Spawn Egg");
            add(Mobs.REBITE.get(), "Rivet");
            add(Mobs.OPERARIO_DE_FORJA.get(), "Forge Worker");
            add(Mobs.OVO_OPERARIO_DE_FORJA.get(), "Forge Worker Spawn Egg");
            add(Mobs.PLACA_DE_FORNALHA.get(), "Furnace Plate");
            add(Mobs.TECELAO_DE_CABOS.get(), "Cable Weaver");
            add(Mobs.OVO_TECELAO_DE_CABOS.get(), "Cable Weaver Spawn Egg");
            add(Mobs.CABO_TRANCADO.get(), "Braided Cable");
            add(VaporEscama.ESCAMA_TERMICA.get(), "Thermal Scale");
            add(VaporEscama.CHIFRE_INCANDESCENTE.get(), "Glowing Horn");
            add(VaporEscama.OLEO_DE_CALDRAX.get(), "Caldrax Oil");
            add(VaporEscama.ISCA_DE_CALDRAX.get(), "Caldrax Bait");
            add(VaporEscama.BUSSOLA_DE_VAPOR.get(), "Steam Compass");
            add("item.vaporescama.bussola_de_vapor.dica", "Points to the lair you have not visited yet");
            add(VaporEscama.CARCACA_DE_CALDRAX.get(), "Caldrax Carcass");
            add(Maquinas.BANCADA.get(), "Dissection Bench");
            add(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.RESPIRADOURO.get(), "Steam Vent");
            add(io.github.dyegotkrd.vaporescama.covil.EstruturaCovil.NUCLEO.get(), "Lair Core");
            add("advancements.vaporescama.raiz.title", "Vapor & Escama");
            add("advancements.vaporescama.raiz.description", "Monsters become machines");
            add("advancements.vaporescama.respiradouros.title", "Steam from the Ground");
            add("advancements.vaporescama.respiradouros.description", "Look for columns of steam rising from the ground: the Caldrax lair lies below them");
            add("advancements.vaporescama.caldeira.title", "Pressure Has Limits");
            add("advancements.vaporescama.caldeira.description", "A boiler without a valve bursts: put a valve on the network before lighting it");
            add("vaporescama.jei.dissecacao", "Dissection");
            add("vaporescama.jei.tier", "Tier %s");
            add("vaporescama.isca.chama", "The ground trembles. Something rises from below...");
            add("vaporescama.isca.fora_de_covil", "Nothing here smells the bait. Use it in a lair.");
            add("vaporescama.isca.chefao_vivo", "The master of this lair is still alive.");
            add("vaporescama.isca.ja_chamado", "It is already on its way.");
            add(VaporEscama.CARCACA_DE_ARANHA_CALDEIRA.get(), "Boiler Spider Carcass");
            add(VaporEscama.CABO_DE_ARANHA.get(), "Spider Cable");
            add(VaporEscama.FIANDEIRA.get(), "Spinneret");
            add(VaporEscama.GARRA_DE_ARANHA.get(), "Spider Claw");
            add(VaporEscama.VALVULA_DE_SOBREPRESSAO.get(), "Relief Valve");
            add(VaporEscama.ISCA_DE_ARANHA_CALDEIRA.get(), "Boiler Spider Bait");
            add(VaporEscama.ASA_DE_LATAO.get(), "Brass Wing");
            add(VaporEscama.FERRAO_DE_LATAO.get(), "Brass Stinger");
            add(VaporEscama.CARCACA_DE_VESPA_RAINHA.get(), "Queen Wasp Carcass");
            add(VaporEscama.GIROSCOPIO_DA_RAINHA.get(), "Queen's Gyroscope");
            add(VaporEscama.CERA_DE_LATAO.get(), "Brass Wax");
            add(VaporEscama.ISCA_DE_VESPA_RAINHA.get(), "Queen Wasp Bait");
            add(VaporEscama.BUSSOLA_DE_PRESSAO.get(), "Pressure Compass");
            add("item.vaporescama.bussola_de_pressao.dica", "Points to the spider mine you have not visited yet");
            add("advancements.vaporescama.mina.title", "Something Bigger in the Mines");
            add("advancements.vaporescama.mina.description", "Something bigger lives in the mines: look for a wooden headframe over a shaft");
            add("advancements.vaporescama.aranha.title", "The Spider Mine");
            add("advancements.vaporescama.aranha.description", "Climb down the shaft and cross the gallery: the Boiler Spider lives at the bottom");
            add(Equipamentos.CHASSI.get(), "Chassis");
            add(Equipamentos.LAMINA_DE_CHIFRE.get(), "Horn Blade");
            add(Equipamentos.LAMINA.get(), "Blade");
            add(Equipamentos.MARTELO.get(), "Hammer");
            add(VaporEscama.PONTA_DE_CAUDA.get(), "Tail Tip");
            add(Equipamentos.CAPACETE_DE_ADAMANTINO.get(), "Adamantine Helmet");
            add(Equipamentos.PEITORAL_DE_ADAMANTINO.get(), "Adamantine Chestplate");
            add(Equipamentos.CALCAS_DE_ADAMANTINO.get(), "Adamantine Leggings");
            add(Equipamentos.BOTAS_DE_ADAMANTINO.get(), "Adamantine Boots");
            add("death.attack.vaporescama.vapor", "%1$s was steamed by %2$s");
            add(Equipamentos.CHASSI_DE_ORICALCO.get(), "Orichalcum Chassis");
            add(Equipamentos.EMPUNHADURA_DE_ORICALCO.get(), "Orichalcum Grip");
            add(Equipamentos.PICARETA_DE_ORICALCO.get(), "Orichalcum Pickaxe");
            add(Equipamentos.MACHADO_DE_ORICALCO.get(), "Orichalcum Axe");
            add(Equipamentos.PA_DE_ORICALCO.get(), "Orichalcum Shovel");
            add(Equipamentos.ENXADA_DE_ORICALCO.get(), "Orichalcum Hoe");
            // PLAN-0031
            add(Equipamentos.MONTANTE.get(), "Greatsword");
            add(Equipamentos.MARRETA.get(), "Sledgehammer");
            add(Equipamentos.CHASSI_DE_PRATA_LUNAR.get(), "Moon Silver Chassis");
            add(Equipamentos.EMPUNHADURA_DE_PRATA_LUNAR.get(), "Moon Silver Grip");
            add(Equipamentos.GUARDA_DE_PRATA_LUNAR.get(), "Moon Silver Guard");
            add(Equipamentos.POMO_DE_PRATA_LUNAR.get(), "Moon Silver Pommel");
            add(Equipamentos.PICARETA_DE_PRATA_LUNAR.get(), "Moon Silver Pickaxe");
            add(Equipamentos.MACHADO_DE_PRATA_LUNAR.get(), "Moon Silver Axe");
            add(Equipamentos.PA_DE_PRATA_LUNAR.get(), "Moon Silver Shovel");
            add(Equipamentos.ENXADA_DE_PRATA_LUNAR.get(), "Moon Silver Hoe");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(0).get(), "Moon Silver Helmet");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(1).get(), "Moon Silver Chestplate");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(2).get(), "Moon Silver Leggings");
            add(Equipamentos.ARMADURA_DE_PRATA_LUNAR.get(3).get(), "Moon Silver Boots");
            add(Maquinas.MONTADORA.get(), "Steam Assembler");
            add(Maquinas.AJUSTE.get(), "Tuning Bench");
            add("vaporescama.jei.ajuste", "Tuning");
            add("vaporescama.reforco.engraxada", "Greased");
            add("vaporescama.reforco.forrada", "Lined");
            add("vaporescama.reforco.rebitada", "Riveted");
            add("vaporescama.reforco.couracada", "Plated");
            add("vaporescama.reforco.foleada", "Bellowed");
            add("vaporescama.reforco.dentada", "Toothed");
            add("vaporescama.reforco.fornalhada", "Furnace-plated");
            add("vaporescama.reforco.brocada", "Drill-tipped");
            add("vaporescama.reforco.escafandrada", "Diving-plated");
            add("vaporescama.reforco.arejada", "Air-bladdered");
            add("vaporescama.reforco.nadadeira", "Finned");
            add("vaporescama.reforco.alada", "Winged");
            add(Equipamentos.CHASSI_ENGRENADO.get(), "Geared Chassis");
            add(Equipamentos.EMPUNHADURA_DE_MOLA.get(), "Spring Grip");
            add(Equipamentos.PISTOLA_DE_PEDERNEIRA.get(), "Flintlock Pistol");
            add(Equipamentos.MOSQUETE_A_VAPOR.get(), "Steam Musket");
            add(Equipamentos.BALA_DE_PRATA_LUNAR.get(), "Moon Silver Bullet");
            add(Equipamentos.BALA_DE_REBITE.get(), "Rivet Bullet");
            add(Equipamentos.CARTUCHO_DE_VAPOR.get(), "Steam Cartridge");
            add("death.attack.vaporescama.bala", "%1$s was shot by %2$s");
            add("death.attack.vaporescama.bala.item", "%1$s was shot by %2$s using %3$s");
            add("vaporescama.jei.montagem", "Assembly");
            add(Maquinas.FORJA.get(), "Steam Forge");
            add("vaporescama.jei.forja", "Forging");
            add(Equipamentos.MOLDE_DE_CHASSI.get(), "Chassis Mold");
            add(Equipamentos.MOLDE_DE_EMPUNHADURA.get(), "Grip Mold");
            add(Equipamentos.MOLDE_DE_GUARDA.get(), "Guard Mold");
            add(Equipamentos.MOLDE_DE_POMO.get(), "Pommel Mold");
            add("vaporescama.dica.partes", "Parts:");
            add("vaporescama.dica.parte", " %s: %s");
            add("vaporescama.parte.cabeca", "Head");
            add("vaporescama.parte.chassi", "Chassis");
            add("vaporescama.parte.empunhadura", "Grip");
            add("vaporescama.parte.guarda", "Guard");
            add("vaporescama.parte.pomo", "Pommel");
            add("vaporescama.dica.corte", "Cut %s");
            add("vaporescama.dica.encaixes", "Slots %s/%s");
            add("vaporescama.dica.reforco", " %s");
            add("vaporescama.dica.sem_partes", "No parts: assemble it in the steam assembler");
            add("vaporescama.dica.trocar", " A new part in the tuning bench swaps the one of the same kind");
            add("vaporescama.dica.tirar", " Shears in the tuning bench remove the last reinforcement");
            add("vaporescama.uso.titulo", "Used in:");
            add("vaporescama.uso.reforco", " %s reinforcement on %s: %s (%s)");
            add("vaporescama.uso.parte", " Weapon part: %s (%s)");
            add("vaporescama.uso.receita", " %s → %s");
            add("vaporescama.uso.receita.parte", " %s → %s (weapon %s)");
            add("vaporescama.uso.combustivel", " Fuel: %s s");
            add("vaporescama.uso.quantidade", "%s (uses %s)");
            add("vaporescama.uso.chance", "%s (+1 at %s%% chance)");
            add("vaporescama.efeito.dano", "%s damage");
            add("vaporescama.efeito.velocidade_ataque", "%s attack speed");
            add("vaporescama.efeito.armadura", "%s armor");
            add("vaporescama.efeito.resistencia", "%s toughness");
            add("vaporescama.efeito.folego.fator_custo", "%s%% breath cost");
            add("vaporescama.efeito.folego.fator_regen", "%s%% breath recovery");
            add("vaporescama.efeito.incendiar.segundos", "sets on fire for %s s");
            add("vaporescama.efeito.atordoar.fator", "%s%% stun");
            add("vaporescama.efeito.protecao_termica.reducao", "%s heat protection");
            add("vaporescama.efeito.nado.eficiencia", "%s swimming efficiency");
            add("vaporescama.efeito.folego_agua.bonus", "%s underwater breath");
            add("vaporescama.efeito.apaga_fogo", "fireproof");
            add(Maquinas.TUBO.get(), "Steam Pipe");
            add(Maquinas.MANOMETRO.get(), "Pressure Gauge");
            add(Maquinas.VALVULA.get(), "Relief Valve");
            add(Maquinas.CALDEIRA.get(), "Boiler");
            add(Maquinas.TRITURADOR.get(), "Steam Crusher");
            add(Maquinas.CONVERSOR.get(), "Steam Converter");
            add(Maquinas.FORNALHA.get(), "Steam Furnace");
            add(Maquinas.TANQUE.get(), "Steam Tank");
            add(Maquinas.TUBO_REFORCADO.get(), "Reinforced Steam Pipe");
            add(Maquinas.VALVULA_REFORCADA.get(), "Reinforced Relief Valve");
            add(Maquinas.MANOMETRO_REFORCADO.get(), "Reinforced Pressure Gauge");
            add(Maquinas.REDUTOR.get(), "Pressure Reducer");
            add(Maquinas.CALDEIRA_MEDIA.get(), "Medium-Pressure Boiler");
            add(Maquinas.CORACAO_DE_PRESSAO.get(), "Pressure Heart");
            add(Maquinas.TRITURADOR_MEDIO.get(), "Medium-Pressure Crusher");
            add(Maquinas.FORNALHA_MEDIA.get(), "Medium-Pressure Furnace");
            add(Maquinas.TANQUE_FLUIDO.get(), "Fluid Tank");
            add(Maquinas.TUBO_FLUIDO.get(), "Fluid Pipe");
            add(Maquinas.BOMBA.get(), "Steam Pump");
            add(Maquinas.LAVADORA.get(), "Ore Washer");
            add(Maquinas.BANCADA_MEDIA.get(), "Medium-Pressure Dissection Bench");
            add(Maquinas.REAGENTE.get(), "Reagent Sac");
            add(io.github.dyegotkrd.vaporescama.fluido.Gases.TIPO_REAGENTE.get().getDescriptionId(), "Reagent Gas");
            add("vaporescama.dica.perde_fluido", "Breaking it loses the fluid inside");
            add(Maquinas.TUBO_ITEM.get(), "Item Pipe");
            add(Maquinas.TUBO_FILTRO.get(), "Filter Pipe");
            add(Maquinas.EXTRATOR.get(), "Steam Extractor");
            add("vaporescama.filtro.modo.item", "Item");
            add("vaporescama.filtro.modo.tag", "Tag");
            add("vaporescama.filtro.sem_tag", "No tag");
            add(Maquinas.TORRETA.get(), "Rivet Turret");
            add(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE_CHAMARIZ.get(), "Decoy Drone");
            add(io.github.dyegotkrd.vaporescama.entidade.Mobs.DRONE.get(), "Decoy Drone");
            add("death.attack.vaporescama.torreta", "%1$s was riveted by a turret");
            add(Maquinas.GLANDULA_DE_PRESSAO.get(), "Pressure Gland");
            Minerios.TODOS.forEach(m -> minerioEn(this, m));
            Minerios.POS_DO_JOGO_BASE.forEach(p -> add(p.po().get(), p.nomeEn() + " Dust"));
            add("itemGroup.vaporescama", "Vapor & Escama");
            add("vaporescama.manometro.leitura", "Pressure %s (steam in network: %s)");
        }
    }
}
