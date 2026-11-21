"""Fonte das animações da enguia de bobina (PLAN-0029). Gera enguia_de_bobina.animation.json.

    uv run modelos/enguia_de_bobina_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/enguia_de_bobina.animation.json

Durações batem com data/vaporescama/monstro/enguia_de_bobina.json (DadosMonstroTest). O nado (`walk`) é uma onda que
corre da cabeça para a cauda: cada segmento gira com atraso em relação ao anterior. O aviso da descarga (1,2 s) enrola
o corpo em S e treme, cada vez mais; o golpe estica tudo de uma vez.
"""
import math
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

SEGMENTOS = [f"seg{i}" for i in range(1, 7)]


def onda(periodo, amplitude, passos=8):
    """Rotação em Y de cada segmento: seno com fase atrasada um sexto de volta por segmento."""
    ossos = {}
    for i, s in enumerate(SEGMENTOS):
        quadros = [(periodo * q / passos, (0, amplitude * math.sin(2 * math.pi * (q / passos - i / 6)), 0)) for q in range(passos + 1)]
        ossos[s] = {"rotation": k(*quadros)}
    return ossos


ESSE = {s: (0, 25 if i % 2 == 0 else -25, 0) for i, s in enumerate(SEGMENTOS)}

ANIMACOES = {
    "idle": anim(2.0, onda(2.0, 8), loop=True),
    "walk": anim(1.0, onda(1.0, 22), loop=True),

    # Descarga (aviso 1,2 s): enrola em S e treme cada vez mais; golpe de 0,2 s estica; recuperação de 1,5 s volta mole.
    "telegraph.descarga": anim(1.2, {
        **{s: {"rotation": segura(1.2, (0, Z), (0.5, r), (0.8, (r[0], r[1] * 1.1, 4)), (0.9, (r[0], r[1] * 1.1, -4)),
                                  (1.0, (r[0], r[1] * 1.15, 6)), (1.1, (r[0], r[1] * 1.15, -6)), (1.15, r))} for s, r in ESSE.items()},
        "cabeca": {"rotation": segura(1.2, (0, Z), (0.5, (-20, 0, 0)))},
    }),
    "attack.descarga": anim(0.2, {
        **{s: {"rotation": k((0, r), (0.05, Z), (0.2, Z))} for s, r in ESSE.items()},
        "cabeca": {"rotation": k((0, (-20, 0, 0)), (0.05, (10, 0, 0)), (0.2, (10, 0, 0)))},
    }),
    "recover.descarga": anim(1.5, {
        "cabeca": {"rotation": k((0, (10, 0, 0)), (1.5, Z))},
        "seg1": {"rotation": k((0, Z), (0.75, (10, 0, 0)), (1.5, Z))},
    }),

    # Mordida (aviso 0,6 s): recolhe a cabeça e abre a boca; golpe de 0,15 s avança.
    "telegraph.mordida": anim(0.6, {
        "cabeca": {"position": segura(0.6, (0, Z), (0.4, (0, 0, 2)))},
        "mandibula": {"rotation": segura(0.6, (0, Z), (0.4, (35, 0, 0)))},
        "seg1": {"rotation": segura(0.6, (0, Z), (0.4, (0, 20, 0)))},
    }),
    "attack.mordida": anim(0.15, {
        "cabeca": {"position": k((0, (0, 0, 2)), (0.07, (0, 0, -3)), (0.15, (0, 0, -3)))},
        "mandibula": {"rotation": k((0, (35, 0, 0)), (0.07, Z), (0.15, Z))},
        "seg1": {"rotation": k((0, (0, 20, 0)), (0.07, Z), (0.15, Z))},
    }),
    "recover.mordida": anim(0.7, {
        "cabeca": {"position": k((0, (0, 0, -3)), (0.7, Z))},
    }),

    # Morte (1 s, segura): barriga para cima, o corpo mole.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.5, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.5, (0, 5, 0)))},
        **{s: {"rotation": segura(1.0, (0, Z), (0.5, (0, 10, 0)))} for s in SEGMENTOS},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "enguia_de_bobina", ANIMACOES)
