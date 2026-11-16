"""Ícones 16x16 do equipamento (PLAN-0007): chassi e lâmina de chifre, pelo kit de materiais.

    uv run modelos/equipamento.py ../../src/main/resources/assets/vaporescama/textures/item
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
PAR_L, PAR, PAR_S = (m.hexa(c) for c in m.RAMPAS["parte"])
MORNO, QUENTE, INCAND = m.BRASA


def chassi():
    """Armação de ferro em H, rebites de latão nos cantos e um tubo de cobre atravessado no meio."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(2, 14):
        for x in (3, 4, 11, 12):  # longarinas
            img.putpixel((x, y), FER_L if x in (3, 11) else FER_S if y == 13 else FER)
    for x in range(3, 13):  # travessas em cima e embaixo
        for y in (2, 13):
            if img.getpixel((x, y)) == VAZIO or y == 2:
                img.putpixel((x, y), FER_L if y == 2 else FER_S)
    for x in range(5, 11):  # tubo de cobre no meio
        img.putpixel((x, 7), COB_L)
        img.putpixel((x, 8), COB)
        img.putpixel((x, 9), COB_S)
    for x, y in ((3, 2), (12, 2), (3, 13), (12, 13), (4, 8), (11, 8)):  # rebites
        img.putpixel((x, y), LAT_L if y < 8 else LAT)
    return img


def lamina():
    """Lâmina de chifre na diagonal (ponta em cima à direita, como espada na mão): gume incandescente,
    corpo do chifre, guarda de latão e cabo de ferro do chassi."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for i in range(10):  # lâmina: de (5,10) até a ponta (14,1), em três diagonais
        x, y = 5 + i, 10 - i
        if i < 9:
            img.putpixel((x + 1, y), PAR_S)  # costas, embaixo à direita
            img.putpixel((x, y - 1), INCAND if i > 5 else QUENTE)  # gume, em cima à esquerda
        img.putpixel((x, y), INCAND if i == 9 else PAR_L if i % 3 == 1 else PAR)
    for d in range(-2, 3):  # guarda de latão, perpendicular
        img.putpixel((4 + d, 11 + d), LAT_L if d < 0 else LAT_S if d > 0 else LAT)
    for i in range(3):  # cabo de ferro
        img.putpixel((3 - i, 12 + i), FER_L if i == 0 else FER)
        img.putpixel((4 - i, 13 + i), FER_S)
    img.putpixel((0, 15), LAT)  # pomo
    return img


MAD_L, MAD, MAD_S = (m.hexa(c) for c in m.RAMPAS["couro"])


def lamina_montada():
    """Lâmina montada (PLAN-0009): a lâmina de chifre na diagonal, presa no chassi de ferro com o tubo de cobre
    (o bloco na junção) e cabo de madeira. Ícone fixo; as partes aparecem na dica."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for i in range(9):  # lâmina: de (6,9) até a ponta (14,1)
        x, y = 6 + i, 9 - i
        if i < 8:
            img.putpixel((x + 1, y), PAR_S)
            img.putpixel((x, y - 1), INCAND if i > 4 else QUENTE)
        img.putpixel((x, y), INCAND if i == 8 else PAR_L if i % 3 == 1 else PAR)
    for y in range(10, 13):  # chassi: bloco de ferro na junção, com o tubo de cobre no meio
        for x in range(3, 6):
            img.putpixel((x, y), FER_L if x == 3 or y == 10 else FER_S if x == 5 or y == 12 else FER)
    img.putpixel((4, 11), COB)
    for i in range(3):  # cabo de madeira
        img.putpixel((2 - i, 13 + i), MAD_L if i == 0 else MAD)
        img.putpixel((3 - i, 13 + i), MAD_S)
    return img


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    chassi().save(saida / "chassi.png")
    lamina().save(saida / "lamina_de_chifre.png")
    lamina_montada().save(saida / "lamina.png")
    print(f"equipamento: {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
