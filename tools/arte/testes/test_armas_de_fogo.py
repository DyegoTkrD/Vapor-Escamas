"""Ícones das armas de fogo e da munição (PLAN-0032): grade válida, 16x16, e o arquivo do mod igual ao script."""
import sys
from pathlib import Path

from PIL import Image, ImageChops

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import armas_de_fogo as a  # noqa: E402

ITENS = Path(__file__).resolve().parents[3] / "src/main/resources/assets/vaporescama/textures/item"


def test_grades_cabem_e_usam_cores_conhecidas():
    for nome, desenho in a.DESENHOS.items():
        assert len(desenho) <= 16 and all(len(linha) == 16 for linha in desenho), nome
        assert {c for linha in desenho for c in linha} - {"."} <= set(a.CORES), nome


def test_textura_do_mod_e_a_do_script():
    for nome in a.DESENHOS:
        arquivo = Image.open(ITENS / f"{nome}.png").convert("RGBA")
        assert arquivo.size == (16, 16)
        assert ImageChops.difference(arquivo, a.icone(nome)).getbbox() is None, f"{nome}.png difere do script: rode armas_de_fogo.py"
