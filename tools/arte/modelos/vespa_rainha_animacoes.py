"""Fonte das animações da Vespa-rainha de latão (PLAN-0035). Gera vespa_rainha.animation.json.

    uv run modelos/vespa_rainha_animacoes.py ../../src/main/resources/assets/vaporescama/animations/entity/vespa_rainha.animation.json

Durações batem com data/vaporescama/monstro/vespa_rainha.json (DadosMonstroTest). Voa sempre: as asas batem em laço
rápido em tudo, menos na morte e no chão (cravada, tonta). Quem move o corpo no mergulho e no rasante é o servidor
(VespaRainha.golpe); a animação faz a pose. Cada aviso se lê pela silhueta:
- mergulho: para no ar, ergue a cabeça e aponta o ferrão para a frente por baixo (o abdômen dobra);
- rajada: o abdômen aponta para baixo e o giroscópio acelera;
- rasante: baixa o corpo na horizontal, as asas abertas para trás;
- zumbido: pousada, as asas abertas vibrando largo;
- ferroadas: o mergulho curto, três vezes.
``cravada`` (2,5 s): corpo de bico para o chão e o abdômen dobrado para a frente, o ferrão enterrado à frente da cabeça.
Rotação X positiva abaixa a frente do osso; no abdômen (que vai para trás do pivô), X negativo abaixa o fundo.
"""
import sys

from esqueleto import Z, anim, gravar_animacoes, k, segura

UM = (1, 1, 1)


def asas(dur, periodo=0.1, amp=30, base=0):
    """Batida das asas em laço de ``periodo`` até ``dur``; ``base`` inclina o plano da asa para trás (Y)."""
    ossos = {}
    passos = max(1, round(dur / periodo))
    for n in ("asa1", "asa2"):
        for lado, sinal in (("esq", 1), ("dir", -1)):
            pares = []
            for i in range(passos + 1):
                t = min(dur, i * periodo)
                pares.append((t, (0, base * sinal, (amp if i % 2 == 0 else -amp) * sinal)))
                if i < passos:
                    pares.append((min(dur, t + periodo / 2), (0, base * sinal, (-amp if i % 2 == 0 else amp) * sinal)))
            ossos[f"{n}_{lado}"] = {"rotation": k(*sorted(set(pares)))}
    return ossos


def juntar(*dicts):
    saida = {}
    for d in dicts:
        for osso, canais in d.items():
            saida.setdefault(osso, {}).update(canais)
    return saida


CURVA = (-150, 0, 0)  # abdômen dobrado por baixo, o ferrão apontando para a frente
BICO = (30, 0, 0)     # corpo de bico para baixo
# Pose da cravada achada por busca (scratchpad do PLAN-0035): com a raiz 8 px acima, o ferrão sai à frente da caixa do
# corpo, de 1,8 a 2,2 blocos, no chão (VespaRainha.posicionarPartes põe a caixa em 2,0).

ANIMACOES = {
    "idle": anim(1.0, juntar(asas(1.0), {"corpo": {"position": k((0, Z), (0.5, (0, 1, 0)), (1.0, Z))},
                                         "giroscopio": {"rotation": k((0, Z), (1.0, (0, 360, 0)))}}), loop=True),
    "walk": anim(1.0, juntar(asas(1.0, 0.08), {"corpo": {"rotation": k((0, (10, 0, 0)), (1.0, (10, 0, 0)))},
                                               "giroscopio": {"rotation": k((0, Z), (1.0, (0, 720, 0)))}}), loop=True),

    # Mergulho (aviso 1,2 s): para, ergue a cabeça e dobra o abdômen para a frente; as asas aceleram.
    "telegraph.mergulho": anim(1.2, juntar(asas(1.2, 0.06, 40), {
        "corpo": {"rotation": segura(1.2, (0, Z), (0.5, (-20, 0, 0)))},
        "abdomen": {"rotation": segura(1.2, (0, Z), (0.6, (-80, 0, 0)))},
        "cabeca": {"rotation": segura(1.2, (0, Z), (0.5, (-15, 0, 0)))},
    })),
    "attack.mergulho": anim(0.5, juntar(asas(0.5, 0.05, 15, 30), {
        "corpo": {"rotation": k((0, (-20, 0, 0)), (0.15, BICO), (0.5, BICO))},
        "abdomen": {"rotation": k((0, (-80, 0, 0)), (0.2, CURVA), (0.5, CURVA))},
    })),
    "recover.mergulho": anim(1.0, juntar(asas(1.0, 0.07, 35), {
        "corpo": {"rotation": k((0, BICO), (0.6, Z), (1.0, Z))},
        "abdomen": {"rotation": k((0, CURVA), (0.8, Z), (1.0, Z))},
    })),

    # Rajada (aviso 1,0 s): o abdômen aponta para baixo e estala; o giroscópio dispara.
    "telegraph.rajada": anim(1.0, juntar(asas(1.0), {
        "abdomen": {"rotation": segura(1.0, (0, Z), (0.4, (-70, 0, 0)))},
        "giroscopio": {"rotation": k((0, Z), (1.0, (0, 1440, 0)))},
    })),
    "attack.rajada": anim(0.4, juntar(asas(0.4), {
        "abdomen": {"rotation": k((0, (-70, 0, 0)), (0.1, (-60, 0, 0)), (0.4, (-70, 0, 0))),
                    "scale": k((0, UM), (0.1, (1.1, 1.1, 1.1)), (0.4, UM))},
    })),
    "recover.rajada": anim(1.0, juntar(asas(1.0), {
        "abdomen": {"rotation": k((0, (-70, 0, 0)), (1.0, Z))},
    })),

    # Rasante (aviso 1,0 s): o corpo na horizontal, baixo, as asas abertas para trás.
    "telegraph.rasante": anim(1.0, juntar(asas(1.0, 0.07, 25, 20), {
        "corpo": {"rotation": segura(1.0, (0, Z), (0.5, (15, 0, 0)))},
        "abdomen": {"rotation": segura(1.0, (0, Z), (0.5, (10, 0, 0)))},
    })),
    "attack.rasante": anim(0.6, juntar(asas(0.6, 0.05, 15, 35), {
        "corpo": {"rotation": k((0, (15, 0, 0)), (0.6, (15, 0, 0)))},
        "abdomen": {"rotation": k((0, (10, 0, 0)), (0.6, (10, 0, 0)))},
    })),
    "recover.rasante": anim(1.0, juntar(asas(1.0), {
        "corpo": {"rotation": k((0, (15, 0, 0)), (1.0, Z))},
        "abdomen": {"rotation": k((0, (10, 0, 0)), (1.0, Z))},
    })),

    # Zumbido (aviso 0,8 s): pousada, as asas abrem largo e vibram cada vez mais.
    "telegraph.zumbido": anim(0.8, juntar(asas(0.8, 0.05, 20), {
        "corpo": {"position": segura(0.8, (0, Z), (0.4, (0, -1, 0)))},
        "abdomen": {"scale": segura(0.8, (0, UM), (0.6, (1.1, 1.1, 1.1)))},
    })),
    "attack.zumbido": anim(0.3, juntar(asas(0.3, 0.03, 45), {
        "abdomen": {"scale": k((0, (1.1, 1.1, 1.1)), (0.3, UM))},
    })),
    "recover.zumbido": anim(0.7, juntar(asas(0.7), {"corpo": {"position": k((0, (0, -1, 0)), (0.7, Z))}})),

    # Ferroadas (aviso 0,7 s, sem recuperação): o mergulho curto, três vezes seguidas.
    "telegraph.ferroadas": anim(0.7, juntar(asas(0.7, 0.05, 40), {
        "abdomen": {"rotation": segura(0.7, (0, Z), (0.3, (-80, 0, 0)))},
    })),
    "attack.ferroadas": anim(0.5, juntar(asas(0.5, 0.05, 20, 30), {
        "corpo": {"rotation": k((0, Z), (0.15, (30, 0, 0)), (0.5, Z))},
        "abdomen": {"rotation": k((0, (-80, 0, 0)), (0.15, CURVA), (0.5, (-40, 0, 0)))},
    })),

    # Cravada (2,5 s, segura): bico para o chão, o abdômen dobrado e o ferrão enterrado à frente; as asas caídas.
    "cravada": anim(2.5, {
        "corpo": {"rotation": segura(2.5, (0, BICO), (0.1, BICO))},
        "abdomen": {"rotation": segura(2.5, (0, CURVA), (0.1, CURVA))},
        "ferrao": {"rotation": k((0, (15, 0, 0)), (1.2, (25, 0, 0)), (1.4, (5, 0, 0)), (1.6, (15, 0, 0)), (2.5, (15, 0, 0)))},
        "raiz": {"position": segura(2.5, (0, (0, 8, 0)), (0.1, (0, 8, 0)))},
        **{f"{n}_{l}": {"rotation": segura(2.5, (0, Z), (0.3, (0, 0, 25 if l == "esq" else -25)))}
           for n in ("asa1", "asa2") for l in ("esq", "dir")},
    }, loop="hold_on_last_frame"),
    # Tonta (sem ferrão; também o tombo): no chão, de lado, a cabeça balançando.
    "stagger": anim(1.5, {
        "raiz": {"rotation": k((0, Z), (0.2, (0, 0, 15)), (1.3, (0, 0, 15)), (1.5, Z))},
        "cabeca": {"rotation": k((0, Z), (0.4, (0, 20, 0)), (0.8, (0, -20, 0)), (1.2, (0, 20, 0)), (1.5, Z))},
        **{f"{n}_{l}": {"rotation": k((0, Z), (0.2, (0, 0, -30 if l == "esq" else 30)), (1.3, (0, 0, -30 if l == "esq" else 30)), (1.5, Z))}
           for n in ("asa1", "asa2") for l in ("esq", "dir")},
    }),

    "break.asas": anim(0.5, {"raiz": {"rotation": k((0, Z), (0.1, (0, 0, 10)), (0.3, (0, 0, -6)), (0.5, Z))},
                             "corpo": {"position": k((0, Z), (0.1, (0, -3, 0)), (0.5, Z))}}),
    "break.ferrao": anim(0.5, {"abdomen": {"rotation": k((0, Z), (0.1, (20, 0, 0)), (0.5, Z))}}),

    # Morte (2 s, segura): as asas param, ela cai de lado e o abdômen assenta.
    "death": anim(2.0, {
        "raiz": {"rotation": segura(2.0, (0, Z), (0.8, (0, 0, 80))), "position": segura(2.0, (0, Z), (0.8, (0, -6, 0)))},
        "abdomen": {"rotation": segura(2.0, (0, Z), (1.2, (-20, 0, 0)))},
        **{f"{n}_{l}": {"rotation": segura(2.0, (0, Z), (0.5, (0, 0, 30 if l == "esq" else -30)))} for n in ("asa1", "asa2") for l in ("esq", "dir")},
    }, loop="hold_on_last_frame"),
}

if __name__ == "__main__":
    gravar_animacoes(sys.argv[1], "vespa_rainha", ANIMACOES)
