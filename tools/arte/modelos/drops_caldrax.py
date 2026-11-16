"""Ícones 16x16 dos drops do Caldrax, pelo kit de materiais.

    uv run modelos/drops_caldrax.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
ESC_L, ESC, ESC_S = (m.hexa(c) for c in m.RAMPAS["escama"])
PAR_L, PAR, PAR_S = (m.hexa(c) for c in m.RAMPAS["parte"])
MORNO, QUENTE, INCAND = m.BRASA


def escama():
    """Uma escama em gota, escura, com borda quente embaixo (retém calor)."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(2, 15):
        meia = int(5.5 * math.sin(math.pi * (y - 1) / 14))
        for x in range(8 - meia, 8 + meia):
            borda = x in (8 - meia, 8 + meia - 1) or y == 14
            c = ESC_S if borda else (ESC_L if x < 8 and y < 7 else ESC)
            img.putpixel((x, y), MORNO if borda and y > 10 else c)
    return img


def chifre():
    """Chifre curvo, um tom acima da escama, com a ponta incandescente."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for i in range(13):
        x = 3 + i
        yc = 13 - int(10 * math.sin(math.pi * i / 24))
        larg = max(1, 3 - i // 5)
        for dy in range(larg):
            c = (INCAND if i > 10 else QUENTE) if i > 8 else (PAR_L if dy == 0 else PAR_S if dy == larg - 1 else PAR)
            img.putpixel((min(15, x), max(0, yc - dy)), c)
    return img


def oleo():
    """Frasco de vidro com óleo escuro e reflexo quente."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    vidro = m.hexa("#BDB8AC")
    for y in range(5, 15):
        for x in range(4, 12):
            borda = x in (4, 11) or y == 14
            img.putpixel((x, y), vidro if borda else (m.hexa("#2C2018") if y > 7 else vidro))
    for y in range(2, 5):
        for x in range(6, 10):
            img.putpixel((x, y), m.hexa("#6B4630") if y == 2 else vidro)
    for y in range(9, 13):
        img.putpixel((6, y), QUENTE)
    return img


def carcaca():
    """Carcaça do Caldrax (PLAN-0007): corpo enrolado de escama escura, costelas claras à mostra e a brasa que resta."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    ven_l, ven, ven_s = (m.hexa(c) for c in m.RAMPAS["ventre"])
    for y in range(3, 14):
        for x in range(2, 14):
            d = math.hypot((x - 7.5) / 6, (y - 8.5) / 5.5)
            if d < 1:
                borda = d > 0.82
                img.putpixel((x, y), ESC_S if borda else (ESC_L if y < 7 and x < 8 else ESC))
    for i, x in enumerate(range(5, 11, 2)):  # costelas à mostra no ventre aberto
        for y in range(7, 12):
            img.putpixel((x, y), ven_l if y == 7 else ven if y < 11 else ven_s)
    for x, y in ((12, 4), (13, 3), (14, 3)):  # cotoco da cauda
        img.putpixel((x, y), ESC_S)
    img.putpixel((6, 9), MORNO)
    img.putpixel((8, 9), QUENTE)
    return img


def isca():
    """Trouxa de couro amarrada, encharcada de óleo escuro que escorre, com brasa no nó (PLAN-0007)."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    cou_l, cou, cou_s = (m.hexa(c) for c in m.RAMPAS["couro"])
    oleo_escuro = m.hexa("#2C2018")
    for y in range(6, 15):
        meia = int(5.5 * math.sin(math.pi * (y - 5) / 10))
        for x in range(8 - meia, 8 + meia):
            borda = x in (8 - meia, 8 + meia - 1) or y == 14
            c = cou_s if borda else (cou_l if x < 7 and y < 9 else cou)
            if y >= 11 and (x + y) % 3 == 0 and not borda:
                c = oleo_escuro  # óleo empapando o fundo
            img.putpixel((x, y), c)
    for x in range(6, 10):  # nó de cima
        img.putpixel((x, 5), cou_s)
    for x, y in ((7, 3), (8, 3), (6, 4), (9, 4)):  # pontas do nó
        img.putpixel((x, y), cou)
    img.putpixel((7, 4), QUENTE)
    img.putpixel((8, 4), INCAND)
    for y in (14, 15):  # gota escorrendo
        img.putpixel((5, y), oleo_escuro)
    return img


def ponta_de_cauda():
    """Ponta de cauda (PLAN-0009): clava de escama na diagonal, fina no corte (embaixo à esquerda, carne à mostra) e
    grossa na ponta (em cima à direita), com esporões de osso um tom acima. A cabeça do martelo."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    ven_l, ven, ven_s = (m.hexa(c) for c in m.RAMPAS["ventre"])
    for y in range(16):
        for x in range(16):
            u, v = (x - y) / 2, (x + y) / 2 - 7.5  # u: do corte (-7) à ponta (+7); v: de lado
            meia = 1.0 + 2.6 * (u + 7) / 14
            if -6.5 <= u <= 6.5 and abs(v) <= meia:
                borda = abs(v) > meia - 1 or u > 5.5
                c = ESC_S if borda else (ESC_L if v < 0 else ESC)
                if u < -5.5:
                    c = ven_s if borda else MORNO  # o corte
                img.putpixel((x, y), c)
    for x, y in ((9, 2), (12, 2), (13, 5), (14, 8)):  # esporões
        img.putpixel((x, y), PAR_L)
    return img


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    escama().save(saida / "escama_termica.png")
    chifre().save(saida / "chifre_incandescente.png")
    oleo().save(saida / "oleo_de_caldrax.png")
    isca().save(saida / "isca_de_caldrax.png")
    carcaca().save(saida / "carcaca_de_caldrax.png")
    ponta_de_cauda().save(saida / "ponta_de_cauda.png")
    print(f"drops_caldrax: {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
