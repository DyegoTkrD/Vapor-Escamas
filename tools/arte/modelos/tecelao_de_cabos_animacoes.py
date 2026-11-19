"""Fonte das animações do tecelão de cabos (PLAN-0028). Gera tecelao_de_cabos.animation.json.

    uv run modelos/tecelao_de_cabos_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/tecelao_de_cabos.animation.json

Durações batem com data/vaporescama/monstro/tecelao_de_cabos.json (DadosMonstroTest).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

PERNAS = ("perna1", "perna2", "perna3", "perna4")


def pernas(amp, periodo=0.4):
    """Patas alternadas: 1 e 3 de um lado com 2 e 4 do outro, como aranha."""
    ossos = {}
    for i, p in enumerate(PERNAS):
        for lado, sinal in (("esq", 1), ("dir", -1)):
            a = amp if ((i % 2 == 0) == (lado == "esq")) else -amp
            ossos[f"{p}_{lado}"] = {"rotation": k((0, (0, a * sinal, 0)), (periodo / 2, (0, -a * sinal, 0)), (periodo, (0, a * sinal, 0)))}
    return ossos


ANIMACOES = {
    "idle": anim(2.0, {
        "carretel": {"rotation": k((0, Z), (1.0, (-4, 0, 0)), (2.0, Z))},
        "presa_esq": {"rotation": k((0, Z), (0.6, (0, -12, 0)), (0.9, Z), (2.0, Z))},
        "presa_dir": {"rotation": k((0, Z), (0.6, (0, 12, 0)), (0.9, Z), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.4, {**pernas(18), "corpo": {"position": k((0, Z), (0.2, (0, 0.4, 0)), (0.4, Z))}}, loop=True),

    # Cabo (aviso 0,8 s): empina a frente, o carretel gira para trás e o bocal mira; golpe de 0,2 s: o tranco do disparo.
    "telegraph.cabo": anim(0.8, {
        "corpo": {"rotation": segura(0.8, (0, Z), (0.3, (-14, 0, 0))), "position": segura(0.8, (0, Z), (0.3, (0, 1, 1)))},
        "carretel": {"rotation": k((0, Z), (0.2, (-60, 0, 0)), (0.4, (-120, 0, 0)), (0.6, (-180, 0, 0)), (0.8, (-240, 0, 0)))},
        "cabeca": {"rotation": segura(0.8, (0, Z), (0.3, (8, 0, 0)))},
    }),
    "attack.cabo": anim(0.2, {
        "corpo": {"rotation": k((0, (-14, 0, 0)), (0.05, (-4, 0, 0)), (0.2, (-4, 0, 0))), "position": k((0, (0, 1, 1)), (0.05, (0, 0, 2.5)), (0.2, (0, 0, 2.5)))},
        "carretel": {"rotation": k((0, (-240, 0, 0)), (0.2, (-300, 0, 0)))},
        "cabeca": {"rotation": k((0, (8, 0, 0)), (0.2, (8, 0, 0)))},
    }),
    # Recuperação longa (1 s): recolhe o cabo devagar, parado; é a janela para chegar perto.
    "recover.cabo": anim(1.0, {
        "corpo": {"rotation": k((0, (-4, 0, 0)), (1.0, Z)), "position": k((0, (0, 0, 2.5)), (1.0, Z))},
        "carretel": {"rotation": k((0, (-300, 0, 0)), (1.0, (-360, 0, 0)))},
        "cabeca": {"rotation": k((0, (8, 0, 0)), (1.0, Z))},
    }),

    # Mordida (aviso 0,5 s): abaixa a cabeça e abre as presas; fecha em 0,15 s.
    "telegraph.mordida": anim(0.5, {
        "cabeca": {"rotation": segura(0.5, (0, Z), (0.2, (-15, 0, 0)))},
        "presa_esq": {"rotation": segura(0.5, (0, Z), (0.2, (0, -35, 0)))},
        "presa_dir": {"rotation": segura(0.5, (0, Z), (0.2, (0, 35, 0)))},
        "corpo": {"position": segura(0.5, (0, Z), (0.2, (0, 0.5, 1)))},
    }),
    "attack.mordida": anim(0.15, {
        "cabeca": {"rotation": k((0, (-15, 0, 0)), (0.075, (10, 0, 0)), (0.15, (10, 0, 0)))},
        "presa_esq": {"rotation": k((0, (0, -35, 0)), (0.075, (0, 10, 0)), (0.15, (0, 10, 0)))},
        "presa_dir": {"rotation": k((0, (0, 35, 0)), (0.075, (0, -10, 0)), (0.15, (0, -10, 0)))},
        "corpo": {"position": k((0, (0, 0.5, 1)), (0.075, (0, 0, -2)), (0.15, (0, 0, -2)))},
    }),
    "recover.mordida": anim(0.6, {
        "cabeca": {"rotation": k((0, (10, 0, 0)), (0.6, Z))},
        "presa_esq": {"rotation": k((0, (0, 10, 0)), (0.6, Z))},
        "presa_dir": {"rotation": k((0, (0, -10, 0)), (0.6, Z))},
        "corpo": {"position": k((0, (0, 0, -2)), (0.6, Z))},
    }),

    # Morte (1 s, segura): cai de costas, patas encolhidas.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.6, (0, 8, 0)))},
        **{f"{p}_{l}": {"rotation": segura(1.0, (0, Z), (0.8, (0, 0, 40 if l == "esq" else -40)))} for p in PERNAS for l in ("esq", "dir")},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "tecelao_de_cabos", ANIMACOES)
