"""Ícones 16x16 dos drops dos mobs do Overworld tier 1 (PLAN-0010), pelo kit de materiais.

    uv run modelos/drops_mobs.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FUL = m.FULIGEM


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def engrenagem():
    """Engrenagem de latão com oito dentes e furo no meio; luz em cima à esquerda."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            dente = math.cos(8 * ang) > 0.3
            if r <= 4.6 or (dente and r <= 6.9):
                if r <= 1.6:
                    continue  # furo do eixo
                borda = r > (6.0 if dente and r > 4.6 else 3.8)
                luz = dx + dy < -2
                img.putpixel((x, y), LAT_S if borda and not luz else (LAT_L if luz else LAT))
    return img


def placa_rebitada():
    """Chapa de ferro levemente curva, com rebites nos cantos e contorno de fuligem."""
    img = _novo()
    for y in range(3, 13):
        for x in range(2, 14):
            borda = x in (2, 13) or y in (3, 12)
            c = FUL if borda else (FER_L if y == 4 or x == 3 else FER)
            img.putpixel((x, y), c)
    for x, y in ((4, 5), (11, 5), (4, 10), (11, 10)):
        img.putpixel((x, y), LAT_L)
        img.putpixel((x + 1, y + 1), LAT_S)
    for x in range(4, 12):
        img.putpixel((x, 8), FER_S)  # dobra da chapa
    return img


ICONES = {"engrenagem": engrenagem, "placa_rebitada": placa_rebitada}

if __name__ == "__main__":
    saida = Path(sys.argv[1])
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_mobs: {len(ICONES)} ícones")
