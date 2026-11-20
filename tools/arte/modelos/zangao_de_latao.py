"""Fonte do modelo do zangão de latão (PLAN-0028). Gera zangao_de_latao.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/zangao_de_latao.py ../../src/main/resources/assets/vaporescama/geo/entity/zangao_de_latao.geo.json

Inseto voador de engrenagens, fauna da vespa-rainha: tórax de latão com a engrenagem do motor nas costas, abdômen em
anéis de latão e ferro com o ferrão, olhos acesos, dois pares de asas de chapa fina e patas recolhidas. Sem parte
quebrável. Voa sempre. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("zangao_de_latao")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 5, 0), "raiz", cubos=[
    ((-2.5, 3, -2.5), (5, 4, 5)),             # tórax
    ((-1.5, 7, -1.5), (3, 1, 3)),             # engrenagem do motor nas costas
])
e.osso("abdomen", (0, 5, 2.5), "corpo", cubos=[
    ((-2, 2.5, 2.5), (4, 4, 3)),              # anel de latão
    ((-1.75, 2.75, 5.5), (3.5, 3.5, 2)),      # anel de ferro
    ((-1.5, 3, 7.5), (3, 3, 2)),              # anel de latão
])
e.osso("ferrao", (0, 4, 9.5), "abdomen", cubos=[
    ((-0.5, 3.5, 9.5), (1, 1, 2)),
])
e.osso("cabeca", (0, 5, -2.5), "corpo", cubos=[
    ((-2, 3.5, -5.5), (4, 3, 3)),
    ((-2.5, 4.5, -5), (1, 1.5, 1.5)),         # olhos
    ((1.5, 4.5, -5), (1, 1.5, 1.5)),
])
e.lado("antena", (1, 6.5, -5), "cabeca", (-30, 0, 15), [
    ((0.5, 6.5, -7), (0.5, 0.5, 2)),
])
e.lado("asa1", (2.5, 7, -1), "corpo", (0, -15, 10), [
    ((2.5, 7, -2), (7, 0.5, 3)),
])
e.lado("asa2", (2.5, 7, 1.5), "corpo", (0, 15, 5), [
    ((2.5, 7, 1), (5, 0.5, 2)),
])
for i, z in enumerate((-1.5, 0, 1.5), start=1):
    e.lado(f"pata{i}", (2, 3, z), "corpo", (0, 0, 30), [((2, 1, z - 0.25), (0.5, 2, 0.5))])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=1.5, altura=1)
