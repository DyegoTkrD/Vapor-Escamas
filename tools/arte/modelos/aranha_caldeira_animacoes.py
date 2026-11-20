"""Fonte das animações da Aranha-caldeira (PLAN-0024). Gera aranha_caldeira.animation.json.

    uv run modelos/aranha_caldeira_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/aranha_caldeira.animation.json

Durações batem com data/vaporescama/monstro/aranha_caldeira.json (DadosMonstroTest). Cada telegraph é uma pose
segurada que se lê pela silhueta (Estilo Visual):
- estocada: as duas pernas dianteiras erguidas acima da cabeça;
- varrida: corpo baixo e pernas abertas;
- teia: o abdômen sobe e os carretéis giram;
- bote: agachada, as traseiras comprimidas;
- sobrepressão: pernas fincadas, abdômen baixo, a válvula incha e a fornalha cresce.
No tombo (stagger) o abdômen cai para trás e a válvula fica baixa, ao alcance (AranhaCaldeira.posicionarPartes).
Rotação X positiva abaixa a frente do osso; no abdômen (que vai para trás do pivô), X positivo ergue o fundo.
Y e Z no sentido do formato Bedrock (geo._rot_bedrock): um Z positivo no osso do lado direito (-X) ergue a ponta da
perna; o lado esquerdo (+X) recebe o espelho. Até a rodada de jogo 1 os sinais de Y e Z estavam todos trocados.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

DIANTEIRAS = ("perna_de", "perna_dd")
TRASEIRAS = ("perna_te", "perna_td")
UM = (1, 1, 1)


def pernas(nomes, canal, *pares, espelha_y=True):
    """O mesmo canal em vários grupos; Y e Z espelhados no lado esquerdo (…e)."""
    saida = {}
    for n in nomes:
        esquerda = n.endswith("e")
        ps = [(t, (v[0], -v[1] if esquerda and espelha_y else v[1], -v[2] if esquerda else v[2])) for t, v in pares]
        saida[n] = {canal: k(*ps)}
    return saida


def juntar(*dicts):
    saida = {}
    for d in dicts:
        for osso, canais in d.items():
            saida.setdefault(osso, {}).update(canais)
    return saida


ANIMACOES = {
    # Parado (3 s): a caldeira respira, o corpo sobe e desce pouco, a válvula vibra.
    "idle": anim(3.0, {
        "abdomen": {"rotation": k((0, Z), (1.5, (3, 0, 0)), (3.0, Z))},
        "corpo": {"position": k((0, Z), (1.5, (0, -0.5, 0)), (3.0, Z))},
        "fornalha": {"scale": k((0, UM), (1.5, (1.1, 1.1, 1.1)), (3.0, UM))},
    }, loop=True),
    # Anda (0,8 s): pernas alternadas em Y, o corpo balança de lado.
    "walk": anim(0.8, juntar(
        pernas(("perna_de", "perna_td"), "rotation", (0, (0, 12, 0)), (0.2, (-8, 0, 0)), (0.4, (0, -12, 0)), (0.8, (0, 12, 0))),
        pernas(("perna_dd", "perna_te"), "rotation", (0, (0, -12, 0)), (0.4, (0, 12, 0)), (0.6, (-8, 0, 0)), (0.8, (0, -12, 0))),
        {"raiz": {"position": k((0, Z), (0.2, (0, 0.8, 0)), (0.4, Z), (0.6, (0, 0.8, 0)), (0.8, Z))},
         "abdomen": {"rotation": k((0, (0, -3, 0)), (0.4, (0, 3, 0)), (0.8, (0, -3, 0)))}}), loop=True),

    # Estocada (aviso 0,9 s): ergue as duas dianteiras acima da cabeça; desce em 0,4 s.
    "telegraph.estocada": anim(0.9, juntar(
        pernas(DIANTEIRAS, "rotation", (0, Z), (0.3, (-110, 0, -15)), (0.9, (-110, 0, -15))),
        {"corpo": {"rotation": segura(0.9, (0, Z), (0.3, (-12, 0, 0)))},
         "raiz": {"position": segura(0.9, (0, Z), (0.3, (0, 2, 2)))}})),
    "attack.estocada": anim(0.4, juntar(
        pernas(DIANTEIRAS, "rotation", (0, (-110, 0, -15)), (0.1, (25, 0, 0)), (0.4, (25, 0, 0))),
        {"corpo": {"rotation": k((0, (-12, 0, 0)), (0.1, (10, 0, 0)), (0.4, (10, 0, 0)))},
         "raiz": {"position": k((0, (0, 2, 2)), (0.1, (0, 0, -4)), (0.4, (0, 0, -4)))}})),
    "recover.estocada": anim(1.1, juntar(
        pernas(DIANTEIRAS, "rotation", (0, (25, 0, 0)), (1.1, Z)),
        {"corpo": {"rotation": k((0, (10, 0, 0)), (1.1, Z))},
         "raiz": {"position": k((0, (0, 0, -4)), (1.1, Z))}})),

    # Varrida (aviso 1 s): abaixa o corpo e abre as pernas; gira o corpo inteiro de um lado ao outro em 0,4 s.
    "telegraph.varrida": anim(1.0, juntar(
        pernas(DIANTEIRAS, "rotation", (0, Z), (0.35, (0, -25, 20)), (1.0, (0, -25, 20))),
        pernas(TRASEIRAS, "rotation", (0, Z), (0.35, (0, 25, 20)), (1.0, (0, 25, 20))),
        {"raiz": {"position": segura(1.0, (0, Z), (0.35, (0, -4, 0))), "rotation": segura(1.0, (0, Z), (0.35, (0, 35, 0)))}})),
    "attack.varrida": anim(0.4, juntar(
        pernas(DIANTEIRAS, "rotation", (0, (0, -25, 20)), (0.4, (0, -25, 20))),
        pernas(TRASEIRAS, "rotation", (0, (0, 25, 20)), (0.4, (0, 25, 20))),
        {"raiz": {"position": k((0, (0, -4, 0)), (0.4, (0, -4, 0))),
                  "rotation": k((0, (0, 35, 0)), (0.2, (0, -80, 0)), (0.4, (0, -90, 0)))}})),
    "recover.varrida": anim(1.1, juntar(
        pernas(DIANTEIRAS, "rotation", (0, (0, -25, 20)), (1.1, Z)),
        pernas(TRASEIRAS, "rotation", (0, (0, 25, 20)), (1.1, Z)),
        {"raiz": {"position": k((0, (0, -4, 0)), (1.1, Z)), "rotation": k((0, (0, -90, 0)), (1.1, Z))}})),

    # Teia (aviso 1,2 s): o abdômen sobe apontando os carretéis, que rangem girando; dispara em 0,5 s.
    "telegraph.teia": anim(1.2, {
        "abdomen": {"rotation": segura(1.2, (0, Z), (0.4, (35, 0, 0)))},
        "carreteis": {"rotation": k((0, Z), (0.6, (180, 0, 0)), (1.2, (360, 0, 0)))},
        "corpo": {"rotation": segura(1.2, (0, Z), (0.4, (12, 0, 0)))},
    }),
    "attack.teia": anim(0.5, {
        "abdomen": {"rotation": k((0, (35, 0, 0)), (0.1, (50, 0, 0)), (0.5, (45, 0, 0)))},
        "carreteis": {"rotation": k((0, Z), (0.5, (720, 0, 0)))},
        "corpo": {"rotation": k((0, (12, 0, 0)), (0.5, (12, 0, 0)))},
    }),
    "recover.teia": anim(1.3, {
        "abdomen": {"rotation": k((0, (45, 0, 0)), (1.3, Z))},
        "corpo": {"rotation": k((0, (12, 0, 0)), (1.3, Z))},
    }),

    # Bote (aviso 1,3 s): agacha, as traseiras comprimem; salta e cai em 0,7 s (o servidor move o corpo).
    "telegraph.bote": anim(1.3, juntar(
        pernas(TRASEIRAS, "rotation", (0, Z), (0.5, (25, 0, 35)), (1.3, (25, 0, 35))),
        pernas(DIANTEIRAS, "rotation", (0, Z), (0.5, (0, 0, 15)), (1.3, (0, 0, 15))),
        {"raiz": {"position": segura(1.3, (0, Z), (0.5, (0, -6, 2)))},
         "corpo": {"rotation": segura(1.3, (0, Z), (0.5, (-15, 0, 0)))}})),
    "attack.bote": anim(0.7, juntar(
        pernas(TRASEIRAS, "rotation", (0, (25, 0, 35)), (0.1, (-30, 0, -10)), (0.55, (-20, 0, 0)), (0.7, (0, 0, 20))),
        pernas(DIANTEIRAS, "rotation", (0, (0, 0, 15)), (0.1, (-40, 0, 0)), (0.55, (-30, 0, 0)), (0.7, (10, 0, 20))),
        {"raiz": {"position": k((0, (0, -6, 2)), (0.1, (0, 2, 0)), (0.6, (0, 0, 0)), (0.7, (0, -4, 0)))},
         "corpo": {"rotation": k((0, (-15, 0, 0)), (0.1, (-20, 0, 0)), (0.6, (10, 0, 0)), (0.7, (10, 0, 0)))}})),
    "recover.bote": anim(1.5, juntar(
        pernas(TRASEIRAS, "rotation", (0, (0, 0, 20)), (1.5, Z)),
        pernas(DIANTEIRAS, "rotation", (0, (10, 0, 20)), (1.5, Z)),
        {"raiz": {"position": k((0, (0, -4, 0)), (1.5, Z))},
         "corpo": {"rotation": k((0, (10, 0, 0)), (1.5, Z))}})),

    # Sobrepressão (aviso 2 s): finca as pernas, baixa o abdômen; a válvula incha e apita, a fornalha cresce. Descarga em 0,3 s.
    "telegraph.sobrepressao": anim(2.0, juntar(
        pernas(DIANTEIRAS + TRASEIRAS, "rotation", (0, Z), (0.4, (0, 0, 25)), (2.0, (0, 0, 25))),
        {"raiz": {"position": segura(2.0, (0, Z), (0.4, (0, -5, 0)))},
         "abdomen": {"rotation": k((0, Z), (0.4, (-20, 0, 0)), (1.0, (-18, 0, -2)), (1.5, (-20, 0, 2)), (2.0, (-20, 0, 0)))},
         "valvula": {"scale": k((0, UM), (0.8, (1.3, 1.3, 1.3)), (1.4, (1.5, 1.5, 1.5)), (2.0, (1.6, 1.6, 1.6)))},
         "fornalha": {"scale": k((0, UM), (2.0, (1.6, 1.6, 1.6)))}})),
    "attack.sobrepressao": anim(0.3, juntar(
        pernas(DIANTEIRAS + TRASEIRAS, "rotation", (0, (0, 0, 25)), (0.3, (0, 0, 35))),
        {"raiz": {"position": k((0, (0, -5, 0)), (0.1, (0, -2, 0)), (0.3, (0, -6, 0)))},
         "abdomen": {"rotation": k((0, (-20, 0, 0)), (0.1, (10, 0, 0)), (0.3, (-20, 0, 0))),
                     "scale": k((0, UM), (0.1, (1.1, 1.1, 1.1)), (0.3, UM))},
         "valvula": {"scale": k((0, (1.6, 1.6, 1.6)), (0.3, UM))},
         "fornalha": {"scale": k((0, (1.6, 1.6, 1.6)), (0.3, UM))}})),

    # Tombo (3 s, o tombo_duracao): o corpo desaba e o abdômen cai para trás, com a válvula baixa.
    "stagger": anim(3.0, juntar(
        pernas(DIANTEIRAS + TRASEIRAS, "rotation", (0, Z), (0.3, (0, 0, 30)), (2.5, (0, 0, 30)), (3.0, Z)),
        {"raiz": {"position": k((0, Z), (0.3, (0, -9, 0)), (2.5, (0, -9, 0)), (3.0, Z))},
         "abdomen": {"rotation": k((0, Z), (0.3, (-30, 0, 0)), (2.5, (-30, 0, 0)), (3.0, Z))},
         "cabeca": {"rotation": k((0, Z), (0.3, (20, 0, 0)), (1.2, (20, -10, 0)), (2.0, (20, 10, 0)), (2.5, (20, 0, 0)), (3.0, Z))}})),

    **{f"break.{g}": anim(0.5, juntar(
        pernas((g,), "rotation", (0, Z), (0.1, (0, 0, 40)), (0.5, Z)),
        {"raiz": {"rotation": k((0, Z), (0.1, (0, 0, -8 if g.endswith("e") else 8)), (0.5, Z))}}))
       for g in DIANTEIRAS + TRASEIRAS},
    "break.valvula": anim(0.5, {
        "abdomen": {"rotation": k((0, Z), (0.1, (-15, 0, 0)), (0.5, Z))},
        "fornalha": {"scale": k((0, UM), (0.1, (1.8, 1.8, 1.8)), (0.5, UM))},
    }),
    # Morte (2 s, segura): as pernas se recolhem para baixo do corpo e ela assenta.
    "death": anim(2.0, juntar(
        pernas(DIANTEIRAS + TRASEIRAS, "rotation", (0, Z), (1.2, (0, 0, -55)), (2.0, (0, 0, -55))),
        {"raiz": {"position": segura(2.0, (0, Z), (1.2, (0, -12, 0)))},
         "abdomen": {"rotation": segura(2.0, (0, Z), (1.4, (-12, 0, -6)))},
         "fornalha": {"scale": segura(2.0, (0, UM), (1.6, (0.5, 0.5, 0.5)))}}), loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "aranha_caldeira", ANIMACOES)
