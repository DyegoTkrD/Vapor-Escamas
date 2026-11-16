"""Diário de campo (PLAN-0011): o ícone do item (16x16) e o fundo da tela (livro aberto, 248x180 numa folha 256x256).

    uv run modelos/diario.py ../../src/main/resources/assets/vaporescama/textures

Capa de couro com cantos de latão; páginas claras, para o texto escuro do jogo base ler bem; lombada no meio
(a aba Guia usa a página da esquerda para a lista e a da direita para o texto; a aba Classe, uma classe por página).
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
COU_L, COU, COU_S = (m.hexa(c) for c in m.RAMPAS["couro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
PAPEL_L, PAPEL, PAPEL_S = m.hexa("#EDE3CC"), m.hexa("#DDD0B4"), m.hexa("#B9A98A")  # papel envelhecido, sem branco puro
FUL = m.FULIGEM
L, A = 248, 180
LOMBADA = L // 2
MARGEM = 7  # couro em volta das páginas


def icone():
    """Livro fechado de couro, visto de frente: cantos e fecho de latão, uma página à mostra na borda."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(1, 15):
        for x in range(3, 14):
            borda = x in (3, 13) or y in (1, 14)
            img.putpixel((x, y), COU_S if borda else (COU_L if x == 4 or y == 2 else COU))
    for y in range(2, 14):  # páginas à mostra no corte, à direita
        img.putpixel((13, y), PAPEL_S if y % 3 == 0 else PAPEL)
    img.putpixel((14, 2), COU_S)
    for y in range(2, 14):
        img.putpixel((14, y), COU_S)
    for x, y in ((3, 1), (4, 1), (3, 2), (12, 1), (3, 14), (4, 14), (3, 13), (12, 14)):  # cantos de latão
        img.putpixel((x, y), LAT if (x + y) % 2 else LAT_L)
    for y in range(6, 10):  # fecho
        for x in range(11, 15):
            img.putpixel((x, y), LAT_S if x == 14 or y == 9 else LAT)
    img.putpixel((12, 7), LAT_L)
    for x in range(6, 11):  # rótulo gravado na capa
        img.putpixel((x, 5), COU_S)
        img.putpixel((x, 7), COU_S)
    return img


def tela():
    img = Image.new("RGBA", (256, 256), VAZIO)
    for y in range(A):
        for x in range(L):
            borda = min(x, y, L - 1 - x, A - 1 - y)
            if borda < MARGEM:
                c = COU_S if borda == 0 else (COU_L if borda == 1 else COU)
            else:
                dist = abs(x - LOMBADA)
                c = COU_S if dist < 2 else (PAPEL_S if dist < 4 else (PAPEL if dist < 8 or borda == MARGEM else PAPEL_L))
            img.putpixel((x, y), c)
    for cx, cy in ((0, 0), (L - 10, 0), (0, A - 10), (L - 10, A - 10)):  # cantoneiras de latão
        for dy in range(10):
            for dx in range(10):
                x, y = cx + dx, cy + dy
                canto_x = dx if cx == 0 else 9 - dx
                canto_y = dy if cy == 0 else 9 - dy
                if canto_x + canto_y < 10:
                    img.putpixel((x, y), LAT_S if canto_x + canto_y == 9 else (LAT_L if canto_x + canto_y < 3 else LAT))
    for x, y in ((3, 3), (L - 4, 3), (3, A - 4), (L - 4, A - 4)):  # rebites
        img.putpixel((x, y), LAT_L)
        img.putpixel((x + 1 if x < L // 2 else x - 1, y + 1 if y < A // 2 else y - 1), LAT_S)
    return img


def main(texturas: Path):
    (texturas / "item").mkdir(parents=True, exist_ok=True)
    (texturas / "gui").mkdir(parents=True, exist_ok=True)
    icone().save(texturas / "item" / "diario_de_campo.png")
    tela().save(texturas / "gui" / "diario.png")
    print(f"diário: {texturas}/item/diario_de_campo.png, {texturas}/gui/diario.png")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
