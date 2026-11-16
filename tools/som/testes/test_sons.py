"""Os sons gerados e os arquivos do mod: determinismo, mono, sem silêncio no começo, aviso cabe no aviso do ataque."""

import json
from pathlib import Path

import numpy as np
import pytest
import soundfile as sf

import sons
from sintese import TAXA

MOD = Path(__file__).resolve().parents[3] / "src/main/resources"
PASTA = MOD / "assets/vaporescama/sounds"
ARQUIVOS = sorted(PASTA.rglob("*.ogg"))
LIMIAR = 0.02  # RMS dos primeiros 20 ms; silêncio de verdade dá ~0


def avisos_do_caldrax() -> dict[str, float]:
    """Segundos de aviso de cada ataque, de ``monstro/caldrax.json`` (ticks / 20)."""
    dados = json.loads((MOD / "data/vaporescama/monstro/caldrax.json").read_text(encoding="utf-8"))
    return {nome: a["aviso"] / 20 for nome, a in dados["ataques"].items()}


def rms_inicio(x: np.ndarray, taxa: int) -> float:
    return float(np.sqrt(np.mean(x[: int(0.02 * taxa)] ** 2)))


@pytest.mark.parametrize("nome", sons.SONS)
def test_mesma_semente_mesmas_amostras(nome):
    assert np.array_equal(sons.gerar(nome), sons.gerar(nome))


def test_sons_diferentes_tem_amostras_diferentes():
    # a semente sai do nome: dois sons nunca reaproveitam o mesmo ruído por engano
    a, b = sons.gerar("maquina/caldeira"), sons.gerar("maquina/valvula")
    assert not np.array_equal(a[: min(len(a), len(b))], b[: min(len(a), len(b))])


@pytest.mark.parametrize("nome", sons.SONS)
def test_gerado_mono_sem_silencio_e_sem_estourar(nome):
    x = sons.gerar(nome)
    assert x.ndim == 1
    assert rms_inicio(x, TAXA) > LIMIAR, f"{nome}: silêncio no começo"
    assert np.max(np.abs(x)) <= 1.0


def test_todo_som_do_script_esta_no_mod():
    faltando = [n for n in sons.SONS if not (PASTA / f"{n}.ogg").exists()]
    assert not faltando, f"rodar `uv run sons.py {PASTA}`: faltam {faltando}"


@pytest.mark.parametrize("arquivo", ARQUIVOS, ids=lambda p: str(p.relative_to(PASTA)))
def test_arquivo_do_mod_mono_e_sem_silencio(arquivo):
    info = sf.info(arquivo)
    assert info.channels == 1, f"{arquivo.name}: {info.channels} canais (o jogo só posiciona som mono)"
    x, taxa = sf.read(arquivo)
    assert rms_inicio(x, taxa) > LIMIAR, f"{arquivo.name}: silêncio no começo"


@pytest.mark.parametrize("ataque", avisos_do_caldrax())
def test_aviso_cabe_no_aviso_do_ataque(ataque):
    arquivo = PASTA / "caldrax/aviso" / f"{ataque}.ogg"
    if not arquivo.exists():
        pytest.skip(f"{ataque}: ainda com o provisório do jogo base")
    limite = avisos_do_caldrax()[ataque]
    assert sf.info(arquivo).duration <= limite, f"{ataque}: {sf.info(arquivo).duration:.2f} s, o aviso tem {limite:.2f} s"
