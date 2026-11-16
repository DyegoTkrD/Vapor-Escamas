"""Fonte das animações do cão de caça mecânico (PLAN-0010). Gera cao_mecanico.animation.json.

    uv run modelos/cao_mecanico_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/cao_mecanico.animation.json

Durações batem com data/vaporescama/monstro/cao_mecanico.json (DadosMonstroTest).
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

ACESA = (1.5, 1.5, 1.5)

ANIMACOES = {
    "idle": anim(2.0, {
        "cauda": {"rotation": k((0, (0, -15, 0)), (0.5, (0, 15, 0)), (1.0, (0, -15, 0)), (1.5, (0, 15, 0)), (2.0, (0, -15, 0)))},
        "cabeca": {"rotation": k((0, Z), (1.0, (5, 0, 0)), (2.0, Z))},
    }, loop=True),
    # Trote.
    "walk": anim(0.6, {
        "pata_frente_esq": {"rotation": k((0, (25, 0, 0)), (0.3, (-25, 0, 0)), (0.6, (25, 0, 0)))},
        "pata_tras_dir": {"rotation": k((0, (25, 0, 0)), (0.3, (-25, 0, 0)), (0.6, (25, 0, 0)))},
        "pata_frente_dir": {"rotation": k((0, (-25, 0, 0)), (0.3, (25, 0, 0)), (0.6, (-25, 0, 0)))},
        "pata_tras_esq": {"rotation": k((0, (-25, 0, 0)), (0.3, (25, 0, 0)), (0.6, (-25, 0, 0)))},
        "corpo": {"position": k((0, Z), (0.15, (0, 0.5, 0)), (0.3, Z), (0.45, (0, 0.5, 0)), (0.6, Z))},
        "cauda": {"rotation": k((0, (0, -10, 0)), (0.3, (0, 10, 0)), (0.6, (0, -10, 0)))},
    }, loop=True),
    # Mordida (aviso 0,6 s): rosna de cabeça baixa, mandíbula aberta, fornalha acesa; fecha em 0,15 s.
    "telegraph.mordida": anim(0.6, {
        "cabeca": {"rotation": segura(0.6, (0, Z), (0.2, (12, 0, 0)))},
        "mandibula": {"rotation": segura(0.6, (0, Z), (0.2, (30, 0, 0)))},
        "corpo": {"rotation": segura(0.6, (0, Z), (0.2, (5, 0, 0)))},
        "fornalha": {"scale": segura(0.6, (0, (1, 1, 1)), (0.3, ACESA))},
    }),
    "attack.mordida": anim(0.15, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (0.075, (-5, 0, 0)), (0.15, (-5, 0, 0)))},
        "mandibula": {"rotation": k((0, (30, 0, 0)), (0.075, Z), (0.15, Z))},
        "corpo": {"rotation": k((0, (5, 0, 0)), (0.15, (5, 0, 0))), "position": k((0, Z), (0.075, (0, 0, -2)), (0.15, (0, 0, -2)))},
        "fornalha": {"scale": k((0, ACESA), (0.15, (1, 1, 1)))},
    }),
    "recover.mordida": anim(0.5, {
        "cabeca": {"rotation": k((0, (-5, 0, 0)), (0.5, Z))},
        "corpo": {"rotation": k((0, (5, 0, 0)), (0.5, Z)), "position": k((0, (0, 0, -2)), (0.5, Z))},
    }),
    # Bote (aviso 0,8 s): agacha nas patas de trás, segura; salta 0,2 s.
    "telegraph.bote": anim(0.8, {
        "corpo": {"rotation": segura(0.8, (0, Z), (0.3, (-15, 0, 0))), "position": segura(0.8, (0, Z), (0.3, (0, -2, 2)))},
        "pata_tras_esq": {"rotation": segura(0.8, (0, Z), (0.3, (30, 0, 0)))},
        "pata_tras_dir": {"rotation": segura(0.8, (0, Z), (0.3, (30, 0, 0)))},
        "cabeca": {"rotation": segura(0.8, (0, Z), (0.3, (10, 0, 0)))},
        "fornalha": {"scale": segura(0.8, (0, (1, 1, 1)), (0.4, ACESA))},
    }),
    "attack.bote": anim(0.2, {
        "corpo": {"rotation": k((0, (-15, 0, 0)), (0.1, (10, 0, 0)), (0.2, (10, 0, 0))),
                  "position": k((0, (0, -2, 2)), (0.1, (0, 2, -8)), (0.2, (0, 0, -8)))},
        "pata_frente_esq": {"rotation": k((0, Z), (0.1, (-60, 0, 0)), (0.2, (-60, 0, 0)))},
        "pata_frente_dir": {"rotation": k((0, Z), (0.1, (-60, 0, 0)), (0.2, (-60, 0, 0)))},
        "mandibula": {"rotation": k((0, Z), (0.1, (30, 0, 0)), (0.2, Z))},
        "fornalha": {"scale": k((0, ACESA), (0.2, (1, 1, 1)))},
    }),
    "recover.bote": anim(0.7, {
        "corpo": {"rotation": k((0, (10, 0, 0)), (0.7, Z)), "position": k((0, (0, 0, -8)), (0.7, Z))},
        "pata_frente_esq": {"rotation": k((0, (-60, 0, 0)), (0.4, Z), (0.7, Z))},
        "pata_frente_dir": {"rotation": k((0, (-60, 0, 0)), (0.4, Z), (0.7, Z))},
    }),
    # Morte (1 s, segura): tomba de lado, a fornalha apaga.
    "death": anim(1.0, {
        "raiz": {"rotation": segura(1.0, (0, Z), (0.6, (0, 0, 90))), "position": segura(1.0, (0, Z), (0.6, (0, 3, 0)))},
        "fornalha": {"scale": segura(1.0, (0, (1, 1, 1)), (0.8, (0.3, 0.3, 0.3)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "cao_mecanico", ANIMACOES)
