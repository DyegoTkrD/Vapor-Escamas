"""Os sons gerados e os arquivos do mod: determinismo, mono, sem silêncio no começo, aviso cabe no aviso do ataque."""

import json
import signal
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


def avisos() -> dict[str, float]:
    """Segundos de aviso de cada ataque de todo ``monstro/*.json`` (ticks / 20), por ``<id>/aviso/<ataque>``."""
    tempos = {}
    for arquivo in sorted((MOD / "data/vaporescama/monstro").glob("*.json")):
        dados = json.loads(arquivo.read_text(encoding="utf-8"))
        tempos.update({f"{arquivo.stem}/aviso/{nome}": a["aviso"] / 20 for nome, a in dados["ataques"].items()})
    return tempos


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
    if arquivo.parent.name != "musica":  # a música não é posicional e é estéreo de propósito (test_musica_estereo_em_stream)
        assert info.channels == 1, f"{arquivo.name}: {info.channels} canais (o jogo só posiciona som mono)"
    x, taxa = sf.read(arquivo)
    assert rms_inicio(x, taxa) > LIMIAR, f"{arquivo.name}: silêncio no começo"


def test_musica_estereo_em_stream():
    """Tudo em ``musica/`` é estéreo e tocado em ``"stream": true`` (laço sem buraco no ``LoopingAudioStream``, PLAN-0019)."""
    sons_json = json.loads((MOD / "assets/vaporescama/sounds.json").read_text(encoding="utf-8"))
    citados = {s["name"].split(":", 1)[1]: s.get("stream", False) for e in sons_json.values() for s in e["sounds"]}
    musicas = [p for p in ARQUIVOS if p.parent.name == "musica"]
    assert musicas, "sem música em sounds/musica/"
    for p in musicas:
        nome = str(p.relative_to(PASTA).with_suffix(""))
        assert sf.info(p).channels == 2, f"{nome}: não é estéreo"
        assert citados.get(nome) is True, f"{nome}: sem \"stream\": true no sounds.json"


@pytest.mark.parametrize("aviso", avisos())
def test_aviso_cabe_no_aviso_do_ataque(aviso):
    arquivo = PASTA / f"{aviso}.ogg"
    if not arquivo.exists():
        pytest.skip(f"{aviso}: ainda com o provisório do jogo base")
    limite = avisos()[aviso]
    assert sf.info(arquivo).duration <= limite, f"{aviso}: {sf.info(arquivo).duration:.2f} s, o aviso tem {limite:.2f} s"


def test_todo_ogg_tem_credito():
    """Todo arquivo de som tem a linha de origem no ``CREDITOS.md`` (pré-requisito da alpha pública)."""
    creditos = (MOD.parents[2] / "CREDITOS.md").read_text(encoding="utf-8")
    sem = [str(p.relative_to(PASTA)) for p in ARQUIVOS if f"| `{p.relative_to(PASTA)}` |" not in creditos]
    assert not sem, f"sem linha no CREDITOS.md: {sem}"


def test_acelerando_termina():
    """A série 0,11 × 0,78ⁿ converge em 0,5 s exatos: sem o piso de 15 ms o laço não acabava e derrubou a sessão.
    Teto de 2 s aqui (o laço sem fim enche a memória; os 30 s do conftest seriam demais)."""
    signal.alarm(2)
    tempos = sons.acelerando(0.11, 0.78, 0.5)
    signal.alarm(0)
    assert len(tempos) < 0.5 / 0.015 + 1
    assert all(b - a >= 0.015 - 1e-12 for a, b in zip(tempos, tempos[1:]))
    assert tempos[-1] < 0.5
