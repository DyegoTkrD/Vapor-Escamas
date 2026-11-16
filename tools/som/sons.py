"""Os sons do Vapor & Escama feitos por script (PLAN-0012). Uma função por evento; o nome do arquivo é o do evento
com ``/`` no lugar do ponto, como o ``sounds.json`` cita.

    uv run sons.py ../../src/main/resources/assets/vaporescama/sounds

Imita de ouvido o caráter do som do jogo base (o chiado do fogo apagando, o estalo da fornalha); nenhum arquivo do jogo
base entra aqui. O ajuste fino é do Dyego, som por som.
"""

import sys
import zlib
from pathlib import Path

import numpy as np

from sintese import (TAXA, banda, banda_movel, decaimento, envelope, estalos, gravar, misturar, normalizar,
                     ruido, tempo, tom)


def jato(rng):
    """Assobio de vapor: tom agudo que sobe meio tom, com vibrato, sobre chiado. 1,2 s (o aviso tem 1,5)."""
    d = 1.2
    subida = 1500 * 2 ** (np.minimum(tempo(d) / 0.6, 1) * 0.5 / 12)
    apito = tom(d, subida, vibrato_hz=6, vibrato_semitons=0.15, harmonicos=(1.0, 0.25, 0.08))
    chiado = banda(ruido(d, rng), 2500, 9000)
    return normalizar(misturar(0.5 * apito, 0.35 * normalizar(chiado)) * envelope(d, 0.008, 0.2))


def superaquecimento(rng):
    """Caldeira chiando e subindo: chiado que sobe de grave a agudo e cresce, ronco embaixo, bolhas. 1,9 s (o aviso tem 2,0)."""
    d = 1.9
    t = tempo(d)
    centros = 350 * 2 ** (t / d * 2.8)
    chiado = banda_movel(ruido(d, rng), centros, largura_oitavas=1.2)
    ronco = banda(ruido(d, rng), 50, 160) * (1 + 0.4 * np.sin(2 * np.pi * 7 * t))
    bolhas = banda(estalos(d, 40, rng, meia_vida=0.006), 200, 1200)
    crescer = 0.35 + 0.65 * (t / d) ** 1.5
    x = misturar(normalizar(chiado), 0.6 * normalizar(ronco), 0.4 * normalizar(bolhas)) * crescer
    return normalizar(x * envelope(d, 0.005, 0.06))


def caldeira(rng):
    """Fogo na fornalha da caldeira: estalos secos sobre um sopro grave. 0,7 s."""
    d = 0.7
    sopro = banda(ruido(d, rng), 90, 500) * envelope(d, 0.01, 0.3)
    crepitar = banda(estalos(d, 7, rng, meia_vida=0.003), 800, 6000)
    return normalizar(misturar(0.5 * normalizar(sopro), normalizar(crepitar)))


def triturador(rng):
    """Moagem: ruído médio batendo nos dentes da engrenagem (22 Hz) e um rangido de metal. 0,8 s."""
    d = 0.8
    t = tempo(d)
    dentes = 0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 22 * t))
    moer = banda(ruido(d, rng), 300, 3000) * dentes
    rangido = tom(d, 210 + 15 * np.sin(2 * np.pi * 1.3 * t), harmonicos=(1.0, 0.5, 0.35, 0.2))
    return normalizar(misturar(normalizar(moer), 0.25 * normalizar(rangido)) * envelope(d, 0.006, 0.25))


def conversor(rng):
    """Zumbido elétrico: 120 Hz cheio de harmônicos, um chiado fino e um estalo. 1,0 s."""
    d = 1.0
    zumbido = tom(d, 120, vibrato_hz=0.7, vibrato_semitons=0.05, harmonicos=(1.0, 0.6, 0.45, 0.3, 0.2, 0.12))
    chiado = banda(ruido(d, rng), 4000, 10000)
    faisca = banda(estalos(d, 2, rng, meia_vida=0.002, primeiro_em=0.45), 2000, 9000)
    return normalizar(misturar(normalizar(zumbido), 0.12 * normalizar(chiado), 0.5 * normalizar(faisca)) * envelope(d, 0.01, 0.3))


def valvula(rng):
    """Válvula de alívio: sopro agudo de vapor com um apito curto no começo. 0,8 s."""
    d = 0.8
    sopro = banda(ruido(d, rng), 2500, 11000) * envelope(d, 0.004, 0.45)
    apito = tom(d, 2700, vibrato_hz=9, vibrato_semitons=0.2) * decaimento(d, 0.08)
    return normalizar(misturar(normalizar(sopro), 0.4 * apito))


def quebra_parte(rng):
    """Parte que se parte: estalo largo, baque grave e lascas caindo. 0,6 s."""
    d = 0.6
    estalo = banda(ruido(d, rng), 400, 8000) * decaimento(d, 0.02)
    baque = tom(d, 75 * 2 ** (-tempo(d) / 0.4)) * decaimento(d, 0.07)
    lascas = banda(estalos(d, 9, rng, meia_vida=0.003, primeiro_em=0.08), 1500, 7000) * decaimento(d, 0.2)
    return normalizar(misturar(normalizar(estalo), 0.8 * normalizar(baque), 0.5 * normalizar(lascas)))


SONS = {
    "caldrax/aviso/jato": jato,
    "caldrax/aviso/superaquecimento": superaquecimento,
    "maquina/caldeira": caldeira,
    "maquina/triturador": triturador,
    "maquina/conversor": conversor,
    "maquina/valvula": valvula,
    "combate/quebra_parte": quebra_parte,
}


def gerar(nome: str) -> np.ndarray:
    """As amostras do som; a semente sai do nome, então trocar a ordem de ``SONS`` não muda nenhum som."""
    return SONS[nome](np.random.default_rng(zlib.crc32(nome.encode())))


def main(destino: str) -> None:
    for nome in SONS:
        x = gerar(nome)
        gravar(Path(destino) / f"{nome}.ogg", x)
        print(f"{nome}.ogg  {len(x) / TAXA:.2f} s")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("uso: uv run sons.py <pasta sounds do mod>")
    main(sys.argv[1])
