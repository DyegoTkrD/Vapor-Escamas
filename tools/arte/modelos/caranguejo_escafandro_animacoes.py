"""Fonte das animações do caranguejo-escafandro (PLAN-0029). Gera caranguejo_escafandro.animation.json.

    uv run modelos/caranguejo_escafandro_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/caranguejo_escafandro.animation.json

Durações batem com data/vaporescama/monstro/caranguejo_escafandro.json (DadosMonstroTest). Anda de lado, as patas
alternadas. O aviso da pinça (1,2 s, o mais longo do mob) ergue a pinça grande e a abre devagar, com o cilindro à
vista; o golpe fecha de uma vez. A estocada recolhe a garra pequena.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

PATAS = [f"pata{i}_{l}" for i in range(1, 5) for l in ("esq", "dir")]


def passo(periodo, amplitude):
    ossos = {}
    for n in PATAS:
        i, lado = int(n[4]), n[-3:]
        fase = (i + (0 if lado == "esq" else 1)) % 2
        a = amplitude if fase else -amplitude
        ossos[n] = {"rotation": k((0, (0, a, 0)), (periodo / 2, (0, -a, 0)), (periodo, (0, a, 0)))}
    return ossos


ANIMACOES = {
    "idle": anim(2.0, {
        "olho_esq": {"rotation": k((0, Z), (1.0, (0, 0, 10)), (2.0, Z))},
        "olho_dir": {"rotation": k((0, Z), (1.0, (0, 0, -10)), (2.0, Z))},
        "pinca_dedo": {"rotation": k((0, Z), (1.0, (8, 0, 0)), (2.0, Z))},
    }, loop=True),
    "walk": anim(0.8, {
        **passo(0.8, 15),
        "corpo": {"position": k((0, Z), (0.2, (0, 0.5, 0)), (0.4, Z), (0.6, (0, 0.5, 0)), (0.8, Z))},
    }, loop=True),

    # Pinça (aviso 1,2 s): ergue a pinça grande e abre devagar; golpe de 0,2 s fecha batendo à frente.
    "telegraph.pinca": anim(1.2, {
        "pinca": {"rotation": segura(1.2, (0, Z), (0.8, (-35, -15, 0)))},
        "pinca_dedo": {"rotation": segura(1.2, (0, Z), (0.4, (15, 0, 0)), (1.0, (40, 0, 0)))},
        "corpo": {"rotation": segura(1.2, (0, Z), (0.8, (0, 0, -5)))},
    }),
    "attack.pinca": anim(0.2, {
        "pinca": {"rotation": k((0, (-35, -15, 0)), (0.07, (10, 0, 0)), (0.2, (10, 0, 0)))},
        "pinca_dedo": {"rotation": k((0, (40, 0, 0)), (0.07, Z), (0.2, Z))},
        "corpo": {"rotation": k((0, (0, 0, -5)), (0.07, Z), (0.2, Z))},
    }),
    "recover.pinca": anim(1.2, {
        "pinca": {"rotation": k((0, (10, 0, 0)), (1.2, Z))},
    }),

    # Estocada (aviso 0,6 s): recolhe a garra; golpe de 0,15 s estoca.
    "telegraph.estocada": anim(0.6, {
        "garra": {"rotation": segura(0.6, (0, Z), (0.4, (0, -30, 0))), "position": segura(0.6, (0, Z), (0.4, (0, 0, 2)))},
    }),
    "attack.estocada": anim(0.15, {
        "garra": {"rotation": k((0, (0, -30, 0)), (0.07, Z), (0.15, Z)), "position": k((0, (0, 0, 2)), (0.07, (0, 0, -4)), (0.15, (0, 0, -4)))},
    }),
    "recover.estocada": anim(0.7, {
        "garra": {"position": k((0, (0, 0, -4)), (0.7, Z))},
    }),

    "break.carapaca": anim(0.5, {
        "corpo": {"position": k((0, Z), (0.1, (0, -1, 0)), (0.5, Z)), "rotation": k((0, Z), (0.1, (0, 0, 6)), (0.3, (0, 0, -4)), (0.5, Z))},
    }),
    # Morte (1 s, segura): as patas cedem e o corpo cai no chão.
    "death": anim(1.0, {
        "corpo": {"position": segura(1.0, (0, Z), (0.6, (0, -3, 0)))},
        **{n: {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 30 if n.endswith("esq") else -30)))} for n in PATAS},
        "pinca": {"rotation": segura(1.0, (0, Z), (0.6, (20, 0, 0)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "caranguejo_escafandro", ANIMACOES)
