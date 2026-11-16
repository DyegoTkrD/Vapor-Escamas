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
    "telegraph.investida": {"animation_length": 1.0, "bones": {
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

Z = (0, 0, 0)


def segura(t_fim, *pares):
    """Keyframes que chegam na pose e seguram até t_fim."""
    ult = pares[-1]
    return k(*pares, (t_fim, ult[1]))


def anim(dur, ossos, loop=False):
    a = {"animation_length": dur, "bones": ossos}
    if loop:
        a["loop"] = loop
    return a


AGACHADO = {  # pose final do telegraph da investida, ponto de partida do golpe
    "corpo": {"position": [0, -3, 0], "rotation": [8, 0, 0]}, "pescoco": [22, 0, 0], "cabeca": [-18, 0, 0],
}

ANIMACOES.update({
    # Anda (1 s): pernas alternadas, corpo balança, cauda contrabalança.
    "walk": anim(1.0, {
        "coxa_esq": {"rotation": k((0, (20, 0, 0)), (0.5, (-20, 0, 0)), (1, (20, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-20, 0, 0)), (0.5, (20, 0, 0)), (1, (-20, 0, 0)))},
        "canela_esq": {"rotation": k((0, Z), (0.25, (-25, 0, 0)), (0.5, Z), (1, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.5, Z), (0.75, (-25, 0, 0)), (1, Z))},
        "corpo": {"position": k((0, Z), (0.25, (0, 0.8, 0)), (0.5, Z), (0.75, (0, 0.8, 0)), (1, Z)),
                  "rotation": k((0, (0, 0, -3)), (0.5, (0, 0, 3)), (1, (0, 0, -3)))},
        "cauda": {"rotation": k((0, (0, 6, 0)), (0.5, (0, -6, 0)), (1, (0, 6, 0)))},
        "pescoco": {"rotation": k((0, (2, 0, 0)), (0.5, (-2, 0, 0)), (1, (2, 0, 0)))},
    }, loop=True),

    # Investida: o golpe é a corrida (0,8 s, o servidor move o corpo); recuperação lenta com a cabeça baixa e exposta.
    "attack.investida": anim(0.8, {
        "corpo": {"position": k((0, (0, -3, 0)), (0.8, (0, -2, 0))), "rotation": k((0, (8, 0, 0)), (0.8, (14, 0, 0)))},
        "pescoco": {"rotation": k((0, (22, 0, 0)), (0.8, (28, 0, 0)))},
        "cabeca": {"rotation": k((0, (-18, 0, 0)), (0.8, (-20, 0, 0)))},
        "coxa_esq": {"rotation": k((0, (30, 0, 0)), (0.2, (-30, 0, 0)), (0.4, (30, 0, 0)), (0.6, (-30, 0, 0)), (0.8, (30, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-30, 0, 0)), (0.2, (30, 0, 0)), (0.4, (-30, 0, 0)), (0.6, (30, 0, 0)), (0.8, (-30, 0, 0)))},
        "asa_esq": {"rotation": segura(0.8, (0, Z), (0.1, (0, -20, 15)))},
        "asa_dir": {"rotation": segura(0.8, (0, Z), (0.1, (0, 20, -15)))},
    }),
    "recover.investida": anim(1.2, {
        "corpo": {"position": k((0, (0, -2, 0)), (0.3, (0, -4, 0)), (1.2, Z)), "rotation": k((0, (14, 0, 0)), (0.3, (16, 0, 0)), (1.2, Z))},
        "pescoco": {"rotation": k((0, (28, 0, 0)), (0.3, (35, 0, 0)), (0.9, (35, 0, 0)), (1.2, Z))},
        "cabeca": {"rotation": k((0, (-20, 0, 0)), (0.3, (-5, 0, 0)), (1.2, Z))},
        "mandibula": {"rotation": k((0, Z), (0.3, (12, 0, 0)), (1.0, (12, 0, 0)), (1.2, Z))},
    }),

    # Golpe de cauda (PLAN-0014): varrida de ~270° por trás, com a fresta na frente da cabeça. No aviso o servidor vira
    # o flanco para o alvo; a animação enrola a cauda num lado (0,8 s), varre até o outro passando por trás (0,3 s:
    # tronco e os três ossos da cauda somam ~130° de cada lado) e volta devagar (1 s).
    "telegraph.cauda": anim(0.8, {
        "corpo": {"position": segura(0.8, (0, Z), (0.4, (0, -1.5, 0))),
                  "rotation": segura(0.8, (0, Z), (0.5, (0, 45, 0)))},
        "cauda": {"rotation": segura(0.8, (0, Z), (0.5, (0, 35, 0)))},
        "cauda_meio": {"rotation": segura(0.8, (0, Z), (0.6, (0, 30, 0)))},
        "cauda_ponta": {"rotation": segura(0.8, (0, Z), (0.7, (0, 20, 0)))},
        "pescoco": {"rotation": segura(0.8, (0, Z), (0.5, (0, -35, 0)))},
        "coxa_esq": {"rotation": segura(0.8, (0, Z), (0.4, (-8, 0, 0)))},
        "coxa_dir": {"rotation": segura(0.8, (0, Z), (0.4, (-8, 0, 0)))},
    }),
    "attack.cauda": anim(0.3, {
        "corpo": {"position": k((0, (0, -1.5, 0)), (0.3, (0, -1.5, 0))),
                  "rotation": k((0, (0, 45, 0)), (0.15, Z), (0.3, (0, -45, 0)))},
        "cauda": {"rotation": k((0, (0, 35, 0)), (0.15, Z), (0.3, (0, -35, 0)))},
        "cauda_meio": {"rotation": k((0, (0, 30, 0)), (0.15, Z), (0.3, (0, -30, 0)))},
        "cauda_ponta": {"rotation": k((0, (0, 20, 0)), (0.15, Z), (0.3, (0, -20, 0)))},
        "pescoco": {"rotation": k((0, (0, -35, 0)), (0.3, (0, 35, 0)))},
        "coxa_esq": {"rotation": k((0, (-8, 0, 0)), (0.3, (-8, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-8, 0, 0)), (0.3, (-8, 0, 0)))},
    }),
    "recover.cauda": anim(1.0, {
        "corpo": {"position": k((0, (0, -1.5, 0)), (0.6, Z), (1.0, Z)),
                  "rotation": k((0, (0, -45, 0)), (1.0, Z))},
        "cauda": {"rotation": k((0, (0, -35, 0)), (0.6, (0, -15, 0)), (1.0, Z))},
        "cauda_meio": {"rotation": k((0, (0, -30, 0)), (1.0, Z))},
        "cauda_ponta": {"rotation": k((0, (0, -20, 0)), (1.0, Z))},
        "pescoco": {"rotation": k((0, (0, 35, 0)), (1.0, Z))},
        "coxa_esq": {"rotation": k((0, (-8, 0, 0)), (0.6, Z), (1.0, Z))},
        "coxa_dir": {"rotation": k((0, (-8, 0, 0)), (0.6, Z), (1.0, Z))},
    }),

    # Jato de vapor: válvulas tremem e assobiam ~1,5 s (GDD); jato de 1 s com a boca aberta; recuperação ofegante.
    "telegraph.jato": anim(1.5, {
        "valvulas": {"scale": k((0, (1, 1, 1)), (0.3, (1.1, 1.25, 1.1)), (0.45, (1, 1.1, 1)), (0.6, (1.1, 1.3, 1.1)),
                                (0.75, (1, 1.15, 1)), (0.9, (1.1, 1.3, 1.1)), (1.5, (1.15, 1.35, 1.15)))},
        "pescoco": {"rotation": segura(1.5, (0, Z), (0.5, (-15, 0, 0)))},
        "cabeca": {"rotation": segura(1.5, (0, Z), (0.5, (-10, 0, 0)))},
        "corpo": {"position": segura(1.5, (0, Z), (0.5, (0, 1, 1)))},
        "asa_esq": {"rotation": segura(1.5, (0, Z), (0.5, (0, 0, 15)))},
        "asa_dir": {"rotation": segura(1.5, (0, Z), (0.5, (0, 0, -15)))},
    }),
    "attack.jato": anim(1.0, {
        "pescoco": {"rotation": k((0, (-15, 0, 0)), (0.1, (10, 0, 0)), (1.0, (10, 0, 0)))},
        "cabeca": {"rotation": k((0, (-10, 0, 0)), (0.1, (5, 0, 0)), (1.0, (5, 0, 0)))},
        "mandibula": {"rotation": k((0, Z), (0.1, (30, 0, 0)), (1.0, (30, 0, 0)))},
        "valvulas": {"scale": k((0, (1.15, 1.35, 1.15)), (0.1, (1, 0.9, 1)), (1.0, (1, 0.9, 1)))},
        "corpo": {"position": k((0, (0, 1, 1)), (0.1, (0, 0, -1)), (1.0, (0, 0, -1)))},
    }),
    "recover.jato": anim(1.2, {
        "pescoco": {"rotation": k((0, (10, 0, 0)), (0.4, (25, 0, 0)), (0.8, (20, 0, 0)), (1.2, Z))},
        "mandibula": {"rotation": k((0, (30, 0, 0)), (0.3, (15, 0, 0)), (0.6, (20, 0, 0)), (1.2, Z))},
        "corpo": {"position": k((0, (0, 0, -1)), (0.3, (0, -1.5, 0)), (0.6, (0, -0.5, 0)), (0.9, (0, -1.5, 0)), (1.2, Z))},
    }),

    # Superaquecimento (vida < 30%): para, se fecha nas asas e treme 2 s; golpe na cabeça interrompe.
    "telegraph.superaquecimento": anim(2.0, {
        "corpo": {"position": segura(2.0, (0, Z), (0.4, (0, -2, 0))),
                  "rotation": k((0, Z), (0.4, (0, 0, 2)), (0.5, (0, 0, -2)), (0.6, (0, 0, 2)), (0.7, (0, 0, -2)), (0.8, (0, 0, 2)),
                                (0.9, (0, 0, -2)), (1.0, (0, 0, 3)), (1.1, (0, 0, -3)), (1.2, (0, 0, 3)), (1.3, (0, 0, -3)),
                                (1.4, (0, 0, 4)), (1.5, (0, 0, -4)), (1.6, (0, 0, 4)), (1.7, (0, 0, -4)), (1.8, (0, 0, 4)), (2.0, Z))},
        "asa_esq": {"rotation": segura(2.0, (0, Z), (0.4, (0, -40, -25)))},
        "asa_dir": {"rotation": segura(2.0, (0, Z), (0.4, (0, 40, 25)))},
        "pescoco": {"rotation": segura(2.0, (0, Z), (0.4, (15, 0, 0)))},
        "placas": {"scale": segura(2.0, (0, (1, 1, 1)), (2.0, (1.2, 1.5, 1.2)))},
    }),
    "attack.superaquecimento": anim(0.3, {
        "asa_esq": {"rotation": k((0, (0, -40, -25)), (0.1, (0, 20, 50)), (0.3, (0, 20, 50)))},
        "asa_dir": {"rotation": k((0, (0, 40, 25)), (0.1, (0, -20, -50)), (0.3, (0, -20, -50)))},
        "pescoco": {"rotation": k((0, (15, 0, 0)), (0.1, (-30, 0, 0)), (0.3, (-30, 0, 0)))},
        "mandibula": {"rotation": k((0, Z), (0.1, (35, 0, 0)), (0.3, (35, 0, 0)))},
        "corpo": {"position": k((0, (0, -2, 0)), (0.1, (0, 2, 0)), (0.3, (0, 1, 0)))},
    }),

    # Tombo: cai de lado e fica exposto; levantar faz parte da mesma animação.
    # Desaba de barriga e balança a cabeça, tonto. Não cai de lado: de lado é a morte (o Dyego confundiu os dois).
    "stagger": anim(2.5, {
        "raiz": {"rotation": k((0, Z), (0.3, (0, 0, 10)), (2.0, (0, 0, 10)), (2.5, Z)),
                 "position": k((0, Z), (0.3, (0, -5, 0)), (2.0, (0, -5, 0)), (2.5, Z))},
        "pescoco": {"rotation": k((0, Z), (0.3, (30, 0, 0)), (0.8, (30, 18, 0)), (1.3, (30, -18, 0)), (1.8, (30, 12, 0)),
                                  (2.0, (30, 0, 0)), (2.5, Z))},
        "mandibula": {"rotation": k((0, Z), (0.4, (20, 0, 0)), (1.9, (20, 0, 0)), (2.5, Z))},
        "coxa_esq": {"rotation": k((0, Z), (0.5, (-20, 0, 0)), (0.9, (15, 0, 0)), (1.3, (-20, 0, 0)), (2.5, Z))},
    }),

    "break.chifre": anim(0.5, {
        "cabeca": {"rotation": k((0, Z), (0.1, (25, 15, 0)), (0.5, Z))},
        "pescoco": {"rotation": k((0, Z), (0.1, (-10, 0, 0)), (0.5, Z))},
    }),
    "break.cauda": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (-8, 0, 0)), (0.5, Z))},
        "pescoco": {"rotation": k((0, Z), (0.1, (-30, 0, 0)), (0.5, Z))},
        "mandibula": {"rotation": k((0, Z), (0.1, (30, 0, 0)), (0.5, Z))},
    }),

    # Morte: desaba de lado e segura a pose.
    "death": anim(2.0, {
        "raiz": {"rotation": segura(2.0, (0, Z), (0.8, (0, 0, 85))), "position": segura(2.0, (0, Z), (0.8, (0, -7, 0)))},
        "pescoco": {"rotation": segura(2.0, (0, Z), (1.0, (25, 0, -30)))},
        "cabeca": {"rotation": segura(2.0, (0, Z), (1.2, (10, 0, 0)))},
        "mandibula": {"rotation": segura(2.0, (0, Z), (1.2, (25, 0, 0)))},
        "asa_esq": {"rotation": segura(2.0, (0, Z), (1.0, (0, 30, 60)))},
        "cauda": {"rotation": segura(2.0, (0, Z), (1.4, (0, 20, 0)))},
    }, loop="hold_on_last_frame"),
})

if __name__ == "__main__":
    with open(sys.argv[1], "w", encoding="utf-8") as f:
        json.dump({"format_version": "1.8.0", "animations": ANIMACOES}, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(f"caldrax: {len(ANIMACOES)} animações")
