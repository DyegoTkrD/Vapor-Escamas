"""Colosso de fornalha (PLAN-0033): ícones das peças e o modelo (orçamento, partes com toco, haste do pistão)."""
import sys
from pathlib import Path

RAIZ = Path(__file__).resolve().parent.parent
sys.path.insert(0, str(RAIZ / "modelos"))
sys.path.insert(0, str(RAIZ))
import colosso  # noqa: E402
import colosso_animacoes as ca  # noqa: E402
import drops_colosso  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_icones_16x16_distintos_e_deterministicos():
    imgs = {n: f() for n, f in drops_colosso.ICONES.items()}
    for n, img in imgs.items():
        assert img.size == (16, 16), n
        assert len(_cores(img)) >= 3, n
        assert list(img.getdata()) == list(drops_colosso.ICONES[n]().getdata()), n
    assert len({tuple(i.getdata()) for i in imgs.values()}) == len(imgs)


def test_modelo_no_orcamento_e_cada_parte_com_toco():
    ossos = {b["name"] for b in colosso.e.ossos}
    assert colosso.e.cubos() <= 160  # orçamento do plano
    for parte in ("braco_pistao", "porta_da_fornalha"):
        assert parte in ossos and parte + "_toco" in ossos, parte


def test_haste_estica_ate_a_cabeca_do_pistao():
    soco = ca.ANIMACOES["recover.soco_pistao"]["bones"]
    for t, v in soco["pistao"]["position"].items():
        assert soco["haste"]["scale"][t][1] == 1 + max(0.0, -v[1]) / 4, t
