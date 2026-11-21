"""Ícones 16x16 dos drops dos mobs do Overworld, tier 1 (PLAN-0010) e tier 2 (PLAN-0028, PLAN-0029), pelo kit de materiais.

    uv run modelos/drops_mobs.py ../../src/main/resources/assets/vaporescama/textures/item
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FUL = m.FULIGEM


def _novo():
    return Image.new("RGBA", (16, 16), VAZIO)


def engrenagem():
    """Engrenagem de latão com oito dentes quadrados e furo no meio; luz em cima à esquerda."""
    img = _novo()
    dentes = {(7, 1), (8, 1), (7, 14), (8, 14), (1, 7), (1, 8), (14, 7), (14, 8),
              (3, 3), (12, 3), (3, 12), (12, 12)}
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if (2.2 < r <= 5.6) or (x, y) in dentes or (r <= 6.6 and ((x in (7, 8) or y in (7, 8)) or abs(abs(x - 7.5) - abs(y - 7.5)) < 1)):
                if r <= 2.2:
                    continue  # furo do eixo
                borda = r > 5.0
                luz = (x - 7.5) + (y - 7.5) < -1
                img.putpixel((x, y), LAT_S if borda and not luz else (LAT_L if luz else LAT))
    return img


def placa_rebitada():
    """Chapa de ferro levemente curva, com rebites nos cantos e contorno de fuligem."""
    img = _novo()
    for y in range(3, 13):
        for x in range(2, 14):
            borda = x in (2, 13) or y in (3, 12)
            c = FUL if borda else (FER_L if y == 4 or x == 3 else FER)
            img.putpixel((x, y), c)
    for x, y in ((4, 5), (11, 5), (4, 10), (11, 10)):
        img.putpixel((x, y), LAT_L)
        img.putpixel((x + 1, y + 1), LAT_S)
    for x in range(4, 12):
        img.putpixel((x, 8), FER_S)  # dobra da chapa
    return img


QUI_L, QUI, QUI_S = (m.hexa(c) for c in m.RAMPAS["carapaca"])
COU_L, COU, COU_S = (m.hexa(c) for c in m.RAMPAS["couro"])
COB_L, COB, COB_S = (m.hexa(c) for c in m.RAMPAS["cobre"])
MORNO, QUENTE, INCAND = m.BRASA


def carapaca_de_besouro():
    """Meio casco oval, com a quilha clara no meio e um respiro de cobre."""
    img = _novo()
    for y in range(2, 14):
        meia = int(6.5 * math.sin(math.pi * (y - 1) / 13))
        for x in range(8 - meia, 8 + meia):
            borda = x in (8 - meia, 8 + meia - 1) or y in (2, 13)
            img.putpixel((x, y), FUL if borda else (QUI_L if x in (7, 8) else (QUI if x < 8 else QUI_S)))
    img.putpixel((5, 9), COB_L)
    img.putpixel((6, 10), COB_S)
    return img


def glandula_de_oleo():
    """Bolsa escura e úmida com o brilho quente do óleo dentro."""
    img = _novo()
    for y in range(3, 14):
        for x in range(3, 13):
            if math.hypot(x - 7.5, (y - 8.5) * 1.1) <= 5:
                borda = math.hypot(x - 7.5, (y - 8.5) * 1.1) > 4.1
                img.putpixel((x, y), FUL if borda else m.hexa("#3A2A1E"))
    for x, y in ((6, 7), (7, 7), (6, 8)):
        img.putpixel((x, y), QUENTE)
    img.putpixel((5, 6), INCAND)
    for y in range(1, 3):
        img.putpixel((8, y), m.hexa("#452C20"))  # cordão
    return img


ACO_L, ACO = m.hexa("#BDB8AC"), m.hexa("#8E8A82")


def mola():
    """Mola de ferro em diagonal: a hélice projetada, com a frente de cada espira clara e o fundo escuro."""
    img = _novo()
    pontos = {}
    for i in range(2001):
        t = i / 2000
        fase = 2 * math.pi * 4.5 * t
        cx, cy = 3 + 10 * t, 12.5 - 9 * t
        frente = math.cos(fase) > 0
        for g in (0, 1):  # arame de 2 px
            x, y = int(round(cx + g + 0.67 * 3.4 * math.sin(fase))), int(round(cy + 0.74 * 3.4 * math.sin(fase)))
            if 0 <= x < 16 and 0 <= y < 16 and (frente or (x, y) not in pontos):
                pontos[(x, y)] = (ACO_L if g == 0 else ACO) if frente else FER
    for (x, y), c in pontos.items():
        img.putpixel((x, y), c)
    return img


def mandibula_mecanica():
    """Mandíbula de latão em U, com dentes de ferro."""
    img = _novo()
    for y in range(4, 13):
        for x in range(3, 13):
            dentro = 5 <= x <= 10 and y <= 10
            if dentro:
                continue
            img.putpixel((x, y), LAT_S if y == 12 or x in (3, 12) else (LAT_L if y == 4 else LAT))
    for x in (5, 7, 9, 10):
        img.putpixel((x, 10), m.hexa("#E8E4DA"))
    img.putpixel((6, 9), m.hexa("#BDB8AC"))
    img.putpixel((9, 9), m.hexa("#BDB8AC"))
    return img


def membrana_de_fole():
    """Pedaço de couro pregueado do fole, com a borda costurada."""
    img = _novo()
    for y in range(3, 13):
        for x in range(2, 14):
            prega = (x - 2) % 3 == 2
            borda = y in (3, 12) or x in (2, 13)
            img.putpixel((x, y), COU_S if borda or prega else (COU_L if (x - 2) % 3 == 0 else COU))
    for x in range(3, 13, 2):
        img.putpixel((x, 4), LAT_L)
    return img


# --- tier 2 (PLAN-0028)

def cabo_trancado():
    """Rolo de cabo de aço trançado (o trançado em diagonal, claro e escuro), com a ponta presa por uma luva de latão."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if 3.2 <= r <= 6.4:
                borda = r > 5.7 or r < 3.8
                img.putpixel((x, y), FUL if borda else (ACO_L if (x + y) % 3 == 0 else (ACO if (x + y) % 3 == 1 else FER)))
    for x, y in ((12, 11), (13, 12), (14, 13)):
        img.putpixel((x, y), LAT)
        img.putpixel((x, y - 1), LAT_L)
    return img


def placa_de_fornalha():
    """Pedaço da porta da fornalha: chapa de ferro grossa com a grade da janela ainda em brasa."""
    img = _novo()
    for y in range(2, 14):
        for x in range(3, 13):
            borda = x in (3, 12) or y in (2, 13)
            img.putpixel((x, y), FUL if borda else (FER_L if y == 3 or x == 4 else FER))
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), FUL if (x in (6, 9) or y in (6, 9)) else (INCAND if (x + y) % 2 else QUENTE))
    for y in (4, 11):
        img.putpixel((11, y), LAT_L)  # rebites da dobradiça
    return img


def rebite():
    """Três rebites de ferro com a cabeça abaulada de latão, espalhados."""
    img = _novo()
    for cx, cy in ((5, 5), (11, 7), (6, 11)):
        for y in range(cy - 2, cy + 1):
            for x in range(cx - 2, cx + 2):
                topo = y == cy - 2 and x in (cx - 1, cx)
                if y == cy - 2 and not topo:
                    continue
                img.putpixel((x, y), LAT_L if topo else (LAT if y == cy - 1 else LAT_S))
        for y in range(cy + 1, cy + 4):
            img.putpixel((cx - 1, y), FER_L)
            img.putpixel((cx, y), FER_S)
    return img


def favo_de_oleo():
    """Favo de latão com células hexagonais cheias de óleo escuro; duas com o brilho quente do óleo."""
    img = _novo()
    oleo = m.hexa("#3A2A1E")
    for y in range(2, 14):
        for x in range(2, 14):
            if abs(x - 7.5) + abs(y - 7.5) * 0.6 > 7:
                continue
            parede = (y % 4 == 1) or ((x + (2 if (y // 4) % 2 else 0)) % 4 == 1)
            img.putpixel((x, y), (LAT_S if y > 9 else LAT) if parede else oleo)
    for x, y in ((6, 6), (10, 10)):
        img.putpixel((x, y), QUENTE)
    img.putpixel((7, 7), INCAND)
    return img


def ponta_de_broca():
    """A ponta da broca do verme: cone de aço em degraus, na diagonal, com a rosca escura e a base de ferro."""
    img = _novo()
    for i in range(12):
        meia = max(0, (11 - i) // 3)  # larga na base (embaixo, à esquerda), fina na ponta
        for d in range(-meia, meia + 1):
            x, y = 2 + i + d, 13 - i + d
            if 0 <= x < 16 and 0 <= y < 16:
                img.putpixel((x, y), FUL if abs(d) == meia else (ACO if (i + d) % 3 else ACO_L))
    for x, y in ((12, 3), (13, 2)):
        img.putpixel((x, y), ACO_L)
    for x, y in ((1, 12), (2, 14), (3, 15), (0, 13)):
        img.putpixel((x, y), FER_S)
    return img


def carcaca_de_sapo_alambique():
    """O sapo de cobre inteiro, de lado e encolhido, com o alambique intacto nas costas (o bulbo claro com o brilho dentro)."""
    img = _novo()
    for y in range(7, 14):
        for x in range(2, 14):
            if math.hypot((x - 7.5) / 6, (y - 10.5) / 3.6) <= 1:
                borda = math.hypot((x - 7.5) / 6, (y - 10.5) / 3.6) > 0.82
                img.putpixel((x, y), FUL if borda else (COB_L if y < 10 else (COB if y < 12 else COB_S)))
    for x, y in ((3, 9), (4, 8)):
        img.putpixel((x, y), LAT_L)  # olho
    vidro, vidro_s = m.hexa("#E8E4DA"), m.hexa("#BDB8AC")
    for y in range(3, 7):
        for x in range(6, 10):
            img.putpixel((x, y), FUL if x in (6, 9) or y == 3 else (vidro if x == 7 else vidro_s))
    img.putpixel((8, 5), QUENTE)
    img.putpixel((7, 2), LAT)
    img.putpixel((7, 1), LAT)
    img.putpixel((8, 1), LAT_S)
    return img


# --- tier 2 aquático (PLAN-0029)

def nadadeira_de_latao():
    """Barbatana de latão em leque, com as varetas escuras e o rebite da base."""
    img = _novo()
    for y in range(16):
        for x in range(16):
            r, ang = math.hypot(x - 3, y - 12), math.atan2(12 - y, x - 3)
            if 2 < r <= 11.5 and 0.05 < ang < 1.5:
                borda = r > 10.6
                vareta = int(ang / 0.29) != int((ang + 0.06) / 0.29)
                img.putpixel((x, y), FUL if borda else (LAT_S if vareta else (LAT_L if ang > 1.0 else LAT)))
    for x, y in ((3, 12), (4, 12), (3, 11)):
        img.putpixel((x, y), FER_L)
    return img


def bobina_de_enguia():
    """Bobina de cobre enrolada num núcleo de ferro, com a ponta do fio solta e uma faísca."""
    img = _novo()
    for y in range(3, 13):
        for x in range(4, 12):
            espira = (y - 3) % 2 == 0
            img.putpixel((x, y), FUL if x in (4, 11) else (COB_L if espira and x < 7 else (COB if espira else COB_S)))
    for x in range(3, 13):
        img.putpixel((x, 2), FER)
        img.putpixel((x, 13), FER_S)
    for x, y in ((12, 5), (13, 4), (14, 4)):
        img.putpixel((x, y), COB_L)
    img.putpixel((14, 3), INCAND)
    img.putpixel((15, 2), QUENTE)
    return img


def bexiga_de_ar():
    """Bexiga de couro inchada de ar, amarrada com arame de latão."""
    img = _novo()
    for y in range(4, 15):
        for x in range(2, 14):
            r = math.hypot((x - 7.5) / 5.5, (y - 9.5) / 5)
            if r <= 1:
                img.putpixel((x, y), FUL if r > 0.85 else (COU_L if (x - 7.5) + (y - 9.5) < -2 else (COU if r < 0.6 else COU_S)))
    for x, y in ((7, 3), (8, 3), (7, 2), (8, 1)):
        img.putpixel((x, y), LAT if y > 1 else LAT_L)
    img.putpixel((5, 7), COU_L)
    return img


def placa_de_escafandro():
    """Pedaço do casco de escafandro: chapa de latão curva com a escotilha de vidro e os parafusos em volta."""
    img = _novo()
    for y in range(2, 14):
        for x in range(2, 14):
            if math.hypot(x - 7.5, y - 7.5) <= 6.4:
                borda = math.hypot(x - 7.5, y - 7.5) > 5.6
                img.putpixel((x, y), FUL if borda else (LAT_L if y < 6 else (LAT if y < 10 else LAT_S)))
    vidro, vidro_s = m.hexa("#9AAAC2"), m.hexa("#64748E")
    for y in range(6, 10):
        for x in range(6, 10):
            img.putpixel((x, y), FUL if x in (6, 9) or y in (6, 9) else (vidro if (x, y) == (7, 7) else vidro_s))
    for x, y in ((7, 4), (4, 7), (11, 8), (8, 11)):
        img.putpixel((x, y), FER_S)
    return img


ICONES = {"engrenagem": engrenagem, "placa_rebitada": placa_rebitada, "carapaca_de_besouro": carapaca_de_besouro,
          "glandula_de_oleo": glandula_de_oleo, "mola": mola, "mandibula_mecanica": mandibula_mecanica,
          "membrana_de_fole": membrana_de_fole, "cabo_trancado": cabo_trancado,
          "placa_de_fornalha": placa_de_fornalha, "rebite": rebite,
          "favo_de_oleo": favo_de_oleo, "ponta_de_broca": ponta_de_broca,
          "carcaca_de_sapo_alambique": carcaca_de_sapo_alambique,
          "nadadeira_de_latao": nadadeira_de_latao, "bobina_de_enguia": bobina_de_enguia,
          "bexiga_de_ar": bexiga_de_ar, "placa_de_escafandro": placa_de_escafandro}

if __name__ == "__main__":
    saida = Path(sys.argv[1])
    for nome, f in ICONES.items():
        f().save(saida / f"{nome}.png")
    print(f"drops_mobs: {len(ICONES)} ícones")
