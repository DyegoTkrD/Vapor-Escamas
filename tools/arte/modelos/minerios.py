"""Minérios do tier 1 (PLAN-0008): bloco em pedra e em ardósia, bruto, pó e lingote, pelo kit de materiais.

    uv run modelos/minerios.py ../../src/main/resources/assets/vaporescama/textures
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FUL = m.FULIGEM

# Cor de cada minério (luz, base, sombra), da seção 3 do PLAN-0008. Sombra fria, luz quente.
MINERIOS = {
    "orichalcum": ("#F2CC7A", "#D29A4A", "#8E5A2C"),  # cobre-dourado, vizinho do latão
    "adamantine": ("#9AAAC2", "#64748E", "#3A4558"),  # cinza-azulado escuro
    "star_iron": ("#77727E", "#4C4954", "#2C2A33"),  # ferro escuro; as pintas de brasa vêm de PINTAS_BRASA
    "cinnabar": ("#D9604F", "#A8322E", "#5E1C26"),  # vermelhão (PLAN-0023), mais carmim que a brasa
    "moon_silver": ("#F2F6FA", "#BCC8D8", "#7C8AA2"),  # prata azulada, mais clara que o adamantino
}

# Pós dos metais do jogo base (PLAN-0014): só o ícone do pó, nas cores do lingote do jogo base.
POS_BASE = {
    "iron": ("#E8E8E8", "#B4B4B4", "#6E6E6E"),
    "copper": ("#FC9982", "#E77C56", "#9C4529"),
    "gold": ("#FDF55F", "#E9B115", "#A35B07"),
}

# Pintas de brasa (calor: o ferro estelar é o reforço térmico, e a brasa é a cor reservada ao calor).
PINTAS_BRASA = {"star_iron"}
MORNO, QUENTE = m.BRASA[0], m.BRASA[1]

# Grumos do minério no bloco: posição do canto e o desenho (L = luz, B = base, S = sombra). Fixos, para os dois
# fundos lerem como o mesmo minério; poucos e grandes, como o minério do jogo base, não confete.
GRUMOS = (
    ((2, 2), ("LB.", "BBB", ".BS")),
    ((10, 1), (".LB", "LBB", "BBS", ".S.")),
    ((6, 7), ("LBB.", "BBBS", ".BS.")),
    ((12, 10), ("LB", "BB", "BS")),
    ((2, 11), (".L.", "LBB", "BBS")),
)


def _rampa(nome):
    return tuple(m.hexa(c) for c in (MINERIOS.get(nome) or POS_BASE[nome]))


def _grade(img, g):
    for y, linha in enumerate(g):
        for x, c in enumerate(linha):
            img.putpixel((x, y), c)


def _primeiro_b(desenho):
    return next((dx, dy) for dy, linha in enumerate(desenho) for dx, ch in enumerate(linha) if ch == "B")


def minerio(nome, fundo):
    """Pedra ou ardósia do kit com grumos na cor do minério e a sombra deles na pedra (volume sem contorno preto)."""
    cores = dict(zip("LBS", _rampa(nome)))
    img = Image.new("RGBA", (16, 16))
    _grade(img, m.face(fundo, 16, 16, "minerio", nome))
    fundo_sombra = m.hexa(m.RAMPAS[fundo][2])
    for (x0, y0), desenho in GRUMOS:
        for dy, linha in enumerate(desenho):
            for dx, ch in enumerate(linha):
                if ch != ".":
                    brasa = nome in PINTAS_BRASA and ch == "B" and (dx, dy) == _primeiro_b(desenho)
                    img.putpixel((x0 + dx, y0 + dy), MORNO if brasa else cores[ch])
                    abaixo = desenho[dy + 1][dx] if dy + 1 < len(desenho) else "."
                    if abaixo == "." and y0 + dy + 1 < 16:
                        img.putpixel((x0 + dx, y0 + dy + 1), fundo_sombra)
    return img


def bruto(nome):
    """Pepita irregular: contorno na sombra, luz em cima à esquerda, duas covas de sombra."""
    luz, base, sombra = _rampa(nome)
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(3, 14):
        for x in range(2, 14):
            d = math.hypot((x - 7.5) / 5.6, (y - 8.2) / 4.8) + 0.12 * math.sin(x * 1.7 + y * 0.9)
            if d < 1:
                c = sombra if d > 0.8 or (x + y) > 21 else (luz if x + y < 11 else base)
                img.putpixel((x, y), c)
    for x, y in ((6, 9), (10, 7)):
        img.putpixel((x, y), MORNO if nome in PINTAS_BRASA else sombra)
    return img


def po(nome):
    """Montinho de pó: grãos alternados, mais claro no topo."""
    luz, base, sombra = _rampa(nome)
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(6, 14):
        meia = int((y - 5) * 0.9) + 1
        for x in range(8 - meia, 8 + meia):
            borda = x in (8 - meia, 8 + meia - 1) or y == 13
            c = sombra if borda else (luz if (x * 3 + y) % 5 == 0 or y < 8 else base)
            if nome in PINTAS_BRASA and not borda and (x * 5 + y) % 11 == 0:
                c = MORNO
            img.putpixel((x, y), c)
    return img


def lingote(nome):
    """Lingote deitado: tampo estreito na luz, frente na base com a ponta direita na sombra, contorno de fuligem."""
    cores = dict(zip("LBS", _rampa(nome)), F=FUL)
    desenho = (
        "....FFFFFFFF....",
        "...FLLLLLLLLF...",
        "..FLLLLLLLLLSF..",
        ".FBBBBBBBBBBSSF.",
        ".FBLBBBBBBBBSSF.",
        ".FBBBBBBBBBBSSF.",
        ".FSSSSSSSSSSSSF.",
        "..FFFFFFFFFFFF..",
    )
    img = Image.new("RGBA", (16, 16), VAZIO)
    for dy, linha in enumerate(desenho):
        for x, ch in enumerate(linha):
            if ch != ".":
                img.putpixel((x, 4 + dy), cores[ch])
    if nome in PINTAS_BRASA:  # veio quente na frente
        for x in (6, 7, 9):
            img.putpixel((x, 9), MORNO)
        img.putpixel((7, 8), QUENTE)
    return img


def main(raiz: Path):
    b, i = raiz / "block", raiz / "item"
    b.mkdir(parents=True, exist_ok=True)
    i.mkdir(parents=True, exist_ok=True)
    for nome in MINERIOS:
        minerio(nome, "pedra").save(b / f"{nome}_ore.png")
        minerio(nome, "ardosia").save(b / f"deepslate_{nome}_ore.png")
        bruto(nome).save(i / f"raw_{nome}.png")
        po(nome).save(i / f"{nome}_dust.png")
        lingote(nome).save(i / f"{nome}_ingot.png")
    for nome in POS_BASE:
        po(nome).save(i / f"{nome}_dust.png")
    print(f"minerios: texturas em {raiz}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
