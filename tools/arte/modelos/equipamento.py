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


ESC_L, ESC, ESC_S = (m.hexa(c) for c in m.RAMPAS["escama"])


def martelo():
    """Martelo montado (PLAN-0009): cabo de madeira na diagonal, bloco do chassi e, em cima, a cabeça de ponta de
    cauda atravessada (perpendicular ao cabo), com esporões de osso e uma placa quente."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(16):
        for x in range(16):
            a, b = x - y, x + y  # a: ao longo do cabo (sobe à direita); b: atravessado
            if abs(a - 7) <= 3 and abs(b - 15) <= 6:  # cabeça
                borda = abs(a - 7) >= 2.5 or abs(b - 15) >= 5.5
                img.putpixel((x, y), ESC_S if borda else ESC_L if a > 7 else ESC)
            elif abs(a - 2) <= 1 and abs(b - 15) <= 1:  # chassi
                img.putpixel((x, y), COB if (a, b) == (2, 15) else FER_L if a > 2 else FER_S if a < 2 else FER)
            elif -13 <= a <= 0 and b in (14, 15):  # cabo
                img.putpixel((x, y), MAD_S if b == 14 else MAD_L if a % 3 == 0 else MAD)
    for x, y in ((8, 0), (15, 7)):  # esporões nas pontas da cabeça
        img.putpixel((x, y), PAR_L)
    img.putpixel((11, 3), QUENTE)  # placa quente
    return img


# Oricalco: a mesma rampa do minério (modelos/minerios.py).
ORI = {"L": m.hexa("#F2CC7A"), "B": m.hexa("#D29A4A"), "S": m.hexa("#8E5A2C")}
CORES = dict(ORI, M=MAD, m=MAD_S, C=COB, F=FER, f=FER_S, A=m.hexa("#BDB8AC"), a=m.hexa("#8E8A82"))


def grade(desenho):
    """Ícone a partir de uma grade de letras (CORES); '.' é vazio. A grade fica encostada embaixo."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    y0 = 16 - len(desenho)
    for dy, linha in enumerate(desenho):
        for x, ch in enumerate(linha):
            if ch != ".":
                img.putpixel((x, y0 + dy), CORES[ch])
    return img


def chassi_oricalco():
    """Chassi de oricalco: a armação em H do chassi de ferro, em oricalco, com o tubo de cobre no meio."""
    return grade((
        "..LLLLLLLLLLLL..",
        "..LB........BL..",
        "..LB........BL..",
        "..LB........BL..",
        "..LBCCCCCCCCBL..",
        "..LBCCCCCCCCBL..",
        "..LB........BL..",
        "..LB........BL..",
        "..LB........BL..",
        "..SSSSSSSSSSSS..",
    ))


def empunhadura_oricalco():
    """Empunhadura de oricalco: graveto na diagonal com duas cintas e o pomo de oricalco."""
    return grade((
        "...........Mm",
        "..........Mm.",
        ".........LB..",
        "........MS...",
        ".......Mm....",
        "......Mm.....",
        ".....LB......",
        "....MS.......",
        "...Mm........",
        "..LB.........",
        ".LBS.........",
        "..S..........",
    ))


def chassi_engrenado():
    """Chassi engrenado (PLAN-0010): a armação de ferro do chassi com a engrenagem de latão do soldado no lugar do tubo."""
    img = chassi()
    for y in range(5, 12):
        for x in range(5, 11):
            img.putpixel((x, y), VAZIO)
    for x, y in ((7, 5), (8, 5), (5, 7), (5, 8), (10, 7), (10, 8), (7, 10), (8, 10)):  # dentes
        img.putpixel((x, y), LAT)
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), LAT_L if x + y < 15 else LAT_S)
    img.putpixel((7, 7), FER_S)  # eixo
    img.putpixel((8, 8), FER_S)
    return img


def empunhadura_mola():
    """Empunhadura de mola (PLAN-0010): o graveto na diagonal com a mola de ferro do cão enrolada no meio."""
    return grade((
        "...........Mm",
        "..........Mm.",
        ".........Mm..",
        "........AAa..",
        ".......aAAa..",
        "......aAAa...",
        ".....aAAa....",
        "....aAA......",
        "...Mm........",
        "..Mm.........",
        ".Mm..........",
        ".m...........",
    ))


def picareta_oricalco():
    """Picareta de oricalco: arco largo de oricalco sobre o cabo de madeira."""
    return grade((
        "....SLLLLLL.....",
        "...SBBBBBBBL....",
        "..SBS.....SBL...",
        "..S.......MSBL..",
        "..........Mm.BL.",
        "..........MmSBL.",
        ".........Mm.SB..",
        "........Mm..S...",
        ".......Mm.......",
        "......Mm........",
        ".....Mm.........",
        "....Mm..........",
        "...Mm...........",
        "..Mm............",
        ".Mm.............",
        "Mm..............",
    ))


def machado_oricalco():
    """Machado de oricalco: lâmina larga à esquerda do topo do cabo."""
    return grade((
        "......LLL.......",
        ".....LBBBL......",
        "....LBBBBBL..Mm.",
        "....LBBBBBBMm...",
        "....LBBBBBMm....",
        ".....SBBSMm.....",
        "......SSMm......",
        ".......Mm.......",
        "......Mm........",
        ".....Mm.........",
        "....Mm..........",
        "...Mm...........",
        "..Mm............",
        ".Mm.............",
        "Mm..............",
        "................",
    ))


def pa_oricalco():
    """Pá de oricalco: lâmina em gota na ponta do cabo."""
    return grade((
        "..........LLL...",
        ".........LBBBL..",
        ".........LBBBS..",
        "..........SBS...",
        "...........S....",
        "..........Mm....",
        ".........Mm.....",
        "........Mm......",
        ".......Mm.......",
        "......Mm........",
        ".....Mm.........",
        "....Mm..........",
        "...Mm...........",
        "..Mm............",
        ".Mm.............",
        "Mm..............",
    ))


def enxada_oricalco():
    """Enxada de oricalco: lâmina chata atravessada na ponta do cabo."""
    return grade((
        ".......LLLLL....",
        "......SBBBBBS...",
        "..........SS....",
        "................",
        "................",
        "..........Mm....",
        ".........Mm.....",
        "........Mm......",
        ".......Mm.......",
        "......Mm........",
        ".....Mm.........",
        "....Mm..........",
        "...Mm...........",
        "..Mm............",
        ".Mm.............",
        "Mm..............",
    ))


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    chassi().save(saida / "chassi.png")
    lamina().save(saida / "lamina_de_chifre.png")
    lamina_montada().save(saida / "lamina.png")
    martelo().save(saida / "martelo.png")
    chassi_oricalco().save(saida / "chassi_de_oricalco.png")
    empunhadura_oricalco().save(saida / "empunhadura_de_oricalco.png")
    chassi_engrenado().save(saida / "chassi_engrenado.png")
    empunhadura_mola().save(saida / "empunhadura_de_mola.png")
    picareta_oricalco().save(saida / "orichalcum_pickaxe.png")
    machado_oricalco().save(saida / "orichalcum_axe.png")
    pa_oricalco().save(saida / "orichalcum_shovel.png")
    enxada_oricalco().save(saida / "orichalcum_hoe.png")
    print(f"equipamento: {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
