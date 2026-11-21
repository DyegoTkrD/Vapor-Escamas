"""Ícones 16x16 das armas de fogo e da munição (PLAN-0032), pelo kit de materiais.

    uv run modelos/armas_de_fogo.py ../../src/main/resources/assets/vaporescama/textures/item
    uv run modelos/armas_de_fogo.py --previa <png>    # os cinco lado a lado, 8x, para o Dyego aprovar

Prata lunar no cano e na bala (rampa do minério, PLAN-0023), latão nas peças do aparato, madeira na coronha, pederneira
em fuligem. O mosquete leva as cintas de cinábrio do tubo reforçado (PLAN-0022). Sem brasa: reservada a calor e perigo.
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
CORES = {
    "u": m.hexa(m.RAMPAS["prata_lunar"][0]), "U": m.hexa(m.RAMPAS["prata_lunar"][1]), "w": m.hexa(m.RAMPAS["prata_lunar"][2]),
    "L": m.hexa(m.RAMPAS["latao"][0]), "A": m.hexa(m.RAMPAS["latao"][1]), "S": m.hexa(m.RAMPAS["latao"][2]),
    "M": m.hexa(m.RAMPAS["couro"][0]), "m": m.hexa(m.RAMPAS["couro"][1]), "d": m.hexa(m.RAMPAS["couro"][2]),
    "r": m.hexa(m.RAMPAS["cinabrio"][0]), "R": m.hexa(m.RAMPAS["cinabrio"][1]),
    "f": m.hexa(m.RAMPAS["ferro"][0]), "F": m.hexa(m.RAMPAS["ferro"][1]), "k": m.FULIGEM,
    "C": m.hexa(m.RAMPAS["cobre"][1]), "V": m.hexa(m.RAMPAS["vapor"][0]),
}

DESENHOS = {
    # pistola de lado, cano para a direita: cão com a pederneira, cano de prata com boca de latão, coronha curva
    "pistola_de_pederneira": (
        "................",
        "................",
        "................",
        "...kk...........",
        "...kS...........",
        "..LuuuuuuuuuuuuL",
        "..AUUUUUUUUUUUUA",
        "..SwwwwwwwwwwwwS",
        ".MAAS...........",
        "MMmS............",
        "MMm.............",
        "Mmd.............",
        "md..............",
        "LA..............",
    ),
    # mosquete na diagonal, boca em cima à direita: cano longo com cintas de cinábrio, válvula de latão, coronha
    "mosquete_a_vapor": (
        "..............uL",
        ".............uUA",
        "............uUw.",
        "...........rRw..",
        "..........uUw...",
        ".........uUw....",
        "........rRw.....",
        ".......uUw......",
        "......LAw.......",
        ".....kAAS.......",
        "....MMAS........",
        "...MMmd.........",
        "..MMmd..........",
        ".MMmd...........",
        "MMmd............",
        "Lmd.............",
    ),
    # duas balas de prata lunar em pé, a da frente mais baixa
    "bala_de_prata_lunar": (
        "................",
        "................",
        "................",
        "................",
        "......uU........",
        ".....uUUw.......",
        ".....uUUw.......",
        ".....uUUw..uU...",
        ".....uUUw.uUUw..",
        ".....UUww.uUUw..",
        ".....wwww.uUUw..",
        "..........uUUw..",
        "..........UUww..",
        "..........wwww..",
    ),
    # bala de rebite: cabeça chata de ferro sobre a haste curta, duas
    "bala_de_rebite": (
        "................",
        "................",
        "................",
        "................",
        "................",
        "....ffFF........",
        "...fFFFFk.......",
        ".....fFk........",
        ".....fFk..ffFF..",
        ".....fFk.fFFFFk.",
        ".....FFk...fFk..",
        "...........fFk..",
        "...........fFk..",
        "...........FFk..",
    ),
    # cartucho de vapor: estojo de latão com cinta de cobre e o visor de vapor, a bala de prata na ponta
    "cartucho_de_vapor": (
        "................",
        "................",
        ".......uU.......",
        "......uUUw......",
        "......uUUw......",
        ".....LLAAAS.....",
        ".....LAAAAS.....",
        ".....CCCCCC.....",
        ".....LAVVAS.....",
        ".....LAVVAS.....",
        ".....LAAAAS.....",
        ".....CCCCCC.....",
        ".....LAAAAS.....",
        ".....SSSSSS.....",
    ),
}


def icone(nome: str) -> Image.Image:
    """Ícone a partir da grade de letras; '.' é vazio. A grade fica encostada embaixo."""
    img = Image.new("RGBA", (16, 16), VAZIO)
    desenho = DESENHOS[nome]
    y0 = 16 - len(desenho)
    for dy, linha in enumerate(desenho):
        for x, ch in enumerate(linha):
            if ch != ".":
                img.putpixel((x, y0 + dy), CORES[ch])
    return img


def previa(escala: int = 8) -> Image.Image:
    """Os ícones lado a lado em fundo de pergaminho, ampliados sem suavizar."""
    lado = 16 * escala
    folha = Image.new("RGBA", ((lado + escala) * len(DESENHOS) + escala, lado + 2 * escala), m.hexa("#D8C8A8"))
    for i, nome in enumerate(DESENHOS):
        img = icone(nome).resize((lado, lado), Image.NEAREST)
        folha.alpha_composite(img, (escala + i * (lado + escala), escala))
    return folha


def main(args):
    if args[0] == "--previa":
        Path(args[1]).parent.mkdir(parents=True, exist_ok=True)
        previa().save(args[1])
        print(f"prévia: {args[1]}")
        return
    saida = Path(args[0])
    saida.mkdir(parents=True, exist_ok=True)
    for nome in DESENHOS:
        icone(nome).save(saida / f"{nome}.png")
    print(f"armas de fogo: {', '.join(DESENHOS)} em {saida}")


if __name__ == "__main__":
    main(sys.argv[1:])
