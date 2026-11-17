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
        add.accept("vaporescama.classe.cacador.foco", "Foco: a luta. Mais dano nas partes, tombo mais rápido, esquiva que volta antes e gasta menos fôlego.");
        add.accept("vaporescama.classe.engenheiro", "Engenheiro");
        add.accept("vaporescama.classe.engenheiro.foco", "Foco: as máquinas que você põe. Máquinas que aguentam mais pressão, triturador que gasta menos vapor, pressão em número.");
        add.accept("vaporescama.perk.dano_parte", "Dano nas partes +%s");
        add.accept("vaporescama.perk.tombo_extra", "Tombo na cabeça +%s");
        add.accept("vaporescama.perk.recarga_esquiva", "Recarga da esquiva −%s");
        add.accept("vaporescama.perk.folego_esquiva", "Fôlego por esquiva −%s");
        add.accept("vaporescama.perk.pressao_extra", "Pressão das suas máquinas +%s");
        add.accept("vaporescama.perk.economia_vapor", "Vapor do seu triturador −%s");
        add.accept("vaporescama.perk.manometro_exato", "Pressão em número nas suas máquinas%s");
        add.accept("vaporescama.perk.retorno", "%s: %s (%s)");
        add.accept("vaporescama.descoberta", "Descoberta: %s +%s XP");
        add.accept("vaporescama.descoberta.parcial", "Descoberta: %s +%s XP (%s de %s)");
        add.accept("vaporescama.descoberta.parte", "%s do %s");
        add.accept("vaporescama.descoberta.reforco", "%s na %s");
        add.accept("vaporescama.descoberta.covil.covil_caldrax", "Covil do Caldrax");
        add.accept("vaporescama.parte.chifre", "Chifre");
        add.accept("vaporescama.parte.cauda", "Cauda");
        add.accept("vaporescama.parte.caldeira", "Caldeira");
        add.accept("vaporescama.parte.carapaca", "Carapaça");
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
                "Este diário guarda o que você descobre. Cada coisa feita pela primeira vez (uma máquina posta, uma parte quebrada, um covil achado) dá XP, e o XP sobe o seu nível, até o 10.\n\nNa aba Classe você escolhe a classe principal, de uma vez por todas; depois, uma secundária.\n\nPara começar: procure respiradouros de vapor na superfície. Embaixo deles mora o Caldrax. Na primeira vez que você o derrota, ele deixa glândulas de pressão, e sem glândula não há caldeira.\n\nNão sabe para que serve um drop? Passe o mouse sobre ele: a dica diz onde ele é usado.");
        guia(add, "caldeira", "A caldeira",
                "A caldeira queima combustível e enche a rede de vapor. A pressão sobe enquanto ela tem calor; passando do estouro, ela explode.\n\nPonha uma válvula na rede antes de acender: a válvula solta o excesso. O manômetro mostra a pressão.");
        guia(add, "rede_vapor", "A rede de vapor",
                "Tubos ligam caldeira e máquinas numa rede só, com uma pressão só.\n\nCada máquina trabalha numa faixa: abaixo da mínima ela para; acima da máxima vaza vapor e gasta mais; no estouro, quebra. O tanque aumenta o volume da rede.");
        guia(add, "triturador", "O triturador",
                "O triturador transforma minério bruto em dois pós, e o pó funde em lingote.\n\nEle também faz a isca: dois óleos de Caldrax viram uma isca que chama o Caldrax de volta ao covil.");
        guia(add, "luta", "A luta com o Caldrax",
                "Todo golpe do Caldrax tem aviso: a pose, o som e a brasa vêm antes do dano. Esquive com Alt esquerdo (gasta fôlego).\n\nQuebre as partes: sem o chifre, o jato encurta; a cauda só se corta com lâmina, e sem ela a varrida encurta.\n\nGolpes na cabeça se acumulam e o derrubam; no tombo, bata à vontade. Se ele começar a superaquecer, um golpe na cabeça o interrompe.");
        guia(add, "covil_isca", "Depois da caçada",
                "A carcaça vai para a bancada de dissecação: dela saem glândula, escamas e óleo.\n\nDois óleos no triturador fazem a isca; usada no covil, ela chama o Caldrax para a revanche. Sem isca, ele volta sozinho alguns dias depois.");
        guia(add, "montagem", "Montagem e ajuste",
                "A montadora junta peças numa arma: cabeça, chassi e empunhadura. A cabeça decide o golpe: lâmina corta a cauda, martelo derruba.\n\nA bancada de ajuste põe reforços nos encaixes do equipamento: óleo engraxa, escama forra, placa rebita.");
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
        add.accept("vaporescama.classe.cacador.foco", "Focus: the fight. More damage to parts, faster stagger, dodge that recovers sooner and costs less stamina.");
        add.accept("vaporescama.classe.engenheiro", "Engineer");
        add.accept("vaporescama.classe.engenheiro.foco", "Focus: the machines you place. Machines that hold more pressure, a crusher that uses less steam, pressure in numbers.");
        add.accept("vaporescama.perk.dano_parte", "Part damage +%s");
        add.accept("vaporescama.perk.tombo_extra", "Head stagger +%s");
        add.accept("vaporescama.perk.recarga_esquiva", "Dodge cooldown −%s");
        add.accept("vaporescama.perk.folego_esquiva", "Stamina per dodge −%s");
        add.accept("vaporescama.perk.pressao_extra", "Your machines' pressure +%s");
        add.accept("vaporescama.perk.economia_vapor", "Your crusher's steam −%s");
        add.accept("vaporescama.perk.manometro_exato", "Pressure in numbers on your machines%s");
        add.accept("vaporescama.perk.retorno", "%s: %s (%s)");
        add.accept("vaporescama.descoberta", "Discovery: %s +%s XP");
        add.accept("vaporescama.descoberta.parcial", "Discovery: %s +%s XP (%s of %s)");
        add.accept("vaporescama.descoberta.parte", "%s of the %s");
        add.accept("vaporescama.descoberta.reforco", "%s on %s");
        add.accept("vaporescama.descoberta.covil.covil_caldrax", "Caldrax Lair");
        add.accept("vaporescama.parte.chifre", "Horn");
        add.accept("vaporescama.parte.cauda", "Tail");
        add.accept("vaporescama.parte.caldeira", "Boiler");
        add.accept("vaporescama.parte.carapaca", "Carapace");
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
                "This journal keeps what you discover. Everything you do for the first time (a machine placed, a part broken, a lair found) gives XP, and XP raises your level, up to 10.\n\nIn the Class tab you choose your main class, once and for all; later, a secondary one.\n\nTo begin: look for steam vents on the surface. The Caldrax lives under them. The first time you defeat it, it leaves pressure glands, and without a gland there is no boiler.\n\nNot sure what a drop is for? Hover over it: the tooltip says where it is used.");
        guia(add, "caldeira", "The boiler",
                "The boiler burns fuel and fills the network with steam. Pressure rises while it is hot; past the burst point, it explodes.\n\nPut a valve on the network before lighting it: the valve releases the excess. The gauge shows the pressure.");
        guia(add, "rede_vapor", "The steam network",
                "Pipes join boiler and machines into one network, with one pressure.\n\nEach machine works in a range: below the minimum it stops; above the maximum it leaks steam and uses more; at the burst point, it breaks. The tank adds volume to the network.");
        guia(add, "triturador", "The crusher",
                "The crusher turns raw ore into two dusts, and dust smelts into an ingot.\n\nIt also makes bait: two Caldrax oils become a bait that calls the Caldrax back to its lair.");
        guia(add, "luta", "Fighting the Caldrax",
                "Every Caldrax attack has a warning: pose, sound and embers come before the damage. Dodge with left Alt (it costs breath).\n\nBreak its parts: without the horn, the jet gets shorter; the tail can only be cut with a blade, and without it the sweep gets shorter.\n\nHits to the head add up and knock it down; while it is staggered, hit freely. If it starts to overheat, a hit to the head stops it.");
        guia(add, "covil_isca", "After the hunt",
                "The carcass goes to the dissection bench: it yields a gland, scales and oil.\n\nTwo oils in the crusher make bait; used in the lair, it calls the Caldrax for a rematch. Without bait, it comes back by itself a few days later.");
        guia(add, "montagem", "Assembly and tuning",
                "The assembler joins parts into a weapon: head, frame and grip. The head decides the blow: a blade cuts the tail, a hammer knocks down.\n\nThe tuning bench puts reinforcements in the equipment's slots: oil greases, scale lines, plate rivets.");
    }

    private static void guia(BiConsumer<String, String> add, String id, String titulo, String texto) {
        add.accept("vaporescama.diario.guia." + id + ".titulo", titulo);
        add.accept("vaporescama.diario.guia." + id + ".texto", texto);
    }
}
