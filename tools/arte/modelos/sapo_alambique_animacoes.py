"""Fonte das animações do sapo-alambique (PLAN-0028). Gera sapo_alambique.animation.json.

    uv run modelos/sapo_alambique_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/sapo_alambique.animation.json

Durações batem com data/vaporescama/monstro/sapo_alambique.json (DadosMonstroTest). Anda aos pulinhos. O aviso do cuspe
(0,9 s) incha o papo e faz o alambique tremer: é ele que se lê, e é ele que não se deve quebrar.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ANIMACOES = {
    "idle": anim(2.0, {
        "cabeca": {"rotation": k((0, Z), (1.0, (-4, 0, 0)), (2.0, Z))},
        "alambique": {"position": k((0, Z), (0.5, (0, 0.2, 0)), (1.0, Z), (1.5, (0, 0.2, 0)), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.6, {
        "corpo": {"position": k((0, Z), (0.2, (0, 2, -1)), (0.4, Z), (0.6, Z)), "rotation": k((0, Z), (0.2, (-10, 0, 0)), (0.4, Z), (0.6, Z))},
        "coxa_esq": {"rotation": k((0, Z), (0.2, (40, 0, 0)), (0.4, Z), (0.6, Z))},
        "coxa_dir": {"rotation": k((0, Z), (0.2, (40, 0, 0)), (0.4, Z), (0.6, Z))},
    }, loop=True),

    # Cuspe (aviso 0,9 s): ergue a cabeça e incha o papo; o alambique treme e ferve. Golpe de 0,2 s: abre a boca à frente.
    "telegraph.cuspe": anim(0.9, {
        "cabeca": {"rotation": segura(0.9, (0, Z), (0.4, (-20, 0, 0)))},
        "corpo": {"scale": segura(0.9, (0, (1, 1, 1)), (0.6, (1.05, 1.08, 1.05)))},
        "alambique": {"position": k((0, Z), (0.15, (0.3, 0, 0)), (0.3, (-0.3, 0, 0)), (0.45, (0.3, 0.2, 0)), (0.6, (-0.3, 0.2, 0)), (0.75, (0.3, 0.3, 0)), (0.9, (0, 0.3, 0)))},
    }),
    "attack.cuspe": anim(0.2, {
        "cabeca": {"rotation": k((0, (-20, 0, 0)), (0.07, (8, 0, 0)), (0.2, (8, 0, 0)))},
        "corpo": {"scale": k((0, (1.05, 1.08, 1.05)), (0.07, (1, 1, 1)), (0.2, (1, 1, 1)))},
        "alambique": {"position": k((0, (0, 0.3, 0)), (0.2, Z))},
    }),
    "recover.cuspe": anim(1.1, {
        "cabeca": {"rotation": k((0, (8, 0, 0)), (1.1, Z))},
    }),

    # Cabeçada (aviso 0,5 s): abaixa e recua; golpe de 0,15 s para a frente.
    "telegraph.cabecada": anim(0.5, {
        "cabeca": {"rotation": segura(0.5, (0, Z), (0.2, (15, 0, 0)))},
        "corpo": {"position": segura(0.5, (0, Z), (0.2, (0, -0.5, 2)))},
    }),
    "attack.cabecada": anim(0.15, {
        "cabeca": {"rotation": k((0, (15, 0, 0)), (0.15, (15, 0, 0)))},
        "corpo": {"position": k((0, (0, -0.5, 2)), (0.07, (0, 0.5, -3)), (0.15, (0, 0.5, -3)))},
    }),
    "recover.cabecada": anim(0.7, {
        "cabeca": {"rotation": k((0, (15, 0, 0)), (0.7, Z))},
        "corpo": {"position": k((0, (0, 0.5, -3)), (0.7, Z))},
    }),

    "break.alambique": anim(0.5, {
        "corpo": {"position": k((0, Z), (0.1, (0, -1, 0)), (0.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.1, (-20, 0, 0)), (0.5, Z))},
    }),
    # Morte (1 s, segura): vira de barriga para cima.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.6, (0, 12, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "sapo_alambique", ANIMACOES)
