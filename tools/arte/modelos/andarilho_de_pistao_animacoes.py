"""Fonte das animações do andarilho de pistão (PLAN-0037). Gera andarilho_de_pistao.animation.json.

    uv run modelos/andarilho_de_pistao_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/andarilho_de_pistao.animation.json

`idle` e `walk` são o fundo (Montaria.registerControllers); `atordoada` é disparada quando um golpe derruba o piloto
(Montaria.derrubar). Rotação X positiva abaixa a frente do osso; numa perna pendurada, X negativo a leva para a frente.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ANIMACOES = {
    # Parado (2 s): o corpo respira com a caldeira, a chaminé solta pressão, a cabeça olha em volta.
    "idle": anim(2.0, {
        "corpo": {"position": k((0, Z), (1.0, (0, -0.3, 0)), (2.0, Z))},
        "chamine": {"scale": k((0, (1, 1, 1)), (0.2, (1.1, 1.2, 1.1)), (0.4, (1, 1, 1)), (2.0, (1, 1, 1)))},
        "cabeca": {"rotation": k((0, Z), (0.6, (0, 20, 0)), (1.2, (0, -15, 0)), (2.0, Z))},
    }, loop=True),
    # Anda (0,6 s): passada longa de avestruz; o corpo sobe a cada passo e o pescoço vai e volta.
    "walk": anim(0.6, {
        "coxa_esq": {"rotation": k((0, (30, 0, 0)), (0.3, (-30, 0, 0)), (0.6, (30, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-30, 0, 0)), (0.3, (30, 0, 0)), (0.6, (-30, 0, 0)))},
        "canela_esq": {"rotation": k((0, Z), (0.15, (35, 0, 0)), (0.3, Z), (0.6, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.3, Z), (0.45, (35, 0, 0)), (0.6, Z))},
        "corpo": {"position": k((0, Z), (0.15, (0, 0.8, 0)), (0.3, Z), (0.45, (0, 0.8, 0)), (0.6, Z))},
        "pescoco": {"rotation": k((0, (8, 0, 0)), (0.15, (-4, 0, 0)), (0.3, (8, 0, 0)), (0.45, (-4, 0, 0)), (0.6, (8, 0, 0)))},
    }, loop=True),
    # Atordoada (1,5 s): o golpe joga o piloto; as pernas cedem, o corpo balança e a chaminé engasga, depois levanta.
    "atordoada": anim(1.5, {
        "raiz": {"position": k((0, Z), (0.2, (0, -4, 0)), (1.1, (0, -4, 0)), (1.5, Z))},
        "coxa_esq": {"rotation": k((0, Z), (0.2, (-40, 0, 0)), (1.1, (-40, 0, 0)), (1.5, Z))},
        "coxa_dir": {"rotation": k((0, Z), (0.2, (-40, 0, 0)), (1.1, (-40, 0, 0)), (1.5, Z))},
        "canela_esq": {"rotation": k((0, Z), (0.2, (70, 0, 0)), (1.1, (70, 0, 0)), (1.5, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.2, (70, 0, 0)), (1.1, (70, 0, 0)), (1.5, Z))},
        "corpo": {"rotation": k((0, Z), (0.3, (0, 0, 12)), (0.5, (0, 0, -12)), (0.7, (0, 0, 10)), (0.9, (0, 0, -8)), (1.1, Z))},
        "pescoco": {"rotation": segura(1.1, (0, Z), (0.2, (35, 0, 0)))},
        "chamine": {"scale": k((0, (1, 1, 1)), (0.3, (1.3, 0.7, 1.3)), (0.6, (1, 1, 1)), (0.9, (1.3, 0.7, 1.3)), (1.2, (1, 1, 1)))},
    }),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "andarilho_de_pistao", ANIMACOES)
