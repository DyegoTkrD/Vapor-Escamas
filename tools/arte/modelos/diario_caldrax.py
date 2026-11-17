"""Gravuras da página da luta no diário (PLAN-0021): a silhueta do Caldrax e os pictogramas dos quatro avisos.

    uv run modelos/diario_caldrax.py ../../src/main/resources/assets/vaporescama

A silhueta sai do próprio modelo (`caldrax.geo.json`, pose `idle`), vista de lado, em fuligem chapada: "silhueta
primeiro" do Estilo Visual. As partes quebráveis (chifre e cauda, sem os tocos) vão por cima em latão claro, para o
jogador saber o que quebrar. Os pictogramas (16x16) usam a brasa, que é a cor de perigo.
"""
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import conferir  # noqa: E402
import geo  # noqa: E402
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
FUL = m.FULIGEM
LAT_L = m.hexa(m.RAMPAS["latao"][0])
MORNO, QUENTE, INCAND = m.BRASA
L, A = 104, 72  # a página tem 104 de largura; embaixo da silhueta ficam os quatro avisos
YAW, PITCH = -90.0, 0.0  # a vista "lado" do conferir
PARTES = ("chifre", "cauda")
RAIZ = Path(__file__).resolve().parents[3] / "src/main/resources/assets/vaporescama"


def _modelo():
    modelo = geo.ler_modelo(RAIZ / "geo/entity/caldrax.geo.json")
    modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}  # tocos só aparecem quebrados
    poses = geo.pose(geo.ler_animacoes(RAIZ / "animations/entity/caldrax.animation.json")["idle"], 0.0)
    return modelo, poses


def _descende(modelo, nome, de):
    while nome is not None:
        if nome in de:
            return True
        nome = modelo.ossos[nome].pai if nome in modelo.ossos else None
    return False


def _poligonos():
    """(osso, [pontos 2D]) de cada face, já na escala e posição da imagem."""
    modelo, poses = _modelo()
    faces = [(osso, [conferir._vista(c, YAW, PITCH)[:2] for c in cantos]) for osso, _c, _f, cantos in geo.faces_mundo(modelo, poses)]
    xs = [p[0] for _, q in faces for p in q]
    ys = [p[1] for _, q in faces for p in q]
    escala = min((L - 2) / (max(xs) - min(xs)), (A - 2) / (max(ys) - min(ys)))
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    return modelo, [(osso, [(L / 2 + (x - cx) * escala, A / 2 - (y - cy) * escala) for x, y in q]) for osso, q in faces]


def caixa_projetada(ossos):
    """Caixa (x0, y0, x1, y1) na imagem das faces dos ossos dados e dos filhos deles."""
    modelo, polis = _poligonos()
    pts = [p for osso, q in polis if _descende(modelo, osso, set(ossos)) for p in q]
    return (min(p[0] for p in pts), min(p[1] for p in pts), max(p[0] for p in pts), max(p[1] for p in pts))


def silhueta(partes=PARTES):
    modelo, polis = _poligonos()
    img = Image.new("RGBA", (L, A), VAZIO)
    d = ImageDraw.Draw(img)
    marcadas = [q for osso, q in polis if _descende(modelo, osso, set(partes))]
    for osso, q in polis:
        if not _descende(modelo, osso, set(partes)):
            d.polygon(q, fill=FUL, outline=FUL)
    for q in marcadas:  # por cima do corpo: a parte quebrável sempre à mostra
        d.polygon(q, fill=LAT_L, outline=LAT_L)
    return img


# Pictogramas: F fuligem, m/q/i brasa morna, quente e incandescente.
_CORES = {"F": FUL, "m": MORNO, "q": QUENTE, "i": INCAND}
PICTOGRAMAS = {
    # investida: corpo que avança, com riscos de velocidade atrás
    "investida": (
        "................",
        "................",
        "........FFFF....",
        "mm.....FqqqqF...",
        ".......FqiiqqF..",
        "mmmm..FqqiiiqqF.",
        "......FqqiiiiqqF",
        "mmmmm.FqqiiiiqqF",
        "......FqqiiiiqqF",
        "mmmm..FqqiiiqqF.",
        ".......FqiiqqF..",
        "mm.....FqqqqF...",
        "........FFFF....",
        "................",
        "................",
        "................",
    ),
    # cauda: varrida em arco
    "cauda": (
        "................",
        "......FFFF......",
        "....FFqqqqFF....",
        "...FqqiiiiqqF...",
        "..FqiiFFFFiiqF..",
        "..FqiF....FiqF..",
        ".FqiF......FqF..",
        ".FqiF.......F...",
        ".FqiF...........",
        ".FqiF.......F...",
        "..FqiF.....FqF..",
        "..FqmmF...FmqF..",
        "...FmmmFFFmmF...",
        "....FFmmmmFF....",
        "......FFFF......",
        "................",
    ),
    # jato: cone de chama saindo para a direita
    "jato": (
        "................",
        "...........FFF..",
        "........FFFqqF..",
        ".....FFFqqqiqF..",
        "FFFFFqqqqiiiqF..",
        "FmmmqqqiiiiiqqF.",
        "FmmqqiiiiiiiiqF.",
        "FmqqiiiiiiiiiqF.",
        "FmmqqiiiiiiiiqF.",
        "FmmmqqqiiiiiqqF.",
        "FFFFFqqqqiiiqF..",
        ".....FFFqqqiqF..",
        "........FFFqqF..",
        "...........FFF..",
        "................",
        "................",
    ),
    # superaquecimento: termômetro estourando
    "superaquecimento": (
        ".......FF.......",
        "..i...FqqF...i..",
        "...i..FiqF..i...",
        "......FiqF......",
        "..i...FiqF...i..",
        "......FiqF......",
        "......FiqF......",
        "......FiqF......",
        "......FiqF......",
        ".....FqiiqF.....",
        "....FqiiiiqF....",
        "....FqiiiiqF....",
        "....FmqiiqmF....",
        ".....FmmmmF.....",
        "......FFFF......",
        "................",
    ),
}


def pictograma(ataque):
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y, linha in enumerate(PICTOGRAMAS[ataque]):
        for x, c in enumerate(linha):
            if c != ".":
                img.putpixel((x, y), _CORES[c])
    return img


def main(assets: Path):
    pasta = assets / "textures/gui/diario"
    (pasta / "aviso").mkdir(parents=True, exist_ok=True)
    silhueta().save(pasta / "caldrax.png")
    for ataque in PICTOGRAMAS:
        pictograma(ataque).save(pasta / "aviso" / f"{ataque}.png")
    print(f"diário (luta): {pasta}/caldrax.png e {len(PICTOGRAMAS)} avisos")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
