"""Fonte das animações do soldado autômato (PLAN-0010). Gera soldado_automato.animation.json.

    uv run modelos/soldado_automato_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/soldado_automato.animation.json

Durações batem com data/vaporescama/monstro/soldado_automato.json (DadosMonstroTest). Telegraph é pose segurada com a
fornalha do peito crescendo (brasa); golpe em 0,2 s; recuperação lenta com a caldeira exposta.
Rotação X positiva abaixa a frente do osso; num braço pendurado, X negativo o leva para a frente.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ACESA = (1.4, 1.4, 1.4)  # fornalha do peito no telegraph: a brasa cresce

ANIMACOES = {
    # Parado (2 s): a chaminé solta pressão, o corpo sobe e desce um pouco.
    "idle": anim(2.0, {
        "corpo": {"position": k((0, Z), (1.0, (0, -0.4, 0)), (2.0, Z))},
        "chamine": {"scale": k((0, (1, 1, 1)), (0.2, (1.1, 1.15, 1.1)), (0.4, (1, 1, 1)), (2.0, (1, 1, 1)))},
        "cabeca": {"rotation": k((0, Z), (1.0, (2, 0, 0)), (2.0, Z))},
    }, loop=True),
    # Anda (1 s): passo pesado, braços quase parados (são armas).
    "walk": anim(1.0, {
        "coxa_esq": {"rotation": k((0, (22, 0, 0)), (0.5, (-22, 0, 0)), (1, (22, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-22, 0, 0)), (0.5, (22, 0, 0)), (1, (-22, 0, 0)))},
        "canela_esq": {"rotation": k((0, Z), (0.25, (20, 0, 0)), (0.5, Z), (1, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.5, Z), (0.75, (20, 0, 0)), (1, Z))},
        "corpo": {"position": k((0, Z), (0.25, (0, 0.6, 0)), (0.5, Z), (0.75, (0, 0.6, 0)), (1, Z)),
                  "rotation": k((0, (0, 4, 0)), (0.5, (0, -4, 0)), (1, (0, 4, 0)))},
        "braco_esq": {"rotation": k((0, (-6, 0, 0)), (0.5, (6, 0, 0)), (1, (-6, 0, 0)))},
        "braco_dir": {"rotation": k((0, (6, 0, 0)), (0.5, (-6, 0, 0)), (1, (6, 0, 0)))},
    }, loop=True),

    # Estocada (aviso 0,7 s): recua o braço da baioneta e gira o tronco, segura; golpe de 0,2 s para a frente.
    "telegraph.estocada": anim(0.7, {
        "corpo": {"rotation": segura(0.7, (0, Z), (0.25, (0, -25, 0)))},
        "braco_esq": {"rotation": segura(0.7, (0, Z), (0.25, (35, 0, 0))), "position": segura(0.7, (0, Z), (0.25, (0, 0, 2)))},
        "coxa_esq": {"rotation": segura(0.7, (0, Z), (0.25, (12, 0, 0)))},
        "coxa_dir": {"rotation": segura(0.7, (0, Z), (0.25, (-18, 0, 0)))},
        "fornalha": {"scale": segura(0.7, (0, (1, 1, 1)), (0.35, ACESA))},
    }),
    "attack.estocada": anim(0.2, {
        "corpo": {"rotation": k((0, (0, -25, 0)), (0.1, (0, 15, 0)), (0.2, (0, 15, 0)))},
        "braco_esq": {"rotation": k((0, (35, 0, 0)), (0.1, (-30, 0, 0)), (0.2, (-30, 0, 0))),
                      "position": k((0, (0, 0, 2)), (0.1, (0, 0, -4)), (0.2, (0, 0, -4)))},
        "coxa_dir": {"rotation": k((0, (-18, 0, 0)), (0.1, (-28, 0, 0)), (0.2, (-28, 0, 0)))},
        "fornalha": {"scale": k((0, ACESA), (0.2, (1, 1, 1)))},
    }),
    "recover.estocada": anim(0.8, {
        "corpo": {"rotation": k((0, (0, 15, 0)), (0.8, Z)), "position": k((0, Z), (0.3, (0, -1, 0)), (0.8, Z))},
        "braco_esq": {"rotation": k((0, (-30, 0, 0)), (0.5, (-20, 0, 0)), (0.8, Z)),
                      "position": k((0, (0, 0, -4)), (0.8, Z))},
        "coxa_dir": {"rotation": k((0, (-28, 0, 0)), (0.8, Z))},
    }),

    # Pistão (aviso 0,9 s): ergue o martelo acima da cabeça e inclina para trás, a fornalha cresce; desce em 0,2 s.
    "telegraph.pistao": anim(0.9, {
        "braco_dir": {"rotation": segura(0.9, (0, Z), (0.35, (-165, 0, 0)))},
        "corpo": {"rotation": segura(0.9, (0, Z), (0.35, (-12, 0, 0)))},
        "cabeca": {"rotation": segura(0.9, (0, Z), (0.35, (-10, 0, 0)))},
        "fornalha": {"scale": segura(0.9, (0, (1, 1, 1)), (0.45, ACESA))},
        "chamine": {"scale": segura(0.9, (0, (1, 1, 1)), (0.45, (1.15, 1.3, 1.15)))},
    }),
    "attack.pistao": anim(0.2, {
        "braco_dir": {"rotation": k((0, (-165, 0, 0)), (0.1, (-35, 0, 0)), (0.2, (-35, 0, 0)))},
        "pistao": {"position": k((0, Z), (0.1, (0, -3, 0)), (0.2, (0, -3, 0)))},
        "corpo": {"rotation": k((0, (-12, 0, 0)), (0.1, (18, 0, 0)), (0.2, (18, 0, 0)))},
        "cabeca": {"rotation": k((0, (-10, 0, 0)), (0.1, (5, 0, 0)), (0.2, (5, 0, 0)))},
        "fornalha": {"scale": k((0, ACESA), (0.2, (1, 1, 1)))},
        "chamine": {"scale": k((0, (1.15, 1.3, 1.15)), (0.2, (1, 1, 1)))},
    }),
    # Recuperação (1 s): curvado, martelo no chão, a caldeira do peito exposta para baixo; volta devagar.
    "recover.pistao": anim(1.0, {
        "braco_dir": {"rotation": k((0, (-35, 0, 0)), (0.6, (-30, 0, 0)), (1.0, Z))},
        "pistao": {"position": k((0, (0, -3, 0)), (0.4, Z), (1.0, Z))},
        "corpo": {"rotation": k((0, (18, 0, 0)), (0.6, (16, 0, 0)), (1.0, Z))},
        "cabeca": {"rotation": k((0, (5, 0, 0)), (1.0, Z))},
    }),

    "break.caldeira": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (-15, 0, 0)), (0.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.1, (-20, 0, 0)), (0.5, Z))},
        "braco_esq": {"rotation": k((0, Z), (0.1, (0, 0, -20)), (0.5, Z))},
        "braco_dir": {"rotation": k((0, Z), (0.1, (0, 0, 20)), (0.5, Z))},
    }),
    # Morte (1 s, segura): os joelhos cedem e cai de costas.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.7, (-85, 0, 0))), "position": segura(1.0, (0, Z), (0.7, (0, -2, 4)))},
        "cabeca": {"rotation": segura(1.0, (0, Z), (0.8, (0, 0, 20)))},
        "braco_esq": {"rotation": segura(1.0, (0, Z), (0.8, (0, 0, -40)))},
        "braco_dir": {"rotation": segura(1.0, (0, Z), (0.8, (0, 0, 40)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "soldado_automato", ANIMACOES)
