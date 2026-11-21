package io.github.dyegotkrd.vaporescama.dados;

import java.util.function.BiConsumer;

/** Textos do RPG e do diário de campo (PLAN-0011), nas duas línguas. As páginas do Guia estão em {@code diario/guia.json}. */
final class LangRpg {
    private LangRpg() {}

    static void pt(BiConsumer<String, String> add) {
        add.accept("item.vaporescama.diario_de_campo", "Diário de campo");
        add.accept("key.vaporescama.diario", "Diário de campo");
        add.accept("vaporescama.diario.titulo", "Diário de campo");
        add.accept("vaporescama.diario.aba.guia", "Guia");
        add.accept("vaporescama.diario.aba.classe", "Classe");
        add.accept("vaporescama.diario.aba.drops", "Drops");
        add.accept("vaporescama.diario.drops.vazio", "Nenhum drop ainda. Cada drop de monstro que você pegar ganha uma página aqui, com onde ele é usado.");
        add.accept("vaporescama.diario.boas_vindas", "Você tem um diário de campo: abra com %s. Ele mostra o que fazer a seguir e é onde você escolhe a sua classe.");
        add.accept("vaporescama.diario.nova_pagina", "Diário de campo: %s");
        add.accept("vaporescama.diario.indice", "Clique numa figura para abrir a página.");
        add.accept("vaporescama.diario.voltar", "Índice");
        add.accept("vaporescama.diario.rotulo.maquina", "Máquina posta");
        add.accept("vaporescama.diario.rotulo.parte", "Parte quebrada");
        add.accept("vaporescama.diario.rotulo.covil", "Covil achado");
        add.accept("vaporescama.diario.paginas_novas", "%s páginas novas");
        add.accept("vaporescama.diario.uso.vazio", "Sem uso conhecido.");
        add.accept("vaporescama.diario.aviso.investida", "Esquive para o lado");
        add.accept("vaporescama.diario.aviso.cauda", "Lâmina corta a cauda");
        add.accept("vaporescama.diario.aviso.jato", "Sem chifre, jato curto");
        add.accept("vaporescama.diario.aviso.superaquecimento", "Golpe na cabeça interrompe");
        add.accept("vaporescama.diario.aviso.varrida", "Fique atrás dela");
        add.accept("vaporescama.diario.aviso.teia", "Saia da linha");
        add.accept("vaporescama.diario.aviso.bote", "Saia de onde estava");
        add.accept("vaporescama.diario.aviso.sobrepressao", "Golpe na válvula interrompe");
        add.accept("vaporescama.diario.nivel", "Nível %s");
        add.accept("vaporescama.diario.xp", "%s / %s XP");
        add.accept("vaporescama.diario.xp_max", "%s XP: nível máximo");
        add.accept("vaporescama.diario.principal", "Principal");
        add.accept("vaporescama.diario.secundaria", "Secundária (até o nível %s)");
        add.accept("vaporescama.diario.escolher_principal", "Escolher como principal");
        add.accept("vaporescama.diario.escolher_secundaria", "Escolher como secundária");
        add.accept("vaporescama.diario.confirmar.titulo", "%s como %s?");
        add.accept("vaporescama.diario.confirmar.texto", "A escolha é definitiva: não dá para trocar depois. Outra classe, só com um personagem novo.");
        add.accept("vaporescama.diario.degrau", "nv %s");
        add.accept("vaporescama.diario.ativo", "ativo");
        add.accept("vaporescama.diario.sem_regras", "O servidor não mandou as regras das classes.");
        add.accept("vaporescama.classe.cacador", "Caçador");
        add.accept("vaporescama.classe.cacador.foco", "A luta: partes, tombo e esquiva.");
        add.accept("vaporescama.classe.engenheiro", "Engenheiro");
        add.accept("vaporescama.classe.engenheiro.foco", "Suas máquinas.");
        add.accept("vaporescama.perk.dano_parte", "Dano nas partes +%s");
        add.accept("vaporescama.perk.tombo_extra", "Tombo na cabeça +%s");
        add.accept("vaporescama.perk.recarga_esquiva", "Recarga da esquiva −%s");
        add.accept("vaporescama.perk.folego_esquiva", "Fôlego por esquiva −%s");
        add.accept("vaporescama.perk.pressao_extra", "Pressão máxima +%s");
        add.accept("vaporescama.perk.economia_vapor", "Vapor do triturador −%s");
        add.accept("vaporescama.perk.manometro_exato", "Manômetro exato%s");
        add.accept("vaporescama.classe.artilheiro", "Artilheiro");
        add.accept("vaporescama.classe.artilheiro.foco", "Arma de fogo: recarga, munição e tombo.");
        add.accept("vaporescama.perk.recarga_arma", "Recarga da arma −%s");
        add.accept("vaporescama.perk.economia_municao", "Recargas sem gastar munição %s");
        add.accept("vaporescama.perk.tombo_bala", "Tombo da bala +%s");
        add.accept("vaporescama.perk.bala_perfurante", "Corte da bala +%s");
        add.accept("vaporescama.perk.recarga_rolando", "Esquiva mantém a recarga%s");
        add.accept("vaporescama.perk.torretas", "Torretas ativas: %s");
        add.accept("vaporescama.perk.drone_chamariz", "Drone-chamariz%s");
        // PLAN-0038: níveis 11 a 20 (a aba Classe cabe até 40 palavras por classe: textos curtos)
        add.accept("vaporescama.perk.ler_parte", "Vida da parte visível%s");
        add.accept("vaporescama.perk.ler_parte.barra", "%s: %s para quebrar");
        add.accept("vaporescama.perk.folego_golpe", "Fôlego por golpe na parte +%s");
        add.accept("vaporescama.perk.contra_golpe", "Tombo após esquiva +%s");
        add.accept("vaporescama.perk.tombo_longo", "Tombo mais longo +%s");
        add.accept("vaporescama.perk.ver_rede", "Manômetro lê a rede%s");
        add.accept("vaporescama.manometro.rede", "%s · rede: entra %s, sai %s por segundo");
        add.accept("vaporescama.perk.economia_fluido", "Fluido gasto −%s");
        add.accept("vaporescama.perk.estouro_contido", "Estouro sem explosão%s");
        add.accept("vaporescama.perk.partida_rapida", "Caldeira aquece +%s");
        add.accept("vaporescama.perk.aviso_vazamento", "Aviso de vazamento%s");
        add.accept("vaporescama.perk.aviso_vazamento.msg", "%s está vazando em %s, %s, %s");
        add.accept("vaporescama.perk.passo_firme", "Passo ao recarregar +%s");
        add.accept("vaporescama.perk.bala_marcada", "Bala marca o tombo +%s");
        add.accept("vaporescama.perk.segunda_carga", "Pistola com dois tiros%s");
        add.accept("vaporescama.torreta.sem_perk", "A torreta só trabalha para quem tem o perk de torretas do Engenheiro");
        add.accept("vaporescama.torreta.limite", "Torreta parada: só as suas %s mais antigas trabalham");
        add.accept("vaporescama.drone.sem_perk", "O drone-chamariz só voa para quem tem o perk do Engenheiro");
        add.accept("vaporescama.perk.retorno", "%s: %s (%s)");
        add.accept("vaporescama.descoberta", "Descoberta: %s +%s XP");
        add.accept("vaporescama.descoberta.parcial", "Descoberta: %s +%s XP (%s de %s)");
        add.accept("vaporescama.descoberta.parte", "%s do %s");
        add.accept("vaporescama.descoberta.reforco", "%s na %s");
        add.accept("vaporescama.descoberta.covil.covil_caldrax", "Covil do Caldrax");
        add.accept("vaporescama.descoberta.covil.covil_aranha_caldeira", "Mina da Aranha-caldeira");
        add.accept("vaporescama.parte.perna", "Perna");
        add.accept("vaporescama.parte.valvula", "Válvula");
        add.accept("vaporescama.descoberta.covil.covil_colosso", "Fábrica do Colosso");
        add.accept("vaporescama.parte.braco_pistao", "Braço-pistão");
        add.accept("vaporescama.parte.porta_da_fornalha", "Porta da fornalha");
        add.accept("vaporescama.descoberta.covil.covil_toupeira_broca", "Galeria da Toupeira-broca"); // PLAN-0036
        add.accept("vaporescama.parte.broca", "Broca");
        add.accept("vaporescama.parte.garras", "Garras");
        add.accept("vaporescama.descoberta.covil.covil_vespa_rainha", "Colmeia da Vespa-rainha");
        add.accept("vaporescama.parte.asas", "Asas");
        add.accept("vaporescama.parte.ferrao", "Ferrão");
        add.accept("vaporescama.parte.chifre", "Chifre");
        add.accept("vaporescama.parte.cauda", "Cauda");
        add.accept("vaporescama.parte.caldeira", "Caldeira");
        add.accept("vaporescama.parte.carapaca", "Carapaça");
        add.accept("vaporescama.parte.barbatana", "Barbatana");
        add.accept("vaporescama.parte.bolsa_de_gas", "Bolsa de gás");
        add.accept("vaporescama.descoberta.covil.covil_leviata", "Lagoa da Leviatã");
        add.accept("vaporescama.lado.arma", "arma");
        add.accept("vaporescama.lado.armadura", "armadura");
        add.accept("vaporescama.nivel.subiu", "Você chegou ao nível %s. Veja os perks no diário de campo.");
        add.accept("vaporescama.comando.xp.definido", "XP de %s: %s (nível %s) -> %s (nível %s).");
        add.accept("vaporescama.comando.xp.negativo", "XP negativo não é aceito: nada foi alterado.");
        add.accept("vaporescama.comando.xp.sem_regras", "As regras do RPG não estão carregadas: nada foi alterado.");
        add.accept("vaporescama.manometro.faixa.baixa", "Pressão baixa");
        add.accept("vaporescama.manometro.faixa.ok", "Pressão boa");
        add.accept("vaporescama.manometro.faixa.alta", "Pressão alta");
        add.accept("vaporescama.tela.faixa.baixa", "Baixa");
        add.accept("vaporescama.tela.faixa.ok", "Boa");
        add.accept("vaporescama.tela.faixa.alta", "Alta");
        guia(add, "inicio", "O diário",
                "A primeira vez de cada coisa dá XP, e o XP sobe seu nível até o 10.\n\nNa aba Classe, escolha a principal (é para sempre) e depois uma secundária.");
        guia(add, "respiradouros", "Respiradouros",
                "Procure respiradouros de vapor na superfície: embaixo deles mora o Caldrax.\n\nNa primeira vitória, ele deixa glândulas de pressão. Sem glândula, não há caldeira.");
        guia(add, "caldeira", "A caldeira",
                "A caldeira queima combustível e enche a rede de vapor. Passou do estouro, ela explode.\n\nPonha uma válvula antes de acender: ela solta o excesso. O manômetro mostra a pressão.");
        guia(add, "rede_vapor", "A rede de vapor",
                "Tubos ligam caldeira e máquinas: uma rede, uma pressão.\n\nCada máquina tem uma faixa: abaixo, para; acima, vaza e gasta mais; no estouro, quebra. O tanque aumenta o volume.");
        guia(add, "tubo", "O tubo",
                "O tubo leva o vapor da caldeira às máquinas. Tubos encostados formam uma rede só, com uma pressão só.");
        guia(add, "valvula", "A válvula",
                "A válvula solta o excesso de vapor antes do estouro. Ponha uma em toda rede com caldeira, antes de acender.");
        guia(add, "triturador", "O triturador",
                "O triturador faz de um minério bruto dois pós, e o pó funde em lingote.\n\nDois óleos de Caldrax viram isca, que chama o Caldrax de volta ao covil.");
        guia(add, "luta", "A luta com o Caldrax",
                "Todo golpe tem aviso: pose, som e brasa. Esquive com Alt (gasta fôlego). Golpes na cabeça o derrubam.");
        guia(add, "covil_isca", "Depois da caçada",
                "A carcaça vai à bancada de dissecação: glândula, escamas e óleo.\n\nDois óleos no triturador fazem a isca, que chama o Caldrax ao covil. Sem isca, ele volta em alguns dias.");
        // PLAN-0028: os mobs do tier 2
        guia(add, "tecelao_de_cabos", "O tecelão de cabos",
                "Aranha de latão das cavernas. O cabo vem em linha reta e prende: saia da linha durante o aviso. Depois do cabo ele recolhe devagar, e é a hora de chegar perto.");
        guia(add, "operario_de_forja", "O operário de forja",
                "Autômato da superfície com uma porta de fornalha por escudo. Arma comum ricocheteia na porta: contorne e bata pelas costas. Depois da martelada ele demora a se erguer.");
        guia(add, "atirador_de_rebites", "O atirador de rebites",
                "Escolta do operário. Mira com um fio de vapor e, pouco antes do tiro, a mira trava: dê um passo para o lado. Parede e escudo seguram o rebite. Perto demais, ele recua.");
        guia(add, "zangao_de_latao", "O zangão de latão",
                "Voa alto demais para a lâmina. Desce só na ferroada e fica embaixo enquanto se recupera: é a janela. Com arma de fogo, derrube-o do chão.");
        guia(add, "verme_broca", "O verme-broca",
                "Anda enterrado, e golpe nele quase não entra. O chão treme e solta terra antes de ele emergir: afaste-se. Fora do chão fica exposto um tempo. Sobre tábua não se enterra.");
        guia(add, "sapo_alambique", "O sapo-alambique",
                "Caçada limpa: o alambique das costas quebra fácil. Quebrado, o sapo para de cuspir veneno, mas a carcaça estraga. Bata pela frente para levar a carcaça à dissecação.");
        add.accept("vaporescama.diario.aviso.cabo", "Saia da linha");
        add.accept("vaporescama.diario.aviso.mordida", "Presas de perto");
        add.accept("vaporescama.diario.aviso.martelada", "Escudo não segura");
        add.accept("vaporescama.diario.aviso.empurrao", "Porta à frente");
        add.accept("vaporescama.diario.aviso.tiro", "Passo depois da trava");
        add.accept("vaporescama.diario.aviso.coronhada", "Encurralado, ele bate");
        add.accept("vaporescama.diario.aviso.ferroada", "Mergulha e fica embaixo");
        add.accept("vaporescama.diario.aviso.zumbido", "Não fique embaixo");
        add.accept("vaporescama.diario.aviso.emergir", "Chão treme: afaste-se");
        add.accept("vaporescama.diario.aviso.chicote", "Varre a frente");
        add.accept("vaporescama.diario.aviso.cuspe", "Veneno em cone");
        add.accept("vaporescama.diario.aviso.cabecada", "Cabeçada curta");
        // PLAN-0029: os mobs da água e a página das três regras
        guia(add, "debaixo_dagua", "Debaixo d'água",
                "Três coisas mudam na água. O inimigo vem de cima e de baixo: encoste no fundo ou numa parede. A descarga da enguia só pega quem está na água: saia. O ar acaba em 15 segundos: a bexiga dobra.");
        guia(add, "piranha_de_rebite", "A piranha de rebite",
                "Vem em cardume e cerca por todos os lados, até por baixo. Morre com um golpe: mate depressa, de costas para uma parede, ou saia da água. Não sai atrás de você.");
        guia(add, "enguia_de_bobina", "A enguia de bobina",
                "Mora na água funda. As bobinas zumbem e faíscam antes da descarga, que pega tudo em volta, mas só quem está dentro d'água. No aviso, afaste-se ou suba para a margem.");
        guia(add, "sanguessuga_de_fole", "A sanguessuga de fole",
                "O fole incha antes da ventosa, e cada ventosa que pega tira um quinto do seu ar. Morde fraco: o perigo é o relógio. Mate rápido ou suba para respirar.");
        guia(add, "caranguejo_escafandro", "O caranguejo-escafandro",
                "Anda no fundo e sai para a praia atrás de você: sair da água não salva. A pinça demora a fechar, mas prende. O casco de escafandro ricocheteia a arma comum: bata no corpo.");
        // PLAN-0037: as montarias
        guia(add, "andarilho_de_pistao", "O andarilho de pistão",
                "Montaria construída com peças do tecelão, do operário e do zangão. Corre quase o dobro de você e sobe um bloco sem pular. Golpe pesado derruba o piloto, e montado não se esquiva.");
        guia(add, "arraia_de_cobre", "A arraia de cobre",
                "Montaria de rio, lago e mar, feita com peças dos quatro mobs da água. Olhe para baixo para mergulhar. Montado nela você não gasta ar. Em seco encalha, e não sai do Overworld.");
        add.accept("vaporescama.diario.aviso.descarga", "Saia da água");
        add.accept("vaporescama.diario.aviso.ventosa", "Tira o seu ar");
        add.accept("vaporescama.diario.aviso.pinca", "Prende: esquive");
        add.accept("vaporescama.diario.aviso.estocada", "Golpe curto à frente");
        // PLAN-0038: além do 10, as máquinas do tier 2 e a luta com os chefões 3 a 6
        guia(add, "alem_do_10", "Além do nível 10",
                "O tier 2 sobe até o nível 20. Cada nível novo dá um perk de leitura, economia ou opção na luta, nunca dano a mais. A classe secundária vai até o 10.");
        guia(add, "media_pressao", "Média pressão",
                "A caldeira média dá a pressão que as máquinas médias pedem. O tubo comum não aguenta: vaza e estoura. O redutor passa vapor da rede forte para uma fraca, a das máquinas do tier 1.");
        guia(add, "aparato_reforcado", "Aparato reforçado",
                "Acima do teto, o tubo comum chia, vaza e acaba estourando. O tubo reforçado aguenta a média pressão; a válvula e o manômetro reforçados trabalham na escala nova.");
        guia(add, "fluidos", "Fluidos",
                "A bomba, a vapor, tira água de uma fonte ou de um tanque e a empurra pelos tubos de fluido até tanques e máquinas. O tanque guarda; a lavadora gasta.");
        guia(add, "lavadora", "A lavadora",
                "Minério bruto com água rende três pós, um a mais que o triturador. Com o gás reagente da bancada média no lugar da água, rende quatro.");
        guia(add, "tubos_de_item", "Tubos de item",
                "O extrator, a vapor, tira itens de um baú ou de uma máquina e os manda pelos tubos de item até outro inventário. O tubo de filtro só deixa passar o item ou a tag escolhida.");
        guia(add, "forja", "A forja a vapor",
                "Lingote e molde viram parte de arma: chassi, empunhadura, guarda e pomo. O molde não se gasta. As partes de prata lunar só saem daqui.");
        guia(add, "luta_colosso", "A luta com o Colosso",
                "Depois do soco, o braço de pistão fica cravado no chão: bata nele. A porta da fornalha só sente golpe aberta, no sopro ou no tombo; fechada, ricocheteia. No pisão, longe dos pés.");
        guia(add, "luta_leviata", "A luta com a Leviatã",
                "Depois do bote e do mergulho, a cabeça fica em terra: hora da barbatana, só com lâmina, e da bolsa de gás, que também cede inflada. Leia as bolhas e saia da nuvem.");
        guia(add, "luta_vespa", "A luta com a Vespa-rainha",
                "Ela voa: a bala alcança as asas. Quando erra o mergulho, crava o ferrão e fica no chão: hora do ferrão, só com lâmina. Contra a rajada, um pilar. Ferida, ataca em série.");
        guia(add, "luta_toupeira", "A luta com a Toupeira-broca",
                "Enterrada, o tremor persegue você: não pare. Ela sai com meio corpo de fora. A broca só cede parada; girando, ricocheteia. Poeira caindo do teto: ande.");
        guia(add, "tirar_e_trocar", "Tirar e trocar",
                "Na bancada de ajuste, a tesoura no material tira o último reforço posto e o devolve no material. Uma parte de arma no material troca a do mesmo tipo; os reforços ficam.");
        add.accept("vaporescama.diario.aviso.soco_pistao", "Passo para o lado");
        add.accept("vaporescama.diario.aviso.pisao", "Longe dos pés");
        add.accept("vaporescama.diario.aviso.sopro", "Flanqueie a porta");
        add.accept("vaporescama.diario.aviso.mergulho", "Saia do ponto marcado");
        add.accept("vaporescama.diario.aviso.nuvem_de_gas", "Saia da nuvem");
        add.accept("vaporescama.diario.aviso.rajada", "Atrás de um pilar");
        add.accept("vaporescama.diario.aviso.ferroadas", "Três esquivas seguidas");
        add.accept("vaporescama.diario.aviso.emersao", "Não pare de andar");
        add.accept("vaporescama.diario.aviso.broca", "Não bata de frente");
        add.accept("vaporescama.diario.aviso.desabamento", "Poeira cai: ande");
        guia(add, "montagem", "Montagem e ajuste",
                "A montadora junta cabeça, chassi e empunhadura numa arma: lâmina corta a cauda, martelo derruba.\n\nA bancada de ajuste põe reforços: óleo engraxa, escama forra, placa rebita.");
        guia(add, "mina", "Algo maior nas minas",
                "Procure um castelete de madeira sobre um poço: embaixo, uma galeria leva à mina da Aranha-caldeira.\n\nA bússola de pressão aponta para a mina mais perto.");
        guia(add, "luta_aranha", "A luta com a aranha",
                "Pernas só cedem à lâmina. Perna cortada a derruba e solta garra. Caída, a válvula fica baixa, atrás: quebre-a.");
        guia(add, "pecas_aranha", "As peças da aranha",
                "A carcaça vai à bancada: coração de pressão, cabos e fiandeiras. O coração é o núcleo da caldeira de média pressão.\n\nDuas fiandeiras no triturador fazem a isca da aranha.");
        guia(add, "armas_de_fogo", "Armas de fogo",
                "Segure o uso para carregar; esquivar ou apanhar perde a recarga. Carregada, clique para atirar.\n\nA bala alcança a parte alta e ricocheteia na dura, mas não corta. Na cabeça, só prepara o tombo; o golpe de perto derruba.");
        guia(add, "torreta_e_drone", "Torreta e drone",
                "A torreta atira rebites nos monstros perto, com vapor de média pressão. No chefão só prepara o tombo; o seu golpe derruba.\n\nO drone-chamariz distrai os monstros por instantes.");
    }

    static void en(BiConsumer<String, String> add) {
        add.accept("item.vaporescama.diario_de_campo", "Field Journal");
        add.accept("key.vaporescama.diario", "Field journal");
        add.accept("vaporescama.diario.titulo", "Field Journal");
        add.accept("vaporescama.diario.aba.guia", "Guide");
        add.accept("vaporescama.diario.aba.classe", "Class");
        add.accept("vaporescama.diario.aba.drops", "Drops");
        add.accept("vaporescama.diario.drops.vazio", "No drops yet. Each monster drop you pick up gets a page here, showing where it is used.");
        add.accept("vaporescama.diario.boas_vindas", "You have a field journal: open it with %s. It shows what to do next and is where you choose your class.");
        add.accept("vaporescama.diario.nova_pagina", "Field journal: %s");
        add.accept("vaporescama.diario.indice", "Click a picture to open its page.");
        add.accept("vaporescama.diario.voltar", "Index");
        add.accept("vaporescama.diario.rotulo.maquina", "Machine placed");
        add.accept("vaporescama.diario.rotulo.parte", "Part broken");
        add.accept("vaporescama.diario.rotulo.covil", "Lair found");
        add.accept("vaporescama.diario.paginas_novas", "%s new pages");
        add.accept("vaporescama.diario.uso.vazio", "No known use.");
        add.accept("vaporescama.diario.aviso.investida", "Dodge to the side");
        add.accept("vaporescama.diario.aviso.cauda", "Blades cut the tail");
        add.accept("vaporescama.diario.aviso.jato", "No horn, short jet");
        add.accept("vaporescama.diario.aviso.superaquecimento", "Head hits stop it");
        add.accept("vaporescama.diario.aviso.varrida", "Stay behind it");
        add.accept("vaporescama.diario.aviso.teia", "Step off the line");
        add.accept("vaporescama.diario.aviso.bote", "Leave where you stood");
        add.accept("vaporescama.diario.aviso.sobrepressao", "Valve hits stop it");
        add.accept("vaporescama.diario.nivel", "Level %s");
        add.accept("vaporescama.diario.xp", "%s / %s XP");
        add.accept("vaporescama.diario.xp_max", "%s XP: max level");
        add.accept("vaporescama.diario.principal", "Main");
        add.accept("vaporescama.diario.secundaria", "Secondary (up to level %s)");
        add.accept("vaporescama.diario.escolher_principal", "Choose as main");
        add.accept("vaporescama.diario.escolher_secundaria", "Choose as secondary");
        add.accept("vaporescama.diario.confirmar.titulo", "%s as %s?");
        add.accept("vaporescama.diario.confirmar.texto", "This choice is final: it cannot be changed later. Another class needs a new character.");
        add.accept("vaporescama.diario.degrau", "lv %s");
        add.accept("vaporescama.diario.ativo", "active");
        add.accept("vaporescama.diario.sem_regras", "The server did not send the class rules.");
        add.accept("vaporescama.classe.cacador", "Hunter");
        add.accept("vaporescama.classe.cacador.foco", "The fight: parts, stagger and dodge.");
        add.accept("vaporescama.classe.engenheiro", "Engineer");
        add.accept("vaporescama.classe.engenheiro.foco", "Your machines.");
        add.accept("vaporescama.perk.dano_parte", "Part damage +%s");
        add.accept("vaporescama.perk.tombo_extra", "Head stagger +%s");
        add.accept("vaporescama.perk.recarga_esquiva", "Dodge cooldown −%s");
        add.accept("vaporescama.perk.folego_esquiva", "Stamina per dodge −%s");
        add.accept("vaporescama.perk.pressao_extra", "Max pressure +%s");
        add.accept("vaporescama.perk.economia_vapor", "Crusher steam −%s");
        add.accept("vaporescama.perk.manometro_exato", "Exact gauge%s");
        add.accept("vaporescama.classe.artilheiro", "Gunner");
        add.accept("vaporescama.classe.artilheiro.foco", "Firearms: reload, ammo and stagger.");
        add.accept("vaporescama.perk.recarga_arma", "Firearm reload −%s");
        add.accept("vaporescama.perk.economia_municao", "Reloads without spending ammo %s");
        add.accept("vaporescama.perk.tombo_bala", "Bullet stagger +%s");
        add.accept("vaporescama.perk.bala_perfurante", "Bullet cut +%s");
        add.accept("vaporescama.perk.recarga_rolando", "Dodging keeps the reload%s");
        add.accept("vaporescama.perk.torretas", "Active turrets: %s");
        add.accept("vaporescama.perk.drone_chamariz", "Decoy drone%s");
        add.accept("vaporescama.perk.ler_parte", "Part health shown%s");
        add.accept("vaporescama.perk.ler_parte.barra", "%s: %s to break");
        add.accept("vaporescama.perk.folego_golpe", "Stamina per part hit +%s");
        add.accept("vaporescama.perk.contra_golpe", "Stagger after a dodge +%s");
        add.accept("vaporescama.perk.tombo_longo", "Longer stagger +%s");
        add.accept("vaporescama.perk.ver_rede", "Gauge reads the network%s");
        add.accept("vaporescama.manometro.rede", "%s · network: in %s, out %s per second");
        add.accept("vaporescama.perk.economia_fluido", "Fluid used −%s");
        add.accept("vaporescama.perk.estouro_contido", "Bursts without explosion%s");
        add.accept("vaporescama.perk.partida_rapida", "Boiler heats +%s");
        add.accept("vaporescama.perk.aviso_vazamento", "Leak warning%s");
        add.accept("vaporescama.perk.aviso_vazamento.msg", "%s is leaking at %s, %s, %s");
        add.accept("vaporescama.perk.passo_firme", "Reload walk speed +%s");
        add.accept("vaporescama.perk.bala_marcada", "Bullet marks the stagger +%s");
        add.accept("vaporescama.perk.segunda_carga", "Pistol holds two shots%s");
        add.accept("vaporescama.torreta.sem_perk", "The turret only works for someone with the Engineer's turret perk");
        add.accept("vaporescama.torreta.limite", "Turret idle: only your %s oldest ones work");
        add.accept("vaporescama.drone.sem_perk", "The decoy drone only flies for someone with the Engineer's perk");
        add.accept("vaporescama.perk.retorno", "%s: %s (%s)");
        add.accept("vaporescama.descoberta", "Discovery: %s +%s XP");
        add.accept("vaporescama.descoberta.parcial", "Discovery: %s +%s XP (%s of %s)");
        add.accept("vaporescama.descoberta.parte", "%s of the %s");
        add.accept("vaporescama.descoberta.reforco", "%s on %s");
        add.accept("vaporescama.descoberta.covil.covil_caldrax", "Caldrax Lair");
        add.accept("vaporescama.descoberta.covil.covil_aranha_caldeira", "Boiler Spider Mine");
        add.accept("vaporescama.parte.perna", "Leg");
        add.accept("vaporescama.parte.valvula", "Valve");
        add.accept("vaporescama.descoberta.covil.covil_colosso", "Colossus Foundry");
        add.accept("vaporescama.parte.braco_pistao", "Piston Arm");
        add.accept("vaporescama.parte.porta_da_fornalha", "Furnace Door");
        add.accept("vaporescama.descoberta.covil.covil_toupeira_broca", "Drill Mole Gallery"); // PLAN-0036
        add.accept("vaporescama.parte.broca", "Drill");
        add.accept("vaporescama.parte.garras", "Claws");
        add.accept("vaporescama.descoberta.covil.covil_vespa_rainha", "Queen Wasp Hive");
        add.accept("vaporescama.parte.asas", "Wings");
        add.accept("vaporescama.parte.ferrao", "Stinger");
        add.accept("vaporescama.parte.chifre", "Horn");
        add.accept("vaporescama.parte.cauda", "Tail");
        add.accept("vaporescama.parte.caldeira", "Boiler");
        add.accept("vaporescama.parte.carapaca", "Carapace");
        add.accept("vaporescama.parte.barbatana", "Fin");
        add.accept("vaporescama.parte.bolsa_de_gas", "Gas Sac");
        add.accept("vaporescama.descoberta.covil.covil_leviata", "River Leviathan Pool");
        add.accept("vaporescama.lado.arma", "weapon");
        add.accept("vaporescama.lado.armadura", "armor");
        add.accept("vaporescama.nivel.subiu", "You reached level %s. See your perks in the field journal.");
        add.accept("vaporescama.comando.xp.definido", "XP of %s: %s (level %s) -> %s (level %s).");
        add.accept("vaporescama.comando.xp.negativo", "Negative XP is not accepted: nothing was changed.");
        add.accept("vaporescama.comando.xp.sem_regras", "The RPG rules are not loaded: nothing was changed.");
        add.accept("vaporescama.manometro.faixa.baixa", "Low pressure");
        add.accept("vaporescama.manometro.faixa.ok", "Good pressure");
        add.accept("vaporescama.manometro.faixa.alta", "High pressure");
        add.accept("vaporescama.tela.faixa.baixa", "Low");
        add.accept("vaporescama.tela.faixa.ok", "Good");
        add.accept("vaporescama.tela.faixa.alta", "High");
        guia(add, "inicio", "The journal",
                "The first time you do anything gives XP, and XP raises your level up to 10.\n\nIn the Class tab, choose your main class (it is final), later a secondary one.");
        guia(add, "respiradouros", "Steam vents",
                "Look for steam vents on the surface: the Caldrax lives under them.\n\nThe first time you defeat it, it leaves pressure glands. No gland, no boiler.");
        guia(add, "caldeira", "The boiler",
                "The boiler burns fuel and fills the network with steam. Past the burst point, it explodes.\n\nPut a valve on before lighting it: the valve releases the excess. The gauge shows the pressure.");
        guia(add, "rede_vapor", "The steam network",
                "Pipes join boiler and machines: one network, one pressure.\n\nEach machine has a range: below it, it stops; above it, it leaks and uses more; at the burst point, it breaks. The tank adds volume.");
        guia(add, "tubo", "The pipe",
                "Pipes carry steam from the boiler to the machines. Touching pipes form one network, with one pressure.");
        guia(add, "valvula", "The valve",
                "The valve releases extra steam before the burst point. Put one on every network with a boiler, before lighting it.");
        guia(add, "triturador", "The crusher",
                "The crusher turns one raw ore into two dusts, and dust smelts into an ingot.\n\nTwo Caldrax oils become bait, which calls the Caldrax back to its lair.");
        guia(add, "luta", "Fighting the Caldrax",
                "Every attack is telegraphed: pose, sound, embers. Dodge with Alt (costs breath). Head hits knock it down.");
        guia(add, "covil_isca", "After the hunt",
                "The carcass goes to the dissection bench: gland, scales and oil.\n\nTwo oils in the crusher make bait; used in the lair, it calls the Caldrax. Without bait, it comes back by itself in a few days.");
        // PLAN-0028: the tier 2 mobs
        guia(add, "tecelao_de_cabos", "The Cable Weaver",
                "A brass cave spider. The cable comes in a straight line and holds you: step out of the line during the warning. After the cable it reels in slowly; that is when to close in.");
        guia(add, "operario_de_forja", "The Forge Worker",
                "A surface automaton with a furnace door for a shield. Common weapons glance off the door: go around and strike its back. After the hammer slam it is slow to rise.");
        guia(add, "atirador_de_rebites", "The Rivet Gunner",
                "The worker's escort. It aims with a thread of steam and, just before the shot, the aim locks: take one step aside. Walls and shields stop the rivet. Too close, it backs off.");
        guia(add, "zangao_de_latao", "The Brass Drone",
                "It flies too high for a blade. It only comes down for the sting and stays low while it recovers: that is the window. With a firearm, shoot it from the ground.");
        guia(add, "verme_broca", "The Drill Worm",
                "It moves buried, and hits barely get through. The ground shakes and spits dirt before it bursts out: step away. Out of the ground it stays exposed for a while. It cannot burrow in planks.");
        guia(add, "sapo_alambique", "The Alembic Toad",
                "A clean hunt: the alembic on its back breaks easily. Broken, the toad stops spitting venom, but the carcass is ruined. Strike from the front to bring the carcass to dissection.");
        add.accept("vaporescama.diario.aviso.cabo", "Leave the line");
        add.accept("vaporescama.diario.aviso.mordida", "Fangs up close");
        add.accept("vaporescama.diario.aviso.martelada", "Shields won't hold");
        add.accept("vaporescama.diario.aviso.empurrao", "Door comes forward");
        add.accept("vaporescama.diario.aviso.tiro", "Step after the lock");
        add.accept("vaporescama.diario.aviso.coronhada", "Cornered, it strikes");
        add.accept("vaporescama.diario.aviso.ferroada", "Dives, then stays low");
        add.accept("vaporescama.diario.aviso.zumbido", "Don't stand below");
        add.accept("vaporescama.diario.aviso.emergir", "Ground shakes: step away");
        add.accept("vaporescama.diario.aviso.chicote", "Sweeps the front");
        add.accept("vaporescama.diario.aviso.cuspe", "Venom in a cone");
        add.accept("vaporescama.diario.aviso.cabecada", "Short headbutt");
        // PLAN-0029: the water mobs and the page of the three rules
        guia(add, "debaixo_dagua", "Under water",
                "Three things change in water. Enemies come from above and below: keep to the bottom or a wall. The eel's discharge only hits who is in the water: get out. Air runs out in 15 seconds: the bladder doubles it.");
        guia(add, "piranha_de_rebite", "The Rivet Piranha",
                "It comes in schools and surrounds you on every side, even from below. One hit kills it: kill fast, back to a wall, or leave the water. It will not follow you out.");
        guia(add, "enguia_de_bobina", "The Coil Eel",
                "It lives in deep water. The coils hum and spark before the discharge, which hits everything around, but only who is in the water. On the warning, back off or climb ashore.");
        guia(add, "sanguessuga_de_fole", "The Bellows Leech",
                "The bellows swell before the sucker, and each sucker that lands takes a fifth of your air. Its bite is weak: the danger is the clock. Kill it fast or go up to breathe.");
        guia(add, "caranguejo_escafandro", "The Diving Crab",
                "It walks the bottom and follows you onto the beach: leaving the water won't save you. The claw is slow to close, but it holds. The diving helmet deflects common weapons: hit the body.");
        // PLAN-0037: the mounts
        guia(add, "andarilho_de_pistao", "The Piston Strider",
                "A mount built from parts of the weaver, the forge worker and the drone. It runs almost twice your speed and climbs a block without jumping. A heavy hit throws the rider, and you cannot dodge while riding.");
        guia(add, "arraia_de_cobre", "The Copper Ray",
                "A mount for rivers, lakes and the sea, made from parts of the four water mobs. Look down to dive. While riding it you use no air. On land it runs aground, and it never leaves the Overworld.");
        add.accept("vaporescama.diario.aviso.descarga", "Leave the water");
        add.accept("vaporescama.diario.aviso.ventosa", "Takes your air");
        add.accept("vaporescama.diario.aviso.pinca", "It holds: dodge");
        add.accept("vaporescama.diario.aviso.estocada", "Short jab ahead");
        guia(add, "alem_do_10", "Beyond level 10",
                "Tier 2 goes up to level 20. Each new level gives a perk for reading, saving or a new option in the fight, never more damage. The second class goes up to 10.");
        guia(add, "media_pressao", "Medium pressure",
                "The medium boiler gives the pressure the medium machines need. The common pipe can't hold it: it leaks and bursts. The reducer passes steam from the strong network to a weak one, for tier 1 machines.");
        guia(add, "aparato_reforcado", "Reinforced gear",
                "Above its ceiling, the common pipe hisses, leaks and finally bursts. The reinforced pipe holds medium pressure; the reinforced valve and gauge work on the new scale.");
        guia(add, "fluidos", "Fluids",
                "The steam pump takes water from a source or a tank and pushes it through fluid pipes to tanks and machines. The tank stores; the washer spends.");
        guia(add, "lavadora", "The ore washer",
                "Raw ore with water gives three dusts, one more than the crusher. With reagent gas from the medium bench instead of water, it gives four.");
        guia(add, "tubos_de_item", "Item pipes",
                "The steam extractor takes items from a chest or a machine and sends them through item pipes to another inventory. The filter pipe only lets through the chosen item or tag.");
        guia(add, "forja", "The steam forge",
                "Ingot and mold become a weapon part: chassis, grip, guard and pommel. The mold is not spent. Moon silver parts only come from here.");
        guia(add, "luta_colosso", "Fighting the Colossus",
                "After the punch, the piston arm stays stuck in the ground: hit it. The furnace door only takes hits when open, in the blast or the stagger; closed, it ricochets. On the stomp, keep off its feet.");
        guia(add, "luta_leviata", "Fighting the Leviathan",
                "After the strike and the dive, the head lies on land: time for the fin, blade only, and for the gas bladder, which also gives way when inflated. Read the bubbles and leave the cloud.");
        guia(add, "luta_vespa", "Fighting the Queen Wasp",
                "She flies: bullets reach the wings. When she misses the dive, the stinger sticks and she stays down: time for the stinger, blade only. Against the volley, a pillar. Wounded, she strikes in series.");
        guia(add, "luta_toupeira", "Fighting the Drill Mole",
                "Buried, the tremor chases you: keep moving. She comes out half above ground. The drill only gives way when still; spinning, it ricochets. Dust falling from the ceiling: move.");
        guia(add, "tirar_e_trocar", "Remove and swap",
                "At the adjusting bench, shears in the material slot remove the last reinforcement and return it there. A weapon part in the material slot swaps the one of the same type; reinforcements stay.");
        add.accept("vaporescama.diario.aviso.soco_pistao", "Step aside");
        add.accept("vaporescama.diario.aviso.pisao", "Away from the feet");
        add.accept("vaporescama.diario.aviso.sopro", "Flank the door");
        add.accept("vaporescama.diario.aviso.mergulho", "Leave the marked spot");
        add.accept("vaporescama.diario.aviso.nuvem_de_gas", "Leave the cloud");
        add.accept("vaporescama.diario.aviso.rajada", "Behind a pillar");
        add.accept("vaporescama.diario.aviso.ferroadas", "Dodge three times");
        add.accept("vaporescama.diario.aviso.emersao", "Keep moving");
        add.accept("vaporescama.diario.aviso.broca", "Never hit head-on");
        add.accept("vaporescama.diario.aviso.desabamento", "Dust falls: move");
        guia(add, "montagem", "Assembly and tuning",
                "The assembler joins head, frame and grip into a weapon. A blade cuts the tail; a hammer knocks down.\n\nThe tuning bench puts reinforcements in the slots: oil greases, scale lines, plate rivets.");
        guia(add, "mina", "Something bigger in the mines",
                "Look for a wooden headframe over a shaft: below it, a gallery leads to the Boiler Spider mine.\n\nThe pressure compass points to the nearest mine.");
        guia(add, "luta_aranha", "Fighting the spider",
                "Legs only yield to a blade. A cut leg knocks it down and drops a claw. Down, its valve hangs low: break it.");
        guia(add, "pecas_aranha", "The spider's parts",
                "The carcass goes to the bench: pressure heart, cables and spinnerets. The heart powers the medium-pressure boiler.\n\nTwo spinnerets in the crusher make bait.");
        guia(add, "armas_de_fogo", "Firearms",
                "Hold use to load; dodging or getting hit loses it. Loaded, click to shoot.\n\nBullets reach high parts, glance off hard ones and never cut. On the head they only set up the stagger; a close hit knocks down.");
        guia(add, "torreta_e_drone", "Turret and drone",
                "The turret fires rivets at nearby monsters on medium-pressure steam. On a boss it only builds the stagger your hit sets off.\n\nThe decoy drone distracts monsters briefly.");
    }

    private static void guia(BiConsumer<String, String> add, String id, String titulo, String texto) {
        add.accept("vaporescama.diario.guia." + id + ".titulo", titulo);
        add.accept("vaporescama.diario.guia." + id + ".texto", texto);
    }
}
