"""O laço da música (PLAN-0019): tamanho em compassos inteiros, estéreo, emenda sem estalo; e o teste distingue emenda
com e sem o cruzamento."""

from pathlib import Path

import numpy as np
import pytest
import soundfile as sf

import musica

TAXA = 48000
BPM = 132
PASTA = Path(__file__).resolve().parents[3] / "src/main/resources/assets/vaporescama/sounds/musica"
JANELA = 0.02  # s


def crescendo() -> np.ndarray:
    """60 compassos de um tom que cresce de 0,1 a 0,9: o fim nunca é igual ao começo, como numa música de verdade."""
    n = round(60 * musica.compasso(BPM, TAXA))
    t = np.arange(n) / TAXA
    x = np.linspace(0.1, 0.9, n) * np.sin(2 * np.pi * 110.3 * t)
    return np.stack([x, 0.8 * x], axis=1)


def salto_ok(y: np.ndarray) -> tuple[bool, str]:
    """A volta do laço (última amostra para a primeira) não salta mais que 1,5× o percentil 99,9 dos saltos dentro do
    laço: emenda que estala salta muito mais que a própria música."""
    salto = float(np.abs(y[0] - y[-1]).max())
    limite = 1.5 * float(np.percentile(np.abs(np.diff(y, axis=0)), 99.9))
    return salto <= limite, f"salto na emenda {salto:.4f}, limite {limite:.4f}"


def rms_ok(y: np.ndarray, taxa: int) -> tuple[bool, str]:
    """RMS dos últimos e dos primeiros 20 ms diferem menos de 10%. Só no sinal sintético: na música o laço começa num
    tempo forte e os primeiros 20 ms são, de propósito, mais altos que o fim do compasso anterior."""
    w = round(JANELA * taxa)
    a, b = np.sqrt(np.mean(y[-w:] ** 2)), np.sqrt(np.mean(y[:w] ** 2))
    dif = abs(a - b) / max(a, b)
    return dif < 0.1, f"RMS fim {a:.3f}, começo {b:.3f} ({dif:.0%})"


def test_tamanho_estereo_e_emenda():
    y, c, _ = musica.laco(crescendo(), TAXA, BPM)
    assert len(y) == round(32 * musica.compasso(BPM, TAXA))
    assert y.shape[1] == 2
    assert c >= musica.PRIMEIRO_COMPASSO
    for ok, msg in (salto_ok(y), rms_ok(y, TAXA)):
        assert ok, msg


def test_emenda_sem_cruzamento_falha():
    """Prova que o teste de emenda distingue: o mesmo trecho sem o cruzamento estala e muda de volume."""
    y, _, _ = musica.laco(crescendo(), TAXA, BPM, cruzar=False)
    assert not salto_ok(y)[0]
    assert not rms_ok(y, TAXA)[0]


def test_curto_demais_diz_por_que():
    with pytest.raises(ValueError, match="não cabem 32 compassos"):
        musica.laco(crescendo()[: TAXA * 10], TAXA, BPM)


def test_gravado_continua_estereo(tmp_path):
    y, _, _ = musica.laco(crescendo(), TAXA, BPM)
    musica.gravar(tmp_path / "laco.ogg", y, TAXA)
    info = sf.info(tmp_path / "laco.ogg")
    assert info.channels == 2
    assert abs(info.frames - len(y)) <= 1


@pytest.mark.parametrize("arquivo", sorted(PASTA.glob("*.ogg")), ids=lambda p: p.name)
def test_laco_do_mod_sem_estalo(arquivo):
    y, _ = sf.read(arquivo, always_2d=True)
    ok, msg = salto_ok(y)
    assert ok, f"{arquivo.name}: {msg}"
