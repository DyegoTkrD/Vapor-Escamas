"""Torreta e drone do Engenheiro (PLAN-0040): a torreta é peça média (cinábrio), os estados diferem, o drone é item."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import blocos_vapor as bv  # noqa: E402
import engenhocas as en  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(16) for y in range(16)}


def test_torreta_tem_cinabrio_e_estados_diferentes():
    estados = [en.torreta(e) for e in ("parada", "funcionando", "perigo")]
    for img in estados:
        assert img.size == (16, 16)
        assert _cores(img) & {bv.CIN, bv.CIN_S}, "torreta sem o cinábrio do aparato médio"
    dados = [list(i.getdata()) for i in estados]
    assert dados[0] != dados[1] != dados[2] != dados[0]


def test_drone_e_item_com_fundo_transparente():
    img = en.drone()
    assert img.getpixel((0, 15))[3] == 0 and img.getpixel((7, 9))[3] == 255


def test_nomes_e_deterministico():
    assert [n for n, _ in en.texturas()] == ["torreta_de_rebites_parada", "torreta_de_rebites_funcionando",
                                            "torreta_de_rebites_perigo", "drone_chamariz"]
    assert list(en.torreta("parada").getdata()) == list(en.torreta("parada").getdata())
