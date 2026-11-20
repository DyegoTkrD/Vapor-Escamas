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


def test_fluido_lavadora_e_bomba_tem_cinabrio_e_tubo_de_fluido_nao_lembra_o_de_vapor():
    """PLAN-0026: lavadora e bomba são de média pressão (cinábrio); o tubo de fluido tem azinhavre e nenhuma cor do
    tubo de vapor, para não se confundir de longe."""
    nomes = dict(bv.fluidos())
    assert {f"lavadora_{e}" for e in ("parada", "funcionando", "perigo")} <= nomes.keys()
    assert {"tubo_fluido", "tanque_fluido", "bomba_frente", "bomba_costas", "bomba_lado"} <= nomes.keys()
    for nome, img in nomes.items():
        assert img.size == (16, 16), nome
        if nome.startswith(("lavadora_", "bomba_")):
            assert _cores(img) & {bv.CIN, bv.CIN_S}, f"{nome} sem cinábrio"
    tubo, vapor = _cores(nomes["tubo_fluido"]), _cores(bv.base("cobre", "tubo"))
    assert bv.AZI in tubo and not tubo & vapor
    assert _cores(nomes["lavadora_parada"]) != _cores(nomes["lavadora_funcionando"]) != _cores(nomes["lavadora_perigo"])


def test_bancada_media_tem_cinabrio_e_gas_e_o_gas_e_cinza():
    """PLAN-0030: a bancada do tier 2 tem cinábrio e o visor de gás e difere da do tier 1 em cada estado; a textura do
    gás é cinza (a cor vem da tinta); o reagente tem a cor do gás."""
    nomes = {n: img for _, n, img in bv.gases()}
    assert {f"bancada_de_dissecacao_media_{e}" for e in ("parada", "funcionando", "perigo")} | {"gas_reagente", "reagente"} <= nomes.keys()
    for e in ("parada", "funcionando", "perigo"):
        img = nomes[f"bancada_de_dissecacao_media_{e}"]
        assert img.size == (16, 16)
        assert _cores(img) & {bv.CIN, bv.CIN_S}, e
        assert list(img.getdata()) != list(bv.bancada_de_dissecacao(e).getdata()), e
    assert bv.GAS in _cores(nomes["bancada_de_dissecacao_media_parada"])
    assert all(r == g == b for r, g, b, _ in nomes["gas_reagente"].getdata())
    assert bv.GAS in _cores(nomes["reagente"])


def test_logistica_cobre_os_estados_e_o_tubo_de_itens_nao_e_o_de_vapor():
    """PLAN-0027: o tubo de itens se distingue do de vapor na faixa que o modelo mostra; o extrator é máquina média."""
    nomes = dict(bv.logistica())
    assert {"tubo_item", "tubo_filtro", "extrator_costas"} <= nomes.keys()
    for e in ("parada", "funcionando", "perigo"):
        assert {f"extrator_frente_{e}", f"extrator_lado_{e}"} <= nomes.keys()
        assert _cores(nomes[f"extrator_lado_{e}"]) & {bv.CIN, bv.CIN_S}, f"extrator_lado_{e} sem cinábrio"
    faixa = lambda img: {img.getpixel((x, y)) for x in range(16) for y in range(6, 10)}
    assert not faixa(nomes["tubo_item"]) & faixa(bv.base("cobre", "tubo"))
    assert faixa(nomes["tubo_item"]) != faixa(nomes["tubo_filtro"])
    assert len({tuple(nomes[f"extrator_lado_{e}"].getdata()) for e in ("parada", "funcionando", "perigo")}) == 3
    assert list(bv.extrator("lado", "perigo").getdata()) == list(bv.extrator("lado", "perigo").getdata())
