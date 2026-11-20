"""Toupeira-broca (PLAN-0036): ícones das peças e as medidas do modelo que o servidor usa nas caixas das partes."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import drops_toupeira  # noqa: E402
import toupeira_broca  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_icones_16x16_distintos_e_deterministicos():
    imgs = {n: f() for n, f in drops_toupeira.ICONES.items()}
    for n, img in imgs.items():
        assert img.size == (16, 16), n
        assert len(_cores(img)) >= 3, n
        assert list(img.getdata()) == list(drops_toupeira.ICONES[n]().getdata()), n
    assert len({tuple(i.getdata()) for i in imgs.values()}) == len(imgs)


def _extensao(osso):
    """(frente mín., frente máx., lado máx., altura mín., altura máx.) em blocos dos cubos do osso, em repouso."""
    cubos = next(b for b in toupeira_broca.e.ossos if b["name"] == osso)["cubes"]
    frente = [-(c["origin"][2] + c["size"][2]) / 16 for c in cubos] + [-c["origin"][2] / 16 for c in cubos]
    lado = [abs(c["origin"][0]) / 16 for c in cubos] + [abs(c["origin"][0] + c["size"][0]) / 16 for c in cubos]
    alto = [c["origin"][1] / 16 for c in cubos] + [(c["origin"][1] + c["size"][1]) / 16 for c in cubos]
    return min(frente), max(frente), max(lado), min(alto), max(alto)


def test_caixas_das_partes_cabem_no_modelo():
    # ToupeiraBroca.posicionarPartes: broca 1,2 × 1 a 4,0 à frente e 1 de altura; garras 3,2 × 1 a 2,3 à frente, no chão
    f0, f1, _, a0, a1 = _extensao("broca")
    assert f0 <= 4.0 - 0.6 and 4.0 + 0.6 <= f1 + 0.3 and a0 <= 1.0 and a1 >= 2.0, _extensao("broca")
    f0, f1, lado, a0, a1 = _extensao("garras")
    assert f0 <= 2.3 and f1 >= 3.5 and lado >= 1.5 and a0 == 0 and a1 <= 1.0, _extensao("garras")
