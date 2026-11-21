"""Equipamento de prata lunar (PLAN-0031): camadas vestidas no UV do jogo e na rampa certa; os 10 ícones novos."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import armadura  # noqa: E402
import equipamento  # noqa: E402
import materiais as m  # noqa: E402

from test_armadura import _usados  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3] > 0}


def test_camadas_de_prata_lunar_dentro_das_partes_e_na_rampa_dela():
    for img, partes in ((armadura.camada_1(*armadura.PRATA), ("cabeca", "corpo", "braco", "perna")),
                        (armadura.camada_2(*armadura.PRATA), ("corpo", "perna"))):
        pintados = {(x, y) for x in range(64) for y in range(32) if img.getpixel((x, y))[3] > 0}
        assert pintados and pintados <= _usados(partes)
        cores = _cores(img)
        assert armadura.ADA_L not in cores, "luz do adamantino na chapa de prata lunar"
        assert any(c[:3] == m.hexa(m.RAMPAS["prata_lunar"][0])[:3] for c in cores), "sem a luz da prata lunar"
    assert armadura.camada_1(*armadura.PRATA).tobytes() != armadura.camada_1().tobytes()


def test_icones_do_tier_2():
    assert len(equipamento.T2) == 10
    for nome, desenho in equipamento.T2.items():
        img = desenho()
        assert img.size == (16, 16), nome
        assert _cores(img), f"{nome} vazio"
