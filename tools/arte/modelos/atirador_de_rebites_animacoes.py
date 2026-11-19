"""Fonte das animações do atirador de rebites (PLAN-0028). Gera atirador_de_rebites.animation.json.

    uv run modelos/atirador_de_rebites_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/atirador_de_rebites.animation.json

Durações batem com data/vaporescama/monstro/atirador_de_rebites.json (DadosMonstroTest). O aviso do tiro (1,2 s) ergue
a rebitadeira e o corpo vira de lado; os últimos 0,4 s são a trava da mira (`tiro_travar_aviso`): o braço para.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

MIRA = (-90, 0, 0)  # o braço direito estendido à frente: o cano aponta para -Z

ANIMACOES = {
    "idle": anim(2.0, {
        "corpo": {"position": k((0, Z), (1.0, (0, -0.3, 0)), (2.0, Z))},
        "cabeca": {"rotation": k((0, Z), (1.0, (0, -8, 0)), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.8, {
        "coxa_esq": {"rotation": k((0, (25, 0, 0)), (0.4, (-25, 0, 0)), (0.8, (25, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-25, 0, 0)), (0.4, (25, 0, 0)), (0.8, (-25, 0, 0)))},
        "braco_esq": {"rotation": k((0, (-15, 0, 0)), (0.4, (15, 0, 0)), (0.8, (-15, 0, 0)))},
    }, loop=True),

    # Tiro (aviso 1,2 s): ergue a rebitadeira até a mira em 0,5 s, segura; o corpo de lado. Nos 0,4 s finais, parado.
    "telegraph.tiro": anim(1.2, {
        "braco_dir": {"rotation": segura(1.2, (0, Z), (0.5, MIRA))},
        "corpo": {"rotation": segura(1.2, (0, Z), (0.5, (0, -20, 0)))},
        "cabeca": {"rotation": segura(1.2, (0, Z), (0.5, (0, 20, 0)))},
        "rebitadeira": {"position": k((0, Z), (0.8, Z), (0.85, (0, 0, 0.5)), (1.2, (0, 0, 0.5)))},
    }),
    "attack.tiro": anim(0.1, {
        "braco_dir": {"rotation": k((0, MIRA), (0.05, (-105, 0, 0)), (0.1, (-105, 0, 0)))},
        "corpo": {"rotation": k((0, (0, -20, 0)), (0.1, (0, -20, 0))), "position": k((0, Z), (0.05, (0, 0, 1)), (0.1, (0, 0, 1)))},
        "cabeca": {"rotation": k((0, (0, 20, 0)), (0.1, (0, 20, 0)))},
    }),
    # Recuperação longa (1,5 s): recarrega, o braço baixa devagar; é a janela de fechar distância.
    "recover.tiro": anim(1.5, {
        "braco_dir": {"rotation": k((0, (-105, 0, 0)), (0.3, (-60, 0, 0)), (1.5, Z))},
        "corpo": {"rotation": k((0, (0, -20, 0)), (1.5, Z)), "position": k((0, (0, 0, 1)), (0.4, Z), (1.5, Z))},
        "cabeca": {"rotation": k((0, (0, 20, 0)), (1.5, Z))},
        "rebitadeira": {"rotation": k((0, Z), (0.6, (0, 0, -30)), (1.0, (0, 0, -30)), (1.5, Z))},
    }),

    # Coronhada (aviso 0,5 s): puxa a rebitadeira para trás; golpe de 0,15 s de lado.
    "telegraph.coronhada": anim(0.5, {
        "braco_dir": {"rotation": segura(0.5, (0, Z), (0.25, (30, 0, -30)))},
        "corpo": {"rotation": segura(0.5, (0, Z), (0.25, (0, 25, 0)))},
    }),
    "attack.coronhada": anim(0.15, {
        "braco_dir": {"rotation": k((0, (30, 0, -30)), (0.075, (-70, 0, 20)), (0.15, (-70, 0, 20)))},
        "corpo": {"rotation": k((0, (0, 25, 0)), (0.075, (0, -25, 0)), (0.15, (0, -25, 0)))},
    }),
    "recover.coronhada": anim(0.7, {
        "braco_dir": {"rotation": k((0, (-70, 0, 20)), (0.7, Z))},
        "corpo": {"rotation": k((0, (0, -25, 0)), (0.7, Z))},
    }),

    # Morte (1 s, segura): cai de costas, a rebitadeira solta.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.7, (-85, 0, 0))), "position": segura(1.0, (0, Z), (0.7, (0, 1, 6)))},
        "braco_dir": {"rotation": segura(1.0, (0, Z), (0.5, (0, 0, 40)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "atirador_de_rebites", ANIMACOES)
