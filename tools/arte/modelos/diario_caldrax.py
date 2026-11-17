"""Gravuras da página da luta no diário (PLAN-0021): a silhueta do Caldrax e os pictogramas dos quatro avisos.

    uv run modelos/diario_caldrax.py ../../src/main/resources/assets/vaporescama

A silhueta sai do próprio modelo (`caldrax.geo.json`, pose `idle`), vista de lado, em fuligem chapada: "silhueta
primeiro" do Estilo Visual. As partes quebráveis (chifre e cauda, sem os tocos) vão por cima em latão claro, para o
jogador saber o que quebrar. Os pictogramas (16x16) usam a brasa, que é a cor de perigo.
Rodada 2 (pedido do Dyego, "como uma foto do Caldrax sem rabo"): `sem_cauda()`, 104x48, o Caldrax com a cauda
quebrada (o toco em latão) e, embaixo, o alcance da varrida: tracejado em vapor o de antes (`raio_externo` da cauda
no `caldrax.json`) e em brasa o de agora (vezes `cauda_sem_cauda`). Os números vêm do JSON, não daqui.
"""
import json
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
DADOS = RAIZ.parents[1] / "data/vaporescama/monstro/caldrax.json"
DET_L, DET_A = 104, 48
VAPOR_S = m.hexa(m.RAMPAS["vapor"][2])
LINHA_LONGA, LINHA_CURTA = DET_A - 6, DET_A - 3  # linhas (y) do alcance de antes e do de agora
SEM_CAUDA = ("cauda_toco", "chifre")  # o que fica em latão sem a cauda: o toco e o chifre, que ainda quebra


def _modelo(sem_cauda=False):
    modelo = geo.ler_modelo(RAIZ / "geo/entity/caldrax.geo.json")
    if sem_cauda:  # a cauda quebrada como o RenderizadorCaldrax mostra: some o meio (e a ponta, filha dele), aparece o toco
        modelo.ossos = {n: o for n, o in modelo.ossos.items() if n not in ("cauda_meio", "cauda_ponta", "chifre_toco")}
    else:
        modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}  # tocos só aparecem quebrados
    poses = geo.pose(geo.ler_animacoes(RAIZ / "animations/entity/caldrax.animation.json")["idle"], 0.0)
    return modelo, poses


def _descende(modelo, nome, de):
    while nome is not None:
        if nome in de:
            return True
        nome = modelo.ossos[nome].pai if nome in modelo.ossos else None
    return False


def _poligonos(sem_cauda=False, largura=L, altura=A, extras=()):
    """(modelo, [(osso, [pontos 2D])], projeção) com as faces na escala e posição da imagem; `extras` (pontos do
    modelo) também cabem na imagem."""
    modelo, poses = _modelo(sem_cauda)
    faces = [(osso, [conferir._vista(c, YAW, PITCH)[:2] for c in cantos]) for osso, _c, _f, cantos in geo.faces_mundo(modelo, poses)]
    pts = [p for _, q in faces for p in q] + [conferir._vista(e, YAW, PITCH)[:2] for e in extras]
    xs, ys = [p[0] for p in pts], [p[1] for p in pts]
    escala = min((largura - 2) / (max(xs) - min(xs)), (altura - 2) / (max(ys) - min(ys)))
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2

    def proj(p):
        x, y = conferir._vista(p, YAW, PITCH)[:2]
        return (largura / 2 + (x - cx) * escala, altura / 2 - (y - cy) * escala)

    return modelo, [(osso, [(largura / 2 + (x - cx) * escala, altura / 2 - (y - cy) * escala) for x, y in q]) for osso, q in faces], proj


def caixa_projetada(ossos, sem_cauda=False):
    """Caixa (x0, y0, x1, y1) na imagem das faces dos ossos dados e dos filhos deles."""
    modelo, polis, _ = _detalhe() if sem_cauda else _poligonos()
    pts = [p for osso, q in polis if _descende(modelo, osso, set(ossos)) for p in q]
    return (min(p[0] for p in pts), min(p[1] for p in pts), max(p[0] for p in pts), max(p[1] for p in pts))


def silhueta(partes=PARTES):
    modelo, polis, _ = _poligonos()
    img = Image.new("RGBA", (L, A), VAZIO)
    d = ImageDraw.Draw(img)
    marcadas = [q for osso, q in polis if _descende(modelo, osso, set(partes))]
    for osso, q in polis:
        if not _descende(modelo, osso, set(partes)):
            d.polygon(q, fill=FUL, outline=FUL)
    for q in marcadas:  # por cima do corpo: a parte quebrável sempre à mostra
        d.polygon(q, fill=LAT_L, outline=LAT_L)
    return img


def alcances():
    """(raio de antes, raio de agora) da varrida da cauda, em blocos, lidos do `caldrax.json`."""
    dados = json.loads(DADOS.read_text())
    raio = dados["ataques"]["cauda"]["forma"]["raio_externo"]
    return raio, raio * dados["cauda_sem_cauda"]


def _detalhe():
    """A projeção da foto sem cauda: o modelo e o fim do alcance de antes atrás dele (a varrida é para trás)."""
    modelo, _ = _modelo(True)
    pivo = modelo.ossos["cauda"].pivo
    sentido = 1 if pivo[2] >= 0 else -1  # a cauda aponta para trás: o lado do alcance
    longo, _curto = alcances()
    return _poligonos(True, DET_L, DET_A, extras=[(0.0, 0.0, sentido * longo * 16)])


def sem_cauda():
    modelo, polis, proj = _detalhe()
    img = Image.new("RGBA", (DET_L, DET_A), VAZIO)
    d = ImageDraw.Draw(img)
    marcadas = [q for osso, q in polis if osso in SEM_CAUDA]
    for osso, q in polis:
        if osso not in SEM_CAUDA:
            d.polygon(q, fill=FUL, outline=FUL)
    for q in marcadas:
        d.polygon(q, fill=LAT_L, outline=LAT_L)
    sentido = 1 if modelo.ossos["cauda"].pivo[2] >= 0 else -1
    longo, curto = alcances()
    x0 = round(proj((0.0, 0.0, 0.0))[0])
    x_longo, x_curto = (round(proj((0.0, 0.0, sentido * r * 16))[0]) for r in (longo, curto))
    passo = 1 if x_longo > x0 else -1
    for x in range(x0, x_longo + passo, passo):  # o alcance de antes, tracejado
        if abs(x - x0) % 4 < 2:
            d.point((x, LINHA_LONGA), fill=VAPOR_S)
            d.point((x, LINHA_LONGA + 1), fill=VAPOR_S)
    d.rectangle((min(x0, x_curto), LINHA_CURTA, max(x0, x_curto), LINHA_CURTA + 1), fill=QUENTE)  # o de agora, cheio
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
    sem_cauda().save(pasta / "caldrax_sem_cauda.png")
    for ataque in PICTOGRAMAS:
        pictograma(ataque).save(pasta / "aviso" / f"{ataque}.png")
    print(f"diário (luta): {pasta}/caldrax.png e {len(PICTOGRAMAS)} avisos")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
