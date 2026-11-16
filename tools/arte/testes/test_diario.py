"""Diário de campo (PLAN-0011): tamanhos, transparência fora do livro e papel claro onde vai o texto."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import diario  # noqa: E402


def test_icone_16_com_fundo_transparente():
    img = diario.icone()
    assert img.size == (16, 16)
    assert img.getpixel((0, 0))[3] == 0 and img.getpixel((8, 8))[3] == 255


def test_tela_cheia_dentro_do_livro_e_vazia_fora():
    img = diario.tela()
    assert img.size == (256, 256)
    assert all(img.getpixel((x, y))[3] == 255 for x in range(diario.L) for y in range(diario.A))
    assert all(img.getpixel((x, y))[3] == 0 for x in range(diario.L, 256) for y in range(256))
    assert all(img.getpixel((x, y))[3] == 0 for x in range(256) for y in range(diario.A, 256))


def test_paginas_claras_para_o_texto_escuro():
    img = diario.tela()
    for x, y in ((40, 60), (180, 120)):  # meio de cada página
        r, g, b, _ = img.getpixel((x, y))
        assert (r + g + b) / 3 > 190, (x, y, img.getpixel((x, y)))
