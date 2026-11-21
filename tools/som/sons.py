"""Os sons do Vapor & Escama feitos por script (PLAN-0012; mobs e covil no PLAN-0016). Uma função por evento; o nome do arquivo é o do evento
com ``/`` no lugar do ponto, como o ``sounds.json`` cita.

    uv run sons.py ../../src/main/resources/assets/vaporescama/sounds

Imita de ouvido o caráter do som do jogo base (o chiado do fogo apagando, o estalo da fornalha); nenhum arquivo do jogo
base entra aqui. O ajuste fino é do Dyego, som por som. Ele prefere grave e mecânico ("chiado" é energia em 300 a
3000 Hz contínua): o ``main`` imprime a fração da energia acima de 1,5 kHz de cada som.
"""

import sys
import zlib
from pathlib import Path

import numpy as np
import soundfile as sf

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
    """Pedra esmagada: três batidas graves do pilão, cascalho estalando baixo e um ronco de engrenagem pesada. 0,8 s.
    Nada acima de ~1,5 kHz: a versão de chiado médio (300–3000 Hz) soou áspera ao Dyego (2026-11-16)."""
    d = 0.8
    t = tempo(d)
    pilao = sum((t >= inicio) * 0.5 ** (np.clip(t - inicio, 0, None) / 0.035) for inicio in (0.0, 0.27, 0.54))
    batida = banda(ruido(d, rng), 50, 350) * pilao + 0.6 * tom(d, 62) * pilao
    cascalho = banda(estalos(d, 18, rng, meia_vida=0.005), 150, 1400)
    ronco = banda(ruido(d, rng), 40, 160) * (1 + 0.3 * np.sin(2 * np.pi * 9 * t))
    x = misturar(normalizar(batida), 0.35 * normalizar(cascalho), 0.3 * normalizar(ronco))
    return normalizar(x * envelope(d, 0.004, 0.2))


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


# ------------------------------------------------------------ mobs e covil (PLAN-0016)
# Paleta do plano: os dois avisos do mesmo mob diferem em textura; nenhum aviso de mob tem apito tonal nem rosnado
# vocal (são do Caldrax); grave por padrão, alto só no estalo e no clique, curto; todo aviso cresce até o fim.

INVESTIDA = Path(__file__).resolve().parents[2] / "src/main/resources/assets/vaporescama/sounds/caldrax/aviso/investida.ogg"


def batidas(d: float, inicios, meia_vida: float) -> np.ndarray:
    """Envelope de impactos: sobe na hora e cai pela meia-vida, em cada tempo de ``inicios`` (s)."""
    t = tempo(d)
    return sum((t >= i) * 0.5 ** (np.clip(t - i, 0, None) / meia_vida) for i in inicios)


def impacto(d: float, inicios, meia_vida: float, baixo: float, alto: float, rng) -> np.ndarray:
    """Ruído cortado pelas batidas e filtrado depois: o ataque seco não espalha energia fora da banda."""
    return banda(ruido(d, rng) * batidas(d, inicios, meia_vida), baixo, alto)


def metal(d: float, inicio: float, base: float, meia_vida: float, parciais=(1.0, 2.31, 3.76)) -> np.ndarray:
    """Chapa batida: parciais inarmônicas que somem rápido (as altas mais rápido)."""
    t = tempo(d)
    dt = np.clip(t - inicio, 0, None)
    return (t >= inicio) * sum(np.sin(2 * np.pi * base * k * dt) * 0.5 ** (dt / (meia_vida / k)) / k for k in parciais)


def crescendo(d: float, potencia: float = 1.5) -> np.ndarray:
    """De 0,35 a 1 até o fim: o aviso cresce e o começo não é silêncio (o teste exige som nos primeiros 20 ms)."""
    return 0.35 + 0.65 * (tempo(d) / d) ** potencia


def acelerando(primeiro: float, fator: float, ate: float) -> list[float]:
    """Tempos de cliques cujo intervalo encolhe por ``fator`` a cada um (até 15 ms), a partir de 0, até ``ate`` s."""
    tempos, t, passo = [], 0.0, primeiro
    while t < ate:
        tempos.append(t)
        t += passo
        passo = max(passo * fator, 0.015)  # piso: a série geométrica pode não chegar a ``ate``
    return tempos


# --- soldado autômato: metal, mola e caldeira

def soldado_aviso_estocada(rng):
    """Catraca de mola se armando: cliques metálicos que aceleram, trava grave no fim. 0,62 s (o aviso tem 0,70)."""
    d = 0.62
    tempos = acelerando(0.11, 0.78, 0.5)
    clique = impacto(d, tempos, 0.004, 700, 2600, rng)
    corpo = impacto(d, tempos, 0.012, 120, 600, rng)
    trava = impacto(d, [0.53], 0.03, 60, 400, rng) + 0.6 * metal(d, 0.53, 190, 0.05)
    x = misturar(0.45 * normalizar(clique), normalizar(corpo), 1.2 * normalizar(trava)) * crescendo(d)
    return normalizar(x * envelope(d, 0.002, 0.04))


def soldado_aviso_pistao(rng):
    """Pressão grave subindo na caldeira do peito e baque de trava, sem chiado agudo. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    t = tempo(d)
    pressao = banda_movel(ruido(d, rng), 80 * 2 ** (t / d * 1.6), largura_oitavas=1.0)
    ronco = tom(d, 48 * 2 ** (t / d * 0.9), harmonicos=(1.0, 0.5, 0.25))
    trava = impacto(d, [0.72], 0.025, 50, 350, rng)
    x = misturar(normalizar(pressao), 0.7 * normalizar(ronco)) * crescendo(d, 2.0) + 1.1 * normalizar(trava)
    return normalizar(x * envelope(d, 0.004, 0.05))


def soldado_golpe_estocada(rng):
    """Baioneta que entra: estalo seco de metal e um tranco grave. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(impacto(d, [0.0], 0.025, 90, 700, rng)), 0.5 * normalizar(metal(d, 0.0, 420, 0.04)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def soldado_golpe_pistao(rng):
    """Pistão que dispara: baque pesado e um jato curto de vapor, grave. 0,38 s."""
    d = 0.38
    baque = impacto(d, [0.0], 0.05, 40, 280, rng) + 0.5 * tom(d, 55) * decaimento(d, 0.06)
    jato = banda(ruido(d, rng), 250, 1300) * decaimento(d, 0.08)
    return normalizar(misturar(normalizar(baque), 0.45 * normalizar(jato)) * envelope(d, 0.002, 0.1))


def soldado_ambiente(rng):
    """Parado: engrenagem tiquetaqueando e o sopro grave da caldeira. 0,9 s."""
    d = 0.9
    t = tempo(d)
    sopro = banda(ruido(d, rng), 70, 380) * (0.6 + 0.4 * np.sin(2 * np.pi * 1.4 * t))
    tique = impacto(d, [0.0, 0.22, 0.44, 0.66], 0.006, 300, 1400, rng)
    return normalizar(misturar(normalizar(sopro), 0.55 * normalizar(tique)) * envelope(d, 0.01, 0.2))


def soldado_dano(rng):
    """Chapa do peito batida: clangor grave e baque. 0,35 s."""
    d = 0.35
    x = misturar(normalizar(metal(d, 0.0, 230, 0.09)), 0.8 * normalizar(impacto(d, [0.0], 0.03, 60, 500, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def soldado_morte(rng):
    """O mecanismo parando: engrenagem que desacelera, vapor escapando e o tombo. 1,2 s."""
    d = 1.2
    t = tempo(d)
    tempos = [0.0]
    while tempos[-1] < 0.75:
        tempos.append(tempos[-1] + 0.05 * 1.35 ** len(tempos))
    engrenagem = impacto(d, tempos, 0.008, 250, 1300, rng)
    vapor = banda(ruido(d, rng), 200, 1200) * decaimento(d, 0.3)
    tombo = impacto(d, [0.95], 0.06, 40, 300, rng) + 0.5 * metal(d, 0.95, 160, 0.12)
    ronco = tom(d, 70 * 2 ** (-t / 0.5)) * decaimento(d, 0.35)
    x = misturar(0.6 * normalizar(engrenagem), 0.5 * normalizar(vapor), normalizar(tombo), 0.5 * normalizar(ronco))
    return normalizar(x * envelope(d, 0.003, 0.15))


# --- besouro couraçado: quitina, patas e carapaça

def besouro_aviso_investida(rng):
    """Raspagem grave de patas e carapaça erguendo, que cresce. 0,62 s (o aviso tem 0,70)."""
    d = 0.62
    t = tempo(d)
    raspa = banda(ruido(d, rng), 90, 650) * (0.55 + 0.45 * np.sign(np.sin(2 * np.pi * 23 * t)))
    raspa = banda(raspa, 70, 900)
    passos = impacto(d, acelerando(0.12, 0.85, 0.55), 0.01, 100, 500, rng)
    x = misturar(normalizar(raspa), 0.6 * normalizar(passos)) * crescendo(d, 1.3)
    return normalizar(x * envelope(d, 0.003, 0.04))


def besouro_aviso_mordida(rng):
    """Mandíbulas estalando rápido: trem de estalos secos de quitina, cada vez mais juntos. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    tempos = acelerando(0.06, 0.9, 0.5)
    estalo = impacto(d, tempos, 0.003, 900, 3200, rng)
    corpo = impacto(d, tempos, 0.008, 180, 700, rng)
    x = misturar(0.6 * normalizar(estalo), normalizar(corpo)) * crescendo(d)
    return normalizar(x * envelope(d, 0.002, 0.03))


def besouro_golpe_investida(rng):
    """Carapaça que bate: baque pesado com um estalo de quitina. 0,35 s."""
    d = 0.35
    x = misturar(normalizar(impacto(d, [0.0], 0.06, 40, 300, rng)), 0.4 * normalizar(impacto(d, [0.01], 0.006, 600, 2500, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def besouro_golpe_mordida(rng):
    """Mandíbula que fecha: dois estalos secos e um baque curto. 0,25 s."""
    d = 0.25
    x = misturar(0.6 * normalizar(impacto(d, [0.0, 0.05], 0.004, 700, 2800, rng)), normalizar(impacto(d, [0.0, 0.05], 0.015, 120, 600, rng)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def besouro_ambiente(rng):
    """Parado: estalos esparsos de quitina, baixos. 0,8 s."""
    d = 0.8
    x = misturar(0.5 * normalizar(impacto(d, [0.0, 0.31, 0.37, 0.62], 0.004, 600, 2400, rng)),
                 normalizar(impacto(d, [0.0, 0.31, 0.37, 0.62], 0.012, 150, 600, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def besouro_dano(rng):
    """Casca batida: estalo de quitina e baque. 0,30 s."""
    d = 0.30
    x = misturar(0.5 * normalizar(impacto(d, [0.0], 0.008, 500, 2500, rng)), normalizar(impacto(d, [0.0], 0.035, 70, 500, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def besouro_morte(rng):
    """A casca rachando em vários estalos e o corpo caindo. 0,9 s."""
    d = 0.9
    racha = [0.0, 0.07, 0.11, 0.2, 0.26, 0.38]
    x = misturar(0.5 * normalizar(impacto(d, racha, 0.006, 500, 2500, rng)), 0.8 * normalizar(impacto(d, racha, 0.02, 120, 700, rng)),
                 normalizar(impacto(d, [0.6], 0.07, 40, 260, rng)))
    return normalizar(x * envelope(d, 0.002, 0.12))


# --- cão de caça mecânico: mola, motor e fole curto

def cao_aviso_mordida(rng):
    """Dois cliques de mandíbula de mola, metálicos, o segundo mais forte. 0,50 s (o aviso tem 0,60)."""
    d = 0.50
    clique = impacto(d, [0.0, 0.36], 0.005, 400, 1800, rng) * crescendo(d, 1.0)
    mola = 0.4 * metal(d, 0.0, 520, 0.05) + 0.9 * metal(d, 0.36, 470, 0.07)
    corpo = impacto(d, [0.0, 0.36], 0.02, 90, 450, rng) * crescendo(d, 1.0)
    x = misturar(normalizar(clique), 0.5 * normalizar(mola), normalizar(corpo))
    return normalizar(x * envelope(d, 0.002, 0.04))


def cao_aviso_bote(rng):
    """Motor acelerando, grave, com modulação; mecânico, sem voz. 0,72 s (o aviso tem 0,80)."""
    d = 0.72
    t = tempo(d)
    rotacao = 32 * 2 ** (t / d * 1.4)
    motor = tom(d, rotacao, harmonicos=(1.0, 0.7, 0.5, 0.35, 0.2))
    explosoes = 0.6 + 0.4 * np.sin(2 * np.pi * np.cumsum(rotacao / 2) / TAXA)  # um tranco a cada duas voltas
    ronco = banda(ruido(d, rng), 60, 400)
    x = misturar(normalizar(banda(motor * explosoes, 25, 900)), 0.35 * normalizar(ronco)) * crescendo(d, 1.2)
    return normalizar(x * envelope(d, 0.004, 0.04))


def cao_golpe_mordida(rng):
    """Mandíbula de mola que fecha: estalo metálico curto. 0,22 s."""
    d = 0.22
    x = misturar(normalizar(impacto(d, [0.0], 0.012, 120, 900, rng)), 0.5 * normalizar(metal(d, 0.0, 610, 0.03)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def cao_golpe_bote(rng):
    """O bote: deslocamento de ar grave e o tranco do corpo de metal. 0,35 s."""
    d = 0.35
    ar = banda(ruido(d, rng), 80, 600) * decaimento(d, 0.07)
    tranco = impacto(d, [0.05], 0.04, 50, 350, rng) + 0.4 * metal(d, 0.05, 300, 0.06)
    return normalizar(misturar(0.7 * normalizar(ar), normalizar(tranco)) * envelope(d, 0.002, 0.08))


def cao_ambiente(rng):
    """Parado: duas baforadas curtas de fole e o tique da mola. 0,7 s."""
    d = 0.7
    t = tempo(d)
    fole = banda(ruido(d, rng), 120, 700) * (np.sin(np.pi * np.clip(t / 0.25, 0, 1)) + np.sin(np.pi * np.clip((t - 0.32) / 0.25, 0, 1)))
    tique = impacto(d, [0.0, 0.6], 0.005, 400, 1500, rng)
    x = misturar(normalizar(fole), 0.4 * normalizar(tique))
    return normalizar(x * envelope(d, 0.003, 0.08))


def cao_dano(rng):
    """Chapa leve batida: clangor mais alto que o do soldado, curto. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(metal(d, 0.0, 380, 0.06)), normalizar(impacto(d, [0.0], 0.02, 80, 600, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def cao_morte(rng):
    """O motor morrendo: rotação que cai até parar e a mola soltando. 1,0 s."""
    d = 1.0
    t = tempo(d)
    rotacao = 70 * 2 ** (-t / 0.35)
    motor = banda(tom(d, rotacao, harmonicos=(1.0, 0.6, 0.4, 0.25)), 15, 900) * decaimento(d, 0.4)
    mola = impacto(d, [0.55], 0.01, 200, 1200, rng) + 0.5 * metal(d, 0.55, 350, 0.1)
    queda = impacto(d, [0.7], 0.05, 40, 300, rng)
    x = misturar(normalizar(motor), 0.6 * normalizar(mola), 0.9 * normalizar(queda))
    return normalizar(x * envelope(d, 0.003, 0.1))


# --- lagarto de fuligem: o único bicho; sibilo abafado, nada acima de ~2 kHz

def lagarto_aviso_mordida(rng):
    """Sibilo curto e abafado (abaixo de ~1,4 kHz: chiado médio é o que o Dyego recusa) que cresce. 0,50 s (o aviso tem 0,60)."""
    d = 0.50
    sibilo = banda(ruido(d, rng), 250, 1400)
    x = sibilo * crescendo(d, 1.2)
    return normalizar(x * envelope(d, 0.01, 0.04))


def lagarto_golpe_mordida(rng):
    """Mordida pequena: estalo curto e grave. 0,20 s."""
    d = 0.20
    return normalizar(impacto(d, [0.0], 0.015, 150, 1100, rng) * envelope(d, 0.002, 0.05))


def lagarto_ambiente(rng):
    """Parado: sibilo baixo e trêmulo (a língua), mais grave que o do aviso. 0,6 s."""
    d = 0.6
    t = tempo(d)
    x = banda(ruido(d, rng), 150, 800) * (0.55 + 0.45 * np.sin(2 * np.pi * 11 * t))
    return normalizar(x * envelope(d, 0.02, 0.2))


def lagarto_dano(rng):
    """Golpe no lagarto: sopro curto de susto e um baque. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(banda(ruido(d, rng), 300, 1500) * decaimento(d, 0.05)), 0.8 * normalizar(impacto(d, [0.0], 0.03, 70, 400, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def lagarto_morte(rng):
    """O sibilo que se apaga descendo, e o corpo no chão. 0,8 s."""
    d = 0.8
    t = tempo(d)
    sibilo = banda_movel(ruido(d, rng), 1100 * 2 ** (-t / d * 2.2), largura_oitavas=1.0) * decaimento(d, 0.25)
    queda = impacto(d, [0.5], 0.04, 50, 300, rng)
    return normalizar(misturar(normalizar(sibilo), 0.7 * normalizar(queda)) * envelope(d, 0.005, 0.1))


# --- ave de fole: couro, ar e madeira

def ave_aviso_rajada(rng):
    """Fole puxando ar fundo: sopro de entrada que sobe e cresce, sem tom. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    t = tempo(d)
    sopro = banda_movel(ruido(d, rng), 180 * 2 ** (t / d * 1.8), largura_oitavas=1.2)
    rangido = banda(ruido(d, rng), 60, 250)
    x = misturar(normalizar(sopro), 0.35 * normalizar(rangido)) * crescendo(d, 1.8)
    return normalizar(x * envelope(d, 0.006, 0.03))


def ave_golpe_rajada(rng):
    """A rajada: ar quente soltado de uma vez, grave, e o estalo do couro. 0,40 s."""
    d = 0.40
    rajada = banda(ruido(d, rng), 150, 1400) * decaimento(d, 0.09)
    couro = impacto(d, [0.0], 0.03, 60, 400, rng)
    return normalizar(misturar(normalizar(rajada), 0.6 * normalizar(couro)) * envelope(d, 0.002, 0.1))


def ave_ambiente(rng):
    """Parado: o fole respirando devagar, duas vezes. 1,0 s."""
    d = 1.0
    t = tempo(d)
    x = banda(ruido(d, rng), 140, 650) * (0.15 + np.sin(np.pi * t / 0.5) ** 2)
    return normalizar(x * envelope(d, 0.01, 0.1))


def ave_dano(rng):
    """Couro e madeira batidos, e um sopro curto escapando. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(impacto(d, [0.0], 0.025, 80, 600, rng)), 0.6 * normalizar(banda(ruido(d, rng), 250, 1200) * decaimento(d, 0.05)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def ave_morte(rng):
    """O fole murchando: expiração longa que desce, um rangido de madeira e a queda. 1,1 s."""
    d = 1.1
    t = tempo(d)
    expira = banda_movel(ruido(d, rng), 700 * 2 ** (-t / d * 2.0), largura_oitavas=1.2) * decaimento(d, 0.4)
    rangido = banda(tom(d, 90 * 2 ** (-t / 0.8), harmonicos=(1.0, 0.5, 0.3, 0.2)), 50, 700) * decaimento(d, 0.3)
    queda = impacto(d, [0.8], 0.05, 50, 350, rng)
    x = misturar(normalizar(expira), 0.4 * normalizar(rangido), 0.8 * normalizar(queda))
    return normalizar(x * envelope(d, 0.005, 0.12))


# --- Caldrax: dano e morte (pergunta 4 do PLAN-0016)

def caldrax_dano(rng):
    """Caldrax batido: baque grave de chapa grossa e um sopro de vapor da caldeira. 0,45 s."""
    d = 0.45
    x = misturar(normalizar(impacto(d, [0.0], 0.06, 35, 250, rng)), 0.6 * normalizar(metal(d, 0.0, 140, 0.12)),
                 0.35 * normalizar(banda(ruido(d, rng), 300, 1200) * decaimento(d, 0.1)))
    return normalizar(x * envelope(d, 0.002, 0.12))


def caldrax_morte(rng):
    """A caldeira do Caldrax se apagando: ronco que desce, vapor escapando longo e o corpo caindo. 2,0 s."""
    d = 2.0
    t = tempo(d)
    ronco = banda(tom(d, 60 * 2 ** (-t / 0.9), harmonicos=(1.0, 0.6, 0.4)) + 0.5 * ruido(d, rng), 25, 300) * decaimento(d, 0.6)
    vapor = banda_movel(ruido(d, rng), 900 * 2 ** (-t / d * 1.5), largura_oitavas=1.0) * decaimento(d, 0.5)
    queda = impacto(d, [1.2, 1.32], 0.08, 30, 220, rng) + 0.4 * metal(d, 1.2, 110, 0.2)
    x = misturar(normalizar(ronco), 0.5 * normalizar(vapor), normalizar(queda))
    return normalizar(x * envelope(d, 0.004, 0.3))


# --- covil

def covil_isca(rng):
    """A isca chamando pela terra: três pulsos graves do chão e o respiradouro bufando. 1,5 s."""
    d = 1.5
    pulsos = impacto(d, [0.0, 0.45, 0.9], 0.12, 25, 140, rng) + 0.6 * tom(d, 38) * batidas(d, [0.0, 0.45, 0.9], 0.12)
    bufo = banda(ruido(d, rng), 180, 900) * batidas(d, [0.05, 0.5, 0.95], 0.15)
    x = misturar(normalizar(pulsos), 0.4 * normalizar(bufo))
    return normalizar(x * envelope(d, 0.003, 0.3))


def covil_nascer(rng):
    """O Caldrax nasce: o rugido da investida (CC0, já no repositório) 0,75× mais lento sobre uma erupção de vapor
    grave e o ronco da terra. ~2,5 s."""
    d = 2.5
    t = tempo(d)
    rugido, taxa = sf.read(INVESTIDA)
    assert taxa == TAXA
    lento = np.interp(np.arange(0, len(rugido) - 1, 0.75), np.arange(len(rugido)), rugido)  # 0,75×: mais lento e mais grave
    voz = np.zeros_like(t)
    inicio = int(0.35 * TAXA)
    voz[inicio:inicio + len(lento)] = lento[: len(t) - inicio]
    erupcao = banda(ruido(d, rng), 120, 1100) * np.minimum(t / 0.15, 1) * decaimento(d, 0.7)
    terra = banda(ruido(d, rng), 25, 120) * (0.6 + 0.4 * np.sin(2 * np.pi * 5 * t))
    x = misturar(normalizar(voz), 0.55 * normalizar(erupcao), 0.7 * normalizar(terra))
    return normalizar(x * envelope(d, 0.004, 0.4))


# --- Aranha-caldeira (PLAN-0024): quitina, pistões de latão, cabos de aço e a caldeira do abdômen. Cada aviso tem
# textura própria (estalo de patas, raspagem, rangido de carretel, mola comprimindo, apito de pressão); grave por padrão.

def aranha_aviso_estocada(rng):
    """As dianteiras erguendo: dois estalos de quitina e pistões silvando grave que crescem. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    pistao = banda(ruido(d, rng), 120, 700) * crescendo(d, 1.6)
    estalos_ = impacto(d, [0.0, 0.18], 0.02, 300, 1400, rng)
    return normalizar(misturar(normalizar(pistao), 0.7 * normalizar(estalos_)) * envelope(d, 0.003, 0.05))


def aranha_aviso_varrida(rng):
    """O corpo baixando e as pernas abrindo: raspagem de patas no chão, que cresce. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    t = tempo(d)
    raspa = banda_movel(ruido(d, rng), 160 * 2 ** (t / d * 1.2), largura_oitavas=1.0) * (1 + 0.5 * np.sin(2 * np.pi * 11 * t))
    return normalizar(raspa * crescendo(d, 1.3) * envelope(d, 0.004, 0.04))


def aranha_aviso_teia(rng):
    """Carretéis rangendo: catraca metálica que acelera sobre um ronco grave. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    catraca = sum(metal(d, i, 420, 0.02) for i in acelerando(0.09, 0.9, d - 0.05))
    ronco = banda(ruido(d, rng), 40, 180)
    return normalizar(misturar(normalizar(catraca), 0.4 * normalizar(ronco)) * crescendo(d) * envelope(d, 0.003, 0.04))


def aranha_aviso_bote(rng):
    """As traseiras comprimindo: mola de aço que range descendo e um silvo grave de pistão. 1,20 s (o aviso tem 1,30)."""
    d = 1.20
    t = tempo(d)
    mola = banda(tom(d, 180 * 2 ** (-t / d * 1.0), harmonicos=(1.0, 0.5, 0.3)), 60, 900)
    silvo = banda(ruido(d, rng), 150, 800)
    return normalizar(misturar(normalizar(mola), 0.5 * normalizar(silvo)) * crescendo(d, 1.8) * envelope(d, 0.004, 0.04))


def aranha_aviso_sobrepressao(rng):
    """A válvula apitando: apito grave que sobe e treme, com a caldeira roncando por baixo. 1,90 s (o aviso tem 2,00)."""
    d = 1.90
    t = tempo(d)
    apito = tom(d, 520 * 2 ** (t / d * 0.6), vibrato_hz=7, vibrato_semitons=0.3, harmonicos=(1.0, 0.3, 0.1))
    ronco = banda(ruido(d, rng), 35, 160) * (1 + 0.5 * np.sin(2 * np.pi * 6 * t))
    return normalizar(misturar(0.6 * apito, normalizar(ronco)) * crescendo(d, 1.4) * envelope(d, 0.004, 0.05))


def aranha_golpe_estocada(rng):
    """As patas cravando: dois baques secos e graves. 0,30 s."""
    d = 0.30
    return normalizar(impacto(d, [0.0, 0.05], 0.03, 40, 400, rng) * envelope(d, 0.002, 0.08))


def aranha_golpe_varrida(rng):
    """As pernas varrendo: sopro grave de ar e o arrasto no chão. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(banda(ruido(d, rng), 100, 900) * decaimento(d, 0.12)), 0.6 * normalizar(impacto(d, [0.15], 0.05, 40, 300, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def aranha_golpe_teia(rng):
    """O cabo disparado: chicote de aço e o carretel soltando. 0,45 s."""
    d = 0.45
    chicote = metal(d, 0.0, 300, 0.08, parciais=(1.0, 2.7, 4.1))
    carretel = banda(ruido(d, rng), 200, 1200) * decaimento(d, 0.15)
    return normalizar(misturar(normalizar(chicote), 0.6 * normalizar(carretel)) * envelope(d, 0.002, 0.1))


def aranha_golpe_bote(rng):
    """A queda do bote: deslocamento de ar e o baque pesado das oito patas. 0,60 s."""
    d = 0.60
    x = misturar(0.5 * normalizar(banda(ruido(d, rng), 80, 600) * decaimento(d, 0.2)), normalizar(impacto(d, [0.0, 0.04, 0.09], 0.06, 30, 250, rng)))
    return normalizar(x * envelope(d, 0.002, 0.12))


def aranha_golpe_sobrepressao(rng):
    """A descarga: estouro grave de vapor saindo da válvula. 0,80 s."""
    d = 0.80
    estouro = banda(ruido(d, rng), 60, 1200) * decaimento(d, 0.25)
    baque = impacto(d, [0.0], 0.08, 25, 160, rng)
    return normalizar(misturar(normalizar(estouro), 0.8 * normalizar(baque)) * envelope(d, 0.002, 0.15))


def aranha_dano(rng):
    """Golpe na aranha: chapa da caldeira batida e estalo de quitina. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(metal(d, 0.0, 170, 0.1)), 0.7 * normalizar(impacto(d, [0.0], 0.03, 200, 1200, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def aranha_morte(rng):
    """A caldeira apagando: ronco que desce, vapor escapando e as patas cedendo uma a uma. 2,0 s."""
    d = 2.0
    t = tempo(d)
    ronco = banda(tom(d, 70 * 2 ** (-t / 1.0), harmonicos=(1.0, 0.6, 0.3)) + 0.4 * ruido(d, rng), 25, 300) * decaimento(d, 0.7)
    vapor = banda_movel(ruido(d, rng), 800 * 2 ** (-t / d * 1.4), largura_oitavas=1.0) * decaimento(d, 0.6)
    patas = impacto(d, [0.9, 1.05, 1.2, 1.4], 0.04, 50, 500, rng)
    return normalizar(misturar(normalizar(ronco), 0.5 * normalizar(vapor), 0.8 * normalizar(patas)) * envelope(d, 0.004, 0.3))


def aranha_cabo(rng):
    """O cabo prendendo: estalo de aço esticado. 0,35 s."""
    d = 0.35
    return normalizar(misturar(normalizar(metal(d, 0.0, 520, 0.06, parciais=(1.0, 1.8, 3.3))),
                               0.4 * normalizar(impacto(d, [0.0], 0.02, 300, 1400, rng))) * envelope(d, 0.002, 0.08))
# --- Leviatã de rio (PLAN-0034): água, escama pesada, placas de ferro e a bolsa de gás. Avisos legíveis de longe: o
# pescoço erguendo, a cauda saindo da água, a bolsa inflando e chiando, as bolhas correndo até a beira.

def leviata_aviso_bote(rng):
    """O pescoço erguendo da água: água escorrendo e um ronco grave que cresce. 1,00 s (o aviso tem 1,10)."""
    d = 1.00
    agua = banda(ruido(d, rng), 300, 2500) * decaimento(d, 0.5)
    ronco = banda(ruido(d, rng), 30, 160) * crescendo(d, 1.5)
    return normalizar(misturar(0.6 * normalizar(agua), normalizar(ronco)) * envelope(d, 0.004, 0.05))


def leviata_aviso_chicote(rng):
    """A cauda saindo da água: espirro grande e o arrasto grave das placas. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    espirro = banda(ruido(d, rng), 400, 3000) * decaimento(d, 0.25)
    arrasto = banda(ruido(d, rng), 60, 400) * crescendo(d, 1.2)
    return normalizar(misturar(normalizar(espirro), 0.8 * normalizar(arrasto)) * envelope(d, 0.003, 0.05))


def leviata_aviso_jato(rng):
    """A bolsa inflando e a boca abrindo: fole de couro enchendo, com um gorgolejo. 1,20 s (o aviso tem 1,30)."""
    d = 1.20
    t = tempo(d)
    fole = banda_movel(ruido(d, rng), 120 * 2 ** (t / d * 1.5), largura_oitavas=1.0) * crescendo(d, 1.4)
    gorgolejo = banda(ruido(d, rng), 80, 500) * (0.5 + 0.5 * np.sin(2 * np.pi * 9 * t))
    return normalizar(misturar(normalizar(fole), 0.5 * normalizar(gorgolejo)) * envelope(d, 0.004, 0.05))


def leviata_aviso_mergulho(rng):
    """As bolhas correndo: borbulhar grave que acelera e se aproxima. 1,90 s (o aviso tem 2,00)."""
    d = 1.90
    bolhas = sum(metal(d, i, 180 + 40 * (n % 4), 0.03, parciais=(1.0, 1.5)) for n, i in enumerate(acelerando(0.14, 0.94, d - 0.05)))
    agua = banda(ruido(d, rng), 60, 300)
    return normalizar(misturar(normalizar(bolhas), 0.5 * normalizar(agua)) * crescendo(d, 1.2) * envelope(d, 0.004, 0.05))


def leviata_aviso_nuvem_de_gas(rng):
    """A bolsa chiando sem abrir a boca: chiado de gás preso que treme e sobe. 1,40 s (o aviso tem 1,50)."""
    d = 1.40
    t = tempo(d)
    chiado = banda_movel(ruido(d, rng), 500 * 2 ** (t / d * 0.8), largura_oitavas=1.2) * (1 + 0.4 * np.sin(2 * np.pi * 7 * t))
    ronco = banda(ruido(d, rng), 40, 200)
    return normalizar(misturar(normalizar(chiado), 0.5 * normalizar(ronco)) * crescendo(d, 1.3) * envelope(d, 0.004, 0.05))


def leviata_golpe_bote(rng):
    """A cabeça caindo na praia: baque pesado e areia molhada. 0,50 s."""
    d = 0.50
    x = misturar(normalizar(impacto(d, [0.0, 0.05], 0.06, 30, 250, rng)), 0.5 * normalizar(banda(ruido(d, rng), 300, 2000) * decaimento(d, 0.15)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def leviata_golpe_chicote(rng):
    """A cauda varrendo: sopro de ar e água atirada. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(banda(ruido(d, rng), 150, 1200) * decaimento(d, 0.12)), 0.7 * normalizar(banda(ruido(d, rng), 500, 3000) * decaimento(d, 0.2)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def leviata_golpe_jato(rng):
    """O jato de água: jorro grave e contínuo que acaba. 0,50 s."""
    d = 0.50
    return normalizar(banda(ruido(d, rng), 100, 1500) * decaimento(d, 0.35) * envelope(d, 0.002, 0.1))


def leviata_golpe_mergulho(rng):
    """A saída do mergulho: erupção de água e o baque do corpo na beira. 0,50 s."""
    d = 0.50
    x = misturar(normalizar(banda(ruido(d, rng), 200, 2500) * decaimento(d, 0.2)), normalizar(impacto(d, [0.08], 0.07, 25, 200, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def leviata_golpe_nuvem_de_gas(rng):
    """A bolsa soltando o gás: sopro grave que se espalha. 0,30 s."""
    d = 0.30
    return normalizar(banda(ruido(d, rng), 80, 900) * decaimento(d, 0.2) * envelope(d, 0.002, 0.08))


def leviata_dano(rng):
    """Golpe na Leviatã: placa de ferro batida e água espirrando. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(metal(d, 0.0, 140, 0.1)), 0.6 * normalizar(banda(ruido(d, rng), 400, 2500) * decaimento(d, 0.1)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def leviata_morte(rng):
    """A serpente afundando: ronco que desce, a bolsa esvaziando e a água fechando. 2,0 s."""
    d = 2.0
    t = tempo(d)
    ronco = banda(tom(d, 60 * 2 ** (-t / 1.0), harmonicos=(1.0, 0.6, 0.3)) + 0.4 * ruido(d, rng), 25, 300) * decaimento(d, 0.7)
    gas = banda_movel(ruido(d, rng), 600 * 2 ** (-t / d * 1.4), largura_oitavas=1.0) * decaimento(d, 0.6)
    agua = banda(ruido(d, rng), 200, 1500) * decaimento(d, 0.3)
    return normalizar(misturar(normalizar(ronco), 0.5 * normalizar(gas), 0.4 * normalizar(agua)) * envelope(d, 0.004, 0.3))


# --- tier 2 (PLAN-0028). Tecelão de cabos: latão leve, carretel e patas finas

def tecelao_aviso_cabo(rng):
    """Carretel enrolando: catraca de latão que acelera sobre um zumbido grave que sobe. 0,72 s (o aviso tem 0,80)."""
    d = 0.72
    t = tempo(d)
    catraca = impacto(d, acelerando(0.09, 0.86, 0.68), 0.004, 500, 2200, rng)
    carretel = banda(tom(d, 70 * 2 ** (t / d), harmonicos=(1.0, 0.5, 0.3)), 40, 600)
    x = misturar(0.7 * normalizar(catraca), normalizar(carretel)) * crescendo(d, 1.4)
    return normalizar(x * envelope(d, 0.003, 0.04))


def tecelao_golpe_cabo(rng):
    """O cabo que sai: chicotada de ar e o arame vibrando, grave. 0,32 s."""
    d = 0.32
    ar = banda(ruido(d, rng), 200, 1300) * decaimento(d, 0.05)
    arame = metal(d, 0.0, 240, 0.12, parciais=(1.0, 2.0, 3.1))
    return normalizar(misturar(normalizar(ar), 0.7 * normalizar(arame)) * envelope(d, 0.002, 0.08))


def tecelao_aviso_mordida(rng):
    """Presas de latão se abrindo: dois cliques secos e um chiado curto de mola. 0,42 s (o aviso tem 0,50)."""
    d = 0.42
    cliques = impacto(d, [0.0, 0.22], 0.004, 600, 2400, rng)
    corpo = impacto(d, [0.0, 0.22], 0.015, 120, 600, rng)
    x = misturar(0.6 * normalizar(cliques), normalizar(corpo)) * crescendo(d, 1.0)
    return normalizar(x * envelope(d, 0.002, 0.04))


def tecelao_golpe_mordida(rng):
    """Presas que fecham: um estalo metálico curto. 0,20 s."""
    d = 0.20
    x = misturar(normalizar(impacto(d, [0.0], 0.006, 500, 2000, rng)), 0.6 * normalizar(metal(d, 0.0, 620, 0.03)))
    return normalizar(x * envelope(d, 0.002, 0.05))


def tecelao_ambiente(rng):
    """Parado: patas finas tamborilando e o carretel rangendo baixo. 0,7 s."""
    d = 0.7
    patas = impacto(d, [0.0, 0.08, 0.16, 0.41, 0.49], 0.004, 400, 1600, rng)
    range_ = banda(tom(d, 55, harmonicos=(1.0, 0.6, 0.4)), 40, 400) * decaimento(d, 0.3)
    return normalizar(misturar(0.6 * normalizar(patas), normalizar(range_)) * envelope(d, 0.002, 0.1))


def tecelao_dano(rng):
    """Latão fino batido: clangor curto e agudo para um bicho pequeno. 0,28 s."""
    d = 0.28
    x = misturar(0.6 * normalizar(metal(d, 0.0, 410, 0.06)), normalizar(impacto(d, [0.0], 0.02, 100, 700, rng)))
    return normalizar(x * envelope(d, 0.002, 0.07))


def tecelao_morte(rng):
    """O carretel desenrolando solto e as patas caindo uma a uma. 0,9 s."""
    d = 0.9
    t = tempo(d)
    solto = banda(tom(d, 110 * 2 ** (-t / d * 2), harmonicos=(1.0, 0.5, 0.3)), 40, 700) * decaimento(d, 0.35)
    patas = impacto(d, [0.3, 0.42, 0.5, 0.62, 0.7], 0.01, 150, 800, rng)
    return normalizar(misturar(normalizar(solto), 0.8 * normalizar(patas)) * envelope(d, 0.003, 0.12))


# --- Operário de forja: ferro grosso, fornalha e martelo

def operario_aviso_martelada(rng):
    """Fornalha das costas puxando ar (ronco grave que sobe) e o martelo raspando ao subir. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    t = tempo(d)
    ronco = banda_movel(ruido(d, rng), 90 * 2 ** (t / d * 1.5), largura_oitavas=1.0)
    raspa = banda(ruido(d, rng), 150, 900) * (0.4 + 0.6 * (t / d))
    x = misturar(normalizar(ronco), 0.35 * normalizar(raspa)) * crescendo(d, 1.6)
    return normalizar(x * envelope(d, 0.004, 0.03))


def operario_golpe_martelada(rng):
    """O martelo no chão: bigorna grave e baque pesado. 0,45 s."""
    d = 0.45
    x = misturar(0.7 * normalizar(metal(d, 0.0, 140, 0.15)), normalizar(impacto(d, [0.0], 0.07, 35, 260, rng)))
    return normalizar(x * envelope(d, 0.002, 0.12))


def operario_aviso_empurrao(rng):
    """Dobradiça da porta rangendo e pistões do ombro carregando. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    t = tempo(d)
    rangido = banda(tom(d, 75 * 2 ** (t / d * 0.6), harmonicos=(1.0, 0.7, 0.5, 0.3)), 50, 800)
    pistao = impacto(d, [0.0, 0.3], 0.02, 80, 400, rng)
    x = misturar(normalizar(rangido), 0.6 * normalizar(pistao)) * crescendo(d, 1.2)
    return normalizar(x * envelope(d, 0.003, 0.04))


def operario_golpe_empurrao(rng):
    """A porta de ferro batendo de chapa. 0,32 s."""
    d = 0.32
    x = misturar(0.6 * normalizar(metal(d, 0.0, 180, 0.08)), normalizar(impacto(d, [0.0], 0.04, 50, 400, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def operario_ambiente(rng):
    """Parado: a fornalha das costas crepitando baixo e um sopro de fole. 1,0 s."""
    d = 1.0
    t = tempo(d)
    fole = banda(ruido(d, rng), 70, 400) * (0.2 + np.sin(np.pi * t / d) ** 2)
    estalos_ = impacto(d, [0.1, 0.33, 0.5, 0.8], 0.004, 300, 1400, rng)
    return normalizar(misturar(normalizar(fole), 0.4 * normalizar(estalos_)) * envelope(d, 0.01, 0.1))


def operario_dano(rng):
    """Chapa grossa batida: clangor grave e curto. 0,40 s."""
    d = 0.40
    x = misturar(0.6 * normalizar(metal(d, 0.0, 160, 0.1)), normalizar(impacto(d, [0.0], 0.04, 50, 450, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def operario_morte(rng):
    """A fornalha se apagando (sopro que desce) e o corpo de ferro caindo de joelhos e de frente. 1,3 s."""
    d = 1.3
    t = tempo(d)
    sopro = banda_movel(ruido(d, rng), 500 * 2 ** (-t / d * 2.5), largura_oitavas=1.2) * decaimento(d, 0.5)
    queda = impacto(d, [0.3, 0.8], 0.08, 35, 280, rng)
    x = misturar(normalizar(sopro), normalizar(queda), 0.4 * normalizar(metal(d, 0.8, 120, 0.2)))
    return normalizar(x * envelope(d, 0.005, 0.15))


# --- Atirador de rebites: rebitadeira pneumática, chapa fina

def atirador_aviso_tiro(rng):
    """A rebitadeira carregando: pressão grave que sobe com a catraca da mira, e a trava estala no fim. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    t = tempo(d)
    pressao = banda_movel(ruido(d, rng), 120 * 2 ** (t / d * 1.4), largura_oitavas=0.8)
    catraca = impacto(d, acelerando(0.12, 0.9, 0.7), 0.004, 400, 1500, rng)
    trava = impacto(d, [0.72], 0.02, 100, 600, rng) + 0.5 * metal(d, 0.72, 330, 0.06)
    x = misturar(normalizar(pressao), 0.4 * normalizar(catraca), 0.8 * normalizar(trava)) * crescendo(d, 1.3)
    return normalizar(x * envelope(d, 0.004, 0.04))


def atirador_golpe_tiro(rng):
    """O tiro: estampido pneumático seco e grave, com o rebite assobiando curto. 0,35 s."""
    d = 0.35
    x = misturar(normalizar(impacto(d, [0.0], 0.03, 60, 700, rng)), 0.4 * normalizar(banda(ruido(d, rng), 500, 1400) * decaimento(d, 0.04)))
    return normalizar(x * envelope(d, 0.001, 0.08))


def atirador_aviso_coronhada(rng):
    """A rebitadeira virando de lado: engrenagem engatando, dois cliques de ferro. 0,42 s (o aviso tem 0,50)."""
    d = 0.42
    x = misturar(normalizar(impacto(d, [0.0, 0.2], 0.012, 120, 700, rng)), 0.5 * normalizar(metal(d, 0.2, 360, 0.05))) * crescendo(d, 1.0)
    return normalizar(x * envelope(d, 0.002, 0.04))


def atirador_golpe_coronhada(rng):
    """A coronhada: baque seco de ferro. 0,25 s."""
    d = 0.25
    x = misturar(normalizar(impacto(d, [0.0], 0.03, 60, 500, rng)), 0.4 * normalizar(metal(d, 0.0, 300, 0.04)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def atirador_ambiente(rng):
    """Parado: um suspiro pneumático e o tique do mecanismo. 0,8 s."""
    d = 0.8
    suspiro = banda(ruido(d, rng), 150, 800) * decaimento(d, 0.2)
    tique = impacto(d, [0.4, 0.6], 0.004, 300, 1300, rng)
    return normalizar(misturar(normalizar(suspiro), 0.5 * normalizar(tique)) * envelope(d, 0.005, 0.1))


def atirador_dano(rng):
    """Chapa fina batida: clangor curto, mais alto que o do operário. 0,30 s."""
    d = 0.30
    x = misturar(0.6 * normalizar(metal(d, 0.0, 280, 0.06)), normalizar(impacto(d, [0.0], 0.02, 80, 600, rng)))
    return normalizar(x * envelope(d, 0.002, 0.07))


def atirador_morte(rng):
    """O ar escapando da rebitadeira e o corpo magro tombando. 1,0 s."""
    d = 1.0
    t = tempo(d)
    ar = banda_movel(ruido(d, rng), 600 * 2 ** (-t / d * 2), largura_oitavas=1.0) * decaimento(d, 0.35)
    queda = impacto(d, [0.55], 0.06, 40, 320, rng)
    return normalizar(misturar(normalizar(ar), normalizar(queda)) * envelope(d, 0.004, 0.12))


# --- Zangão de latão: zumbido de engrenagem, grave para um inseto (o Dyego recusa chiado)

def _zumbido(d, freq, rng, vibrato=7.0):
    """Asas de latão: tom de dente de serra suave (harmônicos que caem), cortado abaixo de 1,2 kHz."""
    return banda(tom(d, freq, vibrato_hz=vibrato, vibrato_semitons=0.4, harmonicos=(1.0, 0.6, 0.45, 0.3, 0.2)), 80, 1200) \
        + 0.15 * banda(ruido(d, rng), 100, 700)


def zangao_aviso_ferroada(rng):
    """Asas acelerando para o mergulho: o zumbido sobe uma quinta e cresce. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    t = tempo(d)
    return normalizar(_zumbido(d, 140 * 2 ** (t / d * 0.6), rng) * crescendo(d, 1.4) * envelope(d, 0.003, 0.03))


def zangao_golpe_ferroada(rng):
    """O mergulho: zumbido que despenca e o ferrão de latão batendo. 0,30 s."""
    d = 0.30
    t = tempo(d)
    queda = _zumbido(d, 200 * 2 ** (-t / d * 1.2), rng) * decaimento(d, 0.12)
    ferrao = metal(d, 0.04, 520, 0.03) + impacto(d, [0.04], 0.01, 200, 900, rng)
    return normalizar(misturar(normalizar(queda), 0.7 * normalizar(ferrao)) * envelope(d, 0.002, 0.07))


def zangao_aviso_zumbido(rng):
    """Zumbido grave que incha, as asas abrindo para soprar para baixo. 0,62 s (o aviso tem 0,70)."""
    d = 0.62
    return normalizar(_zumbido(d, 95, rng, vibrato=11.0) * crescendo(d, 1.8) * envelope(d, 0.004, 0.03))


def zangao_golpe_zumbido(rng):
    """A rajada das asas: zumbido áspero e curto, com sopro grave. 0,35 s."""
    d = 0.35
    x = misturar(normalizar(_zumbido(d, 110, rng, vibrato=16.0)), 0.6 * normalizar(banda(ruido(d, rng), 80, 500)))
    return normalizar(x * decaimento(d, 0.15) * envelope(d, 0.002, 0.08))


def zangao_ambiente(rng):
    """Parado no ar: zumbido baixo e regular das engrenagens. 0,8 s."""
    d = 0.8
    return normalizar(_zumbido(d, 120, rng) * (0.6 + 0.4 * np.sin(np.pi * tempo(d) / d)) * envelope(d, 0.02, 0.15))


def zangao_dano(rng):
    """Latão fino batido e as asas engasgando. 0,25 s."""
    d = 0.25
    x = misturar(0.6 * normalizar(metal(d, 0.0, 470, 0.05)), normalizar(_zumbido(d, 150, rng) * decaimento(d, 0.06)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def zangao_morte(rng):
    """O zumbido morrendo até parar e o corpo caindo. 0,9 s."""
    d = 0.9
    t = tempo(d)
    para = _zumbido(d, 150 * 2 ** (-t / d * 2.2), rng) * decaimento(d, 0.3)
    queda = impacto(d, [0.65], 0.02, 150, 900, rng)
    return normalizar(misturar(normalizar(para), 0.6 * normalizar(queda)) * envelope(d, 0.003, 0.1))


# --- Verme-broca: terra, ronco de broca e anéis de ferro

def _broca(d, freq, rng):
    """Broca girando: tom grave com harmônicos ásperos, modulado pelos dentes, e o ruído da terra."""
    t = tempo(d)
    giro = tom(d, freq, harmonicos=(1.0, 0.8, 0.6, 0.4, 0.3)) * (0.7 + 0.3 * np.sign(np.sin(2 * np.pi * 9 * t)))
    return banda(giro, 30, 900) + 0.4 * banda(ruido(d, rng), 40, 400)


def verme_aviso_emergir(rng):
    """O chão tremendo: ronco grave que cresce, terra estalando e a broca subindo de tom. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    t = tempo(d)
    tremor = banda(ruido(d, rng), 25, 120) * (0.6 + 0.4 * np.sin(2 * np.pi * 7 * t))
    terra = impacto(d, acelerando(0.15, 0.85, 1.0), 0.01, 100, 600, rng)
    x = misturar(normalizar(tremor), 0.5 * normalizar(terra), 0.6 * normalizar(_broca(d, 45 * 2 ** (t / d), rng))) * crescendo(d, 1.8)
    return normalizar(x * envelope(d, 0.005, 0.03))


def verme_golpe_emergir(rng):
    """Saindo do chão: estouro de terra pesado e a broca gritando grave. 0,50 s."""
    d = 0.50
    estouro = impacto(d, [0.0], 0.09, 30, 300, rng)
    x = misturar(normalizar(estouro), 0.5 * normalizar(_broca(d, 70, rng) * decaimento(d, 0.2)))
    return normalizar(x * envelope(d, 0.002, 0.12))


def verme_aviso_chicote(rng):
    """Os anéis do corpo rangendo ao se enrolar. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    t = tempo(d)
    rangido = banda(tom(d, 65 * 2 ** (t / d * 0.5), harmonicos=(1.0, 0.7, 0.5, 0.3)), 40, 700)
    aneis = impacto(d, [0.0, 0.17, 0.33], 0.015, 100, 600, rng)
    return normalizar(misturar(normalizar(rangido), 0.6 * normalizar(aneis)) * crescendo(d, 1.2) * envelope(d, 0.003, 0.04))


def verme_golpe_chicote(rng):
    """O corpo chicoteando: deslocamento de ar e o baque dos anéis. 0,28 s."""
    d = 0.28
    x = misturar(normalizar(banda(ruido(d, rng), 90, 600) * decaimento(d, 0.05)), normalizar(impacto(d, [0.05], 0.03, 50, 400, rng)))
    return normalizar(x * envelope(d, 0.002, 0.07))


def verme_ambiente(rng):
    """Enterrado: a broca moendo pedra, abafada pela terra. 1,0 s."""
    d = 1.0
    return normalizar(_broca(d, 40, rng) * (0.5 + 0.5 * np.sin(np.pi * tempo(d) / d)) * envelope(d, 0.02, 0.15))


def verme_dano(rng):
    """Anel de ferro batido e terra caindo. 0,35 s."""
    d = 0.35
    x = misturar(0.6 * normalizar(metal(d, 0.0, 200, 0.07)), normalizar(impacto(d, [0.0, 0.08], 0.03, 60, 500, rng)))
    return normalizar(x * envelope(d, 0.002, 0.09))


def verme_morte(rng):
    """A broca parando e o corpo desabando anel por anel. 1,1 s."""
    d = 1.1
    t = tempo(d)
    para = _broca(d, 60 * 2 ** (-t / d * 2), rng) * decaimento(d, 0.35)
    aneis = impacto(d, [0.4, 0.55, 0.68, 0.8], 0.04, 40, 350, rng)
    return normalizar(misturar(normalizar(para), normalizar(aneis)) * envelope(d, 0.004, 0.12))


# --- Sapo-alambique: coaxo grave, cobre e o alambique borbulhando

def _coaxo(d, freq, rng):
    """Coaxo: tom grave pulsado (a garganta batendo), com harmônicos, abaixo de 1 kHz."""
    t = tempo(d)
    pulso = 0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 28 * t))
    return banda(tom(d, freq, harmonicos=(1.0, 0.7, 0.4, 0.25)) * pulso, 50, 1000) + 0.1 * banda(ruido(d, rng), 60, 400)


def _bolhas(d, inicios, rng):
    """Bolhas no alambique: estalos curtos e ocos, médios."""
    return impacto(d, inicios, 0.012, 250, 1100, rng)


def sapo_aviso_cuspe(rng):
    """O alambique fervendo: bolhas cada vez mais juntas e a garganta inchando grave. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    x = misturar(0.6 * normalizar(_bolhas(d, acelerando(0.12, 0.85, 0.78), rng)), normalizar(_coaxo(d, 70, rng))) * crescendo(d, 1.5)
    return normalizar(x * envelope(d, 0.004, 0.04))


def sapo_golpe_cuspe(rng):
    """O cuspe: jato úmido e grave, curto. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(banda(ruido(d, rng), 120, 900) * decaimento(d, 0.06)), 0.5 * normalizar(impacto(d, [0.0], 0.02, 60, 300, rng)))
    return normalizar(x * envelope(d, 0.002, 0.07))


def sapo_aviso_cabecada(rng):
    """Um coaxo curto de aviso, baixando a cabeça. 0,42 s (o aviso tem 0,50)."""
    d = 0.42
    return normalizar(_coaxo(d, 85, rng) * crescendo(d, 1.0) * envelope(d, 0.004, 0.05))


def sapo_golpe_cabecada(rng):
    """A cabeçada: baque de cobre grave. 0,25 s."""
    d = 0.25
    x = misturar(normalizar(impacto(d, [0.0], 0.04, 50, 400, rng)), 0.4 * normalizar(metal(d, 0.0, 190, 0.05)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def sapo_ambiente(rng):
    """Parado: dois coaxos graves e o alambique borbulhando baixo. 0,9 s."""
    d = 0.9
    t = tempo(d)
    coaxos = _coaxo(d, 75, rng) * (((t > 0.0) & (t < 0.25)) | ((t > 0.45) & (t < 0.7)))
    return normalizar(misturar(normalizar(coaxos), 0.4 * normalizar(_bolhas(d, [0.3, 0.38, 0.8], rng))) * envelope(d, 0.005, 0.1))


def sapo_dano(rng):
    """O vidro tilintando e um coaxo de susto. 0,35 s."""
    d = 0.35
    x = misturar(0.4 * normalizar(metal(d, 0.0, 560, 0.04)), normalizar(_coaxo(d, 95, rng) * decaimento(d, 0.1)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def sapo_morte(rng):
    """O coaxo murchando para o grave e as últimas bolhas. 1,0 s."""
    d = 1.0
    t = tempo(d)
    x = misturar(normalizar(_coaxo(d, 90 * 2 ** (-t / d * 1.5), rng) * decaimento(d, 0.4)), 0.5 * normalizar(_bolhas(d, [0.5, 0.7, 0.85], rng)))
    return normalizar(x * envelope(d, 0.004, 0.12))


# --- Mobs aquáticos (PLAN-0029). O abafado de debaixo d'água é do jogo: aqui só o timbre de cada um.
# Piranha de rebite: chapa fina e dentes de serra batendo, rápidos e médios.

def _dentes(d, inicios, rng):
    """Dentes de serra batendo: estalo seco de chapa fina, médio."""
    return misturar(impacto(d, inicios, 0.008, 300, 1300, rng), 0.3 * sum(metal(d, i, 620, 0.03) for i in inicios))


def piranha_aviso_mordida(rng):
    """A boca abrindo: dentes rangendo cada vez mais juntos. 0,42 s (o aviso tem 0,50)."""
    d = 0.42
    return normalizar(_dentes(d, acelerando(0.07, 0.75, 0.38), rng) * crescendo(d) * envelope(d, 0.003, 0.03))


def piranha_golpe_mordida(rng):
    """A mordida: dois estalos fechando. 0,20 s."""
    d = 0.20
    return normalizar(_dentes(d, [0.0, 0.05], rng) * envelope(d, 0.002, 0.05))


def piranha_aviso_investida(rng):
    """Rebites vibrando e a cauda batendo a água antes do bote: zumbido grave que sobe. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    t = tempo(d)
    zumbido = tom(d, 140 + 120 * t / d, harmonicos=(1.0, 0.5, 0.3)) * (0.5 + 0.5 * np.sign(np.sin(2 * np.pi * 22 * t)))
    x = misturar(normalizar(banda(zumbido, 80, 900)), 0.4 * normalizar(_dentes(d, [0.0, 0.2, 0.36], rng)))
    return normalizar(x * crescendo(d) * envelope(d, 0.003, 0.04))


def piranha_golpe_investida(rng):
    """O bote: chapa raspando a água num golpe. 0,25 s."""
    d = 0.25
    x = misturar(normalizar(banda(ruido(d, rng), 150, 1000) * decaimento(d, 0.06)), 0.6 * normalizar(_dentes(d, [0.02], rng)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def piranha_ambiente(rng):
    """Parada: três estalos de dente, soltos. 0,6 s."""
    d = 0.6
    return normalizar(_dentes(d, [0.0, 0.22, 0.31], rng) * envelope(d, 0.003, 0.08))


def piranha_dano(rng):
    """Chapa amassando: estalo e um tinido curto. 0,25 s."""
    d = 0.25
    return normalizar(misturar(normalizar(impacto(d, [0.0], 0.02, 200, 1200, rng)), 0.5 * normalizar(metal(d, 0.0, 480, 0.05))) * envelope(d, 0.002, 0.06))


def piranha_morte(rng):
    """Os dentes batendo cada vez mais devagar até parar. 0,7 s."""
    d = 0.7
    return normalizar(_dentes(d, [0.0, 0.12, 0.28, 0.48], rng) * decaimento(d, 0.3) * envelope(d, 0.003, 0.1))


# --- Enguia de bobina: zumbido elétrico grave das bobinas de cobre e faíscas abafadas.

def _bobina(d, freq):
    """Zumbido de bobina: tom grave com harmônicos ímpares (zumbido de transformador)."""
    return banda(tom(d, freq, harmonicos=(1.0, 0.0, 0.5, 0.0, 0.3, 0.0, 0.15)), 50, 1200)


def enguia_aviso_descarga(rng):
    """As bobinas carregando: o zumbido sobe e engrossa, faíscas cada vez mais juntas. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    t = tempo(d)
    x = misturar(normalizar(_bobina(d, 60 + 60 * (t / d) ** 2)), 0.35 * normalizar(impacto(d, acelerando(0.18, 0.8, 1.05), 0.006, 400, 1400, rng)))
    return normalizar(x * crescendo(d, 2.0) * envelope(d, 0.004, 0.04))


def enguia_golpe_descarga(rng):
    """A descarga: estalo forte e o zumbido caindo. 0,50 s."""
    d = 0.50
    t = tempo(d)
    x = misturar(normalizar(impacto(d, [0.0, 0.03, 0.07], 0.015, 100, 1400, rng)), 0.7 * normalizar(_bobina(d, 120 - 70 * t / d) * decaimento(d, 0.15)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def enguia_aviso_mordida(rng):
    """Um zumbido curto e a boca abrindo. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    x = misturar(normalizar(_bobina(d, 90)), 0.4 * normalizar(impacto(d, [0.4], 0.02, 200, 900, rng)))
    return normalizar(x * crescendo(d) * envelope(d, 0.003, 0.04))


def enguia_golpe_mordida(rng):
    """A mordida: baque mole e grave. 0,22 s."""
    d = 0.22
    return normalizar(impacto(d, [0.0], 0.03, 80, 700, rng) * envelope(d, 0.002, 0.05))


def enguia_ambiente(rng):
    """Parada: o zumbido baixo das bobinas, oscilando. 1,0 s."""
    d = 1.0
    t = tempo(d)
    return normalizar(_bobina(d, 70) * (0.6 + 0.4 * np.sin(2 * np.pi * 1.5 * t)) * envelope(d, 0.01, 0.2))


def enguia_dano(rng):
    """Faísca e o zumbido engasgando. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(impacto(d, [0.0], 0.01, 300, 1400, rng)), 0.6 * normalizar(_bobina(d, 110) * decaimento(d, 0.08)))
    return normalizar(x * envelope(d, 0.002, 0.07))


def enguia_morte(rng):
    """As bobinas descarregando: o zumbido descendo até apagar, dois estalos. 1,0 s."""
    d = 1.0
    t = tempo(d)
    x = misturar(normalizar(_bobina(d, 110 * 2 ** (-t / d * 2)) * decaimento(d, 0.4)), 0.4 * normalizar(impacto(d, [0.0, 0.35], 0.01, 300, 1300, rng)))
    return normalizar(x * envelope(d, 0.004, 0.15))


# --- Sanguessuga de fole: o fole puxando e soltando ar, couro molhado.

def _fole(d, rng, sobe=True):
    """O fole puxando ar: sopro grave filtrado, inchando ou murchando."""
    t = tempo(d)
    curva = (t / d) if sobe else (1 - t / d)
    return banda(ruido(d, rng), 90, 700) * (0.3 + 0.7 * curva)


def sanguessuga_aviso_ventosa(rng):
    """O fole se enchendo, cada vez mais forte, e a ventosa abrindo. 0,62 s (o aviso tem 0,70)."""
    d = 0.62
    x = misturar(normalizar(_fole(d, rng)), 0.4 * normalizar(impacto(d, [0.5], 0.02, 120, 600, rng)))
    return normalizar(x * crescendo(d) * envelope(d, 0.004, 0.04))


def sanguessuga_golpe_ventosa(rng):
    """A ventosa pega e suga: estalo úmido e o ar saindo de uma vez. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(impacto(d, [0.0], 0.015, 100, 700, rng)), 0.8 * normalizar(_fole(d, rng, sobe=False) * decaimento(d, 0.15)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def sanguessuga_aviso_mordida(rng):
    """Couro estalando, curto. 0,42 s (o aviso tem 0,50)."""
    d = 0.42
    return normalizar(impacto(d, acelerando(0.1, 0.7, 0.38), 0.015, 100, 650, rng) * crescendo(d) * envelope(d, 0.003, 0.04))


def sanguessuga_golpe_mordida(rng):
    """A mordida: baque úmido. 0,20 s."""
    d = 0.20
    return normalizar(impacto(d, [0.0], 0.025, 80, 600, rng) * envelope(d, 0.002, 0.05))


def sanguessuga_ambiente(rng):
    """Parada: o fole respirando devagar, enche e esvazia. 1,2 s."""
    d = 1.2
    t = tempo(d)
    return normalizar(banda(ruido(d, rng), 90, 600) * (0.2 + 0.8 * np.sin(np.pi * t / d) ** 2) * envelope(d, 0.01, 0.15))


def sanguessuga_dano(rng):
    """O fole furado: ar escapando curto. 0,30 s."""
    d = 0.30
    return normalizar(misturar(normalizar(impacto(d, [0.0], 0.02, 100, 700, rng)), 0.5 * normalizar(_fole(d, rng, sobe=False))) * envelope(d, 0.002, 0.07))


def sanguessuga_morte(rng):
    """O fole murchando de vez. 0,9 s."""
    d = 0.9
    return normalizar(_fole(d, rng, sobe=False) * decaimento(d, 0.35) * envelope(d, 0.004, 0.15))


# --- Caranguejo-escafandro: hidráulica da pinça, casco de escafandro (metal grosso e grave).

def _hidraulica(d, rng, sobe=True):
    """Pistão hidráulico: chiado grave com o tom da bomba subindo ou descendo."""
    t = tempo(d)
    f = 70 + 80 * (t / d if sobe else 1 - t / d)
    return misturar(banda(ruido(d, rng), 80, 600), 0.6 * banda(tom(d, f, harmonicos=(1.0, 0.5, 0.25)), 50, 800))


def caranguejo_aviso_pinca(rng):
    """A pinça abrindo devagar sob pressão, e a trava no fim. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    x = misturar(normalizar(_hidraulica(d, rng)), 0.5 * normalizar(metal(d, 1.0, 160, 0.06)))
    return normalizar(x * crescendo(d) * envelope(d, 0.004, 0.04))


def caranguejo_golpe_pinca(rng):
    """A pinça fecha: estalo grosso de metal. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(impacto(d, [0.0], 0.04, 60, 500, rng)), 0.6 * normalizar(metal(d, 0.0, 130, 0.12)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def caranguejo_aviso_estocada(rng):
    """A pata recolhendo: hidráulica curta. 0,52 s (o aviso tem 0,60)."""
    d = 0.52
    return normalizar(_hidraulica(d, rng) * crescendo(d) * envelope(d, 0.003, 0.04))


def caranguejo_golpe_estocada(rng):
    """A estocada da pata: baque metálico. 0,25 s."""
    d = 0.25
    x = misturar(normalizar(impacto(d, [0.0], 0.03, 70, 600, rng)), 0.4 * normalizar(metal(d, 0.0, 210, 0.06)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def caranguejo_ambiente(rng):
    """Parado: patas batendo no fundo e a válvula do escafandro soltando bolhas. 1,0 s."""
    d = 1.0
    x = misturar(normalizar(impacto(d, [0.0, 0.18, 0.55, 0.7], 0.02, 80, 500, rng)), 0.4 * normalizar(impacto(d, [0.35, 0.4, 0.46], 0.01, 250, 1000, rng)))
    return normalizar(x * envelope(d, 0.004, 0.12))


def caranguejo_dano(rng):
    """O casco do escafandro amassando: metal grave. 0,35 s."""
    d = 0.35
    return normalizar(misturar(normalizar(metal(d, 0.0, 150, 0.1)), 0.6 * normalizar(impacto(d, [0.0], 0.03, 60, 500, rng))) * envelope(d, 0.002, 0.08))


def caranguejo_morte(rng):
    """A hidráulica perdendo pressão e o casco caindo no fundo. 1,0 s."""
    d = 1.0
    x = misturar(normalizar(_hidraulica(d, rng, sobe=False) * decaimento(d, 0.35)), 0.6 * normalizar(impacto(d, [0.7], 0.06, 50, 400, rng)))
    return normalizar(x * envelope(d, 0.004, 0.15))


# ------------------------------------------------------------ engenhocas do Engenheiro (PLAN-0040)

def torreta_tiro(rng):
    """Rebite disparado pela torreta: baque seco do pistão de vapor, estalo de chapa e um sopro grave. 0,35 s."""
    d = 0.35
    baque = impacto(d, [0.0], 0.03, 60, 450, rng)
    chapa = metal(d, 0.01, 340, 0.04)
    sopro = banda(ruido(d, rng), 120, 900) * decaimento(d, 0.08)
    return normalizar(misturar(normalizar(baque), 0.6 * normalizar(chapa), 0.4 * normalizar(sopro)) * envelope(d, 0.002, 0.1))


def drone_zumbido(rng):
    """Drone-chamariz pairando: hélice de mola em 95 Hz batendo a 14 Hz, grave e mecânico, com tique de engrenagem. 0,9 s."""
    d = 0.9
    t = tempo(d)
    helice = tom(d, 95, harmonicos=(1.0, 0.5, 0.3, 0.15)) * (0.6 + 0.4 * np.sin(2 * np.pi * 14 * t))
    tique = banda(estalos(d, 6, rng, meia_vida=0.003), 300, 1400)
    return normalizar(misturar(normalizar(helice), 0.3 * normalizar(tique)) * envelope(d, 0.01, 0.2))


# --- Colosso de fornalha (PLAN-0033): ferro pesado, pistão de cobre, a fornalha do peito e a sirene da linha de
# montagem. Grave por padrão, como a aranha; cada aviso com textura própria.

def colosso_aviso_soco_pistao(rng):
    """O braço recuando: o pistão chiando grave enquanto comprime, e o estalo da trava no fim. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    t = tempo(d)
    chiado = banda_movel(ruido(d, rng), 220 * 2 ** (t / d * 1.0), largura_oitavas=1.0) * crescendo(d, 1.4)
    trava = impacto(d, [d - 0.12], 0.02, 150, 900, rng)
    return normalizar(misturar(normalizar(chiado), 0.7 * normalizar(trava)) * envelope(d, 0.004, 0.04))


def colosso_aviso_varredura(rng):
    """O tronco girando para trás: engrenagem pesada da cintura rangendo. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    catraca = sum(metal(d, i, 140, 0.03) for i in acelerando(0.10, 0.85, d - 0.05))
    ronco = banda(ruido(d, rng), 35, 150)
    return normalizar(misturar(normalizar(catraca), 0.5 * normalizar(ronco)) * crescendo(d) * envelope(d, 0.003, 0.04))


def colosso_aviso_pisao(rng):
    """O pé subindo: junta de ferro rangendo e a corrente do joelho esticando. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    t = tempo(d)
    junta = banda(tom(d, 90 * 2 ** (t / d * 0.8), harmonicos=(1.0, 0.6, 0.35)), 40, 700)
    return normalizar(misturar(normalizar(junta), 0.4 * normalizar(banda(ruido(d, rng), 60, 300))) * crescendo(d, 1.5)
                      * envelope(d, 0.004, 0.04))


def colosso_aviso_sopro(rng):
    """A porta abrindo: dobradiça rangendo e a fornalha rugindo cada vez mais. 1,70 s (o aviso tem 1,80)."""
    d = 1.70
    t = tempo(d)
    dobradica = banda(tom(d, 260 * 2 ** (-t / d * 0.5), harmonicos=(1.0, 0.4, 0.2)), 100, 1000) * decaimento(d, 0.5)
    fogo = banda(ruido(d, rng), 50, 400) * (1 + 0.3 * np.sin(2 * np.pi * 5 * t))
    return normalizar(misturar(0.5 * normalizar(dobradica), normalizar(fogo) * crescendo(d, 1.2)) * envelope(d, 0.004, 0.05))


def colosso_aviso_linha_de_montagem(rng):
    """A sirene da fábrica: dois tons graves alternando sobre o ronco das esteiras. 1,90 s (o aviso tem 2,00)."""
    d = 1.90
    t = tempo(d)
    alterna = (np.floor(t / 0.35) % 2).astype(float)
    sirene = tom(d, 330 + 110 * alterna, harmonicos=(1.0, 0.35, 0.12))
    esteira = banda(ruido(d, rng), 40, 220) * (1 + 0.4 * np.sin(2 * np.pi * 8 * t))
    return normalizar(misturar(0.6 * sirene, normalizar(esteira)) * envelope(d, 0.004, 0.06))


def colosso_golpe_soco_pistao(rng):
    """O punho cravando no chão: o pistão disparando e o baque surdo. 0,50 s."""
    d = 0.50
    disparo = banda(ruido(d, rng), 120, 900) * decaimento(d, 0.06)
    baque = impacto(d, [0.06], 0.08, 25, 180, rng)
    return normalizar(misturar(0.6 * normalizar(disparo), normalizar(baque)) * envelope(d, 0.002, 0.12))


def colosso_golpe_varredura(rng):
    """O braço varrendo: deslocamento de ar grave. 0,40 s."""
    d = 0.40
    return normalizar(banda(ruido(d, rng), 70, 600) * decaimento(d, 0.14) * envelope(d, 0.002, 0.1))


def colosso_golpe_pisao(rng):
    """O pé descendo: baque pesado que treme o chão. 0,60 s."""
    d = 0.60
    x = misturar(normalizar(impacto(d, [0.0], 0.1, 20, 140, rng)), 0.4 * normalizar(banda(ruido(d, rng), 30, 90) * decaimento(d, 0.3)))
    return normalizar(x * envelope(d, 0.002, 0.15))


def colosso_golpe_sopro(rng):
    """O vapor saindo da fornalha: rajada grave e contínua. 0,90 s."""
    d = 0.90
    t = tempo(d)
    rajada = banda_movel(ruido(d, rng), 500 * 2 ** (-t / d * 0.8), largura_oitavas=1.2)
    return normalizar(rajada * decaimento(d, 0.6) * envelope(d, 0.003, 0.2))


def colosso_golpe_linha_de_montagem(rng):
    """As esteiras soltando os soldados: duas batidas de comporta. 0,45 s."""
    d = 0.45
    return normalizar(misturar(normalizar(impacto(d, [0.0, 0.18], 0.04, 60, 500, rng)),
                               0.5 * normalizar(metal(d, 0.0, 120, 0.08))) * envelope(d, 0.002, 0.1))


def colosso_dano(rng):
    """Golpe no colosso: chapa grossa de ferro batida, grave. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(metal(d, 0.0, 95, 0.12)), 0.6 * normalizar(impacto(d, [0.0], 0.03, 80, 600, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def colosso_morte(rng):
    """A fornalha apagando: ronco que desce, vapor escapando e o corpo caindo de joelhos e de frente. 2,0 s."""
    d = 2.0
    t = tempo(d)
    ronco = banda(tom(d, 55 * 2 ** (-t / 1.0), harmonicos=(1.0, 0.6, 0.3)) + 0.4 * ruido(d, rng), 20, 260) * decaimento(d, 0.8)
    vapor = banda_movel(ruido(d, rng), 600 * 2 ** (-t / d * 1.2), largura_oitavas=1.0) * decaimento(d, 0.6)
    queda = impacto(d, [0.5, 1.6], 0.09, 20, 200, rng)
    return normalizar(misturar(normalizar(ronco), 0.4 * normalizar(vapor), normalizar(queda)) * envelope(d, 0.004, 0.3))


# --- Toupeira-broca (PLAN-0036): terra, pedra e a broca de aço. O que se ouve enterrada é o chão; em cima, a broca.

def toupeira_aviso_emersao(rng):
    """O chão estalando onde ela vai sair: ronco grave de terra que cresce e estalos de pedra cada vez mais juntos. 1,40 s (o aviso tem 1,50)."""
    d = 1.40
    ronco = banda(ruido(d, rng), 25, 140) * crescendo(d, 1.6)
    estalos_ = impacto(d, acelerando(0.25, 0.85, d - 0.1), 0.02, 200, 1200, rng)
    return normalizar(misturar(normalizar(ronco), 0.6 * normalizar(estalos_)) * envelope(d, 0.004, 0.05))


def toupeira_aviso_broca(rng):
    """A broca girando: zumbido de aço que sobe de rotação. 0,82 s (o aviso tem 0,90)."""
    d = 0.82
    t = tempo(d)
    giro = banda(tom(d, 90 * 2 ** (t / d * 1.3), harmonicos=(1.0, 0.6, 0.4, 0.2)), 60, 1400)
    raspa = banda(ruido(d, rng), 300, 1200) * (1 + 0.5 * np.sin(2 * np.pi * 30 * t))
    return normalizar(misturar(normalizar(giro), 0.3 * normalizar(raspa)) * crescendo(d, 1.4) * envelope(d, 0.004, 0.04))


def toupeira_aviso_patada(rng):
    """As garras erguendo: arrasto de terra e um rosnado curto e grave. 0,72 s (o aviso tem 0,80)."""
    d = 0.72
    t = tempo(d)
    rosnado = banda(tom(d, 70, harmonicos=(1.0, 0.7, 0.4)) + 0.6 * ruido(d, rng), 40, 500) * (1 + 0.4 * np.sin(2 * np.pi * 9 * t))
    terra = banda(ruido(d, rng), 150, 900) * decaimento(d, 0.3)
    return normalizar(misturar(normalizar(rosnado), 0.5 * normalizar(terra)) * crescendo(d, 1.2) * envelope(d, 0.004, 0.05))


def toupeira_aviso_tunel(rng):
    """A linha de terra levantando: ronco que corre de um lado ao outro, com pedrinhas rolando. 1,10 s (o aviso tem 1,20)."""
    d = 1.10
    t = tempo(d)
    corre = banda_movel(ruido(d, rng), 60 * 2 ** (t / d * 1.5), largura_oitavas=1.2) * crescendo(d, 1.3)
    pedras = impacto(d, [0.2, 0.37, 0.5, 0.66, 0.8, 0.93], 0.015, 400, 1400, rng)
    return normalizar(misturar(normalizar(corre), 0.35 * normalizar(pedras)) * envelope(d, 0.004, 0.05))


def toupeira_aviso_desabamento(rng):
    """O teto rangendo: madeira e pedra cedendo, com poeira chiando grave. 1,40 s (o aviso tem 1,50)."""
    d = 1.40
    t = tempo(d)
    range_ = banda(tom(d, 55 * 2 ** (-t / d * 0.4), harmonicos=(1.0, 0.5, 0.3)), 40, 600) * (1 + 0.6 * np.sin(2 * np.pi * 4 * t))
    poeira = banda(ruido(d, rng), 200, 1000) * crescendo(d, 1.8)
    return normalizar(misturar(normalizar(range_), 0.4 * normalizar(poeira)) * crescendo(d) * envelope(d, 0.004, 0.05))


def toupeira_aviso_tremor(rng):
    """O rastro: um tremor grave e curto de terra, que se repete enquanto ela cava. 0,45 s."""
    d = 0.45
    return normalizar(misturar(normalizar(banda(ruido(d, rng), 25, 120)), 0.5 * normalizar(impacto(d, [0.0], 0.05, 30, 200, rng)))
                      * envelope(d, 0.004, 0.15))


def toupeira_golpe_emersao(rng):
    """Ela irrompe: estouro de terra e pedra voando. 0,70 s."""
    d = 0.70
    x = misturar(normalizar(impacto(d, [0.0, 0.03], 0.08, 25, 300, rng)), 0.7 * normalizar(banda(ruido(d, rng), 100, 1200) * decaimento(d, 0.25)),
                 0.4 * normalizar(impacto(d, [0.12, 0.2, 0.31, 0.45], 0.02, 300, 1300, rng)))
    return normalizar(x * envelope(d, 0.002, 0.15))


def toupeira_golpe_broca(rng):
    """A broca perfurando: aço contra pedra, áspero e curto. 0,40 s."""
    d = 0.40
    t = tempo(d)
    x = misturar(normalizar(banda(tom(d, 150, harmonicos=(1.0, 0.7, 0.5, 0.3)), 80, 1400) * (1 + 0.5 * np.sin(2 * np.pi * 40 * t))),
                 0.6 * normalizar(impacto(d, [0.0], 0.04, 100, 800, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def toupeira_golpe_patada(rng):
    """As garras varrendo: sopro de terra e baque seco. 0,35 s."""
    d = 0.35
    x = misturar(normalizar(banda(ruido(d, rng), 120, 900) * decaimento(d, 0.1)), 0.7 * normalizar(impacto(d, [0.08], 0.04, 40, 400, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def toupeira_golpe_tunel(rng):
    """O túnel estourando em linha: série de baques que correm. 0,55 s."""
    d = 0.55
    return normalizar(impacto(d, [0.0, 0.07, 0.14, 0.21, 0.28], 0.05, 30, 300, rng) * envelope(d, 0.002, 0.12))


def toupeira_golpe_desabamento(rng):
    """O entulho caindo: pedras batendo umas nas outras, grave. 0,70 s."""
    d = 0.70
    pedras = impacto(d, [0.0, 0.06, 0.1, 0.18, 0.25, 0.33, 0.42], 0.03, 60, 900, rng)
    return normalizar(misturar(normalizar(pedras), 0.5 * normalizar(banda(ruido(d, rng), 60, 500) * decaimento(d, 0.3))) * envelope(d, 0.002, 0.15))


def toupeira_dano(rng):
    """Golpe na toupeira: chapa da couraça batida e grunhido grave. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(metal(d, 0.0, 140, 0.08)), 0.7 * normalizar(banda(tom(d, 80, harmonicos=(1.0, 0.6)), 40, 400) * decaimento(d, 0.15)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def toupeira_morte(rng):
    """A toupeira tombando: grunhido que desce, a broca parando e a terra assentando. 2,0 s."""
    d = 2.0
    t = tempo(d)
    voz = banda(tom(d, 90 * 2 ** (-t / 0.9), harmonicos=(1.0, 0.6, 0.3)) + 0.3 * ruido(d, rng), 30, 400) * decaimento(d, 0.6)
    broca = banda(tom(d, 160 * 2 ** (-t / 0.5), harmonicos=(1.0, 0.5)), 60, 900) * decaimento(d, 0.4)
    terra = impacto(d, [1.1, 1.3], 0.08, 25, 200, rng)
    return normalizar(misturar(normalizar(voz), 0.4 * normalizar(broca), 0.7 * normalizar(terra)) * envelope(d, 0.004, 0.3))


# --- Montarias (PLAN-0037): o andarilho é pistão e passo pesado de metal; a arraia, hélice debaixo d'água.

def andarilho_passo(rng):
    """O pé de latão no chão e o pistão da perna soltando um pouco de vapor. 0,30 s."""
    d = 0.30
    x = misturar(normalizar(impacto(d, [0.0], 0.03, 60, 500, rng)), 0.3 * normalizar(banda(ruido(d, rng), 300, 1200) * decaimento(d, 0.06)))
    return normalizar(x * envelope(d, 0.002, 0.06))


def andarilho_motor(rng):
    """Parado: os pistões das pernas chiando baixo e a caldeirinha batendo. 1,2 s."""
    d = 1.2
    x = misturar(normalizar(banda(ruido(d, rng), 150, 900)), 0.5 * normalizar(impacto(d, [0.1, 0.5, 0.9], 0.03, 70, 400, rng)))
    return normalizar(x * envelope(d, 0.05, 0.2))


def andarilho_montar(rng):
    """O piloto senta: a sela de couro afunda e as molas rangem. 0,45 s."""
    d = 0.45
    x = misturar(normalizar(impacto(d, [0.0], 0.05, 80, 600, rng)), 0.5 * normalizar(metal(d, 0.05, 220, 0.12)))
    return normalizar(x * envelope(d, 0.003, 0.1))


def andarilho_atordoada(rng):
    """As pernas cedem: dois baques e o vapor escapando de uma vez. 0,9 s."""
    d = 0.9
    x = misturar(normalizar(impacto(d, [0.0, 0.25], 0.06, 50, 450, rng)), 0.6 * normalizar(banda(ruido(d, rng), 200, 1200) * decaimento(d, 0.3)))
    return normalizar(x * envelope(d, 0.003, 0.2))


def arraia_motor(rng):
    """A hélice girando debaixo d'água: zumbido grave pulsado. 1,2 s."""
    d = 1.2
    t = tempo(d)
    pulso = 0.6 + 0.4 * np.sin(2 * np.pi * 12 * t)
    x = misturar(normalizar(tom(d, 90, harmonicos=(1.0, 0.5, 0.25))), 0.6 * normalizar(banda(ruido(d, rng), 80, 500)))
    return normalizar(x * pulso * envelope(d, 0.05, 0.2))


def arraia_montar(rng):
    """O piloto deita na chapa de cobre: baque oco de metal fino. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(metal(d, 0.0, 260, 0.1)), 0.5 * normalizar(impacto(d, [0.0], 0.03, 100, 700, rng)))
    return normalizar(x * envelope(d, 0.002, 0.08))


def arraia_atordoada(rng):
    """A arraia rodopia: a hélice engasga e a chapa vibra. 0,9 s."""
    d = 0.9
    t = tempo(d)
    x = misturar(normalizar(tom(d, 90 * (1 - 0.5 * t / d), harmonicos=(1.0, 0.5))), 0.6 * normalizar(metal(d, 0.1, 240, 0.2)))
    return normalizar(x * envelope(d, 0.003, 0.2))


def acima(x: np.ndarray, hz: float = 1500) -> float:
    """Fração da energia acima de ``hz``: o "chiado" que o Dyego recusa (o triturador aprovado tem 0,1%)."""
    p = np.abs(np.fft.rfft(x)) ** 2
    return float(p[np.fft.rfftfreq(len(x), 1 / TAXA) > hz].sum() / p.sum())


# ------------------------------------------------------------ armas de fogo (PLAN-0032)

# --- Vespa-rainha de latão (PLAN-0035): o zumbido do zangão, mais grave e mais largo; cada aviso tem a sua curva de
# tom (o do mergulho sobe, o do rasante desce), para se ouvir de longe o que vem.

def vespa_aviso_mergulho(rng):
    """O mergulho armando: o zumbido grave sobe uma oitava e cresce; o tom é o aviso. 1,12 s (o aviso tem 1,20)."""
    d = 1.12
    t = tempo(d)
    return normalizar(_zumbido(d, 70 * 2 ** (t / d * 1.0), rng, vibrato=9.0) * crescendo(d, 1.3) * envelope(d, 0.004, 0.03))


def vespa_aviso_rajada(rng):
    """O abdômen apontando para baixo: estalos de latão que aceleram sobre o zumbido parado. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    estalos_ = sum(metal(d, i, 380, 0.015) for i in acelerando(0.12, 0.85, d - 0.05))
    return normalizar(misturar(normalizar(estalos_), 0.5 * normalizar(_zumbido(d, 80, rng))) * crescendo(d) * envelope(d, 0.003, 0.04))


def vespa_aviso_rasante(rng):
    """Recuando e baixando: o zumbido desce meia oitava e cresce, com o ar passando. 0,92 s (o aviso tem 1,00)."""
    d = 0.92
    t = tempo(d)
    x = misturar(normalizar(_zumbido(d, 110 * 2 ** (-t / d * 0.5), rng)), 0.4 * normalizar(banda(ruido(d, rng), 90, 600)))
    return normalizar(x * crescendo(d, 1.5) * envelope(d, 0.004, 0.04))


def vespa_aviso_zumbido(rng):
    """Pousada, as asas vibrando: zumbido muito grave que incha, tremendo. 0,72 s (o aviso tem 0,80)."""
    d = 0.72
    return normalizar(_zumbido(d, 60, rng, vibrato=13.0) * crescendo(d, 1.8) * envelope(d, 0.004, 0.03))


def vespa_aviso_ferroadas(rng):
    """Três mergulhos: o zumbido sobe rápido, mais curto que o do mergulho. 0,62 s (o aviso tem 0,70)."""
    d = 0.62
    t = tempo(d)
    return normalizar(_zumbido(d, 90 * 2 ** (t / d * 0.8), rng, vibrato=12.0) * crescendo(d, 1.2) * envelope(d, 0.003, 0.03))


def vespa_golpe_mergulho(rng):
    """O mergulho: o zumbido despenca e o ferrão crava no chão. 0,50 s."""
    d = 0.50
    t = tempo(d)
    queda = _zumbido(d, 150 * 2 ** (-t / d * 1.4), rng) * decaimento(d, 0.2)
    crava = impacto(d, [0.4], 0.05, 40, 400, rng) + metal(d, 0.4, 300, 0.04)
    return normalizar(misturar(normalizar(queda), 0.8 * normalizar(crava)) * envelope(d, 0.002, 0.08))


def vespa_golpe_rajada(rng):
    """A rajada: sopro grave de ar saindo do abdômen. 0,45 s."""
    d = 0.45
    x = misturar(normalizar(banda(ruido(d, rng), 70, 700) * decaimento(d, 0.18)), 0.5 * normalizar(_zumbido(d, 90, rng)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def vespa_golpe_rasante(rng):
    """A passagem: zumbido que chega e vai, com o deslocamento de ar. 0,60 s."""
    d = 0.60
    t = tempo(d)
    chega = 0.5 + 0.5 * np.sin(np.pi * t / d)  # já soa no começo: ela passa perto
    passa = _zumbido(d, 130 * 2 ** (-t / d * 0.7), rng) * chega
    ar = banda(ruido(d, rng), 80, 500) * chega
    return normalizar(misturar(normalizar(passa), 0.6 * normalizar(ar)) * envelope(d, 0.003, 0.08))


def vespa_golpe_zumbido(rng):
    """O pulso das asas: zumbido áspero e grave, curto, com baque de ar. 0,40 s."""
    d = 0.40
    x = misturar(normalizar(_zumbido(d, 70, rng, vibrato=18.0)), 0.7 * normalizar(impacto(d, [0.0], 0.06, 30, 200, rng)))
    return normalizar(x * decaimento(d, 0.18) * envelope(d, 0.002, 0.08))


def vespa_golpe_ferroadas(rng):
    """Uma ferroada: zumbido que cai e o ferrão batendo. 0,30 s."""
    d = 0.30
    t = tempo(d)
    queda = _zumbido(d, 140 * 2 ** (-t / d * 1.2), rng) * decaimento(d, 0.12)
    ferrao = metal(d, 0.05, 420, 0.03) + impacto(d, [0.05], 0.01, 150, 800, rng)
    return normalizar(misturar(normalizar(queda), 0.7 * normalizar(ferrao)) * envelope(d, 0.002, 0.07))


def vespa_dano(rng):
    """Latão grosso batido e as asas engasgando. 0,40 s."""
    d = 0.40
    x = misturar(0.7 * normalizar(metal(d, 0.0, 240, 0.08)), normalizar(_zumbido(d, 100, rng) * decaimento(d, 0.08)))
    return normalizar(x * envelope(d, 0.002, 0.1))


def vespa_morte(rng):
    """O zumbido descendo até parar, o giroscópio desacelerando e o corpo caindo. 2,0 s."""
    d = 2.0
    t = tempo(d)
    para = _zumbido(d, 110 * 2 ** (-t / d * 2.5), rng) * decaimento(d, 0.6)
    giro = banda(tom(d, 300 * 2 ** (-t / d * 2.0), harmonicos=(1.0, 0.4)), 60, 1000) * decaimento(d, 0.5)
    queda = impacto(d, [1.3, 1.45], 0.06, 30, 300, rng)
    return normalizar(misturar(normalizar(para), 0.4 * normalizar(giro), 0.8 * normalizar(queda)) * envelope(d, 0.004, 0.3))


def arma_tiro(rng):
    """Tiro de pólvora: estalo seco largo, baque grave do cano e um sopro de fumaça que some. 0,6 s."""
    d = 0.6
    estalo = banda(ruido(d, rng), 300, 7000) * decaimento(d, 0.015)
    baque = tom(d, 90 * 2 ** (-tempo(d) / 0.25)) * decaimento(d, 0.06)
    fumaca = banda(ruido(d, rng), 200, 1500) * envelope(d, 0.01, 0.35)
    return normalizar(misturar(normalizar(estalo), 0.8 * normalizar(baque), 0.25 * normalizar(fumaca)))


def arma_recarga(rng):
    """Arma carregada: dois cliques metálicos do cão sendo armado, o segundo mais forte e mais grave. 0,4 s."""
    d = 0.4
    cliques = misturar(0.6 * metal(d, 0.0, 1800, 0.012), metal(d, 0.18, 1300, 0.02))
    raspa = banda(ruido(d, rng), 1000, 5000) * batidas(d, (0.0, 0.18), 0.008)
    return normalizar(misturar(normalizar(cliques), 0.4 * normalizar(raspa)))


SONS = {
    "caldrax/aviso/jato": jato,
    "caldrax/aviso/superaquecimento": superaquecimento,
    "maquina/caldeira": caldeira,
    "maquina/triturador": triturador,
    "maquina/conversor": conversor,
    "maquina/valvula": valvula,
    "combate/quebra_parte": quebra_parte,
    "soldado_automato/aviso/estocada": soldado_aviso_estocada,
    "soldado_automato/golpe/estocada": soldado_golpe_estocada,
    "soldado_automato/aviso/pistao": soldado_aviso_pistao,
    "soldado_automato/golpe/pistao": soldado_golpe_pistao,
    "soldado_automato/ambiente": soldado_ambiente,
    "soldado_automato/dano": soldado_dano,
    "soldado_automato/morte": soldado_morte,
    "besouro_couracado/aviso/investida": besouro_aviso_investida,
    "besouro_couracado/golpe/investida": besouro_golpe_investida,
    "besouro_couracado/aviso/mordida": besouro_aviso_mordida,
    "besouro_couracado/golpe/mordida": besouro_golpe_mordida,
    "besouro_couracado/ambiente": besouro_ambiente,
    "besouro_couracado/dano": besouro_dano,
    "besouro_couracado/morte": besouro_morte,
    "cao_mecanico/aviso/mordida": cao_aviso_mordida,
    "cao_mecanico/golpe/mordida": cao_golpe_mordida,
    "cao_mecanico/aviso/bote": cao_aviso_bote,
    "cao_mecanico/golpe/bote": cao_golpe_bote,
    "cao_mecanico/ambiente": cao_ambiente,
    "cao_mecanico/dano": cao_dano,
    "cao_mecanico/morte": cao_morte,
    "lagarto_de_fuligem/aviso/mordida": lagarto_aviso_mordida,
    "lagarto_de_fuligem/golpe/mordida": lagarto_golpe_mordida,
    "lagarto_de_fuligem/ambiente": lagarto_ambiente,
    "lagarto_de_fuligem/dano": lagarto_dano,
    "lagarto_de_fuligem/morte": lagarto_morte,
    "ave_de_fole/aviso/rajada": ave_aviso_rajada,
    "ave_de_fole/golpe/rajada": ave_golpe_rajada,
    "ave_de_fole/ambiente": ave_ambiente,
    "ave_de_fole/dano": ave_dano,
    "ave_de_fole/morte": ave_morte,
    "caldrax/dano": caldrax_dano,
    "caldrax/morte": caldrax_morte,
    "tecelao_de_cabos/aviso/cabo": tecelao_aviso_cabo,
    "tecelao_de_cabos/golpe/cabo": tecelao_golpe_cabo,
    "tecelao_de_cabos/aviso/mordida": tecelao_aviso_mordida,
    "tecelao_de_cabos/golpe/mordida": tecelao_golpe_mordida,
    "tecelao_de_cabos/ambiente": tecelao_ambiente,
    "tecelao_de_cabos/dano": tecelao_dano,
    "tecelao_de_cabos/morte": tecelao_morte,
    "operario_de_forja/aviso/martelada": operario_aviso_martelada,
    "operario_de_forja/golpe/martelada": operario_golpe_martelada,
    "operario_de_forja/aviso/empurrao": operario_aviso_empurrao,
    "operario_de_forja/golpe/empurrao": operario_golpe_empurrao,
    "operario_de_forja/ambiente": operario_ambiente,
    "operario_de_forja/dano": operario_dano,
    "operario_de_forja/morte": operario_morte,
    "atirador_de_rebites/aviso/tiro": atirador_aviso_tiro,
    "atirador_de_rebites/golpe/tiro": atirador_golpe_tiro,
    "atirador_de_rebites/aviso/coronhada": atirador_aviso_coronhada,
    "atirador_de_rebites/golpe/coronhada": atirador_golpe_coronhada,
    "atirador_de_rebites/ambiente": atirador_ambiente,
    "atirador_de_rebites/dano": atirador_dano,
    "atirador_de_rebites/morte": atirador_morte,
    "zangao_de_latao/aviso/ferroada": zangao_aviso_ferroada,
    "zangao_de_latao/golpe/ferroada": zangao_golpe_ferroada,
    "zangao_de_latao/aviso/zumbido": zangao_aviso_zumbido,
    "zangao_de_latao/golpe/zumbido": zangao_golpe_zumbido,
    "zangao_de_latao/ambiente": zangao_ambiente,
    "zangao_de_latao/dano": zangao_dano,
    "zangao_de_latao/morte": zangao_morte,
    "verme_broca/aviso/emergir": verme_aviso_emergir,
    "verme_broca/golpe/emergir": verme_golpe_emergir,
    "verme_broca/aviso/chicote": verme_aviso_chicote,
    "verme_broca/golpe/chicote": verme_golpe_chicote,
    "verme_broca/ambiente": verme_ambiente,
    "verme_broca/dano": verme_dano,
    "verme_broca/morte": verme_morte,
    "sapo_alambique/aviso/cuspe": sapo_aviso_cuspe,
    "sapo_alambique/golpe/cuspe": sapo_golpe_cuspe,
    "sapo_alambique/aviso/cabecada": sapo_aviso_cabecada,
    "sapo_alambique/golpe/cabecada": sapo_golpe_cabecada,
    "sapo_alambique/ambiente": sapo_ambiente,
    "sapo_alambique/dano": sapo_dano,
    "sapo_alambique/morte": sapo_morte,
    "piranha_de_rebite/aviso/mordida": piranha_aviso_mordida,
    "piranha_de_rebite/golpe/mordida": piranha_golpe_mordida,
    "piranha_de_rebite/aviso/investida": piranha_aviso_investida,
    "piranha_de_rebite/golpe/investida": piranha_golpe_investida,
    "piranha_de_rebite/ambiente": piranha_ambiente,
    "piranha_de_rebite/dano": piranha_dano,
    "piranha_de_rebite/morte": piranha_morte,
    "enguia_de_bobina/aviso/descarga": enguia_aviso_descarga,
    "enguia_de_bobina/golpe/descarga": enguia_golpe_descarga,
    "enguia_de_bobina/aviso/mordida": enguia_aviso_mordida,
    "enguia_de_bobina/golpe/mordida": enguia_golpe_mordida,
    "enguia_de_bobina/ambiente": enguia_ambiente,
    "enguia_de_bobina/dano": enguia_dano,
    "enguia_de_bobina/morte": enguia_morte,
    "sanguessuga_de_fole/aviso/ventosa": sanguessuga_aviso_ventosa,
    "sanguessuga_de_fole/golpe/ventosa": sanguessuga_golpe_ventosa,
    "sanguessuga_de_fole/aviso/mordida": sanguessuga_aviso_mordida,
    "sanguessuga_de_fole/golpe/mordida": sanguessuga_golpe_mordida,
    "sanguessuga_de_fole/ambiente": sanguessuga_ambiente,
    "sanguessuga_de_fole/dano": sanguessuga_dano,
    "sanguessuga_de_fole/morte": sanguessuga_morte,
    "caranguejo_escafandro/aviso/pinca": caranguejo_aviso_pinca,
    "caranguejo_escafandro/golpe/pinca": caranguejo_golpe_pinca,
    "caranguejo_escafandro/aviso/estocada": caranguejo_aviso_estocada,
    "caranguejo_escafandro/golpe/estocada": caranguejo_golpe_estocada,
    "caranguejo_escafandro/ambiente": caranguejo_ambiente,
    "caranguejo_escafandro/dano": caranguejo_dano,
    "caranguejo_escafandro/morte": caranguejo_morte,
    "covil/isca": covil_isca,
    "covil/nascer": covil_nascer,
    "aranha_caldeira/aviso/estocada": aranha_aviso_estocada,
    "aranha_caldeira/aviso/varrida": aranha_aviso_varrida,
    "aranha_caldeira/aviso/teia": aranha_aviso_teia,
    "aranha_caldeira/aviso/bote": aranha_aviso_bote,
    "aranha_caldeira/aviso/sobrepressao": aranha_aviso_sobrepressao,
    "aranha_caldeira/golpe/estocada": aranha_golpe_estocada,
    "aranha_caldeira/golpe/varrida": aranha_golpe_varrida,
    "aranha_caldeira/golpe/teia": aranha_golpe_teia,
    "aranha_caldeira/golpe/bote": aranha_golpe_bote,
    "aranha_caldeira/golpe/sobrepressao": aranha_golpe_sobrepressao,
    "aranha_caldeira/dano": aranha_dano,
    "aranha_caldeira/morte": aranha_morte,
    "aranha_caldeira/cabo": aranha_cabo,
    "arma/tiro": arma_tiro,
    "vespa_rainha/aviso/mergulho": vespa_aviso_mergulho,
    "vespa_rainha/aviso/rajada": vespa_aviso_rajada,
    "vespa_rainha/aviso/rasante": vespa_aviso_rasante,
    "vespa_rainha/aviso/zumbido": vespa_aviso_zumbido,
    "vespa_rainha/aviso/ferroadas": vespa_aviso_ferroadas,
    "vespa_rainha/golpe/mergulho": vespa_golpe_mergulho,
    "vespa_rainha/golpe/rajada": vespa_golpe_rajada,
    "vespa_rainha/golpe/rasante": vespa_golpe_rasante,
    "vespa_rainha/golpe/zumbido": vespa_golpe_zumbido,
    "vespa_rainha/golpe/ferroadas": vespa_golpe_ferroadas,
    "vespa_rainha/dano": vespa_dano,
    "vespa_rainha/morte": vespa_morte,
    "arma/recarga": arma_recarga,
    "maquina/torreta": torreta_tiro,
    "drone/zumbido": drone_zumbido,
    "colosso/aviso/soco_pistao": colosso_aviso_soco_pistao,
    "colosso/aviso/varredura": colosso_aviso_varredura,
    "colosso/aviso/pisao": colosso_aviso_pisao,
    "colosso/aviso/sopro": colosso_aviso_sopro,
    "colosso/aviso/linha_de_montagem": colosso_aviso_linha_de_montagem,
    "colosso/golpe/soco_pistao": colosso_golpe_soco_pistao,
    "colosso/golpe/varredura": colosso_golpe_varredura,
    "colosso/golpe/pisao": colosso_golpe_pisao,
    "colosso/golpe/sopro": colosso_golpe_sopro,
    "colosso/golpe/linha_de_montagem": colosso_golpe_linha_de_montagem,
    "colosso/dano": colosso_dano,
    "colosso/morte": colosso_morte,
    "toupeira_broca/aviso/emersao": toupeira_aviso_emersao,
    "toupeira_broca/aviso/broca": toupeira_aviso_broca,
    "toupeira_broca/aviso/patada": toupeira_aviso_patada,
    "toupeira_broca/aviso/tunel": toupeira_aviso_tunel,
    "toupeira_broca/aviso/desabamento": toupeira_aviso_desabamento,
    "toupeira_broca/aviso/tremor": toupeira_aviso_tremor,
    "toupeira_broca/golpe/emersao": toupeira_golpe_emersao,
    "toupeira_broca/golpe/broca": toupeira_golpe_broca,
    "toupeira_broca/golpe/patada": toupeira_golpe_patada,
    "toupeira_broca/golpe/tunel": toupeira_golpe_tunel,
    "toupeira_broca/golpe/desabamento": toupeira_golpe_desabamento,
    "toupeira_broca/dano": toupeira_dano,
    "toupeira_broca/morte": toupeira_morte,
    "leviata/aviso/bote": leviata_aviso_bote,
    "leviata/aviso/chicote": leviata_aviso_chicote,
    "leviata/aviso/jato": leviata_aviso_jato,
    "leviata/aviso/mergulho": leviata_aviso_mergulho,
    "leviata/aviso/nuvem_de_gas": leviata_aviso_nuvem_de_gas,
    "leviata/golpe/bote": leviata_golpe_bote,
    "leviata/golpe/chicote": leviata_golpe_chicote,
    "leviata/golpe/jato": leviata_golpe_jato,
    "leviata/golpe/mergulho": leviata_golpe_mergulho,
    "leviata/golpe/nuvem_de_gas": leviata_golpe_nuvem_de_gas,
    "leviata/dano": leviata_dano,
    "leviata/morte": leviata_morte,
    "andarilho_de_pistao/passo": andarilho_passo,
    "andarilho_de_pistao/motor": andarilho_motor,
    "andarilho_de_pistao/montar": andarilho_montar,
    "andarilho_de_pistao/atordoada": andarilho_atordoada,
    "arraia_de_cobre/motor": arraia_motor,
    "arraia_de_cobre/montar": arraia_montar,
    "arraia_de_cobre/atordoada": arraia_atordoada,
}


def gerar(nome: str) -> np.ndarray:
    """As amostras do som; a semente sai do nome, então trocar a ordem de ``SONS`` não muda nenhum som."""
    return SONS[nome](np.random.default_rng(zlib.crc32(nome.encode())))


def main(destino: str) -> None:
    for nome in SONS:
        x = gerar(nome)
        gravar(Path(destino) / f"{nome}.ogg", x)
        print(f"{nome}.ogg  {len(x) / TAXA:.2f} s  acima de 1,5 kHz: {acima(x):.1%}")


if __name__ == "__main__":
    if len(sys.argv) != 2:
        sys.exit("uso: uv run sons.py <pasta sounds do mod>")
    main(sys.argv[1])
