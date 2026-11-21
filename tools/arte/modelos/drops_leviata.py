"""Ícones 16x16 das peças da Leviatã de rio (PLAN-0034), pelo kit de materiais; molde: drops_aranha.py.

A Leviatã é escama escura com placas de ferro, ventre claro, barbatana na rampa das partes e a bolsa de gás de couro
(leviata.materiais.json): os ícones usam as mesmas rampas.

    uv run modelos/drops_leviata.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
ESC_L, ESC, ESC_S = (m.hexa(c) for c in m.RAMPAS["escama"])
VEN_L, VEN, VEN_S = (m.hexa(c) for c in m.RAMPAS["ventre"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
PAR_L, PAR, PAR_S = (m.hexa(c) for c in m.RAMPAS["parte"])
COU_L, COU, COU_S = (m.hexa(c) for c in m.RAMPAS["couro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
VAP_L, VAP, VAP_S = (m.hexa(c) for c in m.RAMPAS["vapor"])
AGUA = m.hexa("#3F6E8C")
OLEO_L, OLEO, OLEO_S = m.hexa("#5E6B3A"), m.hexa("#3E4826"), m.hexa("#262C18")
FUL = m.FULIGEM


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def carcaca():
    """Carcaça: trecho de corpo enrolado em S, escama com as placas de ferro no dorso e o ventre claro por dentro."""
    img = _novo()
    for i in range(30):
        t = i / 29
        x = 2 + 12 * t
        y = 8 + 4 * math.sin(2 * math.pi * t)
        for dy in range(-2, 3):
            px, py = int(x), int(y + dy)
            if 0 <= py < 16:
                img.putpixel((px, py), FER_L if dy == -2 else VEN if dy == 2 else ESC_L if dy == -1 else ESC)
    img.putpixel((2, 6), FUL)  # o corte
    img.putpixel((2, 7), VEN_S)
    return img


def barbatana():
    """Barbatana: vela alta de bordas serrilhadas, na rampa das partes, com as varetas escuras."""
    img = _novo()
    for x in range(2, 15):
        topo = 14 - int(11 * math.sin(math.pi * (x - 2) / 14) ** 0.7)
        for y in range(topo, 15):
            img.putpixel((x, y), PAR_L if y == topo else PAR_S if x % 3 == 0 else PAR)
        if x % 2 == 0 and topo > 0:
            img.putpixel((x, topo - 1), PAR_L)  # serrilha
    for x in range(1, 16):
        img.putpixel((x, 15), ESC_S)  # a base de escama cortada
    return img


def bolsa():
    """Bolsa de gás: bexiga de couro inchada, com a costura e um bocal de latão soltando um fio de gás."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - 7.5) / 6, (y - 9) / 5.5)
            if d < 1:
                img.putpixel((x, y), COU_S if d > 0.82 else (COU_L if x < 7 and y < 8 else COU))
    for y in range(5, 14):
        img.putpixel((8, y), COU_S)  # costura
    for x in range(6, 10):
        img.putpixel((x, 3), LAT_L if x < 8 else LAT)
        img.putpixel((x, 2), LAT_S)
    for x, y in ((10, 1), (11, 0)):
        img.putpixel((x, y), VAP)
    return img


def bexiga():
    """Bexiga de pressão: bexiga clara e lisa presa entre dois anéis de latão, tensa (brilho no alto)."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - 7.5) / 5, (y - 7.5) / 6.5)
            if d < 1:
                img.putpixel((x, y), VEN_S if d > 0.85 else (VEN_L if (x - 6) ** 2 + (y - 5) ** 2 < 5 else VEN))
    for x in range(5, 11):
        img.putpixel((x, 1), LAT)
        img.putpixel((x, 14), LAT_S)
    return img


def oleo():
    """Óleo de leviatã: frasco de vidro com o óleo verde-escuro e uma gota escorrendo, rolha de couro."""
    img = _novo()
    for y in range(5, 15):
        for x in range(4, 12):
            borda = x in (4, 11) or y == 14
            img.putpixel((x, y), VAP_S if borda else (OLEO_L if y < 8 else OLEO if y < 12 else OLEO_S))
    for y in range(2, 5):
        for x in range(6, 10):
            img.putpixel((x, y), COU if y > 2 else COU_L)
    img.putpixel((12, 9), OLEO)
    img.putpixel((12, 10), OLEO_S)
    return img


def isca():
    """Isca de leviatã: dois frascos de óleo amarrados, pingando na água."""
    img = _novo()
    for off in (0, 6):
        for y in range(4, 12):
            for x in range(2 + off, 7 + off):
                img.putpixel((x, y), VAP_S if x in (2 + off, 6 + off) else (OLEO_L if y < 7 else OLEO))
        for x in range(3 + off, 6 + off):
            img.putpixel((x, 3), COU)
    for x in range(2, 13):  # amarra
        img.putpixel((x, 8), m.hexa(m.RAMPAS["couro"][2]))
    for x in range(1, 15):  # a água embaixo
        img.putpixel((x, 14), AGUA)
    img.putpixel((7, 12), OLEO)
    img.putpixel((7, 13), OLEO_S)
    return img


ICONES = {
    "carcaca_de_leviata": carcaca,
    "barbatana_de_leviata": barbatana,
    "bolsa_de_gas": bolsa,
    "bexiga_de_pressao": bexiga,
    "oleo_de_leviata": oleo,
    "isca_de_leviata": isca,
}


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_leviata: {len(ICONES)} ícones em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
