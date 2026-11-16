"""Fonte das animações do lagarto de fuligem (PLAN-0010). Gera lagarto_de_fuligem.animation.json.

    uv run modelos/lagarto_de_fuligem_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/lagarto_de_fuligem.animation.json

Durações batem com data/vaporescama/monstro/lagarto_de_fuligem.json (DadosMonstroTest).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ANIMACOES = {
    "idle": anim(2.0, {
        "cabeca": {"rotation": k((0, Z), (0.6, (-8, 10, 0)), (1.2, (-8, -10, 0)), (2.0, Z))},
        "cauda": {"rotation": k((0, (0, -8, 0)), (1.0, (0, 8, 0)), (2.0, (0, -8, 0)))},
    }, loop=True),
    # Anda serpenteando: corpo e cauda em S, patas em diagonal.
    "walk": anim(0.5, {
        "corpo": {"rotation": k((0, (0, 8, 0)), (0.25, (0, -8, 0)), (0.5, (0, 8, 0)))},
        "cauda": {"rotation": k((0, (0, -14, 0)), (0.25, (0, 14, 0)), (0.5, (0, -14, 0)))},
        "cauda_ponta": {"rotation": k((0, (0, -10, 0)), (0.25, (0, 10, 0)), (0.5, (0, -10, 0)))},
        "pata_frente_esq": {"rotation": k((0, (30, 0, 0)), (0.25, (-30, 0, 0)), (0.5, (30, 0, 0)))},
        "pata_tras_dir": {"rotation": k((0, (30, 0, 0)), (0.25, (-30, 0, 0)), (0.5, (30, 0, 0)))},
        "pata_frente_dir": {"rotation": k((0, (-30, 0, 0)), (0.25, (30, 0, 0)), (0.5, (-30, 0, 0)))},
        "pata_tras_esq": {"rotation": k((0, (-30, 0, 0)), (0.25, (30, 0, 0)), (0.5, (-30, 0, 0)))},
    }, loop=True),
    # Mordida (aviso 0,6 s): ergue o corpo da frente, boca aberta, glândula inchada; bote de 0,15 s.
    "telegraph.mordida": anim(0.6, {
        "corpo": {"rotation": segura(0.6, (0, Z), (0.25, (-18, 0, 0))), "position": segura(0.6, (0, Z), (0.25, (0, 0.5, 1)))},
        "cabeca": {"rotation": segura(0.6, (0, Z), (0.25, (8, 0, 0))), "scale": segura(0.6, (0, (1, 1, 1)), (0.3, (1.1, 1.2, 1.1)))},
        "mandibula": {"rotation": segura(0.6, (0, Z), (0.25, (35, 0, 0)))},
        "cauda": {"rotation": segura(0.6, (0, Z), (0.25, (12, 0, 0)))},
    }),
    "attack.mordida": anim(0.15, {
        "corpo": {"rotation": k((0, (-18, 0, 0)), (0.075, (6, 0, 0)), (0.15, (6, 0, 0))),
                  "position": k((0, (0, 0.5, 1)), (0.075, (0, 0, -3)), (0.15, (0, 0, -3)))},
        "cabeca": {"rotation": k((0, (8, 0, 0)), (0.15, Z)), "scale": k((0, (1.1, 1.2, 1.1)), (0.15, (1, 1, 1)))},
        "mandibula": {"rotation": k((0, (35, 0, 0)), (0.075, Z), (0.15, Z))},
    }),
    "recover.mordida": anim(0.5, {
        "corpo": {"rotation": k((0, (6, 0, 0)), (0.5, Z)), "position": k((0, (0, 0, -3)), (0.5, Z))},
        "cauda": {"rotation": k((0, (12, 0, 0)), (0.5, Z))},
    }),
    # Morte (1 s, segura): rola de lado.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.5, (0, 0, 90))), "position": segura(1.0, (0, Z), (0.5, (0, 1, 0)))},
        "cauda": {"rotation": segura(1.0, (0, Z), (0.7, (0, 25, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "lagarto_de_fuligem", ANIMACOES)
