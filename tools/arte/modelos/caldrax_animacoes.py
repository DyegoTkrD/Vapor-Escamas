"""Fonte das animações do Caldrax. Gera caldrax.animation.json.

    uv run modelos/caldrax_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/caldrax.animation.json

Nomes seguem o Estilo Visual: idle, walk, telegraph.<ataque>, attack.<ataque>, recover.<ataque>, stagger, break.<parte>, death.
Sinais conferidos na imagem de conferência: rotação X positiva abaixa a frente do osso.
"""
import json
import sys


def k(*pares):
    """Keyframes {tempo: [x, y, z]}."""
    return {f"{t:.2f}": list(v) for t, v in pares}


ANIMACOES = {
    # Respira (3 s): peito sobe e desce, cabeça acompanha, cauda balança atrasada.
    "idle": {"loop": True, "animation_length": 3.0, "bones": {
        "corpo": {"position": k((0, (0, 0, 0)), (1.5, (0, -0.6, 0)), (3, (0, 0, 0)))},
        "pescoco": {"rotation": k((0, (0, 0, 0)), (1.5, (4, 0, 0)), (3, (0, 0, 0)))},
        "cabeca": {"rotation": k((0, (0, 0, 0)), (1.5, (-3, 0, 0)), (3, (0, 0, 0)))},
        "mandibula": {"rotation": k((0, (0, 0, 0)), (1.2, (6, 0, 0)), (1.8, (6, 0, 0)), (3, (0, 0, 0)))},
        "cauda": {"rotation": k((0, (0, -5, 0)), (1.5, (0, 5, 0)), (3, (0, -5, 0)))},
        "cauda_meio": {"rotation": k((0, (0, -6, 0)), (0.5, (0, -8, 0)), (2, (0, 8, 0)), (3, (0, -6, 0)))},
        "cauda_ponta": {"rotation": k((0, (0, -6, 0)), (1, (0, -10, 0)), (2.5, (0, 10, 0)), (3, (0, -6, 0)))},
        "asa_esq": {"rotation": k((0, (0, 0, 0)), (1.5, (0, 0, -4)), (3, (0, 0, 0)))},
        "asa_dir": {"rotation": k((0, (0, 0, 0)), (1.5, (0, 0, 4)), (3, (0, 0, 0)))},
    }},
    # Investida, aviso (1 s, segura a pose): abaixa a cabeça, agacha e raspa as garras no chão.
    "telegraph.investida": {"loop": "hold_on_last_frame", "animation_length": 1.0, "bones": {
        "corpo": {"position": k((0, (0, 0, 0)), (0.3, (0, -3, 0)), (1, (0, -3, 0))),
                  "rotation": k((0, (0, 0, 0)), (0.3, (8, 0, 0)), (1, (8, 0, 0)))},
        "pescoco": {"rotation": k((0, (0, 0, 0)), (0.3, (22, 0, 0)), (1, (22, 0, 0)))},
        "cabeca": {"rotation": k((0, (0, 0, 0)), (0.3, (-18, 0, 0)), (1, (-18, 0, 0)))},
        "chifre": {"rotation": k((0, (0, 0, 0)), (0.3, (10, 0, 0)), (1, (10, 0, 0)))},
        "coxa_esq": {"rotation": k((0, (0, 0, 0)), (0.3, (-8, 0, 0)), (1, (-8, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (0, 0, 0)), (0.3, (-8, 0, 0)), (1, (-8, 0, 0)))},
        "canela_esq": {"rotation": k((0, (0, 0, 0)), (0.35, (-30, 0, 0)), (0.55, (15, 0, 0)), (0.75, (-30, 0, 0)), (1, (0, 0, 0)))},
        "canela_dir": {"rotation": k((0, (0, 0, 0)), (0.45, (15, 0, 0)), (0.65, (-30, 0, 0)), (0.85, (15, 0, 0)), (1, (0, 0, 0)))},
        "asa_esq": {"rotation": k((0, (0, 0, 0)), (0.3, (0, 0, 12)), (1, (0, 0, 12)))},
        "asa_dir": {"rotation": k((0, (0, 0, 0)), (0.3, (0, 0, -12)), (1, (0, 0, -12)))},
        "cauda": {"rotation": k((0, (0, 0, 0)), (0.3, (-12, 0, 0)), (1, (-12, 0, 0)))},
    }},
}

if __name__ == "__main__":
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump({"format_version": "1.8.0", "animations": ANIMACOES}, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(f"caldrax: {len(ANIMACOES)} animações")
