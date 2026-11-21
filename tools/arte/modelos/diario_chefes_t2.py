"""Gravuras das páginas de luta dos chefões do tier 2 no diário (PLAN-0038; molde: diario_aranha.py e diario_mobs.py).

    uv run modelos/diario_chefes_t2.py ../../src/main/resources/assets/vaporescama

A silhueta (104x72) sai do modelo de cada chefão (`<chefe>.geo.json`, pose `idle`), de lado, em fuligem; as partes
quebráveis vão por cima em latão claro. Os pictogramas (16x16, fuligem e brasa) são dos três avisos de cada página; o
`bote` da Leviatã usa o da aranha, e o `mergulho` serve à Leviatã e à Vespa (o mesmo texto: sair do ponto marcado).
"""
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
sys.path.insert(0, str(Path(__file__).resolve().parent))
import conferir  # noqa: E402
import diario_mobs as base  # noqa: E402
import geo  # noqa: E402
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FUL = m.FULIGEM
LAT_L = m.hexa(m.RAMPAS["latao"][0])
MORNO, QUENTE, INCAND = m.BRASA
L, A = base.L, base.A
YAW, PITCH = -90.0, 0.0
RAIZ = base.RAIZ
# chefão → partes quebráveis (os ossos do modelo, como em monstro/<chefe>.json) e os avisos da página
CHEFES = {
    "colosso": (("braco_pistao", "porta_da_fornalha"), ("soco_pistao", "pisao", "sopro")),
    "leviata": (("barbatana", "bolsa_de_gas"), ("bote", "mergulho", "nuvem_de_gas")),
    "vespa_rainha": (("asas", "ferrao"), ("mergulho", "rajada", "ferroadas")),
    "toupeira_broca": (("broca", "garras"), ("emersao", "broca", "desabamento")),
}


def silhueta(chefe, raiz=RAIZ):
    modelo = geo.ler_modelo(raiz / f"geo/entity/{chefe}.geo.json")
    modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}  # tocos só aparecem quebrados
    poses = geo.pose(geo.ler_animacoes(raiz / f"animations/entity/{chefe}.animation.json")["idle"], 0.0)
    faces = [(osso, [conferir._vista(c, YAW, PITCH)[:2] for c in cantos]) for osso, _c, _f, cantos in geo.faces_mundo(modelo, poses)]
    pts = [p for _, q in faces for p in q]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    escala = min((L - 2) / (max(xs) - min(xs)), (A - 2) / (max(ys) - min(ys)))
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    polis = [(osso, [(L / 2 + (x - cx) * escala, A / 2 - (y - cy) * escala) for x, y in q]) for osso, q in faces]
    img = Image.new("RGBA", (L, A), VAZIO)
    d = ImageDraw.Draw(img)
    partes = set(CHEFES[chefe][0])
    for osso, q in polis:
        if not base._descende(modelo, osso, partes):
            d.polygon(q, fill=FUL, outline=FUL)
    for osso, q in polis:  # por cima do corpo: a parte quebrável sempre à mostra
        if base._descende(modelo, osso, partes):
            d.polygon(q, fill=LAT_L, outline=LAT_L)
    return img


# --- pictogramas novos (os que nenhuma página tinha)

def _soco(d):
    """Soco de pistão: o punho reto à frente, com a haste e o chiado."""
    d.rectangle((0, 6, 7, 9), fill=FUL)
    d.rectangle((1, 7, 6, 8), fill=MORNO)
    d.rectangle((7, 3, 14, 12), fill=QUENTE, outline=FUL)
    d.line([(15, 5), (15, 10)], fill=INCAND)


def _pisao(d):
    """Pisão: o pé descendo e a onda no chão em volta."""
    d.rectangle((5, 0, 10, 7), fill=QUENTE, outline=FUL)
    d.rectangle((0, 13, 15, 15), fill=FUL)
    for x in (1, 13):
        d.line([(x, 9), (x + 1, 11)], fill=INCAND)
    d.line([(4, 10), (11, 10)], fill=INCAND)


def _sopro(d):
    """Sopro: a porta da fornalha aberta e o cone de vapor quente."""
    d.rectangle((0, 4, 4, 11), fill=FUL)
    d.rectangle((1, 6, 3, 9), fill=INCAND)
    d.polygon([(5, 7), (15, 1), (15, 14), (5, 8)], fill=QUENTE, outline=FUL)
    for x, y in ((9, 6), (12, 9), (11, 4)):
        d.point((x, y), fill=INCAND)


def _mergulho(d):
    """Mergulho: o arco até o ponto marcado no chão."""
    d.arc((0, 1, 14, 24), 200, 300, fill=FUL, width=2)
    d.rectangle((0, 14, 15, 15), fill=FUL)
    d.ellipse((9, 10, 15, 14), fill=QUENTE, outline=FUL)
    d.point((12, 12), fill=INCAND)


def _nuvem(d):
    """Nuvem de gás: a nuvem sobre o chão, larga."""
    for caixa in ((0, 5, 7, 12), (4, 2, 12, 10), (8, 5, 15, 12)):
        d.ellipse(caixa, fill=MORNO, outline=FUL)
    d.rectangle((0, 13, 15, 15), fill=FUL)
    for x, y in ((5, 6), (9, 8), (11, 5)):
        d.point((x, y), fill=QUENTE)


def _rajada(d):
    """Rajada: o cone para baixo, de cima (o pilar segura)."""
    d.ellipse((5, 0, 10, 3), fill=FUL)
    d.polygon([(7, 3), (8, 3), (14, 14), (1, 14)], fill=QUENTE, outline=FUL)
    d.rectangle((11, 8, 13, 15), fill=FUL)
    for x, y in ((5, 9), (7, 12), (8, 7)):
        d.point((x, y), fill=INCAND)


def _ferroadas(d):
    """Ferroadas: três pontas seguidas, a última mais quente."""
    for i, x in enumerate((1, 6, 11)):
        d.polygon([(x, 2 + i), (x + 4, 2 + i), (x + 2, 13)], fill=INCAND if i == 2 else QUENTE, outline=FUL)


def _emersao(d):
    """Emersão: o rastro de tremor no chão e a saída para cima."""
    d.rectangle((0, 12, 15, 15), fill=FUL)
    for x in (1, 4):
        d.line([(x, 11), (x + 1, 10)], fill=MORNO)
    d.polygon([(8, 12), (11, 2), (14, 12)], fill=QUENTE, outline=FUL)
    d.point((11, 6), fill=INCAND)


def _broca(d):
    """Broca: a ponta girando à frente, com as faíscas (de frente, ricocheteia)."""
    d.polygon([(1, 3), (1, 12), (13, 8), (13, 7)], fill=QUENTE, outline=FUL)
    for x in (4, 7, 10):
        d.line([(x, 4 + (x - 1) // 3), (x - 1, 11 - (x - 1) // 3)], fill=FUL)
    for x, y in ((14, 4), (15, 9), (13, 12)):
        d.point((x, y), fill=INCAND)


def _desabamento(d):
    """Desabamento: o teto soltando pedras em quem está embaixo."""
    d.rectangle((0, 0, 15, 2), fill=FUL)
    for x, y in ((2, 5), (7, 8), (11, 4)):
        d.rectangle((x, y, x + 3, y + 3), fill=QUENTE, outline=FUL)
    d.rectangle((0, 14, 15, 15), fill=FUL)
    d.point((8, 13), fill=INCAND)


PICTOGRAMAS = {
    "soco_pistao": _soco, "pisao": _pisao, "sopro": _sopro, "mergulho": _mergulho, "nuvem_de_gas": _nuvem,
    "rajada": _rajada, "ferroadas": _ferroadas, "emersao": _emersao, "broca": _broca, "desabamento": _desabamento,
}


def pictograma(ataque):
    img = Image.new("RGBA", (16, 16), VAZIO)
    PICTOGRAMAS[ataque](ImageDraw.Draw(img))
    return img


def main(assets: Path):
    pasta = assets / "textures/gui/diario"
    (pasta / "aviso").mkdir(parents=True, exist_ok=True)
    for chefe in CHEFES:
        silhueta(chefe, assets).save(pasta / f"{chefe}.png")
    for ataque in PICTOGRAMAS:
        pictograma(ataque).save(pasta / "aviso" / f"{ataque}.png")
    print(f"diário (chefões do tier 2): {len(CHEFES)} silhuetas e {len(PICTOGRAMAS)} avisos em {pasta}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
