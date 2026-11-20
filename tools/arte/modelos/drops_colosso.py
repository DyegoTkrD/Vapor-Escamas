"""Ícones 16x16 das peças do Colosso de fornalha (PLAN-0033), pelo kit de materiais; molde: drops_aranha.py.

O Colosso é ferro rebitado com braço de cobre e porta de latão (colosso.materiais.json): os ícones usam as mesmas rampas.

    uv run modelos/drops_colosso.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
COB_L, COB, COB_S = (m.hexa(c) for c in m.RAMPAS["cobre"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
PED_L, PED, PED_S = (m.hexa(c) for c in m.RAMPAS["pedra"])
FUL = m.FULIGEM
MORNO, QUENTE, INCAND = m.BRASA


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def braco():
    """Braço-pistão: o cilindro de cobre na diagonal, a haste de ferro e a cabeça larga do pistão embaixo à direita."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            t = (x + y) / 2  # ao longo da diagonal, do ombro (alto à esquerda) ao punho
            d = (x - y) / 2  # para o lado
            if 1 <= t <= 9 and abs(d) <= 2.2:  # cilindro
                img.putpixel((x, y), COB_L if d > 1.2 else COB_S if d < -1.2 else COB)
            elif 9 < t <= 11 and abs(d) <= 0.7:  # haste
                img.putpixel((x, y), FER_L if d > 0 else FER)
    for y in range(11, 15):  # cabeça do pistão
        for x in range(10, 16):
            img.putpixel((x, y), COB_L if y == 11 else COB_S if y == 14 else COB)
    img.putpixel((12, 12), FUL)
    return img


def porta():
    """Porta da fornalha: chapa de latão rebitada com a grade e as frestas acesas, a dobradiça à esquerda."""
    img = _novo()
    for y in range(2, 15):
        for x in range(3, 14):
            borda = x in (3, 13) or y in (2, 14)
            img.putpixel((x, y), LAT_S if borda and (x == 13 or y == 14) else LAT_L if borda else LAT)
    for y in (6, 9):
        for x in range(5, 12):
            img.putpixel((x, y), QUENTE if 6 <= x <= 10 else MORNO)
    for x, y in ((5, 4), (11, 4), (5, 12), (11, 12)):  # rebites
        img.putpixel((x, y), LAT_L)
    for y in (4, 12):  # dobradiças
        img.putpixel((2, y), FER)
        img.putpixel((1, y), FER_S)
    return img


def carcaca():
    """Carcaça de colosso: o tronco de ferro caído, a fornalha aberta e apagada no peito, um toco de chaminé."""
    img = _novo()
    for y in range(4, 14):
        for x in range(1, 15):
            img.putpixel((x, y), FER_L if y == 4 else FER_S if y == 13 or x == 14 else FER)
    for y in range(6, 11):
        for x in range(5, 11):
            img.putpixel((x, y), FUL)
    img.putpixel((7, 9), MORNO)
    img.putpixel((8, 9), QUENTE)
    for y in range(1, 4):  # chaminé
        img.putpixel((11, y), FER_S)
        img.putpixel((12, y), FER)
    for x in range(1, 15, 4):  # rebites
        img.putpixel((x, 5), FER_L)
    return img


def nucleo():
    """Núcleo da fornalha: a esfera de brasa num anel de latão, acesa por dentro."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r <= 4.2:
                img.putpixel((x, y), INCAND if r < 1.8 else QUENTE if r < 3.2 else MORNO)
            elif r <= 6.2:
                luz = (x - 7.5) + (y - 7.5) < -2
                img.putpixel((x, y), LAT_L if luz else LAT_S if (x - 7.5) + (y - 7.5) > 3 else LAT)
    return img


def escoria():
    """Escória de fornalha: um torrão poroso de pedra queimada, com brasa nas frestas."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - 7.5) / 6.5, (y - 9) / 5)
            if d < 1:
                s = m.semente("escoria", str(x), str(y)).random()
                img.putpixel((x, y), FUL if s < 0.15 else PED_S if d > 0.8 or s < 0.4 else PED if s < 0.85 else PED_L)
    for x, y in ((6, 8), (9, 10), (4, 10)):
        img.putpixel((x, y), MORNO)
    return img


def isca():
    """Isca de colosso: dois torrões de escória num saco de couro amarrado, com brasa no nó."""
    img = _novo()
    cou_l, cou, cou_s = (m.hexa(c) for c in m.RAMPAS["couro"])
    for y in range(5, 15):
        for x in range(3, 13):
            if math.hypot((x - 7.5) / 5, (y - 10) / 5) < 1:
                img.putpixel((x, y), cou_l if x < 6 and y < 9 else cou_s if y > 12 else cou)
    for x in range(6, 10):
        img.putpixel((x, 4), cou_s)
    img.putpixel((7, 3), QUENTE)
    img.putpixel((8, 3), INCAND)
    for x, y in ((5, 9), (9, 11), (7, 12)):  # escória aparecendo
        img.putpixel((x, y), PED_S)
    return img


ICONES = {
    "braco_pistao": braco,
    "porta_da_fornalha": porta,
    "carcaca_de_colosso": carcaca,
    "nucleo_da_fornalha": nucleo,
    "escoria_de_fornalha": escoria,
    "isca_de_colosso": isca,
}


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_colosso: {len(ICONES)} ícones em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
