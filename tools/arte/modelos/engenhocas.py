"""Torreta de rebites e drone-chamariz do Engenheiro (PLAN-0040), pelo kit de materiais e pelo molde de blocos_vapor.

A torreta é máquina de média pressão: chapa de ferro com a cinta de cinábrio do aparato médio, cano de rebite no meio
(boca escura de latão) e a fileira de rebites prontos embaixo. Funcionando, a boca em brasa; perigo, rachaduras.
O drone é item: corpo de latão com olho de brasa e dois braços de hélice de mola.

    uv run modelos/engenhocas.py ../../src/main/resources/assets/vaporescama/textures
    uv run modelos/engenhocas.py --previa <png>   # torreta nos três estados e o drone, 8x, para aprovar
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent))
import blocos_vapor as bv  # noqa: E402

m = bv.m
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])


def torreta(estado):
    img = bv.cinta_h(bv.cinta_h(bv.base("ferro", "torreta_de_rebites"), 0), 14)
    for y in range(16):  # cano: anel de latão com a boca escura
        for x in range(16):
            d = math.hypot(x - 7.5, y - 6.5)
            if 2.2 <= d < 3.8:
                img.putpixel((x, y), LAT_L if (x < 8 and y < 7) else LAT if d < 3.2 else LAT_S)
            elif d < 2.2:
                boca = {"parada": bv.FUL, "funcionando": bv.QUENTE, "perigo": bv.INCAND}[estado]
                img.putpixel((x, y), boca if d < 1.3 else bv.FUL)
    for x in (3, 6, 9, 12):  # rebites prontos, embaixo do cano
        bv.ret(img, x, 11, x + 2, 13, FER_S)
        img.putpixel((x, 11), LAT_L)
    if estado == "perigo":
        for x, y in ((1, 3), (2, 4), (14, 3), (13, 4), (1, 10), (14, 10)):
            img.putpixel((x, y), bv.INCAND)
    return img


def drone():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):  # corpo redondo de latão
        for x in range(16):
            d = math.hypot(x - 7.5, y - 9)
            if d < 3.6:
                img.putpixel((x, y), LAT_S if d > 2.8 else LAT_L if x + y < 15 else LAT)
    img.putpixel((7, 9), bv.QUENTE); img.putpixel((8, 9), bv.INCAND)  # olho de brasa
    for x0, x1 in ((1, 5), (11, 15)):  # braços e hélices de mola
        bv.ret(img, x0, 5, x1, 6, FER)
        bv.ret(img, x0, 4, x1, 5, FER_L)
    for cx in (3, 12):
        bv.ret(img, cx - 2, 2, cx + 2, 3, LAT_L)
        bv.ret(img, cx, 3, cx + 1, 5, FER_S)
    bv.ret(img, 7, 12, 9, 15, FER_S)  # gancho
    return img


def texturas():
    """Nome e imagem de cada textura (bloco nos três estados, depois o item)."""
    saida = [(f"torreta_de_rebites_{e}", torreta(e)) for e in ("parada", "funcionando", "perigo")]
    saida.append(("drone_chamariz", drone()))
    return saida


def main(raiz: Path):
    (raiz / "block").mkdir(parents=True, exist_ok=True); (raiz / "item").mkdir(parents=True, exist_ok=True)
    for nome, img in texturas():
        img.save(raiz / ("item" if nome == "drone_chamariz" else "block") / f"{nome}.png")
    print(f"engenhocas: texturas em {raiz}")


def previa(destino: Path, escala=8):
    t = 16 * escala
    imgs = [img for _, img in texturas()] + [bv.triturador_medio("funcionando")]  # ao lado de uma máquina média, para a escala
    folha = Image.new("RGBA", (len(imgs) * (t + escala), t), (40, 40, 44, 255))
    for n, img in enumerate(imgs):
        g = img.resize((t, t), Image.NEAREST)
        folha.paste(g, (n * (t + escala), 0), g)
    folha.save(destino)
    print(f"engenhocas: prévia em {destino}")


if __name__ == "__main__":
    if sys.argv[1] == "--previa":
        previa(Path(sys.argv[2]))
    else:
        main(Path(sys.argv[1]))
