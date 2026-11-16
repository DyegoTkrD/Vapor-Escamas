"""Fonte das animações da ave de fole (PLAN-0010). Gera ave_de_fole.animation.json.

    uv run modelos/ave_de_fole_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/ave_de_fole.animation.json

Durações batem com data/vaporescama/monstro/ave_de_fole.json (DadosMonstroTest). Voa sempre: idle e walk batem asas.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura


def asas(periodo, amp):
    return {
        "asa_esq": {"rotation": k((0, (0, 0, amp)), (periodo / 2, (0, 0, -amp)), (periodo, (0, 0, amp)))},
        "asa_dir": {"rotation": k((0, (0, 0, -amp)), (periodo / 2, (0, 0, amp)), (periodo, (0, 0, -amp)))},
        "asa_ponta_esq": {"rotation": k((0, (0, 0, amp / 2)), (periodo / 2, (0, 0, -amp / 2)), (periodo, (0, 0, amp / 2)))},
        "asa_ponta_dir": {"rotation": k((0, (0, 0, -amp / 2)), (periodo / 2, (0, 0, amp / 2)), (periodo, (0, 0, -amp / 2)))},
    }


ANIMACOES = {
    "idle": anim(1.0, {**asas(1.0, 25), "corpo": {"position": k((0, Z), (0.5, (0, -0.8, 0)), (1.0, Z))},
                       "perna_esq": {"rotation": k((0, (30, 0, 0)), (1.0, (30, 0, 0)))},
                       "perna_dir": {"rotation": k((0, (30, 0, 0)), (1.0, (30, 0, 0)))}}, loop=True),
    "walk": anim(0.5, {**asas(0.5, 35), "corpo": {"rotation": k((0, (10, 0, 0)), (0.5, (10, 0, 0)))},
                       "perna_esq": {"rotation": k((0, (60, 0, 0)), (0.5, (60, 0, 0)))},
                       "perna_dir": {"rotation": k((0, (60, 0, 0)), (0.5, (60, 0, 0)))}}, loop=True),
    # Rajada (aviso 1 s): asas para cima, o fole do peito enche e o bocal acende; sopra para baixo em 0,3 s.
    "telegraph.rajada": anim(1.0, {
        "asa_esq": {"rotation": segura(1.0, (0, Z), (0.3, (0, 0, 60)))},
        "asa_dir": {"rotation": segura(1.0, (0, Z), (0.3, (0, 0, -60)))},
        "corpo": {"scale": segura(1.0, (0, (1, 1, 1)), (0.6, (1.2, 1.15, 1.1)))},
        "brasa": {"scale": segura(1.0, (0, (1, 1, 1)), (0.6, (1.8, 1.8, 1.8)))},
        "cabeca": {"rotation": segura(1.0, (0, Z), (0.3, (25, 0, 0)))},
    }),
    "attack.rajada": anim(0.3, {
        "asa_esq": {"rotation": k((0, (0, 0, 60)), (0.1, (0, 0, -40)), (0.3, (0, 0, -40)))},
        "asa_dir": {"rotation": k((0, (0, 0, -60)), (0.1, (0, 0, 40)), (0.3, (0, 0, 40)))},
        "corpo": {"scale": k((0, (1.2, 1.15, 1.1)), (0.1, (0.85, 0.8, 0.9)), (0.3, (0.85, 0.8, 0.9)))},
        "brasa": {"scale": k((0, (1.8, 1.8, 1.8)), (0.1, (2.5, 3, 2.5)), (0.3, (1, 1, 1)))},
    }),
    # Recuperação: fole vazio, asas caídas, perde altura.
    "recover.rajada": anim(0.8, {
        "asa_esq": {"rotation": k((0, (0, 0, -40)), (0.8, Z))},
        "asa_dir": {"rotation": k((0, (0, 0, 40)), (0.8, Z))},
        "corpo": {"scale": k((0, (0.85, 0.8, 0.9)), (0.8, (1, 1, 1))), "position": k((0, Z), (0.3, (0, -3, 0)), (0.8, Z))},
        "cabeca": {"rotation": k((0, (25, 0, 0)), (0.8, Z))},
    }),
    # Morte (1 s, segura): asas fechadas, cai girando.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.8, (0, 180, 80)))},
        "asa_esq": {"rotation": segura(1.0, (0, Z), (0.3, (0, 0, -70)))},
        "asa_dir": {"rotation": segura(1.0, (0, Z), (0.3, (0, 0, 70)))},
        "brasa": {"scale": segura(1.0, (0, (1, 1, 1)), (0.5, (0.2, 0.2, 0.2)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "ave_de_fole", ANIMACOES)
