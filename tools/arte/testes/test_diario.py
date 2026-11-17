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


# PLAN-0021: sprites na faixa livre da folha, abaixo do livro.
def _paleta():
    import materiais as m
    cores = {m.hexa(c) for rampa in m.RAMPAS.values() for c in rampa} | {m.FULIGEM, diario.PAPEL_L, diario.PAPEL, diario.PAPEL_S}
    return cores


def _nas_caixas(x, y):
    return any(u <= x < u + w and v <= y < v + h for u, v, w, h in map(diario.caixa, diario.SPRITES))


def test_sprites_nao_mexem_no_livro():
    antes, depois = diario.tela(), diario.sprites(diario.tela())
    assert all(antes.getpixel((x, y)) == depois.getpixel((x, y)) for x in range(256) for y in range(diario.A))


def test_sprites_opacos_na_faixa_livre_e_transparencia_fora():
    img = diario.sprites(diario.tela())
    for nome in diario.SPRITES:
        u, v, w, h = diario.caixa(nome)
        assert v >= diario.A and u + w <= 256 and v + h <= 256, nome
        assert any(img.getpixel((x, y))[3] == 255 for x in range(u, u + w) for y in range(v, v + h)), f"{nome} vazio"
    fora = [(x, y) for x in range(256) for y in range(diario.A, 256) if not _nas_caixas(x, y) and img.getpixel((x, y))[3] != 0]
    assert not fora, f"pixels fora dos sprites: {fora[:5]}"


def test_sprites_so_cores_da_paleta():
    img = diario.sprites(diario.tela())
    paleta = _paleta()
    fora = {img.getpixel((x, y)) for x in range(256) for y in range(diario.A, 256) if img.getpixel((x, y))[3]} - paleta
    assert not fora, fora


def test_setas_de_pagina_tem_versao_com_mouse_logo_abaixo():
    for nome in ("voltar", "avancar"):
        u, v, w, h = diario.caixa(nome)
        assert diario.caixa(nome + "_sob") == (u, v + h + 1, w, h)
