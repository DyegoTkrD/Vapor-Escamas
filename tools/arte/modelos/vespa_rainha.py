"""Fonte do modelo da Vespa-rainha de latão (PLAN-0035). Gera vespa_rainha.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/vespa_rainha.py ../../src/main/resources/assets/vaporescama/geo/entity/vespa_rainha.geo.json

Vespa mecânica de uns 5 blocos de comprimento, chefão 5 (tier 2): o zangão de latão (zangao_de_latao.py) grande e
rainha. Cabeça de ferro com olhos acesos e mandíbulas; tórax de latão com o giroscópio no dorso, entre as asas; dois pares
de asas de chapa fina (envergadura 7); três pares de patas recolhidas; o abdômen em anéis de latão e ferro, caído para
trás e para baixo, com o ferrão de aço na ponta. Partes quebráveis: ``asas`` (o osso pai dos quatro planos de asa) e
``ferrao``; cada uma tem o ``<parte>_toco``. Frente para -Z, lado esquerdo em +X, 16 px = 1 bloco.

Medidas que o servidor usa (VespaRainha.posicionarPartes): asas no alto do tórax (y 2,1 a 2,7 blocos), de ~1,4 a ~3,8
para cada lado; ferrão na ponta do abdômen, ~2,4 atrás do centro e 0,5 a 1,4 de altura. Na pose ``cravada`` o
abdômen dobra para a frente por baixo do corpo e o ferrão fica enterrado à frente da cabeça (~1,9 à frente, no chão).
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("vespa_rainha")
e.osso("raiz", (0, 0, 0))
e.osso("corpo", (0, 22, -12), "raiz", cubos=[
    ((-10, 14, -28), (20, 18, 22)),           # tórax de latão
    ((-8, 32, -24), (16, 2, 14)),             # dorso
    ((-3, 16, -6), (6, 6, 4)),                # pecíolo de ferro
])
e.osso("giroscopio", (0, 36, -17), "corpo", cubos=[
    ((-5, 34, -22), (10, 2, 10)),             # aro do giroscópio
    ((-1, 34, -18), (2, 6, 2)),               # eixo
])
e.osso("cabeca", (0, 24, -28), "corpo", cubos=[
    ((-8, 16, -40), (16, 14, 12)),            # cabeça
    ((-9, 24, -38), (3, 4, 6)),               # olhos acesos
    ((6, 24, -38), (3, 4, 6)),
])
e.lado("mandibula", (4, 17, -40), "cabeca", (0, -15, 0), [
    ((2, 14, -45), (3, 3, 6)),
])
e.lado("antena", (3, 30, -38), "cabeca", (-35, 0, 15), [
    ((2.5, 30, -48), (1, 1, 10)),
])
e.osso("asas", (0, 34, -16), "corpo")
e.lado("asa1", (10, 35, -20), "asas", (0, -10, 8), [
    ((10, 35, -26), (46, 2, 12)),             # asa da frente: até ~3,5 blocos do centro
])
e.lado("asa2", (10, 35, -10), "asas", (0, 12, 4), [
    ((10, 35, -12), (34, 2, 9)),              # asa de trás
])
e.osso("asas_toco", (0, 34, -16), "corpo", cubos=[
    ((10, 34, -22), (4, 2, 10)),
    ((-14, 34, -22), (4, 2, 10)),
])
for i, z in enumerate((-24, -17, -10), start=1):
    e.lado(f"pata{i}", (8, 15, z), "corpo", (0, 0, 35), [((8, 4, z - 1), (2, 11, 2))])
e.osso("abdomen", (0, 20, -2), "corpo", rot=(-12, 0, 0), cubos=[
    ((-12, 8, -2), (24, 22, 10)),             # anel de latão
    ((-13, 9, 8), (26, 20, 10)),              # anel de ferro (o mais largo)
    ((-11, 10, 18), (22, 17, 10)),            # anel de latão
    ((-8, 11, 28), (16, 13, 8)),              # anel de ferro
])
e.osso("ferrao", (0, 17, 36), "abdomen", cubos=[
    ((-2, 15, 36), (4, 4, 3)),                # base
    ((-1, 16, 39), (2, 2, 8)),                # ferrão de aço
])
e.osso("ferrao_toco", (0, 17, 36), "abdomen", cubos=[
    ((-2, 15, 36), (4, 4, 2)),
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=8, altura=4)
