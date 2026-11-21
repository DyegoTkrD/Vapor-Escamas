"""Fonte do modelo do Colosso de fornalha (PLAN-0033). Gera colosso.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/colosso.py ../../src/main/resources/assets/vaporescama/geo/entity/colosso.geo.json

Autômato de 7 blocos, par grande do soldado autômato (tier 2, fábrica em ruínas): pernas grossas de ferro, um tronco que
é uma fornalha rebitada com a porta de latão no peito (atrás dela a brasa: o núcleo), duas chaminés nas costas, cabeça
pequena com o visor aceso. O braço direito é um pistão enorme (a parte quebrável braco_pistao, com a haste que estende
no soco); o esquerdo, um braço de guindaste com garra. Cada parte tem o osso inteiro e o <parte>_toco. Frente para -Z,
lado esquerdo em +X, 16 px = 1 bloco.

Medidas que o servidor usa (Colosso.posicionarPartes), de pé: pernas até 2,6 de altura; braço-pistão do lado direito,
de 4,75 a 6,5 de altura e 1,9 a 3,3 para o lado; porta de 5,0 a 6,4 de altura, a frente em 2,0 (a face da caixa de 4).
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("colosso")
e.osso("raiz", (0, 0, 0))
e.lado("coxa", (16, 42, 0), "raiz", None, [
    ((7, 22, -9), (18, 20, 18)),
])
e.lado("canela", (16, 22, 0), "coxa_esq", None, [
    ((8, 4, -8), (16, 18, 16)),
    ((6, 0, -12), (20, 4, 22)),               # pé
    ((10, 18, -10), (12, 6, 4)),              # joelheira
])
e.osso("corpo", (0, 42, 0), "raiz", cubos=[
    ((-24, 40, -18), (48, 10, 36)),           # quadril
    ((-30, 50, -28), (60, 52, 56)),           # a fornalha: tronco
    ((-32, 98, -30), (64, 4, 60)),            # beiral de cima
])
e.osso("fornalha", (0, 91, -28), "corpo", cubos=[
    ((-10, 82, -29), (20, 18, 1)),            # brasa atrás da porta: o núcleo
])
e.osso("porta_da_fornalha", (-12, 91, -32), "corpo", cubos=[  # pivô na dobradiça (esquerda de quem olha)
    ((-12, 80, -32), (24, 22, 4)),            # porta de latão
    ((-8, 86, -33), (16, 2, 1)),              # grade: frestas acesas
    ((-8, 92, -33), (16, 2, 1)),
])
e.osso("porta_da_fornalha_toco", (0, 80, -30), "corpo", cubos=[
    ((-13, 80, -32), (3, 22, 3)),             # dobradiça que sobrou
])
e.osso("chamines", (0, 96, 22), "corpo", cubos=[
    ((-22, 92, 18), (10, 20, 10)),
    ((12, 92, 18), (10, 16, 10)),
])
e.osso("cabeca", (0, 102, -6), "corpo", cubos=[
    ((-10, 102, -16), (20, 10, 18)),          # elmo
    ((-7, 106, -17), (14, 2, 1)),             # visor aceso
])
# Braço direito (-X): o pistão, a parte. Ombro a 6,5; punho a 4,75.
e.osso("braco_pistao", (-32, 100, 0), "corpo", cubos=[
    ((-46, 96, -10), (16, 12, 20)),           # ombreira
    ((-48, 86, -8), (16, 12, 16)),            # cilindro
])
e.osso("haste", (-40, 86, 0), "braco_pistao", cubos=[
    ((-44, 82, -4), (8, 4, 8)),               # haste: estica por escala no soco (colosso_animacoes.py)
])
e.osso("pistao", (-40, 82, 0), "braco_pistao", cubos=[
    ((-50, 76, -10), (20, 6, 20)),            # cabeça do pistão
])
e.osso("braco_pistao_toco", (-32, 100, 0), "corpo", cubos=[
    ((-44, 96, -9), (14, 10, 18)),
])
# Braço esquerdo (+X): guindaste com garra.
e.osso("braco_esq", (32, 100, 0), "corpo", cubos=[
    ((30, 96, -10), (14, 12, 20)),            # ombreira
    ((32, 70, -6), (10, 26, 12)),             # braço
])
e.osso("garra", (37, 70, 0), "braco_esq", cubos=[
    ((31, 62, -9), (6, 8, 4)),
    ((37, 62, 5), (6, 8, 4)),
    ((32, 66, -6), (10, 4, 12)),
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=8, altura=8)
