"""Aparato de média pressão (PLAN-0022): o reforçado é o do tier 1 com cinábrio, e se distingue dele."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import blocos_vapor as bv  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(16) for y in range(16)}


def test_todo_bloco_medio_tem_cinabrio_e_o_do_tier_1_nao():
    for nome, img in bv.medias():
        assert img.size == (16, 16), nome
        if not nome.startswith("redutor_frente"):
            assert _cores(img) & {bv.CIN, bv.CIN_S}, f"{nome} sem cinábrio"
    for img in (bv.caldeira("parada"), bv.triturador("parada"), bv.fornalha_vapor("parada"), bv.valvula(False), bv.manometro(0)):
        assert not _cores(img) & {bv.CIN, bv.CIN_S}


def test_nomes_cobrem_os_estados_dos_blocos():
    nomes = {n for n, _ in bv.medias()}
    for m in ("caldeira_media", "triturador_medio", "fornalha_media"):
        assert {f"{m}_{e}" for e in ("parada", "funcionando", "perigo")} <= nomes
    assert {f"manometro_reforcado_{p}" for p in range(8)} <= nomes
    assert {"tubo_reforcado", "valvula_reforcada", "valvula_reforcada_aberta", "coracao_de_pressao",
            "redutor_frente", "redutor_costas", "redutor_lado"} <= nomes


def test_deterministico():
    assert list(bv.tubo_reforcado().getdata()) == list(bv.tubo_reforcado().getdata())
