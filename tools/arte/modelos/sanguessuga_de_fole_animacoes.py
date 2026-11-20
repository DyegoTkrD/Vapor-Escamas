"""Fonte das animações da sanguessuga de fole (PLAN-0029). Gera sanguessuga_de_fole.animation.json.

    uv run modelos/sanguessuga_de_fole_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/sanguessuga_de_fole.animation.json

Durações batem com data/vaporescama/monstro/sanguessuga_de_fole.json (DadosMonstroTest). O nado (`walk`) é a ondulação
de cima para baixo da sanguessuga. O aviso da ventosa (0,7 s) enche o fole, que incha bem à vista, e abre a ventosa; no
golpe o fole esvazia de uma vez (o ar que ela tira).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

UM = (1, 1, 1)

ANIMACOES = {
    "idle": anim(2.0, {
        "fole": {"scale": k((0, UM), (1.0, (1.1, 1.2, 1.05)), (2.0, UM))},
        "cauda": {"rotation": k((0, Z), (1.0, (8, 0, 0)), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.8, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (0.4, (-12, 0, 0)), (0.8, (12, 0, 0)))},
        "cauda": {"rotation": k((0, (-15, 0, 0)), (0.4, (15, 0, 0)), (0.8, (-15, 0, 0)))},
        "corpo": {"position": k((0, Z), (0.2, (0, 0.5, 0)), (0.6, (0, -0.5, 0)), (0.8, Z))},
    }, loop=True),

    # Ventosa (aviso 0,7 s): o fole enche e a ventosa se abre; golpe de 0,15 s gruda e o fole esvazia.
    "telegraph.ventosa": anim(0.7, {
        "fole": {"scale": segura(0.7, (0, UM), (0.55, (1.4, 1.8, 1.3)))},
        "cabeca": {"rotation": segura(0.7, (0, Z), (0.4, (-15, 0, 0))), "scale": segura(0.7, (0, UM), (0.4, (1.3, 1.3, 1)))},
    }),
    "attack.ventosa": anim(0.15, {
        "fole": {"scale": k((0, (1.4, 1.8, 1.3)), (0.1, (0.8, 0.6, 0.9)), (0.15, (0.8, 0.6, 0.9)))},
        "cabeca": {"rotation": k((0, (-15, 0, 0)), (0.05, (5, 0, 0)), (0.15, (5, 0, 0))), "scale": k((0, (1.3, 1.3, 1)), (0.15, (1.3, 1.3, 1))),
                   "position": k((0, Z), (0.05, (0, 0, -2)), (0.15, (0, 0, -2)))},
    }),
    "recover.ventosa": anim(0.8, {
        "fole": {"scale": k((0, (0.8, 0.6, 0.9)), (0.8, UM))},
        "cabeca": {"rotation": k((0, (5, 0, 0)), (0.8, Z)), "scale": k((0, (1.3, 1.3, 1)), (0.8, UM)), "position": k((0, (0, 0, -2)), (0.8, Z))},
    }),

    # Mordida (aviso 0,5 s): recolhe a cabeça; golpe de 0,15 s.
    "telegraph.mordida": anim(0.5, {
        "cabeca": {"position": segura(0.5, (0, Z), (0.3, (0, 0, 1.5))), "rotation": segura(0.5, (0, Z), (0.3, (10, 0, 0)))},
    }),
    "attack.mordida": anim(0.15, {
        "cabeca": {"position": k((0, (0, 0, 1.5)), (0.05, (0, 0, -2)), (0.15, (0, 0, -2))), "rotation": k((0, (10, 0, 0)), (0.05, Z), (0.15, Z))},
    }),
    "recover.mordida": anim(0.5, {
        "cabeca": {"position": k((0, (0, 0, -2)), (0.5, Z))},
    }),

    # Morte (1 s, segura): o fole murcha e ela vira.
    "death": anim(1.0, {
        "fole": {"scale": segura(1.0, (0, UM), (0.5, (0.9, 0.3, 0.9)))},
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.6, (0, 5, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "sanguessuga_de_fole", ANIMACOES)
