"""Fonte do modelo do verme-broca (PLAN-0028). Gera verme_broca.geo.json; o UV sai do pintar.py --auto-uv.

    uv run modelos/verme_broca.py ../../src/main/resources/assets/vaporescama/geo/entity/verme_broca.geo.json

Verme segmentado de ferro, fauna da toupeira-broca: a cabeça é uma broca de aço em três degraus com dentes de corte na
base, quatro anéis com cintas de latão e respiros acesos, e a cauda em ponta. Os anéis são encadeados (cada um filho do
de trás da cabeça) para o chicote ondular. Enterrado, as animações `idle_enterrado`/`walk_enterrado` afundam a raiz:
fica de fora o dorso, como a caixa baixa do `VermeBroca`. Sem parte quebrável. Frente para -Z.
"""
import sys

from esqueleto import Esqueleto

e = Esqueleto("verme_broca")
e.osso("raiz", (0, 0, 0))
e.osso("cabeca", (0, 7, -6), "raiz", cubos=[
    ((-4, 3, -9), (8, 8, 5)),                 # cabeça de ferro
    ((-3, 4, -11), (6, 6, 2)),                # broca: três degraus
    ((-2, 5, -13), (4, 4, 2)),
    ((-1, 6, -15), (2, 2, 2)),
    ((-4.5, 6, -8), (1, 2, 1)),               # dentes de corte em volta da base
    ((3.5, 6, -8), (1, 2, 1)),
    ((-1, 10.5, -8), (2, 1, 1)),
    ((-1, 2.5, -8), (2, 1, 1)),
])
pai = "cabeca"
for i, z in enumerate((-4, 1, 6, 11), start=1):
    lado = 7 - i                              # anéis cada vez mais finos para trás
    meio = lado / 2
    e.osso(f"anel{i}", (0, 7, z), pai, cubos=[
        ((-meio, 7 - meio, z), (lado, lado, 5)),
        ((-meio - 0.5, 7 - meio - 0.5, z + 3.5), (lado + 1, lado + 1, 1)),   # cinta de latão
    ] + ([((-0.5, 7 + meio, z + 1), (1, 1, 2))] if i in (1, 2, 3) else []))  # respiro aceso no dorso
    pai = f"anel{i}"
e.osso("cauda", (0, 7, 16), "anel4", cubos=[
    ((-1, 6, 16), (2, 2, 3)),
])

if __name__ == "__main__":
    e.gravar(sys.argv[1], largura=2, altura=1.5)
