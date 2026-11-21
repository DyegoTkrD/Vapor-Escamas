"""Vespa-rainha de latão (PLAN-0035): ícones das peças, orçamento do modelo e o toco de cada parte."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import drops_vespa  # noqa: E402
import vespa_rainha  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_icones_16x16_distintos_e_deterministicos():
    imgs = {n: f() for n, f in drops_vespa.ICONES.items()}
    for n, img in imgs.items():
        assert img.size == (16, 16), n
        assert len(_cores(img)) >= 3, n
        assert list(img.getdata()) == list(drops_vespa.ICONES[n]().getdata()), n
    assert len({tuple(i.getdata()) for i in imgs.values()}) == len(imgs)


def test_modelo_no_orcamento_e_cada_parte_com_toco():
    e = vespa_rainha.e
    assert e.cubos() <= 140
    nomes = {o["name"] for o in e.ossos}
    materiais = json.loads((Path(vespa_rainha.__file__).with_suffix(".materiais.json")).read_text(encoding="utf-8"))
    for parte, ossos in materiais["partes"].items():
        assert parte in nomes and parte + "_toco" in nomes, parte
        assert set(ossos) <= nomes, parte


def test_as_quatro_asas_sao_filhas_do_osso_asas():
    pais = {o["name"]: o.get("parent") for o in vespa_rainha.e.ossos}
    assert all(pais[f"asa{i}_{l}"] == "asas" for i in (1, 2) for l in ("esq", "dir"))
