"""Forja a vapor e moldes (PLAN-0041): o bloco é do aparato médio e os moldes têm a cavidade da parte."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import blocos_vapor as bv  # noqa: E402
import equipamento  # noqa: E402
import materiais as m  # noqa: E402


def test_forja_nos_tres_estados_e_diferentes():
    nomes = dict(bv.medias())
    estados = [nomes[f"forja_a_vapor_{e}"] for e in ("parada", "funcionando", "perigo")]
    assert len({img.tobytes() for img in estados}) == 3


def test_moldes_com_cavidade_na_forma_da_parte():
    assert set(equipamento.MOLDES) == {"molde_de_chassi", "molde_de_empunhadura", "molde_de_guarda", "molde_de_pomo"}
    imgs = {n: d() for n, d in equipamento.MOLDES.items()}
    for nome, img in imgs.items():
        assert img.size == (16, 16), nome
        cores = {img.getpixel((x, y)) for x in range(16) for y in range(16)}
        assert equipamento.CIN in cores and m.FULIGEM in cores, f"{nome} sem cinábrio ou sem cavidade"
    assert len({img.tobytes() for img in imgs.values()}) == 4, "dois moldes iguais"
