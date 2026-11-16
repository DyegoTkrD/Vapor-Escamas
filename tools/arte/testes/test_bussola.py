"""Bússola de vapor (PLAN-0014): os quadros seguem a convenção da bússola do jogo."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import bussola  # noqa: E402


def _ponta(img):
    return {(x, y) for x in range(16) for y in range(16) if img.getpixel((x, y)) == bussola.PONTA}


def test_quadro_16_aponta_para_cima_e_24_para_a_direita():
    cima = _ponta(bussola.quadro(16))
    assert cima and all(y < bussola.CY and abs(x - bussola.CX) < 1 for x, y in cima), cima
    direita = _ponta(bussola.quadro(24))
    assert direita and all(x > bussola.CX and abs(y - bussola.CY) < 1 for x, y in direita), direita


def test_overrides_como_a_bussola_do_jogo():
    base, quadros = bussola.modelos()
    ov = base["overrides"]
    assert len(ov) == 33 and len(quadros) == 31
    assert ov[0] == {"predicate": {"angle": 0.0}, "model": "vaporescama:item/bussola_de_vapor"}
    assert ov[1]["predicate"]["angle"] == 0.015625 and ov[1]["model"].endswith("_17")
    assert ov[-1]["predicate"]["angle"] == 0.984375 and ov[-1]["model"] == "vaporescama:item/bussola_de_vapor"
