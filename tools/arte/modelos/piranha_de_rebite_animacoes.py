"""Fonte das animações da piranha de rebite (PLAN-0029). Gera piranha_de_rebite.animation.json.

    uv run modelos/piranha_de_rebite_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/piranha_de_rebite.animation.json

Durações batem com data/vaporescama/monstro/piranha_de_rebite.json (DadosMonstroTest). A locomoção (`walk`) é o nado:
a cauda bate de lado. O aviso da mordida (0,5 s) escancara a mandíbula de serra; o da investida (0,6 s) encolhe o corpo
para trás e curva a cauda, como uma mola.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ANIMACOES = {
    "idle": anim(2.0, {
        "cauda": {"rotation": k((0, Z), (0.5, (0, 15, 0)), (1.5, (0, -15, 0)), (2.0, Z))},
        "nadadeira_esq": {"rotation": k((0, Z), (1.0, (0, 0, -15)), (2.0, Z))},
        "nadadeira_dir": {"rotation": k((0, Z), (1.0, (0, 0, 15)), (2.0, Z))},
        "mandibula": {"rotation": k((0, Z), (1.0, (6, 0, 0)), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.5, {
        "cauda": {"rotation": k((0, (0, 30, 0)), (0.25, (0, -30, 0)), (0.5, (0, 30, 0)))},
        "corpo": {"rotation": k((0, (0, -5, 0)), (0.25, (0, 5, 0)), (0.5, (0, -5, 0)))},
    }, loop=True),

    # Mordida (aviso 0,5 s): escancara a mandíbula; golpe de 0,15 s fecha de uma vez.
    "telegraph.mordida": anim(0.5, {
        "mandibula": {"rotation": segura(0.5, (0, Z), (0.3, (40, 0, 0)))},
        "cabeca": {"rotation": segura(0.5, (0, Z), (0.3, (-10, 0, 0)))},
    }),
    "attack.mordida": anim(0.15, {
        "mandibula": {"rotation": k((0, (40, 0, 0)), (0.05, Z), (0.15, Z))},
        "cabeca": {"rotation": k((0, (-10, 0, 0)), (0.05, (5, 0, 0)), (0.15, (5, 0, 0)))},
        "corpo": {"position": k((0, Z), (0.05, (0, 0, -1.5)), (0.15, (0, 0, -1.5)))},
    }),
    "recover.mordida": anim(0.5, {
        "cabeca": {"rotation": k((0, (5, 0, 0)), (0.5, Z))},
        "corpo": {"position": k((0, (0, 0, -1.5)), (0.5, Z))},
    }),

    # Investida (aviso 0,6 s): o corpo recua e a cauda curva; golpe de 0,15 s dispara para a frente.
    "telegraph.investida": anim(0.6, {
        "corpo": {"position": segura(0.6, (0, Z), (0.4, (0, 0, 2)))},
        "cauda": {"rotation": segura(0.6, (0, Z), (0.4, (0, 45, 0)))},
        "mandibula": {"rotation": segura(0.6, (0, Z), (0.4, (20, 0, 0)))},
    }),
    "attack.investida": anim(0.15, {
        "corpo": {"position": k((0, (0, 0, 2)), (0.07, (0, 0, -4)), (0.15, (0, 0, -4)))},
        "cauda": {"rotation": k((0, (0, 45, 0)), (0.07, (0, -30, 0)), (0.15, Z))},
        "mandibula": {"rotation": k((0, (20, 0, 0)), (0.07, Z), (0.15, Z))},
    }),
    "recover.investida": anim(0.7, {
        "corpo": {"position": k((0, (0, 0, -4)), (0.7, Z))},
    }),

    # Morte (1 s, segura): vira de barriga para cima e afunda um pouco.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.5, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.5, (0, 6, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "piranha_de_rebite", ANIMACOES)
