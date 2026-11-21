"""Gravuras das páginas dos mobs do tier 2 no diário (PLAN-0028, aquáticos no PLAN-0029): a silhueta de cada um e os
pictogramas dos avisos. O ataque que já tem pictograma do Caldrax (`investida`) usa o dele.

    uv run modelos/diario_mobs.py ../../src/main/resources/assets/vaporescama

Como a página da luta do Caldrax (`diario_caldrax.py`): a silhueta sai do próprio modelo (`<mob>.geo.json`, pose `idle`),
vista de lado, em fuligem chapada; a parte quebrável (porta do operário, alambique do sapo) vai por cima em latão claro,
para o jogador saber o que quebrar, ou o que não quebrar. Os pictogramas (16x16, fuligem e brasa) desenham a forma do
golpe: linha, arco, cone, caixa para baixo.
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
L, A = 104, 72  # o tamanho da silhueta na página (TelaDiario.PAGINA × SILHUETA)
YAW, PITCH = -90.0, 0.0
RAIZ = Path(__file__).resolve().parents[3] / "src/main/resources/assets/vaporescama"
# mob → partes quebráveis marcadas em latão
MOBS = {"tecelao_de_cabos": (), "operario_de_forja": ("porta",), "atirador_de_rebites": (), "zangao_de_latao": (),
        "verme_broca": (), "sapo_alambique": ("alambique",),
        # PLAN-0029: os aquáticos (o casco do caranguejo é a parte)
        "piranha_de_rebite": (), "enguia_de_bobina": (), "sanguessuga_de_fole": (), "caranguejo_escafandro": ("carapaca",)}


def _descende(modelo, nome, de):
    while nome is not None:
        if nome in de:
            return True
        nome = modelo.ossos[nome].pai if nome in modelo.ossos else None
    return False


def silhueta(mob, raiz=RAIZ):
    modelo = geo.ler_modelo(raiz / f"geo/entity/{mob}.geo.json")
    modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}  # tocos só aparecem quebrados
    poses = geo.pose(geo.ler_animacoes(raiz / f"animations/entity/{mob}.animation.json")["idle"], 0.0)
    faces = [(osso, [conferir._vista(c, YAW, PITCH)[:2] for c in cantos]) for osso, _c, _f, cantos in geo.faces_mundo(modelo, poses)]
    pts = [p for _, q in faces for p in q]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    escala = min((L - 2) / (max(xs) - min(xs)), (A - 2) / (max(ys) - min(ys)))
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    polis = [(osso, [(L / 2 + (x - cx) * escala, A / 2 - (y - cy) * escala) for x, y in q]) for osso, q in faces]
    img = Image.new("RGBA", (L, A), VAZIO)
    d = ImageDraw.Draw(img)
    partes = set(MOBS[mob])
    for osso, q in polis:
        if not _descende(modelo, osso, partes):
            d.polygon(q, fill=FUL, outline=FUL)
    for osso, q in polis:  # por cima do corpo: a parte quebrável sempre à mostra
        if _descende(modelo, osso, partes):
            d.polygon(q, fill=LAT_L, outline=LAT_L)
    return img


# --- pictogramas: cada um desenha a forma do golpe, em brasa com contorno de fuligem

def _linha(d, comprida):
    fim = 14 if comprida else 9
    d.rectangle((1, 6, fim, 9), fill=FUL)
    d.rectangle((2, 7, fim - 1, 8), fill=QUENTE)
    d.polygon([(fim, 3), (15, 7), (15, 8), (fim, 12)], fill=INCAND, outline=FUL)


def _varrida(d):
    """Chicote: a varrida em arco à frente, grossa."""
    d.arc((0, 2, 15, 22), 200, 340, fill=FUL, width=4)
    d.arc((1, 3, 14, 21), 205, 335, fill=QUENTE, width=2)
    d.ellipse((6, 11, 9, 14), fill=FUL)


def _coronha(d):
    """Coronhada: a coronha batendo de lado, com o estalo."""
    d.polygon([(2, 13), (5, 13), (12, 4), (9, 2)], fill=QUENTE, outline=FUL)
    for x, y in ((12, 10), (14, 8), (13, 12)):
        d.point((x, y), fill=INCAND)


def _cone(d):
    d.polygon([(2, 7), (14, 2), (14, 13)], fill=QUENTE, outline=FUL)
    for x, y in ((9, 6), (11, 9), (12, 5)):
        d.point((x, y), fill=INCAND)


def _baixo(d, ondas):
    d.ellipse((5, 0, 10, 4), fill=FUL)
    if ondas:
        for y in (6, 9, 12):
            d.line([(3, y), (5, y - 1), (7, y), (9, y - 1), (11, y), (13, y - 1)], fill=QUENTE)
    else:
        d.polygon([(7, 4), (8, 4), (13, 14), (2, 14)], fill=QUENTE, outline=FUL)
        d.line([(7, 6), (7, 13)], fill=INCAND)


def _do_chao(d):
    d.rectangle((0, 12, 15, 15), fill=FUL)
    for x in (2, 7, 12):
        d.polygon([(x - 2, 12), (x, 2 if x == 7 else 5), (x + 2, 12)], fill=QUENTE, outline=FUL)


def _presas(d):
    for x in (3, 9):
        d.polygon([(x, 2), (x + 4, 2), (x + 2, 13)], fill=QUENTE, outline=FUL)


def _mira(d):
    d.ellipse((3, 3, 12, 12), outline=FUL)
    d.line([(7, 0), (7, 15)], fill=FUL)
    d.line([(0, 7), (15, 7)], fill=FUL)
    d.rectangle((6, 6, 8, 8), fill=INCAND)


def _porta(d):
    d.rectangle((1, 2, 7, 13), fill=QUENTE, outline=FUL)
    d.polygon([(9, 4), (14, 7), (14, 8), (9, 11)], fill=INCAND, outline=FUL)


def _martelo(d):
    d.line([(3, 13), (9, 5)], fill=FUL, width=2)
    d.rectangle((7, 1, 14, 6), fill=QUENTE, outline=FUL)
    d.arc((0, 6, 15, 18), 200, 340, fill=INCAND)


def _descarga(d):
    """Descarga: o raio em volta, em anéis, com a faísca no meio."""
    d.ellipse((0, 0, 15, 15), outline=FUL)
    d.ellipse((3, 3, 12, 12), outline=QUENTE)
    d.polygon([(8, 2), (5, 8), (8, 8), (6, 13), (11, 6), (8, 6), (10, 2)], fill=INCAND, outline=FUL)


def _ventosa(d):
    """Ventosa: a boca redonda que puxa, com as setas do ar saindo."""
    d.ellipse((1, 4, 9, 12), fill=QUENTE, outline=FUL)
    d.ellipse((3, 6, 7, 10), fill=FUL)
    for y in (5, 8, 11):
        d.line([(10, y), (14, y)], fill=INCAND)
        d.point((15, y), fill=FUL)


def _pinca(d):
    """Pinça: as duas mandíbulas abertas, prontas para fechar."""
    d.polygon([(1, 7), (14, 1), (12, 6), (5, 8)], fill=QUENTE, outline=FUL)
    d.polygon([(1, 8), (14, 14), (12, 9), (5, 7)], fill=QUENTE, outline=FUL)
    d.point((13, 7), fill=INCAND)


def _estocada(d):
    """Estocada: a ponta curta que vem reta, com o risco de movimento atrás."""
    d.polygon([(4, 6), (11, 6), (15, 8), (11, 9), (4, 9)], fill=QUENTE, outline=FUL)
    for y in (5, 8, 11):
        d.line([(0, y), (2, y)], fill=FUL)


PICTOGRAMAS = {
    "cabo": lambda d: _linha(d, True), "tiro": _mira, "ferroada": lambda d: _baixo(d, False),
    "zumbido": lambda d: _baixo(d, True), "mordida": _presas, "martelada": _martelo, "empurrao": _porta,
    "coronhada": _coronha, "chicote": _varrida, "emergir": _do_chao,
    "cuspe": _cone, "cabecada": lambda d: _linha(d, False),
    "descarga": _descarga, "ventosa": _ventosa, "pinca": _pinca, "estocada": _estocada,
}


def pictograma(ataque):
    img = Image.new("RGBA", (16, 16), VAZIO)
    PICTOGRAMAS[ataque](ImageDraw.Draw(img))
    return img


def main(assets: Path):
    pasta = assets / "textures/gui/diario"
    (pasta / "aviso").mkdir(parents=True, exist_ok=True)
    for mob in MOBS:
        silhueta(mob, assets).save(pasta / f"{mob}.png")
    for ataque in PICTOGRAMAS:
        pictograma(ataque).save(pasta / "aviso" / f"{ataque}.png")
    print(f"diário (mobs do tier 2): {len(MOBS)} silhuetas e {len(PICTOGRAMAS)} avisos em {pasta}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
