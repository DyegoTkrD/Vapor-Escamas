"""Peças da Aranha-caldeira (PLAN-0025): ícones, bússola de pressão e gravuras do diário."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import bussola  # noqa: E402
import diario_aranha as d  # noqa: E402
import drops_aranha  # noqa: E402
import materiais as m  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_icones_16x16_distintos_e_deterministicos():
    imgs = {n: f() for n, f in drops_aranha.ICONES.items()}
    for n, img in imgs.items():
        assert img.size == (16, 16), n
        assert len(_cores(img)) >= 3, n
        assert list(img.getdata()) == list(drops_aranha.ICONES[n]().getdata()), n
    assert len({tuple(i.getdata()) for i in imgs.values()}) == len(imgs)


def test_bussola_de_pressao_e_a_de_vapor_com_aro_de_cinabrio():
    vapor, pressao = bussola.quadro(16), bussola.quadro(16, bussola.PRESSAO)
    assert bussola.AROS[bussola.PRESSAO][1] in _cores(pressao)
    assert bussola.AROS[bussola.PRESSAO][1] not in _cores(vapor)
    base, quadros = bussola.modelos(bussola.PRESSAO)
    assert base["overrides"][0]["model"] == "vaporescama:item/bussola_de_pressao" and len(quadros) == 31


def test_silhueta_da_aranha_marca_as_cinco_partes():
    img = d.silhueta()
    assert img.size == (d.L, d.A)
    assert _cores(img) == {m.FULIGEM, d.LAT_L}


def test_tombada_so_a_valvula_em_latao():
    img = d.tombada()
    assert img.size == (d.DET_L, d.DET_A)
    assert _cores(img) == {m.FULIGEM, d.LAT_L}
    modelo, polis = d.poligonos("stagger", 1.0, d.DET_L, d.DET_A)
    valvula = [p for osso, q in polis if d.descende(modelo, osso, {"valvula"}) for p in q]
    x0, y0 = min(p[0] for p in valvula) - 1, min(p[1] for p in valvula) - 1
    x1, y1 = max(p[0] for p in valvula) + 1, max(p[1] for p in valvula) + 1
    latao = [(x, y) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y)) == d.LAT_L]
    assert latao and all(x0 <= x <= x1 and y0 <= y <= y1 for x, y in latao)


def test_pictogramas_sao_ataques_da_aranha_so_brasa_e_fuligem():
    ataques = json.loads((d.RAIZ.parents[1] / "data/vaporescama/monstro/aranha_caldeira.json").read_text())["ataques"]
    assert set(d.PICTOGRAMAS) <= set(ataques)
    for ataque, linhas in d.PICTOGRAMAS.items():
        assert len(linhas) == 16 and all(len(l) == 16 for l in linhas), ataque
        assert _cores(d.pictograma(ataque)) <= {m.FULIGEM, *m.BRASA}, ataque
