"""Gravuras da página da luta com a Aranha-caldeira no diário (PLAN-0025; molde: diario_caldrax.py).

    uv run modelos/diario_aranha.py ../../src/main/resources/assets/vaporescama

`silhueta()` (104x72): o modelo (`aranha_caldeira.geo.json`, pose `idle`), de lado, em fuligem; as partes quebráveis
(as quatro pernas e a válvula, sem os tocos) por cima em latão claro. `tombada()` (104x48): a imagem de detalhe, a aranha
no `stagger` com só a válvula em latão: caída, a válvula fica ao alcance. Os pictogramas (16x16) usam a brasa.
"""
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
L, A = 104, 72
DET_L, DET_A = 104, 48
YAW, PITCH = -90.0, 0.0  # a vista "lado" do conferir
PARTES = ("perna_de", "perna_dd", "perna_te", "perna_td", "valvula")
RAIZ = Path(__file__).resolve().parents[3] / "src/main/resources/assets/vaporescama"


def _modelo(animacao, t):
    modelo = geo.ler_modelo(RAIZ / "geo/entity/aranha_caldeira.geo.json")
    modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}  # tocos só aparecem quebrados
    poses = geo.pose(geo.ler_animacoes(RAIZ / "animations/entity/aranha_caldeira.animation.json")[animacao], t)
    return modelo, poses


def descende(modelo, nome, de):
    while nome is not None:
        if nome in de:
            return True
        nome = modelo.ossos[nome].pai if nome in modelo.ossos else None
    return False


def poligonos(animacao="idle", t=0.0, largura=L, altura=A):
    """(modelo, [(osso, [pontos 2D])]) com as faces na escala e posição da imagem."""
    modelo, poses = _modelo(animacao, t)
    faces = [(osso, [conferir._vista(c, YAW, PITCH)[:2] for c in cantos]) for osso, _c, _f, cantos in geo.faces_mundo(modelo, poses)]
    pts = [p for _, q in faces for p in q]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    escala = min((largura - 2) / (max(xs) - min(xs)), (altura - 2) / (max(ys) - min(ys)))
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    return modelo, [(osso, [(largura / 2 + (x - cx) * escala, altura / 2 - (y - cy) * escala) for x, y in q]) for osso, q in faces]


def _desenho(modelo, polis, tamanho, marcadas):
    img = Image.new("RGBA", tamanho, VAZIO)
    d = ImageDraw.Draw(img)
    for osso, q in polis:
        if not descende(modelo, osso, set(marcadas)):
            d.polygon(q, fill=FUL, outline=FUL)
    for osso, q in polis:  # por cima do corpo: a parte quebrável sempre à mostra
        if descende(modelo, osso, set(marcadas)):
            d.polygon(q, fill=LAT_L, outline=LAT_L)
    return img


def silhueta():
    modelo, polis = poligonos()
    return _desenho(modelo, polis, (L, A), PARTES)


def tombada():
    """A aranha no meio do tombo (stagger), só a válvula marcada."""
    modelo, polis = poligonos("stagger", 1.0, DET_L, DET_A)
    return _desenho(modelo, polis, (DET_L, DET_A), ("valvula",))


# Pictogramas: F fuligem, m/q/i brasa morna, quente e incandescente. A estocada fica sem (cabem quatro na página).
_CORES = {"F": FUL, "m": MORNO, "q": QUENTE, "i": INCAND}
PICTOGRAMAS = {
    # varrida: arco largo à frente, aberto atrás (quem está atrás escapa)
    "varrida": (
        "................",
        "....FFFFFFFF....",
        "..FFqqqqqqqqFF..",
        ".FqqiiiiiiiiqqF.",
        "FqiiFFFFFFFFiiqF",
        "FqiF........FiqF",
        "FqiF........FiqF",
        "FqiF...FF...FiqF",
        "FqiF..FmmF..FiqF",
        ".FqF..FmmF..FqF.",
        "..F....FF....F..",
        "................",
        "................",
        "................",
        "................",
        "................",
    ),
    # teia: linha reta de cabo, com nós
    "teia": (
        "................",
        "................",
        "................",
        "................",
        "...........FF...",
        "FF........FiiF..",
        "FmF..F...FqiiqF.",
        "FmmFFqFFFqqiiiqF",
        "FmmFFqFFFqqiiiqF",
        "FmF..F...FqiiqF.",
        "FF........FiiF..",
        "...........FF...",
        "................",
        "................",
        "................",
        "................",
    ),
    # bote: salto em parábola até o ponto marcado
    "bote": (
        "................",
        ".....FFFFF......",
        "...FFmmmmmFF....",
        "..FmmF...FqqF...",
        ".FmF.......FqF..",
        ".FmF........FqF.",
        "FmF.........FiF.",
        "FmF..........FiF",
        "FF...........FiF",
        "............FiiF",
        "...........FFiiF",
        "..........FqiiqF",
        "..........FqqqqF",
        "...........FFFF.",
        "................",
        "................",
    ),
    # sobrepressão: a válvula estourando, jatos para os lados
    "sobrepressao": (
        "................",
        "..i....FF....i..",
        "...i..FiiF..i...",
        "......FiiF......",
        "i.....FFFF.....i",
        ".i...FqqqqF...i.",
        "....FqiiiiqF....",
        "....FqiFFiqF....",
        "....FqiFFiqF....",
        "....FqiiiiqF....",
        ".i...FqqqqF...i.",
        "i....FmmmmF....i",
        ".....FmmmmF.....",
        "......FFFF......",
        "................",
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
    silhueta().save(pasta / "aranha_caldeira.png")
    tombada().save(pasta / "aranha_caldeira_tombada.png")
    for ataque in PICTOGRAMAS:
        pictograma(ataque).save(pasta / "aviso" / f"{ataque}.png")
    print(f"diário (aranha): {pasta}/aranha_caldeira.png, a tombada e {len(PICTOGRAMAS)} avisos")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
