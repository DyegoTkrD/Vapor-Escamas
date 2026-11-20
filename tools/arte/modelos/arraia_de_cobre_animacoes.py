"""Fonte das animações da arraia de cobre (PLAN-0037). Gera arraia_de_cobre.animation.json.

    uv run modelos/arraia_de_cobre_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/arraia_de_cobre.animation.json

`idle` e `walk` são o fundo (Montaria.registerControllers; `walk` é o nado); `atordoada` é disparada quando um golpe
derruba o piloto. As asas ondulam em Z; a hélice gira em Z (eixo da cauda).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k

ANIMACOES = {
    # Parada (2 s): as asas ondulam devagar e a hélice gira em marcha lenta.
    "idle": anim(2.0, {
        "asa_esq": {"rotation": k((0, Z), (1.0, (0, 0, 8)), (2.0, Z))},
        "asa_dir": {"rotation": k((0, Z), (1.0, (0, 0, -8)), (2.0, Z))},
        "helice": {"rotation": k((0, Z), (1.0, (0, 0, 180)), (2.0, (0, 0, 360)))},
    }, loop=True),
    # Nadando (0,8 s): bate as asas e a hélice gira rápido; a cauda acompanha.
    "walk": anim(0.8, {
        "asa_esq": {"rotation": k((0, (0, 0, -20)), (0.4, (0, 0, 20)), (0.8, (0, 0, -20)))},
        "asa_dir": {"rotation": k((0, (0, 0, 20)), (0.4, (0, 0, -20)), (0.8, (0, 0, 20)))},
        "cauda": {"rotation": k((0, (0, 6, 0)), (0.4, (0, -6, 0)), (0.8, (0, 6, 0)))},
        "helice": {"rotation": k((0, Z), (0.2, (0, 0, 180)), (0.4, (0, 0, 360)), (0.6, (0, 0, 540)), (0.8, (0, 0, 720)))},
    }, loop=True),
    # Atordoada (1,5 s): o golpe a faz rodar de lado e a hélice para; depois volta.
    "atordoada": anim(1.5, {
        "corpo": {"rotation": k((0, Z), (0.25, (0, 0, 30)), (0.5, (0, 0, -25)), (0.75, (0, 0, 15)), (1.0, (0, 0, -8)), (1.5, Z))},
        "asa_esq": {"rotation": k((0, Z), (0.3, (0, 0, -25)), (1.2, (0, 0, -25)), (1.5, Z))},
        "asa_dir": {"rotation": k((0, Z), (0.3, (0, 0, 25)), (1.2, (0, 0, 25)), (1.5, Z))},
    }),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "arraia_de_cobre", ANIMACOES)
