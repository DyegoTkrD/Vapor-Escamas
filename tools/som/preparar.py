"""Prepara um som de banco (CC0) para o mod: corta, mono, 44,1 kHz, tira o silêncio do começo, normaliza, grava .ogg.

    uv run preparar.py <entrada> <saída.ogg> [--inicio s] [--duracao s]

O original fica fora do repositório; só a saída entra (PLAN-0012, Fase 2, passo 4).
"""

import argparse
from pathlib import Path

import numpy as np
import soundfile as sf

from sintese import TAXA, amostras, gravar, normalizar

LIMIAR_INICIO = 0.1  # fração do pico: antes disso é silêncio ou chiado de fundo
QUEDA = 0.02  # s de fade no fim, para o corte no meio do som não estalar


def preparar(x: np.ndarray, taxa: int, inicio: float = 0.0, duracao: float | None = None) -> np.ndarray:
    if x.ndim == 2:
        x = x.mean(axis=1)
    if taxa != TAXA:
        # shortcut: interpolação linear, sem filtro anti-aliasing; trocar por resample de verdade se entrar original acima de 44,1 kHz
        x = np.interp(np.arange(round(len(x) * TAXA / taxa)) * taxa / TAXA, np.arange(len(x)), x)
    x = x[amostras(inicio):]
    if duracao is not None:
        x = x[: amostras(duracao)]
    acima = np.flatnonzero(np.abs(x) >= LIMIAR_INICIO * np.max(np.abs(x)))
    if not len(acima):
        raise ValueError("trecho sem som")
    x = x[acima[0]:]
    q = min(amostras(QUEDA), len(x))
    x = x.copy()
    x[len(x) - q:] *= np.linspace(1, 0, q)
    return normalizar(x)


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("entrada", type=Path)
    p.add_argument("saida", type=Path)
    p.add_argument("--inicio", type=float, default=0.0, help="segundos")
    p.add_argument("--duracao", type=float, default=None, help="segundos (o arquivo final cabe nisso)")
    a = p.parse_args()
    x, taxa = sf.read(a.entrada)
    y = preparar(x, taxa, a.inicio, a.duracao)
    gravar(a.saida, y)
    print(f"{a.saida}: {len(y) / TAXA:.2f} s")


if __name__ == "__main__":
    main()
