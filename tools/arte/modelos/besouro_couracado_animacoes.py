"""Fonte das animações do besouro couraçado (PLAN-0010). Gera besouro_couracado.animation.json.

    uv run modelos/besouro_couracado_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/besouro_couracado.animation.json

Durações batem com data/vaporescama/monstro/besouro_couracado.json (DadosMonstroTest).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

PERNAS = ("perna1", "perna2", "perna3")


def pernas(amp, periodo=0.5):
    """Patas alternadas em trípode (como inseto): esquerda 1 e 3 com a direita 2, e o contrário."""
    ossos = {}
    for i, p in enumerate(PERNAS):
        fase = (i % 2 == 0)
        for lado, sinal in (("esq", 1), ("dir", -1)):
            a = amp if (fase == (lado == "esq")) else -amp
            ossos[f"{p}_{lado}"] = {"rotation": k((0, (0, a * sinal, 0)), (periodo / 2, (0, -a * sinal, 0)), (periodo, (0, a * sinal, 0)))}
    return ossos


ANIMACOES = {
    "idle": anim(2.0, {
        "cabeca": {"rotation": k((0, Z), (1.0, (0, 6, 0)), (2.0, Z))},
        "mandibula_esq": {"rotation": k((0, Z), (0.8, (0, -10, 0)), (1.2, Z), (2.0, Z))},
        "mandibula_dir": {"rotation": k((0, Z), (0.8, (0, 10, 0)), (1.2, Z), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.5, {**pernas(20), "corpo": {"position": k((0, Z), (0.25, (0, 0.3, 0)), (0.5, Z))}}, loop=True),

    # Investida (aviso 0,7 s): recua, abaixa a cabeça e ergue a carapaça como escudo; golpe de 0,2 s para a frente.
    "telegraph.investida": anim(0.7, {
        "corpo": {"position": segura(0.7, (0, Z), (0.3, (0, -1, 2))), "rotation": segura(0.7, (0, Z), (0.3, (6, 0, 0)))},
        "carapaca": {"rotation": segura(0.7, (0, Z), (0.3, (-10, 0, 0)))},
        "cabeca": {"rotation": segura(0.7, (0, Z), (0.3, (15, 0, 0)))},
        **{n: v for n, v in pernas(12, 0.35).items()},
    }),
    "attack.investida": anim(0.2, {
        "corpo": {"position": k((0, (0, -1, 2)), (0.1, (0, 0, -6)), (0.2, (0, 0, -6))), "rotation": k((0, (6, 0, 0)), (0.2, (6, 0, 0)))},
        "carapaca": {"rotation": k((0, (-10, 0, 0)), (0.2, (-10, 0, 0)))},
        "cabeca": {"rotation": k((0, (15, 0, 0)), (0.2, (15, 0, 0)))},
    }),
    # Recuperação: parado, carapaça baixada e aberta atrás, a cabeça exposta.
    "recover.investida": anim(0.8, {
        "corpo": {"position": k((0, (0, 0, -6)), (0.8, Z)), "rotation": k((0, (6, 0, 0)), (0.8, Z))},
        "carapaca": {"rotation": k((0, (-10, 0, 0)), (0.3, (8, 0, 0)), (0.8, Z))},
        "cabeca": {"rotation": k((0, (15, 0, 0)), (0.8, Z))},
    }),

    # Mordida (aviso 0,6 s): ergue a cabeça e abre as mandíbulas; fecha em 0,15 s.
    "telegraph.mordida": anim(0.6, {
        "cabeca": {"rotation": segura(0.6, (0, Z), (0.25, (-20, 0, 0)))},
        "mandibula_esq": {"rotation": segura(0.6, (0, Z), (0.25, (0, -40, 0)))},
        "mandibula_dir": {"rotation": segura(0.6, (0, Z), (0.25, (0, 40, 0)))},
        "corpo": {"position": segura(0.6, (0, Z), (0.25, (0, 1, 1)))},
    }),
    "attack.mordida": anim(0.15, {
        "cabeca": {"rotation": k((0, (-20, 0, 0)), (0.075, (12, 0, 0)), (0.15, (12, 0, 0)))},
        "mandibula_esq": {"rotation": k((0, (0, -40, 0)), (0.075, (0, 10, 0)), (0.15, (0, 10, 0)))},
        "mandibula_dir": {"rotation": k((0, (0, 40, 0)), (0.075, (0, -10, 0)), (0.15, (0, -10, 0)))},
        "corpo": {"position": k((0, (0, 1, 1)), (0.075, (0, 0, -2)), (0.15, (0, 0, -2)))},
    }),
    "recover.mordida": anim(0.5, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (0.5, Z))},
        "mandibula_esq": {"rotation": k((0, (0, 10, 0)), (0.5, Z))},
        "mandibula_dir": {"rotation": k((0, (0, -10, 0)), (0.5, Z))},
        "corpo": {"position": k((0, (0, 0, -2)), (0.5, Z))},
    }),

    "break.carapaca": anim(0.5, {
        "corpo": {"position": k((0, Z), (0.1, (0, -1.5, 0)), (0.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.1, (-25, 0, 0)), (0.5, Z))},
    }),
    # Morte (1 s, segura): vira de costas, patas para cima.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 180))), "position": segura(1.0, (0, Z), (0.6, (0, 10, 0)))},
        **{f"{p}_{l}": {"rotation": segura(1.0, (0, Z), (0.8, (0, 0, 30 if l == "esq" else -30)))} for p in PERNAS for l in ("esq", "dir")},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "besouro_couracado", ANIMACOES)
