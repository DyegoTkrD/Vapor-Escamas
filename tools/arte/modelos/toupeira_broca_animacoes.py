"""Fonte das animações da Toupeira-broca (PLAN-0036). Gera toupeira_broca.animation.json.

    uv run modelos/toupeira_broca_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/toupeira_broca.animation.json

Durações batem com data/vaporescama/monstro/toupeira_broca.json (DadosMonstroTest). Enterrada ela não se desenha (o
servidor a deixa invisível depois de `mergulho`, 8 ticks): o aviso dos ataques subterrâneos é o rastro no chão, não a
pose. Por isso o telegraph da emersão, do túnel e do desabamento é só o mergulho (0,4 s) e o corpo fica sob o piso; o
que se vê de novo é a saída: na emersão, o golpe (irrompe) e a recuperação com meio corpo de fora, a broca ao alcance;
no túnel e no desabamento, a recuperação.
- broca: a cabeça baixa e a broca gira (faísca vem do servidor);
- patada: ergue as duas garras;
- investida (o túnel sem a broca): agachada, as garras cavando o chão.
Rotação X positiva abaixa a frente do osso (o mesmo sentido da aranha); a broca gira em Z, que é o eixo dela.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

FUNDO = (0, -52, 0)  # o corpo inteiro sob o piso
MEIO = (0, -10, 4)   # meio corpo de fora, a anca enterrada


def mergulho(dur):
    """Telegraph dos subterrâneos: mergulha de focinho em 0,4 s e fica sob o piso (invisível pelo resto do aviso)."""
    return anim(dur, {
        "raiz": {"position": segura(dur, (0, Z), (0.15, (0, -6, -4)), (0.4, FUNDO))},
        "corpo": {"rotation": segura(dur, (0, Z), (0.15, (35, 0, 0)), (0.4, (35, 0, 0)))},
        "garras": {"rotation": segura(dur, (0, Z), (0.1, (-40, 0, 0)), (0.25, (30, 0, 0)), (0.4, (30, 0, 0)))},
    })


def sob(dur):
    """O golpe dado enterrada: nada a ver, o corpo segue sob o piso."""
    return anim(dur, {"raiz": {"position": k((0, FUNDO), (dur, FUNDO))}})


def sai(dur):
    """Sai do chão na recuperação: sobe de cabeça e assenta."""
    return anim(dur, {
        "raiz": {"position": k((0, FUNDO), (0.35, (0, -4, 0)), (dur, Z))},
        "corpo": {"rotation": k((0, (-30, 0, 0)), (0.35, (-12, 0, 0)), (dur, Z))},
        "garras": {"rotation": k((0, (-50, 0, 0)), (0.35, (-20, 0, 0)), (dur, Z))},
    })


ANIMACOES = {
    # Parada (3 s): respira, a chaminé pulsa, a broca gira devagar.
    "idle": anim(3.0, {
        "corpo": {"position": k((0, Z), (1.5, (0, -0.5, 0)), (3.0, Z))},
        "chamine": {"scale": k((0, (1, 1, 1)), (1.5, (1.08, 1.08, 1.08)), (3.0, (1, 1, 1)))},
        "broca": {"rotation": k((0, Z), (3.0, (0, 0, 360)))},
    }, loop=True),
    # Anda (1 s): as patas da frente remam, o corpo balança.
    "walk": anim(1.0, {
        "garras": {"rotation": k((0, (-10, 0, 0)), (0.5, (15, 0, 0)), (1.0, (-10, 0, 0)))},
        "pata_tras_esq": {"rotation": k((0, (15, 0, 0)), (0.5, (-15, 0, 0)), (1.0, (15, 0, 0)))},
        "pata_tras_dir": {"rotation": k((0, (-15, 0, 0)), (0.5, (15, 0, 0)), (1.0, (-15, 0, 0)))},
        "corpo": {"rotation": k((0, (0, 0, -2)), (0.5, (0, 0, 2)), (1.0, (0, 0, -2)))},
    }, loop=True),
    "enterrar": mergulho(0.4),

    # Emersão (aviso 1,5 s): mergulha; o rastro corre no chão. Irrompe em 0,3 s; 1,5 s com meio corpo de fora.
    "telegraph.emersao": mergulho(1.5),
    "attack.emersao": anim(0.3, {
        "raiz": {"position": k((0, FUNDO), (0.15, (0, 4, -2)), (0.3, MEIO))},
        "corpo": {"rotation": k((0, (-45, 0, 0)), (0.15, (-30, 0, 0)), (0.3, (-14, 0, 0)))},
        "garras": {"rotation": k((0, (-80, 0, 0)), (0.3, (-30, 0, 0)))},
    }),
    "recover.emersao": anim(1.5, {
        "raiz": {"position": k((0, MEIO), (1.1, MEIO), (1.5, Z))},
        "corpo": {"rotation": k((0, (-14, 0, 0)), (1.1, (-14, 0, 0)), (1.5, Z))},
        "garras": {"rotation": k((0, (-30, 0, 0)), (0.6, (-25, 0, 0)), (1.1, (-30, 0, 0)), (1.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.5, (0, -8, 0)), (1.0, (0, 8, 0)), (1.5, Z))},
    }),

    # Broca (aviso 0,9 s): abaixa a cabeça e a broca gira cada vez mais rápido; estoca em 0,4 s; para, exposta, em 1 s.
    "telegraph.broca": anim(0.9, {
        "cabeca": {"rotation": segura(0.9, (0, Z), (0.3, (12, 0, 0)))},
        "raiz": {"position": segura(0.9, (0, Z), (0.3, (0, -2, 3)))},
        "broca": {"rotation": k((0, Z), (0.45, (0, 0, 540)), (0.9, (0, 0, 1440)))},
    }),
    "attack.broca": anim(0.4, {
        "cabeca": {"rotation": k((0, (12, 0, 0)), (0.1, (4, 0, 0)), (0.4, (4, 0, 0)))},
        "raiz": {"position": k((0, (0, -2, 3)), (0.1, (0, -1, -10)), (0.4, (0, -1, -10)))},
        "broca": {"rotation": k((0, Z), (0.4, (0, 0, 1080)))},
    }),
    "recover.broca": anim(1.0, {
        "cabeca": {"rotation": k((0, (4, 0, 0)), (0.2, (18, 0, 0)), (0.8, (18, 0, 0)), (1.0, Z))},
        "raiz": {"position": k((0, (0, -1, -10)), (1.0, Z))},
        "broca": {"rotation": k((0, Z), (0.3, (0, 0, 180)), (1.0, (0, 0, 200)))},
    }),

    # Patada (aviso 0,8 s): empina e ergue as duas garras; bate em 0,3 s; volta em 0,9 s.
    "telegraph.patada": anim(0.8, {
        "corpo": {"rotation": segura(0.8, (0, Z), (0.3, (-18, 0, 0)))},
        "garras": {"rotation": segura(0.8, (0, Z), (0.3, (-85, 0, 0)))},
        "raiz": {"position": segura(0.8, (0, Z), (0.3, (0, 2, 3)))},
    }),
    "attack.patada": anim(0.3, {
        "corpo": {"rotation": k((0, (-18, 0, 0)), (0.1, (8, 0, 0)), (0.3, (8, 0, 0)))},
        "garras": {"rotation": k((0, (-85, 0, 0)), (0.1, (25, 0, 0)), (0.3, (25, 0, 0)))},
        "raiz": {"position": k((0, (0, 2, 3)), (0.1, (0, 0, -3)), (0.3, (0, 0, -3)))},
    }),
    "recover.patada": anim(0.9, {
        "corpo": {"rotation": k((0, (8, 0, 0)), (0.9, Z))},
        "garras": {"rotation": k((0, (25, 0, 0)), (0.9, Z))},
        "raiz": {"position": k((0, (0, 0, -3)), (0.9, Z))},
    }),

    # Túnel (aviso 1,2 s): mergulha; a linha de terra cruza a arena. Golpe sob o piso (0,5 s); sai em 1,2 s.
    "telegraph.tunel": mergulho(1.2),
    "attack.tunel": sob(0.5),
    "recover.tunel": sai(1.2),
    # Investida (o túnel sem a broca, mesmos tempos): agacha e cava com as garras; arranca em 0,5 s.
    "telegraph.investida": anim(1.2, {
        "corpo": {"rotation": segura(1.2, (0, Z), (0.3, (10, 0, 0)))},
        "raiz": {"position": segura(1.2, (0, Z), (0.3, (0, -3, 4)))},
        "garras": {"rotation": k((0, Z), (0.3, (-30, 0, 0)), (0.5, (20, 0, 0)), (0.7, (-30, 0, 0)), (0.9, (20, 0, 0)), (1.2, (-30, 0, 0)))},
    }),
    "attack.investida": anim(0.5, {
        "corpo": {"rotation": k((0, (10, 0, 0)), (0.5, (6, 0, 0)))},
        "raiz": {"position": k((0, (0, -3, 4)), (0.1, (0, -1, -6)), (0.5, (0, -1, -6)))},
        "garras": {"rotation": k((0, (-30, 0, 0)), (0.25, (20, 0, 0)), (0.5, (-30, 0, 0)))},
    }),
    "recover.investida": anim(1.2, {
        "corpo": {"rotation": k((0, (6, 0, 0)), (1.2, Z))},
        "raiz": {"position": k((0, (0, -1, -6)), (1.2, Z))},
        "garras": {"rotation": k((0, (-30, 0, 0)), (1.2, Z))},
    }),

    # Desabamento (aviso 1,5 s): mergulha e bate no teto (a poeira vem do servidor). Golpe sob o piso; sai em 1 s.
    "telegraph.desabamento": mergulho(1.5),
    "attack.desabamento": sob(0.3),
    "recover.desabamento": sai(1.0),

    # Tombo (3 s): desaba de lado com a cabeça no chão: broca ao alcance.
    "stagger": anim(3.0, {
        "raiz": {"position": k((0, Z), (0.3, (0, -6, 0)), (2.5, (0, -6, 0)), (3.0, Z)),
                 "rotation": k((0, Z), (0.3, (0, 0, 18)), (2.5, (0, 0, 18)), (3.0, Z))},
        "cabeca": {"rotation": k((0, Z), (0.3, (16, 0, 0)), (1.2, (16, -8, 0)), (2.0, (16, 8, 0)), (2.5, (16, 0, 0)), (3.0, Z))},
        "garras": {"rotation": k((0, Z), (0.3, (30, 0, 0)), (2.5, (30, 0, 0)), (3.0, Z))},
    }),
    "break.broca": anim(0.5, {
        "cabeca": {"rotation": k((0, Z), (0.1, (-20, 0, 0)), (0.5, Z))},
        "raiz": {"position": k((0, Z), (0.1, (0, 0, 4)), (0.5, Z))},
    }),
    "break.garras": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (-12, 0, 0)), (0.5, Z))},
        "garras": {"rotation": k((0, Z), (0.1, (-40, 0, 0)), (0.5, Z))},
    }),
    # Morte (2 s, segura): tomba de lado e a chaminé apaga.
    "death": anim(2.0, {
        "raiz": {"position": segura(2.0, (0, Z), (1.2, (0, -8, 0))), "rotation": segura(2.0, (0, Z), (1.2, (0, 0, 70)))},
        "chamine": {"scale": segura(2.0, (0, (1, 1, 1)), (1.6, (0.6, 0.6, 0.6)))},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "toupeira_broca", ANIMACOES)
