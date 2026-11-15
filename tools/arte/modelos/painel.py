"""Painel das telas de máquina: ferro rebitado com moldura de latão (Estilo Visual, "GUI").

    uv run modelos/painel.py ../../src/main/resources/assets/vaporescama/textures/gui/maquina.png

Só o fundo e os compartimentos do inventário do jogador; o resto (manômetro, termômetro, barras,
compartimentos da máquina) a tela desenha em código, porque muda com o tipo e o estado.
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

L, A = 176, 166
FERRO_L, FERRO, FERRO_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
LATAO_L, LATAO, LATAO_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FUL = m.FULIGEM


def compartimento(img, x, y):
    """Compartimento de 18x18 afundado: sombra em cima e à esquerda, luz embaixo e à direita."""
    for i in range(18):
        for j in range(18):
            c = FUL if (i == 0 or j == 0) else (FERRO_L if (i == 17 or j == 17) else m.hexa("#2C2F34"))
            img.putpixel((x + i, y + j), c)


def main(saida: Path):
    img = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    g = m.face("ferro", L, A, "painel")
    for y in range(A):
        for x in range(L):
            img.putpixel((x, y), g[y][x])
    for y in range(A):
        for x in range(L):
            borda = min(x, y, L - 1 - x, A - 1 - y)
            if borda < 3:
                img.putpixel((x, y), (LATAO_L, LATAO, LATAO_S)[borda] if borda < 3 else LATAO)
    for x, y in ((5, 5), (L - 7, 5), (5, A - 7), (L - 7, A - 7)):  # rebites da moldura
        img.putpixel((x, y), LATAO_L); img.putpixel((x + 1, y + 1), LATAO_S)
    for linha in range(3):
        for col in range(9):
            compartimento(img, 7 + col * 18, 83 + linha * 18)
    for col in range(9):
        compartimento(img, 7 + col * 18, 141)
    for x in range(7, L - 7):  # filete de latão separando máquina e inventário
        img.putpixel((x, 78), LATAO_S); img.putpixel((x, 79), LATAO_L)
    saida.parent.mkdir(parents=True, exist_ok=True)
    img.save(saida)
    print(f"painel: {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
