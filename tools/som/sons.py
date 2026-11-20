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


def acima(x: np.ndarray, hz: float = 1500) -> float:
    """Fração da energia acima de ``hz``: o "chiado" que o Dyego recusa (o triturador aprovado tem 0,1%)."""
    p = np.abs(np.fft.rfft(x)) ** 2
    return float(p[np.fft.rfftfreq(len(x), 1 / TAXA) > hz].sum() / p.sum())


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
