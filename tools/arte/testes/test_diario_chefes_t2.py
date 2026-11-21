"""Páginas de luta dos chefões do tier 2 no diário (PLAN-0038): silhueta de cada um e os pictogramas dos avisos."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import diario_aranha  # noqa: E402
import diario_chefes_t2 as d  # noqa: E402
import materiais as m  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_silhueta_de_cada_chefe_cabe_na_pagina_e_marca_as_partes():
    for chefe, (partes, _avisos) in d.CHEFES.items():
        img = d.silhueta(chefe)
        assert img.size == (d.L, d.A)
        cores = _cores(img)
        assert {d.FUL, d.LAT_L} <= cores, chefe
        assert cores <= {d.FUL, d.LAT_L}, (chefe, cores)
        dados = json.loads((d.RAIZ.parents[1] / f"data/vaporescama/monstro/{chefe}.json").read_text())
        assert set(partes) == set(dados["partes"]), chefe


def test_avisos_sao_ataques_do_chefe_e_todos_tem_pictograma():
    for chefe, (_partes, avisos) in d.CHEFES.items():
        dados = json.loads((d.RAIZ.parents[1] / f"data/vaporescama/monstro/{chefe}.json").read_text())
        assert set(avisos) <= set(dados["ataques"]), chefe
        for a in avisos:
            assert a in d.PICTOGRAMAS or a in diario_aranha.PICTOGRAMAS, (chefe, a)
    for ataque in d.PICTOGRAMAS:
        img = d.pictograma(ataque)
        assert img.size == (16, 16)
        assert _cores(img) <= {m.FULIGEM, *m.BRASA}, ataque
        assert len(_cores(img)) >= 2, ataque
