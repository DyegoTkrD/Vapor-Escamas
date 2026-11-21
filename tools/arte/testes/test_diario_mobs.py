"""Páginas dos mobs do tier 2 no diário (PLAN-0028, PLAN-0029): silhueta de cada mob e um pictograma por ataque."""
import json
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import diario_caldrax  # noqa: E402
import diario_mobs as d  # noqa: E402
import materiais as m  # noqa: E402


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_silhueta_de_cada_mob_cabe_na_pagina_e_so_marca_a_parte():
    for mob, partes in d.MOBS.items():
        img = d.silhueta(mob)
        assert img.size == (d.L, d.A)
        cores = _cores(img)
        assert d.FUL in cores, mob
        assert (d.LAT_L in cores) == bool(partes), (mob, partes)
        assert cores <= {d.FUL, d.LAT_L}, (mob, cores)


def test_um_pictograma_por_ataque_dos_mobs_so_brasa_e_fuligem():
    ataques = set()
    for mob in d.MOBS:
        ataques |= set(json.loads((d.RAIZ.parents[1] / f"data/vaporescama/monstro/{mob}.json").read_text())["ataques"])
    assert set(d.PICTOGRAMAS) == ataques - set(diario_caldrax.PICTOGRAMAS)  # investida: o da página do Caldrax
    for ataque in d.PICTOGRAMAS:
        img = d.pictograma(ataque)
        assert img.size == (16, 16)
        assert _cores(img) <= {m.FULIGEM, *m.BRASA}, ataque
        assert len(_cores(img)) >= 2, ataque
