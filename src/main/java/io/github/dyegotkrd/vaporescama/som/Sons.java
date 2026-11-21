package io.github.dyegotkrd.vaporescama.som;

import io.github.dyegotkrd.vaporescama.VaporEscama;
import io.github.dyegotkrd.vaporescama.maquina.EstadoMaquina;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Sons próprios do mod (PLAN-0012; mobs e covil no PLAN-0016). O arquivo, o volume e o alcance de cada um ficam em {@code assets/vaporescama/sounds.json};
 * aqui, só o evento e a legenda. Evento novo: uma linha aqui e a entrada no {@code sounds.json} ({@code SonsTest} confere).
 */
public final class Sons {
    private Sons() {}

    public static final DeferredRegister<SoundEvent> REGISTRO = DeferredRegister.create(Registries.SOUND_EVENT, VaporEscama.MODID);

    /**
     * Alcance do aviso dos ataques, em blocos: ouvido fora da tela. O servidor só manda o som a quem está dentro deste raio
     * (o evento de alcance variável cortaria em 16), e o {@code attenuation_distance} do {@code sounds.json} tem de ser o mesmo.
     */
    public static final float ALCANCE_AVISO = 32f;

    /** Chance, por chamada de {@code animateTick}, de a máquina funcionando tocar o som: a da fornalha do jogo base. */
    public static final double CHANCE_MAQUINA = 0.1;

    /**
     * Ritmo do apito da válvula aberta, em ticks: um apito por janela, sem sorteio. É apresentação (não muda vapor nem
     * pressão), por isso fica aqui como {@link #CHANCE_MAQUINA}; com o {@code intervalo} de 5, é o mesmo 1 em 4 de antes.
     */
    public static final int APITO_VALVULA = 20;

    /** Nome do evento (sem o domínio) e a legenda nas duas línguas: {@code Dados} gera os idiomas daqui. */
    public record Legenda(String nome, String pt, String en) {
        public String chave() {
            return "subtitles." + VaporEscama.MODID + "." + nome;
        }
    }

    private static final List<Legenda> LISTA = new ArrayList<>();
    public static final List<Legenda> LEGENDAS = Collections.unmodifiableList(LISTA);
    private static final Map<String, DeferredHolder<SoundEvent, SoundEvent>> POR_NOME = new LinkedHashMap<>();

    /**
     * Intervalo mínimo do ambiente de quem nasce em bando (o lagarto, 3 a 5 por grupo), em ticks: 3× os 80 do jogo base,
     * para o bando não afogar o aviso da mordida. Apresentação, como {@link #CHANCE_MAQUINA} (PLAN-0016).
     */
    public static final int INTERVALO_BANDO = 240;

    static {
        fixo("caldrax.aviso.investida", "Caldrax ruge para investir", "Caldrax roars to charge");
        fixo("caldrax.aviso.cauda", "Caldrax arma a cauda", "Caldrax coils its tail");
        fixo("caldrax.aviso.jato", "Caldrax assobia", "Caldrax whistles");
        fixo("caldrax.aviso.superaquecimento", "Caldeira do Caldrax ferve", "Caldrax's boiler seethes");
        som("caldrax.dano", "Caldrax ferido", "Caldrax hurts");
        som("caldrax.morte", "Caldrax morre", "Caldrax dies");

        // Mobs (PLAN-0016): <id>.ambiente, .dano, .morte, .aviso.<ataque> e .golpe.<ataque>; alcance variável (16 sobra
        // para ataque de até 3 blocos). O SonsTest exige um de cada para todo ataque de monstro/<id>.json.
        som("soldado_automato.ambiente", "Soldado autômato range", "Automaton Soldier whirs");
        som("soldado_automato.dano", "Soldado autômato ferido", "Automaton Soldier hurts");
        som("soldado_automato.morte", "Soldado autômato para", "Automaton Soldier dies");
        som("soldado_automato.aviso.estocada", "Soldado arma a baioneta", "Soldier cocks its bayonet");
        som("soldado_automato.aviso.pistao", "Caldeira do soldado pressuriza", "Soldier's boiler builds pressure");
        som("soldado_automato.golpe.estocada", "Soldado estoca", "Soldier thrusts");
        som("soldado_automato.golpe.pistao", "Pistão do soldado dispara", "Soldier's piston fires");

        som("besouro_couracado.ambiente", "Besouro couraçado estala", "Armored Beetle clicks");
        som("besouro_couracado.dano", "Besouro couraçado ferido", "Armored Beetle hurts");
        som("besouro_couracado.morte", "Besouro couraçado morre", "Armored Beetle dies");
        som("besouro_couracado.aviso.investida", "Besouro raspa as patas", "Beetle scrapes its legs");
        som("besouro_couracado.aviso.mordida", "Besouro estala as mandíbulas", "Beetle clacks its mandibles");
        som("besouro_couracado.golpe.investida", "Besouro investe", "Beetle charges");
        som("besouro_couracado.golpe.mordida", "Besouro morde", "Beetle bites");

        som("cao_mecanico.ambiente", "Cão mecânico tiquetaqueia", "Mechanical Hound ticks");
        som("cao_mecanico.dano", "Cão mecânico ferido", "Mechanical Hound hurts");
        som("cao_mecanico.morte", "Cão mecânico para", "Mechanical Hound dies");
        som("cao_mecanico.aviso.mordida", "Cão arma a mandíbula", "Hound cocks its jaw");
        som("cao_mecanico.aviso.bote", "Motor do cão acelera", "Hound's motor revs");
        som("cao_mecanico.golpe.mordida", "Cão morde", "Hound bites");
        som("cao_mecanico.golpe.bote", "Cão dá o bote", "Hound pounces");

        som("lagarto_de_fuligem.ambiente", "Lagarto de fuligem sibila", "Soot Lizard hisses");
        som("lagarto_de_fuligem.dano", "Lagarto de fuligem ferido", "Soot Lizard hurts");
        som("lagarto_de_fuligem.morte", "Lagarto de fuligem morre", "Soot Lizard dies");
        som("lagarto_de_fuligem.aviso.mordida", "Lagarto sibila para morder", "Lizard hisses to bite");
        som("lagarto_de_fuligem.golpe.mordida", "Lagarto morde", "Lizard bites");

        som("ave_de_fole.ambiente", "Ave de fole respira", "Bellows Bird breathes");
        som("ave_de_fole.dano", "Ave de fole ferida", "Bellows Bird hurts");
        som("ave_de_fole.morte", "Ave de fole morre", "Bellows Bird dies");
        som("ave_de_fole.aviso.rajada", "Ave de fole puxa ar", "Bellows Bird draws air");
        som("ave_de_fole.golpe.rajada", "Ave de fole sopra", "Bellows Bird blasts");

        // Aranha-caldeira (PLAN-0024): avisos de alcance fixo, como os do Caldrax; golpe, dano, morte e o cabo que prende.
        fixo("aranha_caldeira.aviso.estocada", "Aranha ergue as patas", "Boiler Spider rears its legs");
        fixo("aranha_caldeira.aviso.varrida", "Aranha raspa o chão", "Boiler Spider scrapes the ground");
        fixo("aranha_caldeira.aviso.teia", "Carretéis da aranha rangem", "Boiler Spider's reels creak");
        fixo("aranha_caldeira.aviso.bote", "Aranha se encolhe para o bote", "Boiler Spider crouches to pounce");
        fixo("aranha_caldeira.aviso.sobrepressao", "Válvula da aranha apita", "Boiler Spider's valve shrieks");
        som("aranha_caldeira.golpe.estocada", "Aranha crava as patas", "Boiler Spider stabs");
        som("aranha_caldeira.golpe.varrida", "Aranha varre com as patas", "Boiler Spider sweeps");
        som("aranha_caldeira.golpe.teia", "Aranha dispara o cabo", "Boiler Spider fires a cable");
        som("aranha_caldeira.golpe.bote", "Aranha cai do bote", "Boiler Spider lands");
        som("aranha_caldeira.golpe.sobrepressao", "Caldeira da aranha descarrega", "Boiler Spider vents");
        som("aranha_caldeira.dano", "Aranha-caldeira ferida", "Boiler Spider hurts");
        som("aranha_caldeira.morte", "Aranha-caldeira morre", "Boiler Spider dies");
        som("aranha_caldeira.cabo", "Cabo prende", "Cable snares");
        // Leviatã de rio (PLAN-0034): avisos de alcance fixo, como os dos outros chefões (as bolhas e o chiado da bolsa).
        fixo("leviata.aviso.bote", "Leviatã ergue o pescoço", "River Leviathan rears its neck");
        fixo("leviata.aviso.chicote", "Cauda da Leviatã sai da água", "River Leviathan's tail breaks the surface");
        fixo("leviata.aviso.jato", "Bolsa da Leviatã infla", "River Leviathan's gas sac swells");
        fixo("leviata.aviso.mergulho", "Bolhas correm pela água", "Bubbles race through the water");
        fixo("leviata.aviso.nuvem_de_gas", "Bolsa da Leviatã chia", "River Leviathan's gas sac hisses");
        som("leviata.golpe.bote", "Leviatã dá o bote", "River Leviathan lunges");
        som("leviata.golpe.chicote", "Leviatã chicoteia", "River Leviathan lashes");
        som("leviata.golpe.jato", "Leviatã cospe um jato", "River Leviathan spits a jet");
        som("leviata.golpe.mergulho", "Leviatã sai da água", "River Leviathan bursts out");
        som("leviata.golpe.nuvem_de_gas", "Leviatã solta gás", "River Leviathan releases gas");
        som("leviata.dano", "Leviatã ferida", "River Leviathan hurts");
        som("leviata.morte", "Leviatã morre", "River Leviathan dies");

        // Montarias (PLAN-0037): passo, motor (ambiente), montar e atordoada (o golpe que derruba o piloto).
        som("andarilho_de_pistao.passo", "Andarilho pisa", "Piston Strider steps");
        som("andarilho_de_pistao.motor", "Pistões do andarilho chiam", "Piston Strider hisses");
        som("andarilho_de_pistao.montar", "Andarilho é montado", "Piston Strider mounted");
        som("andarilho_de_pistao.atordoada", "Andarilho cambaleia", "Piston Strider staggers");
        som("arraia_de_cobre.motor", "Hélice da arraia gira", "Copper Ray's propeller whirs");
        som("arraia_de_cobre.montar", "Arraia é montada", "Copper Ray mounted");
        som("arraia_de_cobre.atordoada", "Arraia rodopia", "Copper Ray spins");
        // Vespa-rainha (PLAN-0035): avisos de alcance fixo, como os dos outros chefões
        fixo("vespa_rainha.aviso.mergulho", "Vespa aponta o ferrão, o zumbido sobe", "Queen Wasp aims its stinger, buzz rising");
        fixo("vespa_rainha.aviso.rajada", "Abdômen da vespa estala", "Queen Wasp's abdomen clicks");
        fixo("vespa_rainha.aviso.rasante", "Vespa recua e baixa", "Queen Wasp backs off and drops low");
        fixo("vespa_rainha.aviso.zumbido", "Asas da vespa vibram", "Queen Wasp's wings thrum");
        fixo("vespa_rainha.aviso.ferroadas", "Vespa arma as ferroadas", "Queen Wasp readies its stings");
        som("vespa_rainha.golpe.mergulho", "Vespa mergulha", "Queen Wasp dives");
        som("vespa_rainha.golpe.rajada", "Vespa sopra a rajada", "Queen Wasp blasts");
        som("vespa_rainha.golpe.rasante", "Vespa passa rasante", "Queen Wasp skims past");
        som("vespa_rainha.golpe.zumbido", "Zumbido empurra", "Buzz shoves");
        som("vespa_rainha.golpe.ferroadas", "Vespa ferroa", "Queen Wasp stings");
        som("vespa_rainha.dano", "Vespa-rainha ferida", "Queen Wasp hurts");
        som("vespa_rainha.morte", "Vespa-rainha cai", "Queen Wasp dies");
        som("tecelao_de_cabos.ambiente", "Tecelão de cabos tamborila", "Cable Weaver taps");
        som("tecelao_de_cabos.dano", "Tecelão de cabos ferido", "Cable Weaver hurts");
        som("tecelao_de_cabos.morte", "Tecelão de cabos para", "Cable Weaver dies");
        som("tecelao_de_cabos.aviso.cabo", "Carretel do tecelão enrola", "Weaver winds its reel");
        som("tecelao_de_cabos.aviso.mordida", "Tecelão abre as presas", "Weaver bares its fangs");
        som("tecelao_de_cabos.golpe.cabo", "Tecelão cospe o cabo", "Weaver shoots its cable");
        som("tecelao_de_cabos.golpe.mordida", "Tecelão morde", "Weaver bites");

        som("operario_de_forja.ambiente", "Fornalha do operário crepita", "Forge Worker crackles");
        som("operario_de_forja.dano", "Operário de forja ferido", "Forge Worker hurts");
        som("operario_de_forja.morte", "Operário de forja apaga", "Forge Worker dies");
        som("operario_de_forja.aviso.martelada", "Operário ergue o martelo", "Worker raises its hammer");
        som("operario_de_forja.aviso.empurrao", "Porta do operário range", "Worker's door creaks");
        som("operario_de_forja.golpe.martelada", "Martelo do operário bate", "Worker's hammer slams");
        som("operario_de_forja.golpe.empurrao", "Operário empurra com a porta", "Worker shoves with its door");

        som("atirador_de_rebites.ambiente", "Atirador de rebites suspira", "Rivet Gunner hisses");
        som("atirador_de_rebites.dano", "Atirador de rebites ferido", "Rivet Gunner hurts");
        som("atirador_de_rebites.morte", "Atirador de rebites tomba", "Rivet Gunner dies");
        som("atirador_de_rebites.aviso.tiro", "Rebitadeira carrega e trava", "Rivet gun primes and locks");
        som("atirador_de_rebites.aviso.coronhada", "Atirador vira a rebitadeira", "Gunner turns its rivet gun");
        som("atirador_de_rebites.golpe.tiro", "Rebitadeira dispara", "Rivet gun fires");
        som("atirador_de_rebites.golpe.coronhada", "Atirador dá a coronhada", "Gunner strikes with the stock");

        som("zangao_de_latao.ambiente", "Zangão de latão zumbe", "Brass Drone buzzes");
        som("zangao_de_latao.dano", "Zangão de latão ferido", "Brass Drone hurts");
        som("zangao_de_latao.morte", "Zangão de latão cai", "Brass Drone dies");
        som("zangao_de_latao.aviso.ferroada", "Asas do zangão aceleram", "Drone's wings speed up");
        som("zangao_de_latao.aviso.zumbido", "Zangão zumbe grave", "Drone drones low");
        som("zangao_de_latao.golpe.ferroada", "Zangão mergulha e ferroa", "Drone dives and stings");
        som("zangao_de_latao.golpe.zumbido", "Zangão sopra para baixo", "Drone blasts downward");

        som("verme_broca.ambiente", "Verme-broca mói a pedra", "Drill Worm grinds");
        som("verme_broca.dano", "Verme-broca ferido", "Drill Worm hurts");
        som("verme_broca.morte", "Verme-broca para", "Drill Worm dies");
        som("verme_broca.aviso.emergir", "O chão treme", "The ground rumbles");
        som("verme_broca.aviso.chicote", "Anéis do verme rangem", "Worm's rings creak");
        som("verme_broca.golpe.emergir", "Verme-broca irrompe do chão", "Drill Worm bursts out");
        som("verme_broca.golpe.chicote", "Verme chicoteia", "Worm lashes");

        som("sapo_alambique.ambiente", "Sapo-alambique coaxa", "Alembic Toad croaks");
        som("sapo_alambique.dano", "Sapo-alambique ferido", "Alembic Toad hurts");
        som("sapo_alambique.morte", "Sapo-alambique morre", "Alembic Toad dies");
        som("sapo_alambique.aviso.cuspe", "Alambique do sapo ferve", "Toad's alembic boils");
        som("sapo_alambique.aviso.cabecada", "Sapo coaxa curto", "Toad croaks short");
        som("sapo_alambique.golpe.cuspe", "Sapo cospe veneno", "Toad spits venom");
        som("sapo_alambique.golpe.cabecada", "Sapo dá a cabeçada", "Toad headbutts");

        som("piranha_de_rebite.ambiente", "Piranha de rebite range os dentes", "Rivet Piranha grinds");
        som("piranha_de_rebite.dano", "Piranha de rebite ferida", "Rivet Piranha hurts");
        som("piranha_de_rebite.morte", "Piranha de rebite morre", "Rivet Piranha dies");
        som("piranha_de_rebite.aviso.mordida", "Dentes da piranha rangem", "Piranha teeth grind");
        som("piranha_de_rebite.aviso.investida", "Rebites da piranha vibram", "Piranha rivets rattle");
        som("piranha_de_rebite.golpe.mordida", "Piranha morde", "Piranha bites");
        som("piranha_de_rebite.golpe.investida", "Piranha dá o bote", "Piranha lunges");

        som("enguia_de_bobina.ambiente", "Bobinas da enguia zumbem", "Coil Eel hums");
        som("enguia_de_bobina.dano", "Enguia de bobina ferida", "Coil Eel hurts");
        som("enguia_de_bobina.morte", "Enguia de bobina descarrega", "Coil Eel discharges");
        som("enguia_de_bobina.aviso.descarga", "Bobinas da enguia carregam", "Eel coils charge");
        som("enguia_de_bobina.aviso.mordida", "Enguia abre a boca", "Eel opens its jaws");
        som("enguia_de_bobina.golpe.descarga", "Enguia solta a descarga", "Eel discharges");
        som("enguia_de_bobina.golpe.mordida", "Enguia morde", "Eel bites");

        som("sanguessuga_de_fole.ambiente", "Fole da sanguessuga respira", "Bellows Leech breathes");
        som("sanguessuga_de_fole.dano", "Sanguessuga de fole ferida", "Bellows Leech hurts");
        som("sanguessuga_de_fole.morte", "Fole da sanguessuga murcha", "Bellows Leech deflates");
        som("sanguessuga_de_fole.aviso.ventosa", "Fole da sanguessuga se enche", "Leech bellows fill");
        som("sanguessuga_de_fole.aviso.mordida", "Couro da sanguessuga estala", "Leech hide creaks");
        som("sanguessuga_de_fole.golpe.ventosa", "Sanguessuga suga o ar", "Leech sucks air");
        som("sanguessuga_de_fole.golpe.mordida", "Sanguessuga morde", "Leech bites");

        som("caranguejo_escafandro.ambiente", "Caranguejo-escafandro bate as patas", "Diving Crab taps");
        som("caranguejo_escafandro.dano", "Casco do caranguejo amassa", "Diving Crab hurts");
        som("caranguejo_escafandro.morte", "Caranguejo-escafandro perde a pressão", "Diving Crab dies");
        som("caranguejo_escafandro.aviso.pinca", "Pinça hidráulica abre", "Hydraulic claw opens");
        som("caranguejo_escafandro.aviso.estocada", "Pata do caranguejo recolhe", "Crab leg draws back");
        som("caranguejo_escafandro.golpe.pinca", "Pinça fecha", "Claw snaps shut");
        som("caranguejo_escafandro.golpe.estocada", "Caranguejo estoca", "Crab jabs");

        // Colosso de fornalha (PLAN-0033): avisos de alcance fixo, como os dos outros chefões; golpe, dano e morte.
        fixo("colosso.aviso.soco_pistao", "Pistão do colosso chia", "Colossus piston hisses");
        fixo("colosso.aviso.varredura", "Cintura do colosso range", "Colossus waist grinds");
        fixo("colosso.aviso.pisao", "Colosso ergue o pé", "Colossus raises a foot");
        fixo("colosso.aviso.sopro", "Fornalha do colosso ruge", "Colossus furnace roars");
        fixo("colosso.aviso.linha_de_montagem", "Sirene da fábrica", "Factory siren");
        som("colosso.golpe.soco_pistao", "Colosso soca o chão", "Colossus slams the ground");
        som("colosso.golpe.varredura", "Colosso varre", "Colossus sweeps");
        som("colosso.golpe.pisao", "Colosso pisa", "Colossus stomps");
        som("colosso.golpe.sopro", "Colosso sopra vapor", "Colossus blasts steam");
        som("colosso.golpe.linha_de_montagem", "Esteiras soltam soldados", "Conveyors release soldiers");
        som("colosso.dano", "Colosso ferido", "Colossus hurts");
        som("colosso.morte", "Colosso de fornalha morre", "Furnace Colossus dies");

        // Toupeira-broca (PLAN-0036): avisos de alcance fixo; o tremor do rastro também (é o aviso de onde ela está).
        fixo("toupeira_broca.aviso.emersao", "Chão estala sob os pés", "Ground cracks underfoot");
        fixo("toupeira_broca.aviso.broca", "Broca gira", "Drill spins up");
        fixo("toupeira_broca.aviso.patada", "Toupeira ergue as garras", "Drill Mole raises its claws");
        fixo("toupeira_broca.aviso.tunel", "Terra se levanta em linha", "Earth heaves in a line");
        fixo("toupeira_broca.aviso.desabamento", "Teto range", "Ceiling groans");
        fixo("toupeira_broca.aviso.tremor", "Algo cava por baixo", "Something digs below");
        som("toupeira_broca.golpe.emersao", "Toupeira irrompe do chão", "Drill Mole bursts out");
        som("toupeira_broca.golpe.broca", "Broca perfura", "Drill bores");
        som("toupeira_broca.golpe.patada", "Garras varrem", "Claws swipe");
        som("toupeira_broca.golpe.tunel", "Túnel estoura", "Tunnel bursts");
        som("toupeira_broca.golpe.desabamento", "Entulho cai", "Rubble falls");
        som("toupeira_broca.dano", "Toupeira-broca ferida", "Drill Mole hurts");
        som("toupeira_broca.morte", "Toupeira-broca morre", "Drill Mole dies");
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> RICOCHETE = som("combate.ricochete", "Golpe ricocheteia", "Hit glances off");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUEBRA_PARTE = som("combate.quebra_parte", "Parte quebra", "Part breaks");
    public static final DeferredHolder<SoundEvent, SoundEvent> CALDEIRA = som("maquina.caldeira", "Caldeira crepita", "Boiler crackles");
    public static final DeferredHolder<SoundEvent, SoundEvent> TRITURADOR = som("maquina.triturador", "Triturador mói", "Crusher grinds");
    public static final DeferredHolder<SoundEvent, SoundEvent> CONVERSOR = som("maquina.conversor", "Conversor zumbe", "Converter hums");
    public static final DeferredHolder<SoundEvent, SoundEvent> VALVULA = som("maquina.valvula", "Válvula apita", "Valve whistles");
    /** Armas de fogo (PLAN-0032): o tiro toca com volume 2 (ouvido a 32 blocos); a recarga, no fim, quando a arma fica carregada. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMA_TIRO = som("arma.tiro", "Tiro", "Gunshot");
    public static final DeferredHolder<SoundEvent, SoundEvent> ARMA_RECARGA = som("arma.recarga", "Arma carregada", "Gun loaded");
    /** Engenhocas do Engenheiro (PLAN-0040): o tiro da torreta (do servidor, a cada tiro) e o zumbido do drone pairando. */
    public static final DeferredHolder<SoundEvent, SoundEvent> TORRETA = som("maquina.torreta", "Torreta dispara um rebite", "Turret fires a rivet");
    public static final DeferredHolder<SoundEvent, SoundEvent> DRONE = som("drone.zumbido", "Drone-chamariz zumbe", "Decoy drone buzzes");
    /** Tocados no centro do covil, com o jogador a até {@code raio_covil} dele: alcance fixo, como os avisos do Caldrax. */
    public static final DeferredHolder<SoundEvent, SoundEvent> ISCA = fixo("covil.isca", "Isca chama do covil", "Lure calls from the lair");
    public static final DeferredHolder<SoundEvent, SoundEvent> NASCER = fixo("covil.nascer", "Caldrax desperta", "Caldrax awakens");
    /**
     * Música da luta com o Caldrax (PLAN-0019): tocada só no cliente por {@code cliente.MusicaLuta}, sem posição, em laço.
     * Uma faixa no {@code sounds.json}: o estilo A, semente 202 (escolha do Dyego, 2026-11-16). O {@code caldrax_b.ogg} fica para os discos.
     */
    public static final DeferredHolder<SoundEvent, SoundEvent> MUSICA_CALDRAX = som("musica.caldrax", "Música da luta com o Caldrax", "Caldrax battle music");

    private static DeferredHolder<SoundEvent, SoundEvent> fixo(String nome, String pt, String en) {
        LISTA.add(new Legenda(nome, pt, en));
        var h = REGISTRO.register(nome, () -> SoundEvent.createFixedRangeEvent(id(nome), ALCANCE_AVISO));
        POR_NOME.put(nome, h);
        return h;
    }

    private static DeferredHolder<SoundEvent, SoundEvent> som(String nome, String pt, String en) {
        LISTA.add(new Legenda(nome, pt, en));
        var h = REGISTRO.register(nome, () -> SoundEvent.createVariableRangeEvent(id(nome)));
        POR_NOME.put(nome, h);
        return h;
    }

    private static ResourceLocation id(String nome) {
        return ResourceLocation.fromNamespaceAndPath(VaporEscama.MODID, nome);
    }

    /** O evento pelo nome sem o domínio ({@code "lagarto_de_fuligem.dano"}); nulo se não existe. */
    public static SoundEvent de(String nome) {
        var h = POR_NOME.get(nome);
        return h == null ? null : h.get();
    }

    /** O aviso do ataque da criatura (o {@code id()} do monstro); nulo se não tem (o {@code SonsTest} não deixa chegar ao jogo). */
    public static SoundEvent aviso(String criatura, String ataque) {
        return de(criatura + ".aviso." + ataque);
    }

    /** O som da entrada no golpe do ataque da criatura; nulo se não tem (o Caldrax não tem). */
    public static SoundEvent golpe(String criatura, String ataque) {
        return de(criatura + ".golpe." + ataque);
    }

    /** A máquina neste estado faz som? Só funcionando; a caldeira também em perigo, que é quando ela vai estourar. */
    public static boolean maquinaToca(EstadoMaquina estado, boolean tocaEmPerigo) {
        return estado == EstadoMaquina.FUNCIONANDO || tocaEmPerigo && estado == EstadoMaquina.PERIGO;
    }

    /** Som de máquina funcionando, sorteado no {@code animateTick} (só cliente), como a fornalha do jogo base. */
    public static void maquina(Level nivel, BlockPos pos, RandomSource aleatorio, DeferredHolder<SoundEvent, SoundEvent> som) {
        if (aleatorio.nextDouble() < CHANCE_MAQUINA) {
            nivel.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, som.get(), SoundSource.BLOCKS, 1f, 1f, false);
        }
    }
}
