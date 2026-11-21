"""Ícones 16x16 das peças da Vespa-rainha de latão (PLAN-0035), pelo kit de materiais; molde: drops_aranha.py.

A vespa é latão e ferro com o giroscópio de cobre (vespa_rainha.materiais.json): os ícones usam as mesmas rampas.

    uv run modelos/drops_vespa.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
COB_L, COB, COB_S = (m.hexa(c) for c in m.RAMPAS["cobre"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
FUL = m.FULIGEM
MORNO, QUENTE, INCAND = m.BRASA


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def asa():
    """Asa de latão: folha alongada de chapa fina de ferro, na diagonal, com a nervura e as veias de latão."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            u, v = (x - y) / 1.41, (x + y - 15) / 1.41  # u: largura da asa, v: ao longo dela
            if (u / 3.2) ** 2 + (v / 9.5) ** 2 <= 1:
                veia = abs(u) < 0.5 or (abs(u - 0.35 * (v + 9)) < 0.5 and u > 0) or (abs(u + 0.35 * (v + 9)) < 0.5 and u < 0)
                borda = (u / 3.2) ** 2 + (v / 9.5) ** 2 > 0.7
                img.putpixel((x, y), LAT if veia else FER_S if borda else (FER_L if u < 0 else FER))
    for x, y in ((1, 14), (2, 14), (1, 13)):  # raiz presa ao tórax
        img.putpixel((x, y), LAT_S)
    return img


def ferrao():
    """Ferrão de latão: a base de anéis de latão e a ponta de aço, apontando para baixo à direita."""
    img = _novo()
    for i in range(15):
        x = y = i
        larg = 3 if i < 5 else 2 if i < 10 else 1
        for d in range(-(larg // 2), larg - larg // 2):
            c = (LAT_L if d < 0 else LAT_S if d > 0 else LAT) if i < 5 else (FER_L if d <= 0 else FER)
            if 0 <= x + d < 16:
                img.putpixel((x + d, y), c)
    img.putpixel((15, 15), FER_S)
    return img


def carcaca():
    """Carcaça: a vespa caída de lado, abdômen em anéis de latão e ferro, uma asa quebrada por cima."""
    img = _novo()
    for x in range(1, 15):
        for y in range(6, 13):
            if math.hypot((x - 9) / 6, (y - 9.5) / 3.4) < 1:
                img.putpixel((x, y), LAT if (x // 2) % 2 else FER)
    for y in range(5, 11):  # tórax e cabeça
        for x in range(1, 5):
            img.putpixel((x, y), FER_S if x == 1 or y == 10 else FER)
    img.putpixel((2, 6), QUENTE)  # olho ainda aceso
    for i in range(6):  # asa quebrada
        img.putpixel((5 + i, 4 - i // 2), FER_L)
    return img


def giroscopio():
    """Giroscópio da rainha: dois aros de cobre cruzados com o eixo de latão e a brasa no meio."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            dx, dy = x - 7.5, y - 7.5
            if 5.2 < math.hypot(dx, dy) <= 6.6:
                img.putpixel((x, y), COB_L if dx + dy < -2 else COB_S if dx + dy > 2 else COB)
            elif abs(dx) < 1.6 and abs(dy) <= 5.2:  # o aro de lado
                img.putpixel((x, y), COB_S)
    for y in range(1, 15):  # eixo
        img.putpixel((7, y) if y % 2 else (8, y), LAT_L)
    img.putpixel((7, 7), QUENTE)
    img.putpixel((8, 8), INCAND)
    return img


def cera():
    """Cera de latão: um favo de três células cheio de cera dourada, com a borda de latão escuro."""
    img = _novo()
    for cx, cy in ((5, 6), (11, 6), (8, 11)):
        for y in range(16):
            for x in range(16):
                d = max(abs(x - cx), abs(y - cy) + abs(x - cx) / 2)
                if d <= 3:
                    img.putpixel((x, y), LAT_S if d > 2.2 else (LAT_L if y < cy else LAT))
    return img


def isca():
    """Isca de vespa-rainha: duas pelotas de cera presas num arame de ferro, com a brasa entre elas."""
    img = _novo()
    for cx in (5, 11):
        for y in range(16):
            for x in range(16):
                if math.hypot(x - cx, y - 9) <= 3:
                    img.putpixel((x, y), LAT_L if y < 8 else LAT)
    for x in range(2, 15):  # arame
        img.putpixel((x, 4), FER)
    for x in (5, 11):
        for y in range(4, 7):
            img.putpixel((x, y), FER_S)
    img.putpixel((8, 9), QUENTE)
    return img


ICONES = {
    "asa_de_latao": asa,
    "ferrao_de_latao": ferrao,
    "carcaca_de_vespa_rainha": carcaca,
    "giroscopio_da_rainha": giroscopio,
    "cera_de_latao": cera,
    "isca_de_vespa_rainha": isca,
}


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_vespa: {len(ICONES)} ícones em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
