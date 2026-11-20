"""Fonte das animações do operário de forja (PLAN-0028). Gera operario_de_forja.animation.json.

    uv run modelos/operario_de_forja_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/operario_de_forja.animation.json

Durações batem com data/vaporescama/monstro/operario_de_forja.json (DadosMonstroTest). Pesado e lento: a martelada tem o
aviso mais longo do mob (1 s) e a recuperação maior que o aviso (é a janela de quem contorna a porta).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura


def passos(amp, periodo=1.2):
    return {
        "coxa_esq": {"rotation": k((0, (amp, 0, 0)), (periodo / 2, (-amp, 0, 0)), (periodo, (amp, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-amp, 0, 0)), (periodo / 2, (amp, 0, 0)), (periodo, (-amp, 0, 0)))},
        "corpo": {"position": k((0, Z), (periodo / 4, (0, -0.6, 0)), (periodo / 2, Z), (3 * periodo / 4, (0, -0.6, 0)), (periodo, Z))},
    }


ANIMACOES = {
    "idle": anim(3.0, {
        "corpo": {"position": k((0, Z), (1.5, (0, -0.4, 0)), (3.0, Z))},
        "chamine": {"scale": k((0, (1, 1, 1)), (1.5, (1, 1.08, 1)), (3.0, (1, 1, 1)))},
    }, loop=True),
    "walk": anim(1.2, passos(18), loop=True),

    # Martelada (aviso 1 s): ergue o martelo por cima do ombro e abre a porta para o lado; golpe de 0,2 s para baixo e
    # à frente; recuperação de 1,2 s com o martelo no chão.
    "telegraph.martelada": anim(1.0, {
        "braco_dir": {"rotation": segura(1.0, (0, Z), (0.5, (-160, 0, 15)))},
        "braco_esq": {"rotation": segura(1.0, (0, Z), (0.5, (0, -25, 0)))},
        "corpo": {"rotation": segura(1.0, (0, Z), (0.5, (-6, 10, 0)))},
    }),
    "attack.martelada": anim(0.2, {
        "braco_dir": {"rotation": k((0, (-160, 0, 15)), (0.1, (-40, 0, 0)), (0.2, (-40, 0, 0)))},
        "braco_esq": {"rotation": k((0, (0, -25, 0)), (0.2, (0, -25, 0)))},
        "corpo": {"rotation": k((0, (-6, 10, 0)), (0.1, (14, -5, 0)), (0.2, (14, -5, 0)))},
    }),
    "recover.martelada": anim(1.2, {
        "braco_dir": {"rotation": k((0, (-40, 0, 0)), (0.8, (-40, 0, 0)), (1.2, Z))},
        "braco_esq": {"rotation": k((0, (0, -25, 0)), (1.2, Z))},
        "corpo": {"rotation": k((0, (14, -5, 0)), (0.8, (14, -5, 0)), (1.2, Z))},
    }),

    # Empurrão (aviso 0,6 s): recolhe a porta junto ao peito e abaixa o ombro; golpe de 0,15 s com a porta à frente.
    "telegraph.empurrao": anim(0.6, {
        "braco_esq": {"rotation": segura(0.6, (0, Z), (0.3, (0, 10, 0))), "position": segura(0.6, (0, Z), (0.3, (0, 0, 2)))},
        "corpo": {"position": segura(0.6, (0, Z), (0.3, (0, -1, 2)))},
    }),
    "attack.empurrao": anim(0.15, {
        "braco_esq": {"rotation": k((0, (0, 10, 0)), (0.15, (0, 10, 0))), "position": k((0, (0, 0, 2)), (0.07, (0, 0, -4)), (0.15, (0, 0, -4)))},
        "corpo": {"position": k((0, (0, -1, 2)), (0.07, (0, 0, -3)), (0.15, (0, 0, -3)))},
    }),
    "recover.empurrao": anim(0.7, {
        "braco_esq": {"rotation": k((0, (0, 10, 0)), (0.7, Z)), "position": k((0, (0, 0, -4)), (0.7, Z))},
        "corpo": {"position": k((0, (0, 0, -3)), (0.7, Z))},
    }),

    "break.porta": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (-10, 0, 0)), (0.5, Z))},
        "braco_esq": {"rotation": k((0, Z), (0.1, (0, -40, 0)), (0.5, Z))},
    }),
    # Morte (1 s, segura): ajoelha e cai de frente, a fornalha das costas apagando.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.3, (10, 0, 0)), (0.8, (85, 0, 0))), "position": segura(1.0, (0, Z), (0.3, (0, -3, 0)), (0.8, (0, 2, -8)))},
        "braco_dir": {"rotation": segura(1.0, (0, Z), (0.6, (-30, 0, 20)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "operario_de_forja", ANIMACOES)
