"""Fonte das animações do verme-broca (PLAN-0028). Gera verme_broca.animation.json.

    uv run modelos/verme_broca_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/verme_broca.animation.json

Durações batem com data/vaporescama/monstro/verme_broca.json (DadosMonstroTest). Enterrado (`idle_enterrado`,
`walk_enterrado`, `telegraph.emergir`), a raiz afunda 9 px: fica de fora o dorso. O emergir sobe no golpe; a recuperação
longa (2 s) é com o corpo todo fora e a broca baixa: a janela.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

FUNDO = (0, -9, 0)
ANEIS = ("anel1", "anel2", "anel3", "anel4")


def onda(amp, periodo):
    """O corpo ondulando de lado, cada anel meio passo atrás do anterior."""
    ossos = {}
    for i, n in enumerate(ANEIS):
        f = i * periodo / 8
        ossos[n] = {"rotation": k((0, (0, amp if i % 2 else -amp, 0)), (periodo / 2, (0, -amp if i % 2 else amp, 0)), (periodo, (0, amp if i % 2 else -amp, 0)))}
    return ossos


def broca(periodo=0.4):
    return {"rotation": k((0, Z), (periodo / 2, (0, 0, 180)), (periodo, (0, 0, 360)))}


ANIMACOES = {
    "idle": anim(2.0, {"cabeca": {"rotation": k((0, Z), (1.0, (-10, 8, 0)), (2.0, Z))}, **onda(4, 2.0)}, loop=True),
    "walk": anim(1.0, onda(14, 1.0), loop=True),
    "idle_enterrado": anim(2.0, {"raiz": {"position": k((0, FUNDO), (1.0, (0, -8.5, 0)), (2.0, FUNDO))}}, loop=True),
    "walk_enterrado": anim(1.0, {"raiz": {"position": k((0, FUNDO), (1.0, FUNDO))}, **onda(10, 1.0)}, loop=True),

    # Emergir (aviso 1,2 s): ainda enterrado, o dorso treme e sobe um pouco; golpe de 0,2 s: sai do chão com a broca para
    # cima; recuperação de 2 s fora, a broca baixando devagar.
    "telegraph.emergir": anim(1.2, {
        "raiz": {"position": k((0, FUNDO), (0.3, (0.5, -8.5, 0)), (0.6, (-0.5, -8, 0)), (0.9, (0.5, -7.5, 0)), (1.2, (0, -7, 0)))},
        "cabeca": broca(0.3),
    }),
    "attack.emergir": anim(0.2, {
        "raiz": {"position": k((0, (0, -7, 0)), (0.1, (0, 2, 0)), (0.2, (0, 2, 0)))},
        "cabeca": {"rotation": k((0, Z), (0.1, (-50, 0, 0)), (0.2, (-50, 0, 0)))},
    }),
    "recover.emergir": anim(2.0, {
        "raiz": {"position": k((0, (0, 2, 0)), (0.3, Z), (2.0, Z))},
        "cabeca": {"rotation": k((0, (-50, 0, 0)), (0.5, (20, 0, 0)), (1.6, (20, 0, 0)), (2.0, Z))},
    }),

    # Chicote (aviso 0,6 s): enrola o corpo para um lado; golpe de 0,15 s varrendo a frente.
    "telegraph.chicote": anim(0.6, {
        **{n: {"rotation": segura(0.6, (0, Z), (0.3, (0, 20, 0)))} for n in ANEIS},
        "cabeca": {"rotation": segura(0.6, (0, Z), (0.3, (0, 30, 0)))},
    }),
    "attack.chicote": anim(0.15, {
        **{n: {"rotation": k((0, (0, 20, 0)), (0.075, (0, -25, 0)), (0.15, (0, -25, 0)))} for n in ANEIS},
        "cabeca": {"rotation": k((0, (0, 30, 0)), (0.075, (0, -40, 0)), (0.15, (0, -40, 0)))},
    }),
    "recover.chicote": anim(0.8, {
        **{n: {"rotation": k((0, (0, -25, 0)), (0.8, Z))} for n in ANEIS},
        "cabeca": {"rotation": k((0, (0, -40, 0)), (0.8, Z))},
    }),

    # Morte (1 s, segura): a broca para e o corpo desaba de lado.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 80))), "position": segura(1.0, (0, Z), (0.6, (0, -2, 0)))},
        "cabeca": {"rotation": segura(1.0, (0, Z), (0.8, (25, 0, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "verme_broca", ANIMACOES)
