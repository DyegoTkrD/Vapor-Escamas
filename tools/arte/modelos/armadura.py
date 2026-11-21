"""Armadura de adamantino (PLAN-0009) e de prata lunar (PLAN-0031): os ícones 16x16 das quatro peças e as duas
camadas vestidas 64x32. A de prata lunar é o mesmo desenho na rampa da prata lunar, com as cintas de adamantino (o
lingote da receita) no lugar das de ferro estelar.

As camadas usam o UV de caixa do modelo humanoide do jogo (cabeça, corpo, braço, perna), o mesmo de `geo.regioes_uv`:
a camada 1 tem capacete, peitoral (corpo e braços) e botas (fim da perna); a camada 2, calças (cinto do corpo e pernas).

    uv run modelos/armadura.py ../../src/main/resources/assets/vaporescama/textures
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import geo  # noqa: E402
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FUL = m.FULIGEM
ADA_L, ADA, ADA_S = (m.hexa(c) for c in m.RAMPAS["adamantino"])
EST = m.hexa("#4C4954")  # ferro estelar (base do minério): as cintas
MORNO = m.BRASA[0]
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])  # a válvula das costas

# Costas (relato do Dyego, 2026-11-15: "tudo uma coisa só"): desenho por face "south" (as costas no UV de caixa).
# '.' mantém a chapa; L/B/S rampa do adamantino (rebite, chapa, junta), E ferro estelar (cintas), F fuligem,
# a/A latão (válvula), M brasa (manômetro). Contraste de rampa para ler de longe; nada de ruído miúdo.
COSTAS_1 = {
    "cabeca": (
        "........",
        "L......L",
        "SSSSSSSS",
        "........",
        "...EE...",
        "SSSEESSS",
        "L......L",
        "EEEEEEEE",
    ),
    "corpo": (
        "L.SFFS.L",
        ".SFaaFS.",
        ".FaMMAF.",
        ".FaMMAF.",
        ".SFAAFS.",
        "SSSFFSSS",
        "...EE...",
        "L..EE..L",
        "SSSEESSS",
        "...EE...",
        "L..EE..L",
        "EEEEEEEE",
    ),
    "braco": (
        "L..L",
        "SSSS",
        "....",
        "....",
        "....",
        "EEEE",
        "SSSS",
        "....",
        "....",
        "L..L",
        "SSSS",
        "....",
    ),
}
COSTAS_BOTA = ("SSSS", "L..L", "EEEE", "....")  # as BOTA linhas de baixo da perna
COSTAS_2 = {
    "corpo": ("SSSSSSSS", "EEEaaEEE", "L..AA..L"),  # as CINTO linhas de baixo do corpo
    "perna": (
        "L..L",
        "....",
        "....",
        "SSSS",
        "....",
        "EEEE",
        "SSSS",
        "....",
        "L..L",
        "....",
        "SSSS",
        "....",
    ),
}

# Partes do modelo humanoide do jogo: tamanho (largura, altura, profundidade) e canto do UV de caixa.
PARTES = {
    "cabeca": ((8, 8, 8), (0, 0)),
    "corpo": ((8, 12, 4), (16, 16)),
    "braco": ((4, 12, 4), (40, 16)),
    "perna": ((4, 12, 4), (0, 16)),
}
# Linhas de baixo da perna que a bota cobre, e do corpo que o cinto da calça cobre.
BOTA, CINTO = 4, 3
# Linha dos olhos na face da cabeça (pele do jogo base): a fresta da viseira fica vazada nela.
OLHOS = 4


def regioes(parte):
    tamanho, uv = PARTES[parte]
    return geo.regioes_uv(geo.Cubo(origem=(0, 0, 0), tamanho=tamanho, uv=uv))


def _chapa(img, parte, so_de_baixo=None, rampa="adamantino"):
    """Pinta todas as faces da parte com chapa da rampa; `so_de_baixo`: só as últimas N linhas das faces laterais
    (e a face de baixo), o resto fica vazio."""
    for nome, (x, y, w, h) in regioes(parte).items():
        if so_de_baixo is not None and nome == "up":
            continue
        g = m.face(rampa, w, h, "armadura", parte, nome)
        for dy in range(h):
            if so_de_baixo is not None and nome != "down" and dy < h - so_de_baixo:
                continue
            for dx in range(w):
                img.putpixel((x + dx, y + dy), g[dy][dx])


def _cores(rampa, cinta):
    """Letras dos desenhos: L/B/S a rampa da chapa, E a cinta, F fuligem, a/A latão, M brasa."""
    luz, base, sombra = (m.hexa(c) for c in m.RAMPAS[rampa])
    return {"L": luz, "B": base, "S": sombra, "E": cinta, "F": FUL, "a": LAT_L, "A": LAT, "M": MORNO}


_COR_COSTAS = _cores("adamantino", EST)
# Prata lunar (PLAN-0031): cinta de adamantino, a base da rampa dele.
PRATA = ("prata_lunar", ADA)


def _costas(img, parte, desenho, cores=_COR_COSTAS):
    """Pinta o desenho nas costas da parte, alinhado por baixo (bota e cinto ocupam só as linhas de baixo)."""
    x, y, w, h = regioes(parte)["south"]
    y0 = y + h - len(desenho)
    for dy, linha in enumerate(desenho):
        for dx, ch in enumerate(linha):
            if ch != ".":
                img.putpixel((x + dx, y0 + dy), cores[ch])


def camada_1(rampa="adamantino", cinta=EST):
    cores = _cores(rampa, cinta)
    img = Image.new("RGBA", (64, 32), VAZIO)
    for parte in ("cabeca", "corpo", "braco"):
        _chapa(img, parte, rampa=rampa)
    _chapa(img, "perna", so_de_baixo=BOTA, rampa=rampa)
    x, y, w, h = regioes("cabeca")["north"]  # viseira: aba de fuligem e a fresta dos olhos vazada (linha dos olhos da pele)
    for dx in range(1, w - 1):
        img.putpixel((x + dx, y + OLHOS - 1), FUL)
        img.putpixel((x + dx, y + OLHOS), VAZIO)
    x, y, w, h = regioes("corpo")["north"]  # cinta de ferro estelar no peito, com a brasa da proteção térmica
    for dx in range(w):
        img.putpixel((x + dx, y + 4), cinta)
    img.putpixel((x + w // 2, y + 4), MORNO)
    for parte, desenho in COSTAS_1.items():
        _costas(img, parte, desenho, cores)
    _costas(img, "perna", COSTAS_BOTA, cores)
    return img


def camada_2(rampa="adamantino", cinta=EST):
    cores = _cores(rampa, cinta)
    img = Image.new("RGBA", (64, 32), VAZIO)
    _chapa(img, "corpo", so_de_baixo=CINTO, rampa=rampa)
    _chapa(img, "perna", rampa=rampa)
    x, y, w, h = regioes("corpo")["north"]  # fivela
    img.putpixel((x + w // 2, y + h - 2), cinta)
    for parte, desenho in COSTAS_2.items():
        _costas(img, parte, desenho, cores)
    return img


CORES = {"L": ADA_L, "B": ADA, "S": ADA_S, "E": EST, "F": FUL, "M": MORNO}


def _icone(desenho, cores=CORES):
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y, linha in enumerate(desenho):
        for x, ch in enumerate(linha):
            if ch != ".":
                img.putpixel((x, y), cores[ch])
    return img


ICONES = {
    "adamantine_helmet": (
        "................",
        "................",
        "....FFFFFFFF....",
        "...FLLLLLLLBF...",
        "..FLBBBBBBBBSF..",
        "..FLEEEEMEEESF..",
        "..FLBFFFFFFBSF..",
        "..FLBF....FBSF..",
        "..FSSF....FSSF..",
        "...FF......FF...",
    ),
    "adamantine_chestplate": (
        "..FFFF....FFFF..",
        ".FLLBBF..FLBBSF.",
        ".FLBBBBFFBBBBSF.",
        ".FLBBBBBBBBBBSF.",
        "..FFLBBBBBBSFF..",
        "...FEEEEMEEEF...",
        "...FLBBBBBBSF...",
        "...FLBBBBBBSF...",
        "...FLBBBBBBSF...",
        "...FLBBBBBBSF...",
        "...FSSSSSSSSF...",
        "....FFFFFFFF....",
    ),
    "adamantine_leggings": (
        "...FFFFFFFFFF...",
        "...FEEEEMEEEF...",
        "...FLBBBBBBSF...",
        "...FLBBFFBBSF...",
        "...FLBSFFLBSF...",
        "...FLBSFFLBSF...",
        "...FLBSFFLBSF...",
        "...FLBSFFLBSF...",
        "...FSSSFFSSSF...",
        "...FFFF..FFFF...",
    ),
    "adamantine_boots": (
        "................",
        "................",
        "................",
        "................",
        "................",
        "................",
        "..FFFF....FFFF..",
        "..FLBF....FLBF..",
        "..FLBF....FLBF..",
        "..FEMF....FEMF..",
        ".FLBBSF..FLBBSF.",
        ".FSSSSF..FSSSSF.",
        ".FFFFFF..FFFFFF.",
    ),
}


def main(raiz: Path):
    item, armadura = raiz / "item", raiz / "models" / "armor"
    item.mkdir(parents=True, exist_ok=True)
    armadura.mkdir(parents=True, exist_ok=True)
    for nome, desenho in ICONES.items():
        _icone(desenho).save(item / f"{nome}.png")
        _icone(desenho, _cores(*PRATA)).save(item / f"{nome.replace('adamantine', 'moon_silver')}.png")
    camada_1().save(armadura / "adamantine_layer_1.png")
    camada_2().save(armadura / "adamantine_layer_2.png")
    camada_1(*PRATA).save(armadura / "moon_silver_layer_1.png")
    camada_2(*PRATA).save(armadura / "moon_silver_layer_2.png")
    print(f"armadura: {raiz}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
