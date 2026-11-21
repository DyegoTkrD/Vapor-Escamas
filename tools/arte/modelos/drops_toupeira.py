"""Ícones 16x16 das peças da Toupeira-broca (PLAN-0036), pelo kit de materiais; molde: drops_aranha.py.

A toupeira é couro com couraça de ferro, broca de aço com colar de latão e garras claras (toupeira_broca.materiais.json):
os ícones usam as mesmas rampas.

    uv run modelos/drops_toupeira.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
COU_L, COU, COU_S = (m.hexa(c) for c in m.RAMPAS["couro"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
VAP_L, VAP, VAP_S = (m.hexa(c) for c in m.RAMPAS["vapor"])
VEN_L, VEN, VEN_S = (m.hexa(c) for c in m.RAMPAS["ventre"])
FUL = m.FULIGEM


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def broca():
    """Broca de toupeira: cone de aço da base (embaixo à esquerda) à ponta (em cima à direita), colar de latão e a rosca."""
    img = _novo()
    ux, uy = 1 / math.sqrt(2), -1 / math.sqrt(2)  # eixo da broca
    for y in range(16):
        for x in range(16):
            px, py = x + 0.5 - 4.5, y + 0.5 - 11.5  # a partir da base
            ao_longo = px * ux + py * uy
            lado = px * uy * -1 + py * ux  # perpendicular, + para baixo à direita
            raio = 3.4 * (1 - ao_longo / 13.5)
            if -1.5 <= ao_longo <= 13 and abs(lado) <= max(raio, 0.5):
                if ao_longo < 1:
                    cor = LAT_L if lado < -1 else LAT_S if lado > 1.5 else LAT
                elif int(ao_longo + lado * 0.6) % 3 == 0:
                    cor = FER_S  # rosca em espiral
                else:
                    cor = FER_L if lado < -0.8 else FER_S if lado > raio - 1 else FER
                img.putpixel((x, y), cor)
    return img


def garra():
    """Garra escavadora: pata larga de couro com três unhas claras e curvas para baixo."""
    img = _novo()
    for y in range(3, 9):
        for x in range(3, 13):
            img.putpixel((x, y), COU_L if y == 3 else COU_S if y == 8 else COU)
    for base in (4, 7, 10):
        for i in range(7):
            x, y = base + i // 3, 9 + i
            if y < 16:
                img.putpixel((x, y), VAP_L if i < 2 else VAP if i < 5 else VAP_S)
    return img


def carcaca():
    """Carcaça: o corpo de couro caído de lado, a couraça de ferro por cima e o toco da broca."""
    img = _novo()
    for y in range(4, 14):
        for x in range(1, 14):
            d = math.hypot((x - 7) / 6.5, (y - 9) / 4.8)
            if d < 1:
                img.putpixel((x, y), COU_S if d > 0.82 else (COU_L if y < 8 else COU))
    for x in range(3, 12):  # couraça
        img.putpixel((x, 4), FER_L)
        img.putpixel((x, 5), FER if x % 3 else FER_S)
    for x, y in ((14, 8), (15, 8), (14, 9), (15, 9)):  # toco da broca
        img.putpixel((x, y), FER)
    img.putpixel((13, 9), LAT)
    return img


def couro():
    """Couro blindado: um retalho de couro com duas chapas de ferro rebitadas."""
    img = _novo()
    for y in range(2, 14):
        for x in range(2, 14):
            borda = x in (2, 13) or y in (2, 13)
            img.putpixel((x, y), COU_S if borda else (COU_L if (x + y) % 5 == 0 else COU))
    for y0 in (4, 9):
        for y in range(y0, y0 + 3):
            for x in range(4, 12):
                img.putpixel((x, y), FER_L if y == y0 else FER_S if y == y0 + 2 else FER)
        img.putpixel((4, y0 + 1), LAT_L)  # rebites
        img.putpixel((11, y0 + 1), LAT_L)
    return img


def sebo():
    """Sebo de toupeira: um bloco de gordura clara, com a casca mais escura."""
    img = _novo()
    for y in range(5, 14):
        for x in range(3, 13):
            d = math.hypot((x - 7.5) / 5, (y - 9.5) / 4.5)
            if d < 1:
                img.putpixel((x, y), VEN_S if d > 0.8 else (VAP_L if y < 8 and x < 8 else VEN_L))
    img.putpixel((6, 7), VAP_L)
    return img


def isca():
    """Isca de toupeira-broca: dois blocos de sebo amarrados com couro, um fio de latão no nó."""
    img = _novo()
    for off in (0, 6):
        for y in range(6, 14):
            for x in range(2 + off, 8 + off):
                img.putpixel((x, y), VEN_S if y == 13 or x in (2 + off, 7 + off) else VEN_L)
    for x in range(2, 14):
        img.putpixel((x, 9), COU_S)
    img.putpixel((7, 9), LAT_L)
    img.putpixel((8, 9), LAT)
    for x, y in ((7, 5), (8, 4), (8, 3)):
        img.putpixel((x, y), LAT)
    return img


ICONES = {
    "broca_de_toupeira": broca,
    "garra_escavadora": garra,
    "carcaca_de_toupeira_broca": carcaca,
    "couro_blindado": couro,
    "sebo_de_toupeira": sebo,
    "isca_de_toupeira_broca": isca,
}


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_toupeira: {len(ICONES)} ícones em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
