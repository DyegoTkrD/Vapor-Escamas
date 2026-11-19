"""Fonte das animações do zangão de latão (PLAN-0028). Gera zangao_de_latao.animation.json.

    uv run modelos/zangao_de_latao_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/zangao_de_latao.animation.json

Durações batem com data/vaporescama/monstro/zangao_de_latao.json (DadosMonstroTest). Voa sempre: idle e walk batem asas.
A ferroada mergulha (quem desce é o servidor, `ZangaoDeLatao.aoMudar`); a animação dobra o abdômen e aponta o ferrão.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura


def asas(periodo=0.1, amp=35):
    ossos = {}
    for n in ("asa1", "asa2"):
        for lado, sinal in (("esq", 1), ("dir", -1)):
            ossos[f"{n}_{lado}"] = {"rotation": k((0, (0, 0, amp * sinal)), (periodo / 2, (0, 0, -amp * sinal)), (periodo, (0, 0, amp * sinal)))}
    return ossos


ANIMACOES = {
    "idle": anim(1.0, {**asas(), "corpo": {"position": k((0, Z), (0.5, (0, 0.6, 0)), (1.0, Z))}}, loop=True),
    "walk": anim(1.0, {**asas(0.08), "corpo": {"rotation": k((0, (8, 0, 0)), (1.0, (8, 0, 0)))}}, loop=True),

    # Ferroada (aviso 0,6 s): para no ar, dobra o abdômen para a frente e aponta o ferrão; as asas aceleram.
    "telegraph.ferroada": anim(0.6, {
        **asas(0.06, 45),
        "abdomen": {"rotation": segura(0.6, (0, Z), (0.3, (60, 0, 0)))},
        "corpo": {"rotation": segura(0.6, (0, Z), (0.3, (-15, 0, 0)))},
    }),
    "attack.ferroada": anim(0.2, {
        **asas(0.06, 45),
        "abdomen": {"rotation": k((0, (60, 0, 0)), (0.07, (100, 0, 0)), (0.2, (100, 0, 0)))},
        "corpo": {"rotation": k((0, (-15, 0, 0)), (0.07, (25, 0, 0)), (0.2, (25, 0, 0)))},
    }),
    # Recuperação longa (1,2 s), embaixo, na altura do alvo: as asas lentas, o ferrão preso à frente.
    "recover.ferroada": anim(1.2, {
        **asas(0.2, 20),
        "abdomen": {"rotation": k((0, (100, 0, 0)), (0.8, (100, 0, 0)), (1.2, Z))},
        "corpo": {"rotation": k((0, (25, 0, 0)), (1.2, Z))},
    }),

    # Zumbido (aviso 0,7 s): abre as asas para baixo e incha o abdômen; golpe: rajada para baixo.
    "telegraph.zumbido": anim(0.7, {
        **asas(0.1, 25),
        "abdomen": {"scale": segura(0.7, (0, (1, 1, 1)), (0.4, (1.15, 1.15, 1.15)))},
        "corpo": {"position": segura(0.7, (0, Z), (0.4, (0, 1, 0)))},
    }),
    "attack.zumbido": anim(0.2, {
        **asas(0.04, 60),
        "abdomen": {"scale": k((0, (1.15, 1.15, 1.15)), (0.2, (1, 1, 1)))},
        "corpo": {"position": k((0, (0, 1, 0)), (0.2, (0, -0.5, 0)))},
    }),
    "recover.zumbido": anim(0.8, {
        **asas(0.1, 30),
        "corpo": {"position": k((0, (0, -0.5, 0)), (0.8, Z))},
    }),

    # Morte (1 s, segura): as asas param abertas e ele cai de lado.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.5, (0, 0, 90))), "position": segura(1.0, (0, Z), (0.5, (0, -2, 0)))},
        **{f"{n}_{l}": {"rotation": segura(1.0, (0, Z), (0.3, (0, 0, 40 if l == "esq" else -40)))} for n in ("asa1", "asa2") for l in ("esq", "dir")},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "zangao_de_latao", ANIMACOES)
