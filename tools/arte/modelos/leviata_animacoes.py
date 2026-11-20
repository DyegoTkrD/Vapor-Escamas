"""Fonte das animações da Leviatã de rio (PLAN-0034). Gera leviata.animation.json.

    uv run modelos/leviata_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/leviata.animation.json

Durações batem com data/vaporescama/monstro/leviata.json (DadosMonstroTest). A curva do corpo pela trilha é do
renderizador e soma por cima destas (Leviata.curvas); aqui só a onda do nado e as poses. Cada telegraph se lê pela
silhueta ou pelo que se vê em volta (Estilo Visual):
- bote: ergue o pescoço e recua a cabeça;
- chicote: a cauda sobe da água para o lado;
- jato: a bolsa infla e a boca abre;
- mergulho: afunda (no jogo ela fica invisível; o aviso são as bolhas que correm até a beira);
- nuvem de gás: a bolsa infla mais e treme, a boca fechada.
Rotação X positiva abaixa a frente do osso (e ergue o que fica atrás do pivô, como a cauda); negativa ergue a frente. Y no sentido do formato Bedrock (geo._rot_bedrock).
"""
import math
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

CORPO = [f"corpo{i}" for i in range(1, 6)]
UM = (1, 1, 1)


def onda(periodo, amplitude, passos=8):
    """Rotação em Y de cada segmento: seno com fase atrasada um quinto de volta por segmento (o nado)."""
    ossos = {}
    for i, s in enumerate(CORPO):
        quadros = [(periodo * q / passos, (0, amplitude * math.sin(2 * math.pi * (q / passos - i / 5)), 0)) for q in range(passos + 1)]
        ossos[s] = {"rotation": k(*quadros)}
    return ossos


def bolsa(fim, cheia, treme=False):
    """A bolsa enche até `cheia` e segura até `fim`; tremendo, alterna 5% nos últimos quadros."""
    pares = [(0, UM), (fim * 0.6, (cheia,) * 3)]
    if treme:
        pares += [(fim * 0.75, (cheia * 1.05,) * 3), (fim * 0.85, (cheia,) * 3), (fim * 0.95, (cheia * 1.05,) * 3)]
    return {"scale": segura(fim, *pares)}


ANIMACOES = {
    # Parado (2,5 s): o corpo ondula pouco, a cabeça boia.
    "idle": anim(2.5, {**onda(2.5, 6), "cabeca": {"position": k((0, Z), (1.25, (0, -1, 0)), (2.5, Z))}}, loop=True),
    # Nadando (1,2 s): a onda corre da cabeça para a cauda.
    "walk": anim(1.2, onda(1.2, 18), loop=True),

    # Bote (aviso 1,1 s): ergue o pescoço e recua; golpe de 0,4 s lança a cabeça; recuperação de 1,5 s com a cabeça no chão.
    "telegraph.bote": anim(1.1, {
        "cabeca": {"rotation": segura(1.1, (0, Z), (0.6, (-30, 0, 0))), "position": segura(1.1, (0, Z), (0.6, (0, 6, 8)))},
        "corpo1": {"rotation": segura(1.1, (0, Z), (0.6, (-15, 0, 0)))},
    }),
    "attack.bote": anim(0.4, {
        "cabeca": {"rotation": k((0, (-30, 0, 0)), (0.15, (12, 0, 0)), (0.4, (12, 0, 0))),
                   "position": k((0, (0, 6, 8)), (0.15, (0, -2, -6)), (0.4, (0, -2, -6)))},
        "mandibula": {"rotation": k((0, Z), (0.1, (35, 0, 0)), (0.25, Z), (0.4, Z))},
        "corpo1": {"rotation": k((0, (-15, 0, 0)), (0.15, Z), (0.4, Z))},
    }),
    "recover.bote": anim(1.5, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (1.2, (12, 0, 0)), (1.5, Z)), "position": k((0, (0, -2, -6)), (1.5, Z))},
    }),

    # Chicote (aviso 0,9 s): a cauda sobe da água para o lado; golpe de 0,4 s varre; recuperação de 1,1 s.
    "telegraph.chicote": anim(0.9, {
        "corpo3": {"rotation": segura(0.9, (0, Z), (0.5, (0, 30, 0)))},
        "corpo4": {"rotation": segura(0.9, (0, Z), (0.5, (20, 40, 0)))},
        "corpo5": {"rotation": segura(0.9, (0, Z), (0.5, (35, 40, 0)))},
        "cauda": {"rotation": segura(0.9, (0, Z), (0.5, (20, 0, 0)))},
    }),
    "attack.chicote": anim(0.4, {
        "corpo3": {"rotation": k((0, (0, 30, 0)), (0.2, (0, -30, 0)), (0.4, (0, -30, 0)))},
        "corpo4": {"rotation": k((0, (20, 40, 0)), (0.2, (0, -45, 0)), (0.4, (0, -45, 0)))},
        "corpo5": {"rotation": k((0, (35, 40, 0)), (0.2, (0, -50, 0)), (0.4, (0, -50, 0)))},
    }),
    "recover.chicote": anim(1.1, {
        "corpo3": {"rotation": k((0, (0, -30, 0)), (1.1, Z))},
        "corpo4": {"rotation": k((0, (0, -45, 0)), (1.1, Z))},
        "corpo5": {"rotation": k((0, (0, -50, 0)), (1.1, Z))},
    }),

    # Jato (aviso 1,3 s): a bolsa infla e a boca abre; golpe de 0,5 s esvazia a bolsa; recuperação de 1,2 s.
    "telegraph.jato": anim(1.3, {
        "bolsa_de_gas": bolsa(1.3, 1.6),
        "mandibula": {"rotation": segura(1.3, (0, Z), (0.8, (30, 0, 0)))},
        "cabeca": {"rotation": segura(1.3, (0, Z), (0.8, (-10, 0, 0)))},
    }),
    "attack.jato": anim(0.5, {
        "bolsa_de_gas": {"scale": k((0, (1.6,) * 3), (0.5, UM))},
        "mandibula": {"rotation": k((0, (30, 0, 0)), (0.5, (30, 0, 0)))},
        "cabeca": {"rotation": k((0, (-10, 0, 0)), (0.5, (-10, 0, 0)))},
    }),
    "recover.jato": anim(1.2, {
        "mandibula": {"rotation": k((0, (30, 0, 0)), (0.6, Z), (1.2, Z))},
        "cabeca": {"rotation": k((0, (-10, 0, 0)), (1.2, Z))},
    }),

    # Mergulho (aviso 2 s): afunda; golpe de 0,5 s sai com a cabeça erguida e cai na praia; recuperação de 2 s no chão.
    "telegraph.mergulho": anim(2.0, {
        "raiz": {"position": segura(2.0, (0, Z), (0.6, (0, -40, 0)))},
    }),
    "attack.mergulho": anim(0.5, {
        "raiz": {"position": k((0, (0, -24, 0)), (0.2, Z), (0.5, Z))},
        "cabeca": {"rotation": k((0, (-35, 0, 0)), (0.25, (-35, 0, 0)), (0.5, (12, 0, 0)))},
        "mandibula": {"rotation": k((0, (35, 0, 0)), (0.35, (35, 0, 0)), (0.5, Z))},
    }),
    "recover.mergulho": anim(2.0, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (1.6, (12, 0, 0)), (2.0, Z))},
    }),

    # Nuvem de gás (aviso 1,5 s): a bolsa incha mais e treme, a boca fechada; golpe de 0,3 s esvazia; recuperação de 1 s.
    "telegraph.nuvem_de_gas": anim(1.5, {
        "bolsa_de_gas": bolsa(1.5, 1.8, treme=True),
        "cabeca": {"rotation": segura(1.5, (0, Z), (0.9, (-15, 0, 0)))},
    }),
    "attack.nuvem_de_gas": anim(0.3, {
        "bolsa_de_gas": {"scale": k((0, (1.8,) * 3), (0.3, (0.8,) * 3))},
        "mandibula": {"rotation": k((0, Z), (0.1, (20, 0, 0)), (0.3, (20, 0, 0)))},
    }),
    "recover.nuvem_de_gas": anim(1.0, {
        "bolsa_de_gas": {"scale": k((0, (0.8,) * 3), (1.0, UM))},
        "mandibula": {"rotation": k((0, (20, 0, 0)), (0.5, Z), (1.0, Z))},
        "cabeca": {"rotation": k((0, (-15, 0, 0)), (1.0, Z))},
    }),

    # Partes quebradas (0,5 s): a cabeça sacode.
    "break.barbatana": anim(0.5, {"cabeca": {"rotation": k((0, Z), (0.1, (0, 0, 15)), (0.25, (0, 0, -10)), (0.5, Z))}}),
    "break.bolsa_de_gas": anim(0.5, {"cabeca": {"rotation": k((0, Z), (0.1, (-25, 0, 0)), (0.3, (10, 0, 0)), (0.5, Z))}}),

    # Morte (2 s, segura): rola de lado, o corpo amolece.
    "death": anim(2.0, {
        "raiz": {"rotation": segura(2.0, (0, Z), (1.0, (0, 0, 90))), "position": segura(2.0, (0, Z), (1.0, (0, 6, 0)))},
        **{s: {"rotation": segura(2.0, (0, Z), (1.2, (0, 8, 0)))} for s in CORPO},
        "mandibula": {"rotation": segura(2.0, (0, Z), (1.0, (25, 0, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "leviata", ANIMACOES)
