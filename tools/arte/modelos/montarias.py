"""Ícones 16x16 dos itens das montarias (PLAN-0037), pelo kit de materiais: a montaria inteira de lado, pequena.

    uv run modelos/montarias.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
COB_L, COB, COB_S = (m.hexa(c) for c in m.RAMPAS["cobre"])
COU_L, COU, COU_S = (m.hexa(c) for c in m.RAMPAS["couro"])
FUL = m.FULIGEM
OLHO = m.BRASA[2]


def _ret(img, x0, y0, x1, y1, cor, luz=None, sombra=None):
    """Retângulo de x0..x1 e y0..y1 (inclusivos), com a borda de cima clara e a de baixo escura."""
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            c = luz if luz and y == y0 else (sombra if sombra and y == y1 else cor)
            img.putpixel((x, y), c)


def andarilho_de_pistao():
    """O bípede de lado, olhando para a direita: corpo de ferro com a sela, caldeirinha atrás, pescoço de latão e as pernas."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    _ret(img, 3, 6, 9, 8, FER, FER_L, FER_S)          # corpo
    _ret(img, 5, 5, 7, 5, COU)                          # sela
    _ret(img, 1, 6, 2, 8, COB, COB_L, COB_S)            # caldeirinha
    img.putpixel((1, 5), LAT)                           # chaminé
    img.putpixel((1, 4), LAT_L)
    _ret(img, 10, 2, 10, 7, LAT, LAT_L)                 # pescoço
    _ret(img, 11, 1, 13, 2, FER, FER_L, FER_S)          # cabeça
    img.putpixel((14, 2), LAT)                          # bico
    img.putpixel((12, 1), OLHO)
    for x in (5, 8):                                    # pernas: coxa de cobre, canela de ferro, pé de latão
        _ret(img, x, 9, x, 11, COB, COB_L, COB_S)
        _ret(img, x, 12, x, 13, FER_S)
        _ret(img, x - 1, 14, x + 1, 14, LAT)
    return img


def arraia_de_cobre():
    """A arraia vista de cima, em losango de cobre, com as alças, os olhos e a cauda com a hélice."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    larguras = {2: 1, 3: 2, 4: 3, 5: 5, 6: 7, 7: 7, 8: 5, 9: 3, 10: 2}  # meia largura por linha: focinho, asas, traseira
    for y, meia in larguras.items():
        for x in range(8 - meia, 8 + meia):
            borda = x in (8 - meia, 7 + meia) or y == 10
            img.putpixel((x, y), COB_S if borda else (COB_L if y <= 5 else COB))
    img.putpixel((6, 4), OLHO)
    img.putpixel((9, 4), OLHO)
    img.putpixel((6, 6), LAT_L)                         # alças
    img.putpixel((9, 6), LAT_L)
    for y in range(11, 14):
        img.putpixel((7, y), FER)                       # cauda
        img.putpixel((8, y), FER_S)
    _ret(img, 5, 14, 10, 14, LAT, None, None)           # hélice
    img.putpixel((7, 15), LAT_S)
    img.putpixel((8, 15), LAT_S)
    return img


ICONES = {"andarilho_de_pistao": andarilho_de_pistao, "arraia_de_cobre": arraia_de_cobre}

if __name__ == "__main__":
    destino = Path(sys.argv[1])
    for nome, f in ICONES.items():
        f().save(destino / f"{nome}.png")
        print(f"{nome}.png")
