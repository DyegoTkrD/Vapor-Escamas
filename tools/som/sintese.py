"""Blocos de síntese: ruído filtrado, envelope, tom com vibrato, mistura. Tudo em numpy, mono, 44,1 kHz.

Nada aqui sorteia sem o ``rng`` que quem chama passa: mesma semente, mesmas amostras.
"""

from pathlib import Path

import numpy as np
import soundfile as sf

TAXA = 44_100


def amostras(segundos: float) -> int:
    return int(round(segundos * TAXA))


def tempo(segundos: float) -> np.ndarray:
    return np.arange(amostras(segundos)) / TAXA


def ruido(segundos: float, rng: np.random.Generator) -> np.ndarray:
    return rng.standard_normal(amostras(segundos))


def banda(x: np.ndarray, baixo: float, alto: float) -> np.ndarray:
    """Passa-banda por máscara na FFT, com rampa de 1/4 de oitava nas bordas para não soar metálico."""
    espectro = np.fft.rfft(x)
    f = np.fft.rfftfreq(len(x), 1 / TAXA)
    ganho = np.clip((np.log2(np.maximum(f, 1) / baixo)) * 4 + 1, 0, 1) * np.clip((np.log2(alto / np.maximum(f, 1))) * 4 + 1, 0, 1)
    return np.fft.irfft(espectro * ganho, len(x))


def banda_movel(x: np.ndarray, centros: np.ndarray, largura_oitavas: float = 1.0, blocos: int = 32) -> np.ndarray:
    """Passa-banda cujo centro anda com o tempo (``centros`` em Hz, uma por amostra), em blocos com sobreposição."""
    saida = np.zeros_like(x)
    pesos = np.zeros_like(x)
    tam = len(x) // blocos * 2
    janela = np.hanning(tam)
    for i in range(0, len(x) - tam // 2, tam // 2):
        trecho = x[i:i + tam]
        c = centros[min(i + tam // 2, len(x) - 1)]
        meia = 2 ** (largura_oitavas / 2)
        filtrado = banda(trecho, c / meia, c * meia)
        n = len(trecho)
        saida[i:i + n] += filtrado * janela[:n]
        pesos[i:i + n] += janela[:n]
    return saida / np.maximum(pesos, 1e-3)


def envelope(segundos: float, ataque: float, queda: float, sustento: float = 1.0) -> np.ndarray:
    """Sobe linear em ``ataque`` s, fica em ``sustento`` e cai linear nos últimos ``queda`` s."""
    n = amostras(segundos)
    e = np.full(n, sustento)
    na, nq = amostras(ataque), amostras(queda)
    if na:
        e[:na] = np.linspace(0, sustento, na, endpoint=False) + sustento / na  # a primeira amostra já soa
    if nq:
        e[n - nq:] *= np.linspace(1, 0, nq)
    return e


def decaimento(segundos: float, meia_vida: float) -> np.ndarray:
    return 0.5 ** (tempo(segundos) / meia_vida)


def tom(segundos: float, freq, vibrato_hz: float = 0.0, vibrato_semitons: float = 0.0, harmonicos=(1.0,)) -> np.ndarray:
    """Seno (com harmônicos de pesos dados) de frequência constante ou uma por amostra, com vibrato."""
    t = tempo(segundos)
    f = np.broadcast_to(np.asarray(freq, dtype=float), t.shape)
    if vibrato_hz:
        f = f * 2 ** (vibrato_semitons / 12 * np.sin(2 * np.pi * vibrato_hz * t))
    fase = 2 * np.pi * np.cumsum(f) / TAXA
    return sum(p * np.sin(fase * (k + 1)) for k, p in enumerate(harmonicos))


def estalos(segundos: float, quantos: int, rng: np.random.Generator, meia_vida: float = 0.004, primeiro_em: float = 0.0) -> np.ndarray:
    """Estalos curtos (ruído com queda rápida) em tempos sorteados; o primeiro em ``primeiro_em``."""
    n = amostras(segundos)
    x = np.zeros(n)
    duracao = amostras(meia_vida * 8)
    inicios = np.concatenate([[amostras(primeiro_em)], rng.integers(0, max(n - duracao, 1), quantos - 1)])
    for i in inicios:
        trecho = rng.standard_normal(duracao) * 0.5 ** (np.arange(duracao) / TAXA / meia_vida) * rng.uniform(0.4, 1.0)
        fim = min(i + duracao, n)
        x[i:fim] += trecho[:fim - i]
    return x


def misturar(*partes) -> np.ndarray:
    n = max(len(p) for p in partes)
    x = np.zeros(n)
    for p in partes:
        x[:len(p)] += p
    return x


def normalizar(x: np.ndarray, pico: float = 0.89) -> np.ndarray:
    return x * (pico / max(np.max(np.abs(x)), 1e-9))


def gravar(caminho: Path, x: np.ndarray) -> None:
    caminho.parent.mkdir(parents=True, exist_ok=True)
    sf.write(caminho, np.clip(x, -1, 1).astype(np.float32), TAXA, format="OGG", subtype="VORBIS")
