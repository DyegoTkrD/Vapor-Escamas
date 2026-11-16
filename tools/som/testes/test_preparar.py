"""preparar.py com áudio sintético: estéreo e outra taxa viram mono 44,1 kHz, sem silêncio no começo, cabe na duração."""

import numpy as np
import soundfile as sf

from preparar import preparar
from sintese import TAXA, tom


def test_estereo_48k_com_silencio_vira_mono_44k_sem_silencio_e_cabe():
    taxa = 48_000
    silencio = np.zeros(int(0.3 * taxa))
    som = np.sin(2 * np.pi * 220 * np.arange(taxa) / taxa) * 0.3
    x = np.stack([np.concatenate([silencio, som])] * 2, axis=1)

    y = preparar(x, taxa, inicio=0.1, duracao=0.8)

    assert y.ndim == 1
    assert len(y) <= round(0.8 * TAXA)
    assert len(y) >= round(0.55 * TAXA)  # só o silêncio (0,2 s depois do início) saiu
    assert np.sqrt(np.mean(y[: int(0.02 * TAXA)] ** 2)) > 0.02
    assert np.isclose(np.max(np.abs(y)), 0.89)


def test_grava_ogg_mono(tmp_path):
    from sintese import gravar

    gravar(tmp_path / "a.ogg", preparar(tom(0.5, 440), TAXA))
    assert sf.info(tmp_path / "a.ogg").channels == 1
