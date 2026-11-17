"""Página da luta no diário (PLAN-0021): silhueta do Caldrax com as partes quebráveis marcadas e os pictogramas."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import diario_caldrax as d  # noqa: E402
import materiais as m  # noqa: E402


def _dentro(x, y, caixa, folga=1):
    x0, y0, x1, y1 = caixa
    return x0 - folga <= x <= x1 + folga and y0 - folga <= y <= y1 + folga


def test_silhueta_cabe_na_pagina_so_fuligem_e_latao():
    img = d.silhueta()
    assert img.size[0] <= 104 and img.size[1] <= 96
    cores = {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}
    assert cores == {m.FULIGEM, d.LAT_L}, cores


def test_latao_so_no_chifre_e_na_cauda():
    img = d.silhueta()
    chifre, cauda = d.caixa_projetada(["chifre"]), d.caixa_projetada(["cauda"])
    latao = [(x, y) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y)) == d.LAT_L]
    assert any(_dentro(x, y, chifre, 0) for x, y in latao), "chifre sem marca"
    assert any(_dentro(x, y, cauda, 0) for x, y in latao), "cauda sem marca"
    fora = [p for p in latao if not (_dentro(*p, chifre) or _dentro(*p, cauda))]
    assert not fora, f"latão fora do chifre e da cauda: {fora[:5]}"


def test_um_pictograma_por_ataque_do_caldrax_so_brasa_e_fuligem():
    ataques = json.loads((d.RAIZ.parents[1] / "data/vaporescama/monstro/caldrax.json").read_text())["ataques"]
    assert set(d.PICTOGRAMAS) == set(ataques)
    for ataque in d.PICTOGRAMAS:
        img = d.pictograma(ataque)
        assert img.size == (16, 16)
        cores = {img.getpixel((x, y)) for x in range(16) for y in range(16) if img.getpixel((x, y))[3]}
        assert cores <= {m.FULIGEM, *m.BRASA}, (ataque, cores)
