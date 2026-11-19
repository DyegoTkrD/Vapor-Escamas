"""Ícones dos efeitos do mod (PLAN-0024): 18×18, como os do jogo base. Hoje só o "preso" da teia da Aranha-caldeira.

    uv run modelos/efeitos.py ../../src/main/resources/assets/vaporescama/textures/mob_effect

Cabos de aço cruzados em xadrez largo, com um nó de latão no meio, na paleta do kit de materiais.
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais  # noqa: E402

LUZ, BASE, SOMBRA = (materiais.hexa(c) for c in materiais.RAMPAS["ferro"])
NO = materiais.hexa(materiais.RAMPAS["latao"][0])


def preso() -> Image.Image:
    img = Image.new("RGBA", (18, 18), (0, 0, 0, 0))
    px = img.load()
    for i in range(1, 17):
        for a, b in ((i, i), (i, 17 - i)):  # as duas diagonais: o cabo
            px[a, b] = BASE
            if a + 1 < 18:
                px[a + 1, b] = SOMBRA
        for y in (5, 12):  # dois cabos deitados
            px[i, y] = LUZ if i % 3 else SOMBRA
    for x in range(7, 11):
        for y in range(7, 11):
            px[x, y] = NO if (x + y) % 2 else SOMBRA
    return img


if __name__ == "__main__":
    destino = Path(sys.argv[1])
    destino.mkdir(parents=True, exist_ok=True)
    preso().save(destino / "preso.png")
    print("preso.png 18x18")
