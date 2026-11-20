"""Ícones 16x16 das peças da Aranha-caldeira (PLAN-0025), pelo kit de materiais; molde: drops_caldrax.py.

A aranha é quitina escura sobre máquina de cobre e latão (aranha_caldeira.materiais.json): os ícones usam as mesmas rampas.

    uv run modelos/drops_aranha.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
QUI_L, QUI, QUI_S = (m.hexa(c) for c in m.RAMPAS["quitina"])
COB_L, COB, COB_S = (m.hexa(c) for c in m.RAMPAS["cobre"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
VAP_L, VAP, VAP_S = (m.hexa(c) for c in m.RAMPAS["vapor"])
FUL = m.FULIGEM
MORNO, QUENTE, INCAND = m.BRASA


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def carcaca():
    """Carcaça: corpo de quitina caído de costas, a caldeira de cobre aberta no meio com a brasa no fundo, tocos de pernas."""
    img = _novo()
    for y in range(4, 14):
        for x in range(2, 14):
            d = math.hypot((x - 7.5) / 6, (y - 8.5) / 5)
            if d < 1:
                img.putpixel((x, y), QUI_S if d > 0.8 else (QUI_L if y < 7 and x < 8 else QUI))
    for y in range(6, 11):  # caldeira aberta
        for x in range(5, 11):
            if math.hypot(x - 7.5, y - 8.5) < 2.6:
                img.putpixel((x, y), COB_S if y == 10 else COB)
    img.putpixel((7, 8), MORNO)
    img.putpixel((8, 8), QUENTE)
    for x, y in ((1, 5), (0, 4), (14, 5), (15, 4), (1, 12), (0, 13), (14, 12), (15, 13)):  # tocos das pernas
        img.putpixel((x, y), QUI_S)
    return img


def cabo():
    """Cabo de aranha: um rolo de cabo de aço trançado, com a ponta solta de latão."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if 2.5 < r <= 6.5:
                volta = int(r) % 2 == 0
                luz = (x - 7.5) + (y - 7.5) < -2
                img.putpixel((x, y), FER_L if luz else (FER if volta else FER_S))
    for i, (x, y) in enumerate(((13, 9), (14, 10), (15, 11))):  # ponta solta
        img.putpixel((x, y), LAT if i < 2 else LAT_L)
    return img


def fiandeira():
    """Fiandeira: o carretel do abdômen, latão com cabo fino enrolado e um fio solto que pinga brasa."""
    img = _novo()
    for x in range(4, 12):
        img.putpixel((x, 2), LAT_L)
        img.putpixel((x, 13), LAT_S)
    for y in range(3, 13):
        for x in range(5, 11):
            img.putpixel((x, y), FER_L if y % 2 else FER_S)
        img.putpixel((4, y), LAT)
        img.putpixel((11, y), LAT_S)
    for y in range(8, 15):  # fio solto
        img.putpixel((12 + (y - 8) // 3, y), FER)
    img.putpixel((14, 15), QUENTE)
    return img


def garra():
    """Garra de aranha: a ponta da perna, quitina curva que afina numa ponta de ferro, para baixo à direita."""
    img = _novo()
    for i in range(13):
        x = 2 + i
        yc = 3 + int(9 * math.sin(math.pi * i / 26))
        larg = max(1, 4 - i // 4)
        for dy in range(larg):
            c = (FER_L if dy == 0 else FER) if i > 9 else (QUI_L if dy == 0 else QUI_S if dy == larg - 1 else QUI)
            img.putpixel((min(15, x), min(15, yc + dy)), c)
    return img


def valvula():
    """Válvula de sobrepressão: o volante de latão sobre o bocal de cobre, com um fio de vapor saindo."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 5.5)
            if 3.6 < r <= 4.8:  # aro do volante
                img.putpixel((x, y), LAT_L if (x - 7.5) + (y - 5.5) < -1 else LAT_S if (x - 7.5) + (y - 5.5) > 2 else LAT)
            elif r <= 3.6 and (x in (7, 8) or y in (5, 6)):  # raios e eixo
                img.putpixel((x, y), LAT_S if r > 1.2 else FUL)
    for y in range(10, 15):
        for x in range(5, 11):
            img.putpixel((x, y), COB_S if x in (5, 10) or y == 14 else COB)
    for x, y in ((12, 3), (13, 2), (13, 1)):  # vapor
        img.putpixel((x, y), VAP)
    return img


def isca():
    """Isca de aranha-caldeira: duas fiandeiras amarradas num feixe, com a brasa no nó."""
    img = _novo()
    for off in (0, 5):
        for y in range(5, 15):
            for x in range(3 + off, 8 + off):
                img.putpixel((x, y), FER_L if y % 2 else FER_S)
            img.putpixel((3 + off, y), LAT)
    for x in range(3, 13):  # amarra
        img.putpixel((x, 9), m.hexa(m.RAMPAS["couro"][2]))
    img.putpixel((7, 9), QUENTE)
    img.putpixel((8, 9), INCAND)
    for x, y in ((6, 4), (7, 3), (9, 3), (10, 2)):  # fios soltos
        img.putpixel((x, y), FER)
    return img


ICONES = {
    "carcaca_de_aranha_caldeira": carcaca,
    "cabo_de_aranha": cabo,
    "fiandeira": fiandeira,
    "garra_de_aranha": garra,
    "valvula_de_sobrepressao": valvula,
    "isca_de_aranha_caldeira": isca,
}


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_aranha: {len(ICONES)} ícones em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
