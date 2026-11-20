"""Fonte do modelo da Leviatã de rio (PLAN-0034). Gera leviata.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/leviata.py ../../src/main/resources/assets/vaporescama/geo/entity/leviata.geo.json

Serpente anfíbia blindada de uns 13 blocos, dona de uma lagoa de pântano. A cabeça com o pescoço é a caixa da entidade
(2,5 × 2,0 blocos, centro na origem): crânio chato de escama com placas de ferro rebitadas no alto, mandíbula larga,
olhos acesos. Na garganta, a bolsa de gás de couro (parte; incha no aviso do jato e da nuvem); no dorso, logo atrás da
cabeça, a barbatana alta de bordas serrilhadas (parte). O corpo são cinco segmentos de 2 blocos encadeados (cada um
filho do anterior): o servidor os põe sobre a trilha da cabeça (Leviata.posicionarPartes) e o renderizador gira a junta
curvaN (osso sem cubo, pai do corpoN) pelo ângulo da trilha (Leviata.curvas); as animações só mexem no corpoN. Cauda em leque no fim. Frente para -Z, lado
esquerdo em +X, 16 px = 1 bloco.

Medidas que o servidor usa (Leviata): o primeiro segmento começa 1,25 atrás do centro da cabeça (z = 20 px) e cada um
tem 2 blocos (32 px), 2 de largura e 1,5 de altura; barbatana centrada 1,0 atrás, de 1,5 a 2,7 de altura; bolsa à frente
da garganta, perto do chão.
"""
import sys

from esqueleto import Esqueleto

SEGMENTOS = 5
INICIO, COMPRIMENTO = 20, 32  # px: onde começa o corpo atrás do centro da cabeça; comprimento de cada segmento

e = Esqueleto("leviata")
e.osso("raiz", (0, 0, 0))
e.osso("cabeca", (0, 12, 10), "raiz", cubos=[
    ((-18, 6, -20), (36, 16, 26)),            # crânio chato, mais largo que o corpo
    ((-14, 22, -16), (28, 3, 20)),            # placas de ferro do alto
    ((-19, 16, -14), (2, 3, 3)),              # olhos acesos
    ((17, 16, -14), (2, 3, 3)),
    ((-12, 4, 6), (24, 18, 14)),              # pescoço
])
e.osso("mandibula", (0, 8, 2), "cabeca", cubos=[
    ((-16, 2, -22), (32, 5, 24)),             # mandíbula larga
    ((-15, 7, -21), (30, 1, 2)),              # dentes da frente
])
e.osso("bolsa_de_gas", (0, 4, -6), "cabeca", cubos=[
    ((-8, -2, -16), (16, 9, 12)),             # bolsa de gás na garganta
])
e.osso("bolsa_de_gas_toco", (0, 4, -6), "cabeca", cubos=[
    ((-5, 2, -12), (10, 2, 6)),               # pele murcha da bolsa rasgada
])
e.osso("barbatana", (0, 26, 16), "raiz", cubos=[
    ((-1.5, 24, 8), (3, 16, 16)),             # barbatana alta do dorso
    ((-1, 40, 12), (2, 4, 6)),                # ponta serrilhada
])
e.osso("barbatana_toco", (0, 26, 16), "raiz", cubos=[
    ((-1.5, 24, 10), (3, 4, 12)),
])

pai, z = "raiz", INICIO
for i in range(1, SEGMENTOS + 1):
    afina = 1.5 * (i - 1)                     # o corpo afina para a cauda
    nome = f"corpo{i}"
    # curvaN: junta sem cubo que só o renderizador gira (a curva da trilha); as animações mexem no corpoN
    e.osso(f"curva{i}", (0, 12, z), pai)
    e.osso(nome, (0, 12, z), f"curva{i}", cubos=[
        ((-16 + afina, 0 + afina / 2, z), (32 - 2 * afina, 24 - afina, COMPRIMENTO)),   # segmento de escama
        ((-12 + afina, 24 - afina / 2, z + 4), (24 - 2 * afina, 3, COMPRIMENTO - 8)),  # placa de ferro do dorso
        ((-14 + afina, -1 + afina / 2, z + 2), (28 - 2 * afina, 1, COMPRIMENTO - 4)),  # ventre
    ])
    pai, z = nome, z + COMPRIMENTO
e.osso("cauda", (0, 12, z), pai, cubos=[
    ((-1, 2, z), (2, 18, 20)),                # leque da cauda
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=14, altura=3)
