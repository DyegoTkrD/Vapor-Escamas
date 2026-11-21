"""Prévias do diário (PLAN-0021, rodada 2): geram os PNGs sem erro, e o texto cabe na página com a largura da fonte do jogo."""
from pathlib import Path

import previa_classe
import previa_diario

RAIZ = Path(__file__).resolve().parents[3]


def test_largura_da_fonte_do_jogo():
    assert previa_diario.largura("il") == 5 and previa_diario.largura("ab") == 12
    assert previa_diario.quebrar("aaaa aaaa", 30) == ["aaaa", "aaaa"]


def test_previa_das_paginas_gera_e_cabe(tmp_path):
    for lingua in ("pt_br", "en_us"):
        feitos = previa_diario.gerar(RAIZ, tmp_path / lingua, lingua)
        assert len(feitos) > 10
        for arquivo, fim, limite in feitos:
            assert arquivo.is_file() and arquivo.stat().st_size > 0, arquivo
            assert fim is None or fim <= limite, f"{lingua} {arquivo.name}: texto até {fim:.0f}, cabem {limite}"


def test_previa_da_classe_gera_e_nao_encosta_no_botao(tmp_path):
    casos = previa_classe.gerar(RAIZ, tmp_path)
    assert len(casos) == 48  # 2 línguas × 6 pares das 3 classes × com e sem botões × 2 blocos
    assert len({arquivo for arquivo, *_ in casos}) == 24, "uma prévia sobrescreveu outra"  # revisão do PLAN-0038
    for arquivo, classe, fim, limite, fora in casos:
        assert arquivo.is_file(), arquivo
        assert fim <= limite, f"{arquivo.name}: {classe} até {fim:.0f}, limite {limite}"  # o que não cabe vai para a rolagem (PLAN-0038)
        assert fora < 5, f"{arquivo.name}: {classe} com {fora} perks na rolagem"
