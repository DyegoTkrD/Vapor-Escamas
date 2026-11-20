"""Fonte do modelo da Aranha-caldeira (PLAN-0024). Gera aranha_caldeira.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/aranha_caldeira.py ../../src/main/resources/assets/vaporescama/geo/entity/aranha_caldeira.geo.json

Aracnídeo de uns 5 blocos, do tier 2 (mina abandonada): cefalotórax baixo de quitina com quelíceras e olhos acesos; o
abdômen é uma caldeira de cobre rebitada, com a fornalha acesa atrás de uma grade e a válvula de latão no alto; carretéis
de cabo sob o abdômen (a teia). Oito pernas de três segmentos (coxa, canela, pata) com pistão de latão na junta, em quatro
grupos de duas, um por parte quebrável: perna_de, perna_dd (dianteiras esquerda e direita), perna_te, perna_td
(traseiras). Cada parte tem o osso inteiro e o <parte>_toco. Frente para -Z, lado esquerdo em +X, 16 px = 1 bloco.

Medidas que o servidor usa (AranhaCaldeira.posicionarPartes): pernas com a canela entre ~1,7 e ~2,6 blocos do quadril,
quadris em x = ±0,7; válvula no alto do abdômen, de 2,75 a 3,4 de altura, 0,4 atrás do centro.
"""
import math
import sys

from esqueleto import Esqueleto

e = Esqueleto("aranha_caldeira")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 20, -22), "raiz", cubos=[
    ((-11, 14, -34), (22, 14, 22)),           # cefalotórax
    ((-8, 28, -30), (16, 2, 14)),             # dorso
])
e.osso("cabeca", (0, 20, -34), "corpo", cubos=[
    ((-6, 16, -38), (12, 9, 4)),              # rosto
    ((-4, 22, -39), (3, 2, 1)),               # olhos acesos
    ((1, 22, -39), (3, 2, 1)),
])
e.lado("queliceras", (3, 16, -38), "cabeca", None, [
    ((1.5, 9, -42), (3, 8, 4)),
])
e.osso("abdomen", (0, 24, -12), "raiz", cubos=[
    ((-17, 16, -12), (34, 28, 44)),           # tambor da caldeira
    ((-18, 20, 0), (36, 4, 4)),               # cinta de ferro
    ((-18, 20, 18), (36, 4, 4)),              # cinta de ferro
    ((-14, 44, -9), (28, 2, 38)),             # tampo: arredonda o tambor
    ((-14, 14, -9), (28, 2, 38)),             # fundo
])
e.osso("fornalha", (0, 28, 32), "abdomen", cubos=[
    ((-6, 22, 32), (12, 10, 1)),              # grade da fornalha: brasa
])
e.osso("carreteis", (0, 14, 10), "abdomen", cubos=[
    ((-10, 11, 2), (20, 5, 5)),               # carretel da frente
    ((-10, 11, 12), (20, 5, 5)),              # carretel de trás
])
e.osso("valvula", (0, 44, 6), "abdomen", cubos=[
    ((-2, 44, 4), (4, 5, 4)),                 # haste
    ((-5, 49, 1), (10, 2, 10)),               # volante
    ((-1, 51, 5), (2, 3, 2)),                 # apito: brasa na sobrepressão
])
e.osso("valvula_toco", (0, 44, 6), "abdomen", cubos=[
    ((-2, 44, 4), (4, 2, 4)),
])

QUADRIL_X, QUADRIL_Y = 11, 22
COXA, CANELA, PATA = 20, 30, 6
ERGUE, ABRE = 35, 25  # graus: a coxa sobe do quadril, a canela desce abrindo para fora
# Pernas por grupo: (z do quadril, yaw); yaw negativo aponta para a frente (-Z), positivo para trás.
# Y e Z com o sinal trocado: no formato Bedrock só o X gira ao contrário do sentido destro (geo._rot_bedrock); com o
# sinal antigo as pernas cruzavam embaixo do corpo no jogo (PLAN-0024, rodada de jogo 1).
GRUPOS = {"d": [(-30, -45), (-24, -15)], "t": [(-18, 15), (-12, 45)]}


def _espelho(cubos, sinal):
    if sinal > 0:
        return cubos
    return [((-(o[0] + s[0]), o[1], o[2]), s, {"mirror": True}) for o, s in cubos]


def perna(grupo, n, z, yaw, sinal):
    """Uma perna sob o osso do grupo: osso de yaw no quadril, coxa erguida, canela com pistão e pata, abrindo para fora."""
    x = QUADRIL_X * sinal
    nome = f"{grupo}_{n}"
    e.osso(nome, (x, QUADRIL_Y, z), grupo, rot=(0, -yaw * sinal, 0))
    # coxa: ao longo de ±X a partir do quadril, girada em Z para cima
    coxa = [((QUADRIL_X, QUADRIL_Y - 2, z - 2), (COXA, 4, 4))]
    e.osso(nome + "_coxa", (x, QUADRIL_Y, z), nome, rot=(0, 0, -ERGUE * sinal), cubos=_espelho(coxa, sinal))
    jx = QUADRIL_X + COXA * math.cos(math.radians(ERGUE))
    jy = QUADRIL_Y + COXA * math.sin(math.radians(ERGUE))
    canela = [
        ((jx - 2.5, jy - 2.5, z - 2.5), (5, 5, 5)),            # pistão da junta
        ((jx - 1.5, jy - CANELA, z - 1.5), (3, CANELA - 2, 3)),  # canela
        ((jx - 1, jy - CANELA - PATA, z - 1), (2, PATA, 2)),    # pata
    ]
    e.osso(nome + "_canela", (jx * sinal, jy, z), nome, rot=(0, 0, -ABRE * sinal), cubos=_espelho(canela, sinal))


for g, pernas in GRUPOS.items():
    for lado, sinal in (("e", 1), ("d", -1)):
        grupo = f"perna_{g}{lado}"
        zq = sum(z for z, _ in pernas) / len(pernas)
        e.osso(grupo, (QUADRIL_X * sinal, QUADRIL_Y, zq), "raiz")
        for n, (z, yaw) in enumerate(pernas, 1):
            perna(grupo, n, z, yaw, sinal)
        # toco: o par de coxas cortado perto do quadril
        toco = [((QUADRIL_X, QUADRIL_Y - 2, z - 2), (6, 4, 4)) for z, _ in pernas]
        e.osso(grupo + "_toco", (QUADRIL_X * sinal, QUADRIL_Y, zq), "raiz", cubos=_espelho(toco, sinal))

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=6, altura=4)
