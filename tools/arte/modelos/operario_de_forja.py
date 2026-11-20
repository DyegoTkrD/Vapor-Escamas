"""Fonte do modelo do operário de forja (PLAN-0028). Gera operario_de_forja.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/operario_de_forja.py ../../src/main/resources/assets/vaporescama/geo/entity/operario_de_forja.geo.json

Autômato corpulento de ferro, fauna do colosso de fornalha. No braço esquerdo carrega a porta de uma fornalha como
escudo (a parte quebrável, dureza 3: a arma do tier 1 ricocheteia), com a janela acesa; no direito, o martelo de forja.
A porta fica de 0,25 a 1,65 de altura e de 0,44 a 0,56 bloco à frente, rente ao peito: a caixa da parte em `OperarioDeForja` sai daqui.
Quebrada, sobra a dobradiça. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("operario_de_forja")
e.osso("raiz", (0, 0, 0))
e.lado("coxa", (3, 13, 0), "raiz", None, [
    ((1, 7, -2.5), (5, 6, 5)),
])
e.lado("canela", (3, 7, 0), "coxa_esq", None, [
    ((1.5, 1, -2), (4, 6, 4)),
    ((1, 0, -3.5), (5, 1, 6)),                # pé
])
e.osso("corpo", (0, 13, 0), "raiz", cubos=[
    ((-5, 13, -3), (10, 3, 6)),               # quadril
    ((-7, 16, -4), (14, 12, 8)),              # tronco largo
    ((-2, 20, 4), (4, 6, 2)),                 # fornalha das costas
])
e.osso("chamine", (0, 28, 2), "corpo", cubos=[
    ((-1, 28, 1), (2, 6, 2)),
])
e.osso("cabeca", (0, 28, -1), "corpo", cubos=[
    ((-2.5, 28, -4), (5, 4, 5)),              # cabeça pequena, enterrada nos ombros
    ((-1.5, 29.5, -4.5), (3, 1, 1)),          # visor aceso
])
e.osso("braco_esq", (8, 26, 0), "corpo", cubos=[
    ((7, 23, -3), (4, 5, 6)),                 # ombreira
    ((7.5, 13, -2), (3, 10, 4)),              # braço
])
e.osso("porta", (8, 15, -8), "braco_esq", cubos=[
    ((-7, 4, -9), (14, 22, 2)),              # a porta da fornalha, à frente do corpo
    ((-3, 15, -10), (6, 4, 1)),               # janela acesa
    ((-8, 8, -8.5), (1, 3, 1)),              # dobradiças
    ((-8, 20, -8.5), (1, 3, 1)),
])
e.osso("porta_toco", (8, 15, -8), "braco_esq", cubos=[
    ((-8, 8, -8.5), (3, 15, 1)),             # o que sobra: a dobradiça e um pedaço da borda
])
e.osso("braco_dir", (-8, 26, 0), "corpo", cubos=[
    ((-11, 23, -3), (4, 5, 6)),
    ((-10.5, 13, -2), (3, 10, 4)),
])
e.osso("martelo", (-9, 13, 0), "braco_dir", cubos=[
    ((-9.5, 3, -1), (1, 11, 1)),              # cabo
    ((-11.5, 0, -3), (5, 4, 6)),              # cabeça do martelo de forja
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2.5, altura=2.5)
