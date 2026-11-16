"""Corta uma música gerada num laço sem emenda audível, em compassos inteiros, e grava .ogg Vorbis estéreo (PLAN-0019).

    uv run musica.py <entrada.wav> --bpm 132 [--compassos 32] --saida <laco.ogg>

Começo e fim de uma geração são introdução e final; o laço sai do meio. Procura, entre o 8º compasso e o último que
ainda caiba, o início cujo trecho de N compassos termina mais parecido com o começo (RMS e espectro de um tempo), e
cruza no começo o tempo que viria depois do fim: a volta do laço passa a ser a continuação natural da música.
Estéreo de propósito: a música não é posicional (o jogo só exige mono para som posicionado).
"""

import argparse
from pathlib import Path

import numpy as np
import soundfile as sf

PRIMEIRO_COMPASSO = 8  # pula a introdução
TEMPOS = 4  # 4/4


def compasso(bpm: float, taxa: int) -> float:
    """Amostras por compasso (fracionário: o laço arredonda uma vez, no total)."""
    return TEMPOS * 60 / bpm * taxa


def pontuacao(x: np.ndarray, inicio: int, fim: int, janela: int) -> float:
    """Quão diferente o que viria depois do fim é do começo do laço: 0 é igual. Diferença relativa de RMS + distância
    de cosseno entre os espectros de magnitude, numa janela de um tempo."""
    a, b = x[inicio : inicio + janela].mean(axis=1), x[fim : fim + janela].mean(axis=1)
    ra, rb = np.sqrt(np.mean(a**2)), np.sqrt(np.mean(b**2))
    fa, fb = np.abs(np.fft.rfft(a)), np.abs(np.fft.rfft(b))
    cosseno = float(fa @ fb / (np.linalg.norm(fa) * np.linalg.norm(fb) + 1e-12))
    return float(abs(ra - rb) / (max(ra, rb) + 1e-12) + (1 - cosseno))


def laco(x: np.ndarray, taxa: int, bpm: float, compassos: int = 32, cruzar: bool = True) -> tuple[np.ndarray, int, float]:
    """O laço (amostras × canais), o compasso de início e a pontuação da emenda. ``cruzar=False`` só para o teste
    provar que a emenda sem cruzamento falha."""
    if x.ndim == 1:
        x = x[:, None]
    passo = compasso(bpm, taxa)
    tamanho = round(compassos * passo)
    janela = round(passo / TEMPOS)  # um tempo
    candidatos = [c for c in range(PRIMEIRO_COMPASSO, int(len(x) / passo)) if round(c * passo) + tamanho + janela <= len(x)]
    if not candidatos:
        raise ValueError(f"{len(x) / taxa:.1f} s não cabem {compassos} compassos a {bpm} BPM depois do {PRIMEIRO_COMPASSO}º")
    notas = {c: pontuacao(x, round(c * passo), round(c * passo) + tamanho, janela) for c in candidatos}
    melhor = min(notas, key=notas.get)
    inicio = round(melhor * passo)
    saida = x[inicio : inicio + tamanho].copy()
    if cruzar:
        t = np.linspace(0, np.pi / 2, janela)[:, None]
        # potência constante: o começo entra em seno, a continuação do fim sai em cosseno
        saida[:janela] = saida[:janela] * np.sin(t) + x[inicio + tamanho : inicio + tamanho + janela] * np.cos(t)
    return saida, melhor, notas[melhor]


def gravar(caminho: Path, x: np.ndarray, taxa: int) -> None:
    x = np.clip(x, -1, 1).astype(np.float32)
    # em blocos: a libsndfile 1.2.2 cai com falha de segmentação gravando ~1 min de Vorbis numa chamada só
    with sf.SoundFile(caminho, "w", taxa, x.shape[1], format="OGG", subtype="VORBIS") as f:
        for i in range(0, len(x), taxa):
            f.write(x[i : i + taxa])


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    p.add_argument("entrada", type=Path)
    p.add_argument("--bpm", type=float, required=True)
    p.add_argument("--compassos", type=int, default=32)
    p.add_argument("--saida", type=Path, required=True)
    a = p.parse_args()
    x, taxa = sf.read(a.entrada, always_2d=True)
    y, c, nota = laco(x, taxa, a.bpm, a.compassos)
    a.saida.parent.mkdir(parents=True, exist_ok=True)
    gravar(a.saida, y, taxa)
    print(f"{a.entrada.name}: compasso {c}, {len(y) / taxa:.2f} s, pontuação da emenda {nota:.4f} -> {a.saida}")


if __name__ == "__main__":
    main()
