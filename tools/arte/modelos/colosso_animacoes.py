"""Fonte das animações do Colosso de fornalha (PLAN-0033). Gera colosso.animation.json.

    uv run modelos/colosso_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/colosso.animation.json

Durações batem com data/vaporescama/monstro/colosso.json (DadosMonstroTest). Cada telegraph é uma pose segurada que se
lê pela silhueta (Estilo Visual):
- soco_pistao: recolhe o braço-pistão para trás, o pistão chia; no golpe o tronco curva e o punho crava no chão à frente,
  e fica lá na recuperação (a janela do braço);
- varredura: gira o tronco para trás, o braço aberto;
- pisao: ergue o pé esquerdo;
- sopro: curva o tronco, a porta abre e a brasa cresce (a janela da porta, perto do chão);
- linha_de_montagem: endireita, ergue os dois braços, as chaminés pulsam (a sirene).
No tombo (stagger) ajoelha: o braço apoia no chão e o peito desce (Colosso.posicionarPartes mede as caixas destas poses).
Rotação X positiva abaixa a frente do osso; num braço pendurado, X negativo o leva para a frente.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

UM = (1, 1, 1)
ACESA = (1.3, 1.3, 1.3)

# Ajoelhado (tombo e começo da morte): coxas para a frente, canelas deitadas, o corpo desce e curva.
JOELHO = {
    "raiz": (0, -22, 0),
    "coxa": (-75, 0, 0),
    "canela": (95, 0, 0),
    "corpo": (30, 0, 0),
    "braco_pistao": (-30, 0, 0),
    "pistao": (0, -24, 0),
}
# Soco cravado (golpe e recuperação): agacha, curva o tronco e estende o pistão até o chão à frente.
SOCO = {
    "raiz": (0, -10, 0),
    "coxa": (-30, 0, 0),
    "canela": (30, 0, 0),
    "corpo": (60, 0, 0),
    "braco_pistao": (-60, 0, 0),
    "pistao": (0, -40, 0),
}
# Curvado no sopro: o tronco desce, a porta abre.
CURVA = (55, 0, 0)

ANIMACOES = {
    # Parado (3 s): a fornalha respira, as chaminés soltam pressão.
    "idle": anim(3.0, {
        "corpo": {"position": k((0, Z), (1.5, (0, -0.6, 0)), (3.0, Z))},
        "fornalha": {"scale": k((0, UM), (1.5, (1.1, 1.1, 1.1)), (3.0, UM))},
        "chamines": {"scale": k((0, UM), (0.3, (1.05, 1.12, 1.05)), (0.6, UM), (3.0, UM))},
    }, loop=True),
    # Anda (1,6 s): passo pesado, o tronco balança.
    "walk": anim(1.6, {
        "coxa_esq": {"rotation": k((0, (18, 0, 0)), (0.8, (-18, 0, 0)), (1.6, (18, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-18, 0, 0)), (0.8, (18, 0, 0)), (1.6, (-18, 0, 0)))},
        "canela_esq": {"rotation": k((0, Z), (0.4, (16, 0, 0)), (0.8, Z), (1.6, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.8, Z), (1.2, (16, 0, 0)), (1.6, Z))},
        "corpo": {"position": k((0, Z), (0.4, (0, 1.0, 0)), (0.8, Z), (1.2, (0, 1.0, 0)), (1.6, Z)),
                  "rotation": k((0, (0, 0, 3)), (0.8, (0, 0, -3)), (1.6, (0, 0, 3)))},
        "braco_esq": {"rotation": k((0, (-8, 0, 0)), (0.8, (8, 0, 0)), (1.6, (-8, 0, 0)))},
    }, loop=True),

    # Soco de pistão (aviso 1,2 s): o braço recua e o pistão chia; golpe de 0,4 s até o chão à frente; fica cravado 2 s.
    "telegraph.soco_pistao": anim(1.2, {
        "braco_pistao": {"rotation": segura(1.2, (0, Z), (0.4, (45, 0, 0)))},
        "pistao": {"position": segura(1.2, (0, Z), (0.4, (0, 3, 0)))},
        "corpo": {"rotation": segura(1.2, (0, Z), (0.4, (-8, -15, 0)))},
        "coxa_dir": {"rotation": segura(1.2, (0, Z), (0.4, (-15, 0, 0)))},
    }),
    "attack.soco_pistao": anim(0.4, {
        "raiz": {"position": k((0, Z), (0.15, SOCO["raiz"]), (0.4, SOCO["raiz"]))},
        "coxa_esq": {"rotation": k((0, Z), (0.15, SOCO["coxa"]), (0.4, SOCO["coxa"]))},
        "coxa_dir": {"rotation": k((0, (-15, 0, 0)), (0.15, SOCO["coxa"]), (0.4, SOCO["coxa"]))},
        "canela_esq": {"rotation": k((0, Z), (0.15, SOCO["canela"]), (0.4, SOCO["canela"]))},
        "canela_dir": {"rotation": k((0, Z), (0.15, SOCO["canela"]), (0.4, SOCO["canela"]))},
        "corpo": {"rotation": k((0, (-8, -15, 0)), (0.15, SOCO["corpo"]), (0.4, SOCO["corpo"]))},
        "braco_pistao": {"rotation": k((0, (45, 0, 0)), (0.15, SOCO["braco_pistao"]), (0.4, SOCO["braco_pistao"]))},
        "pistao": {"position": k((0, (0, 3, 0)), (0.15, SOCO["pistao"]), (0.4, SOCO["pistao"]))},
    }),
    "recover.soco_pistao": anim(2.0, {
        "raiz": {"position": k((0, SOCO["raiz"]), (1.5, SOCO["raiz"]), (2.0, Z))},
        "coxa_esq": {"rotation": k((0, SOCO["coxa"]), (1.5, SOCO["coxa"]), (2.0, Z))},
        "coxa_dir": {"rotation": k((0, SOCO["coxa"]), (1.5, SOCO["coxa"]), (2.0, Z))},
        "canela_esq": {"rotation": k((0, SOCO["canela"]), (1.5, SOCO["canela"]), (2.0, Z))},
        "canela_dir": {"rotation": k((0, SOCO["canela"]), (1.5, SOCO["canela"]), (2.0, Z))},
        "corpo": {"rotation": k((0, SOCO["corpo"]), (1.5, SOCO["corpo"]), (2.0, Z))},
        "braco_pistao": {"rotation": k((0, SOCO["braco_pistao"]), (1.5, SOCO["braco_pistao"]), (2.0, Z))},
        "pistao": {"position": k((0, SOCO["pistao"]), (1.5, SOCO["pistao"]), (2.0, Z))},
    }),

    # Varredura (aviso 0,9 s): gira o tronco para trás com o pistão aberto; varre em 0,4 s.
    "telegraph.varredura": anim(0.9, {
        "corpo": {"rotation": segura(0.9, (0, Z), (0.35, (0, 70, 0)))},
        "braco_pistao": {"rotation": segura(0.9, (0, Z), (0.35, (0, 0, 60)))},
        "braco_esq": {"rotation": segura(0.9, (0, Z), (0.35, (0, 0, -30)))},
    }),
    "attack.varredura": anim(0.4, {
        "corpo": {"rotation": k((0, (0, 70, 0)), (0.2, (0, -80, 0)), (0.4, (0, -80, 0)))},
        "braco_pistao": {"rotation": k((0, (0, 0, 60)), (0.4, (0, 0, 70)))},
        "braco_esq": {"rotation": k((0, (0, 0, -30)), (0.4, (0, 0, -40)))},
    }),
    "recover.varredura": anim(1.1, {
        "corpo": {"rotation": k((0, (0, -80, 0)), (1.1, Z))},
        "braco_pistao": {"rotation": k((0, (0, 0, 70)), (1.1, Z))},
        "braco_esq": {"rotation": k((0, (0, 0, -40)), (1.1, Z))},
    }),

    # Pisão (aviso 1,0 s): ergue o pé esquerdo bem alto; desce em 0,3 s.
    "telegraph.pisao": anim(1.0, {
        "coxa_esq": {"rotation": segura(1.0, (0, Z), (0.4, (-60, 0, 0)))},
        "canela_esq": {"rotation": segura(1.0, (0, Z), (0.4, (50, 0, 0)))},
        "corpo": {"rotation": segura(1.0, (0, Z), (0.4, (-6, 0, -6)))},
    }),
    "attack.pisao": anim(0.3, {
        "coxa_esq": {"rotation": k((0, (-60, 0, 0)), (0.1, (5, 0, 0)), (0.3, (5, 0, 0)))},
        "canela_esq": {"rotation": k((0, (50, 0, 0)), (0.1, Z), (0.3, Z))},
        "corpo": {"rotation": k((0, (-6, 0, -6)), (0.1, (6, 0, 3)), (0.3, (6, 0, 3))),
                  "position": k((0, Z), (0.1, (0, -2, 0)), (0.3, (0, -2, 0)))},
    }),
    "recover.pisao": anim(1.0, {
        "coxa_esq": {"rotation": k((0, (5, 0, 0)), (1.0, Z))},
        "corpo": {"rotation": k((0, (6, 0, 3)), (1.0, Z)), "position": k((0, (0, -2, 0)), (1.0, Z))},
    }),

    # Sopro (aviso 1,8 s): curva o tronco, a porta abre e a brasa cresce; o vapor sai por 1 s.
    "telegraph.sopro": anim(1.8, {
        "corpo": {"rotation": segura(1.8, (0, Z), (0.6, CURVA))},
        "coxa_esq": {"rotation": segura(1.8, (0, Z), (0.6, (-30, 0, 0)))},
        "coxa_dir": {"rotation": segura(1.8, (0, Z), (0.6, (-30, 0, 0)))},
        "canela_esq": {"rotation": segura(1.8, (0, Z), (0.6, (40, 0, 0)))},
        "canela_dir": {"rotation": segura(1.8, (0, Z), (0.6, (40, 0, 0)))},
        "porta_da_fornalha": {"rotation": segura(1.8, (0, Z), (0.8, (0, -100, 0)))},
        "fornalha": {"scale": segura(1.8, (0, UM), (1.2, ACESA))},
    }),
    "attack.sopro": anim(1.0, {
        "corpo": {"rotation": k((0, CURVA), (1.0, CURVA))},
        "coxa_esq": {"rotation": k((0, (-30, 0, 0)), (1.0, (-30, 0, 0)))},
        "coxa_dir": {"rotation": k((0, (-30, 0, 0)), (1.0, (-30, 0, 0)))},
        "canela_esq": {"rotation": k((0, (40, 0, 0)), (1.0, (40, 0, 0)))},
        "canela_dir": {"rotation": k((0, (40, 0, 0)), (1.0, (40, 0, 0)))},
        "porta_da_fornalha": {"rotation": k((0, (0, -100, 0)), (1.0, (0, -100, 0)))},
        "fornalha": {"scale": k((0, ACESA), (0.5, (1.5, 1.5, 1.5)), (1.0, ACESA))},
    }),
    "recover.sopro": anim(1.2, {
        "corpo": {"rotation": k((0, CURVA), (1.2, Z))},
        "coxa_esq": {"rotation": k((0, (-30, 0, 0)), (1.2, Z))},
        "coxa_dir": {"rotation": k((0, (-30, 0, 0)), (1.2, Z))},
        "canela_esq": {"rotation": k((0, (40, 0, 0)), (1.2, Z))},
        "canela_dir": {"rotation": k((0, (40, 0, 0)), (1.2, Z))},
        "porta_da_fornalha": {"rotation": k((0, (0, -100, 0)), (0.4, Z), (1.2, Z))},
        "fornalha": {"scale": k((0, ACESA), (1.2, UM))},
    }),

    # Linha de montagem (aviso 2 s): endireita, ergue os braços, as chaminés pulsam (a sirene); 0,5 s de chamada.
    "telegraph.linha_de_montagem": anim(2.0, {
        "braco_pistao": {"rotation": segura(2.0, (0, Z), (0.5, (-150, 0, 0)))},
        "braco_esq": {"rotation": segura(2.0, (0, Z), (0.5, (-150, 0, 0)))},
        "cabeca": {"rotation": segura(2.0, (0, Z), (0.5, (-30, 0, 0)))},
        "chamines": {"scale": k((0, UM), (0.25, (1.1, 1.3, 1.1)), (0.5, UM), (0.75, (1.1, 1.3, 1.1)), (1.0, UM),
                                (1.25, (1.1, 1.3, 1.1)), (1.5, UM), (1.75, (1.1, 1.3, 1.1)), (2.0, UM))},
    }),
    "attack.linha_de_montagem": anim(0.5, {
        "braco_pistao": {"rotation": k((0, (-150, 0, 0)), (0.2, (-60, 0, 0)), (0.5, (-60, 0, 0)))},
        "braco_esq": {"rotation": k((0, (-150, 0, 0)), (0.2, (-60, 0, 0)), (0.5, (-60, 0, 0)))},
        "cabeca": {"rotation": k((0, (-30, 0, 0)), (0.5, Z))},
    }),
    "recover.linha_de_montagem": anim(1.0, {
        "braco_pistao": {"rotation": k((0, (-60, 0, 0)), (1.0, Z))},
        "braco_esq": {"rotation": k((0, (-60, 0, 0)), (1.0, Z))},
    }),

    # Tombo (3 s, o tombo_duracao): ajoelha, apoia o pistão no chão; peito e braço ao alcance.
    "stagger": anim(3.0, {
        "raiz": {"position": k((0, Z), (0.3, JOELHO["raiz"]), (2.6, JOELHO["raiz"]), (3.0, Z))},
        "coxa_esq": {"rotation": k((0, Z), (0.3, JOELHO["coxa"]), (2.6, JOELHO["coxa"]), (3.0, Z))},
        "coxa_dir": {"rotation": k((0, Z), (0.3, JOELHO["coxa"]), (2.6, JOELHO["coxa"]), (3.0, Z))},
        "canela_esq": {"rotation": k((0, Z), (0.3, JOELHO["canela"]), (2.6, JOELHO["canela"]), (3.0, Z))},
        "canela_dir": {"rotation": k((0, Z), (0.3, JOELHO["canela"]), (2.6, JOELHO["canela"]), (3.0, Z))},
        "corpo": {"rotation": k((0, Z), (0.3, JOELHO["corpo"]), (2.6, JOELHO["corpo"]), (3.0, Z))},
        "braco_pistao": {"rotation": k((0, Z), (0.3, JOELHO["braco_pistao"]), (2.6, JOELHO["braco_pistao"]), (3.0, Z))},
        "pistao": {"position": k((0, Z), (0.3, JOELHO["pistao"]), (2.6, JOELHO["pistao"]), (3.0, Z))},
        "porta_da_fornalha": {"rotation": k((0, Z), (0.4, (0, -100, 0)), (2.6, (0, -100, 0)), (3.0, Z))},
        "fornalha": {"scale": k((0, UM), (0.4, ACESA), (2.6, ACESA), (3.0, UM))},
    }),

    "break.braco_pistao": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (0, 0, 12)), (0.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.1, (-15, 0, 0)), (0.5, Z))},
    }),
    "break.porta_da_fornalha": anim(0.5, {
        "corpo": {"rotation": k((0, Z), (0.1, (-12, 0, 0)), (0.5, Z))},
        "fornalha": {"scale": k((0, UM), (0.1, (1.6, 1.6, 1.6)), (0.5, (1.2, 1.2, 1.2)))},
    }),
    # Morte (2 s, segura): ajoelha e tomba para a frente, a fornalha apaga.
    "death": anim(2.0, {
        "raiz": {"position": segura(2.0, (0, Z), (0.5, JOELHO["raiz"]), (1.6, (0, -30, -20))),
                 "rotation": segura(2.0, (0, Z), (0.5, Z), (1.6, (80, 0, 0)))},
        "coxa_esq": {"rotation": segura(2.0, (0, Z), (0.5, JOELHO["coxa"]))},
        "coxa_dir": {"rotation": segura(2.0, (0, Z), (0.5, JOELHO["coxa"]))},
        "canela_esq": {"rotation": segura(2.0, (0, Z), (0.5, JOELHO["canela"]))},
        "canela_dir": {"rotation": segura(2.0, (0, Z), (0.5, JOELHO["canela"]))},
        "fornalha": {"scale": segura(2.0, (0, UM), (1.6, (0.2, 0.2, 0.2)))},
        "braco_pistao": {"rotation": segura(2.0, (0, Z), (1.0, (-40, 0, 30)))},
        "braco_esq": {"rotation": segura(2.0, (0, Z), (1.0, (-40, 0, -30)))},
    }, loop="hold_on_last_frame"),
}



def _haste(animacoes):
    """A haste acompanha a cabeça do pistão: 4 px de haste esticados até onde a cabeça desceu (escala em Y no pivô)."""
    for a in animacoes.values():
        pos = a["bones"].get("pistao", {}).get("position")
        if pos:
            a["bones"]["haste"] = {"scale": {t: [1, 1 + max(0.0, -v[1]) / 4, 1] for t, v in pos.items()}}


_haste(ANIMACOES)

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "colosso", ANIMACOES)
