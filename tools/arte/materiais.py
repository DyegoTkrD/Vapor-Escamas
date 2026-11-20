"""Kit de materiais: paleta do Estilo Visual e o desenho de cada material numa face.

Cada material recebe a face inteira (largura x altura em texels) e devolve a grade de cores.
Determinístico: a mesma semente gera a mesma face.
"""
from __future__ import annotations

import hashlib
import random

Cor = tuple[int, int, int, int]
Grade = list[list[Cor]]


def hexa(h: str) -> Cor:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)


# Rampas (luz, base, sombra) do Vapor & Escama — Estilo Visual. Sombra fria, luz quente.
RAMPAS = {
    "latao": ("#E0B860", "#B8893A", "#7A5524"),
    "cobre": ("#D98A5F", "#B5613C", "#7A3B25"),
    "ferro": ("#5C6068", "#3A3D42", "#23252A"),
    "couro": ("#8C5F3F", "#6B4630", "#452C20"),
    "vapor": ("#E8E4DA", "#BDB8AC", "#8E8A82"),
    # Caldrax: escama #4A3F3C, ventre #8A6A55 (Estilo Visual); luz e sombra derivadas pela regra da paleta.
    "escama": ("#66574C", "#4A3F3C", "#30282F"),
    "ventre": ("#A3836A", "#8A6A55", "#6A4E46"),
    # Parte quebrável: um tom mais claro que o corpo.
    "parte": ("#857462", "#66574C", "#4A3F3C"),
    # Fundo dos minérios (PLAN-0008): próximas da pedra e da ardósia do jogo base, sem copiar a textura dele.
    "pedra": ("#908F8C", "#7E7E80", "#66666C"),
    "ardosia": ("#67666A", "#4F4F53", "#34343B"),
    # Adamantino (PLAN-0009, armadura): a rampa do minério do PLAN-0008, cinza-azulado.
    "adamantino": ("#9AAAC2", "#64748E", "#3A4558"),
    # Tier 2 (PLAN-0023): as rampas dos minérios, para o equipamento e as máquinas que vierem deles.
    "cinabrio": ("#D9604F", "#A8322E", "#5E1C26"),
    "prata_lunar": ("#F2F6FA", "#BCC8D8", "#7C8AA2"),
    # Mobs do Overworld tier 1 (PLAN-0010): terrosos pouco saturados, como pede o Estilo Visual para criaturas.
    "quitina": ("#5E5A48", "#45412F", "#2E2B26"),      # besouro: corpo
    "carapaca": ("#7E7860", "#5E5A48", "#45412F"),     # besouro: carapaça, a parte, um tom acima do corpo
    "lagarto": ("#4A403A", "#332C29", "#221D1E"),      # lagarto de fuligem
}
FULIGEM = hexa("#1C1A19")
BRASA = (hexa("#C23A0E"), hexa("#FF7A1A"), hexa("#FFD27A"))

# Materiais que acendem (vão para a máscara de brilho).
EMISSIVOS = {"brasa", "olho"}


def semente(*partes: str) -> random.Random:
    return random.Random(int(hashlib.sha256("/".join(partes).encode()).hexdigest()[:16], 16))


def _vazia(w: int, h: int, cor: Cor) -> Grade:
    return [[cor for _ in range(w)] for _ in range(h)]


def _chapa(rampa: str, w: int, h: int, rng: random.Random, rebites: bool) -> Grade:
    luz, base, sombra = (hexa(c) for c in RAMPAS[rampa])
    g = _vazia(w, h, base)
    for y in range(h):
        for x in range(w):
            if x == w - 1 or y == h - 1:
                g[y][x] = sombra
            elif (x == 0 or y == 0) and w > 2 and h > 2:
                g[y][x] = luz
    if rebites and w >= 5 and h >= 5:
        for x, y in ((1, 1), (w - 3, 1), (1, h - 3), (w - 3, h - 3)):
            g[y][x], g[y + 1][x + 1] = luz, sombra
    # desgaste: poucos blocos de sombra, nunca ruído de filtro
    for _ in range(max(0, (w * h) // 40)):
        x, y = rng.randrange(1, max(2, w - 1)), rng.randrange(1, max(2, h - 1))
        if g[y][x] == base:
            g[y][x] = sombra
    return g


def _escama(rampa: str, w: int, h: int, rng: random.Random) -> Grade:
    luz, base, sombra = (hexa(c) for c in RAMPAS[rampa])
    g = _vazia(w, h, base)
    for y in range(h):
        linha, dy = divmod(y, 3)
        desloc = 2 if linha % 2 else 0
        for x in range(w):
            dx = (x + desloc) % 4
            # Arco de escama: luz no topo, sombra só nas pontas de baixo; em fileiras desencontradas vira
            # zigue-zague, e não a linha contínua de um tijolo.
            if dy == 0 and dx in (1, 2):
                g[y][x] = luz
            elif dy == 2 and dx in (0, 3):
                g[y][x] = sombra
    return g


def _ventre(w: int, h: int) -> Grade:
    luz, base, sombra = (hexa(c) for c in RAMPAS["ventre"])
    return [[sombra if y % 3 == 2 else (luz if y % 3 == 0 and 0 < x < w - 1 else base) for x in range(w)] for y in range(h)]


def _couro(w: int, h: int, rng: random.Random) -> Grade:
    luz, base, sombra = (hexa(c) for c in RAMPAS["couro"])
    g = _vazia(w, h, base)
    for y in range(h):
        for x in range(w):
            if (y in (1, h - 2) and x % 2 == 0 and 0 < x < w - 1) or (x in (1, w - 2) and y % 2 == 0 and 0 < y < h - 1):
                g[y][x] = sombra  # costura
    for _ in range(max(0, (w * h) // 30)):
        g[rng.randrange(h)][rng.randrange(w)] = luz
    return g


def _parte(w: int, h: int) -> Grade:
    """Chifre e cauda: sulcos diagonais, um tom acima da escama."""
    luz, base, sombra = (hexa(c) for c in RAMPAS["parte"])
    return [[sombra if (x + y) % 4 == 0 else (luz if (x + y) % 4 == 1 else base) for x in range(w)] for y in range(h)]


def _brasa(w: int, h: int) -> Grade:
    morno, quente, incandescente = BRASA
    g = _vazia(w, h, morno)
    for y in range(h):
        for x in range(w):
            borda = min(x, y, w - 1 - x, h - 1 - y)
            g[y][x] = incandescente if borda >= 2 else (quente if borda == 1 else morno)
    return g


def _pedra(w: int, h: int, rng: random.Random) -> Grade:
    """Pedra: manchas curtas de luz e sombra, deitadas, sem padrão que se repita."""
    luz, base, sombra = (hexa(c) for c in RAMPAS["pedra"])
    g = _vazia(w, h, base)
    for _ in range(max(1, (w * h) // 12)):
        x, y, cor = rng.randrange(w), rng.randrange(h), rng.choice((luz, sombra, sombra))
        for dx in range(rng.choice((1, 2, 3))):
            g[y][(x + dx) % w] = cor
    return g


def _ardosia(w: int, h: int, rng: random.Random) -> Grade:
    """Ardósia: estratos deitados (veios longos de sombra), com luz rala em cima de cada um."""
    luz, base, sombra = (hexa(c) for c in RAMPAS["ardosia"])
    g = _vazia(w, h, base)
    for y in range(h):
        if rng.random() < 0.45:
            x0, n = rng.randrange(w), rng.randrange(3, max(4, w - 2))
            for dx in range(n):
                g[y][(x0 + dx) % w] = sombra
                if y > 0 and rng.random() < 0.3 and g[y - 1][(x0 + dx) % w] == base:
                    g[y - 1][(x0 + dx) % w] = luz
    return g


def face(material: str, w: int, h: int, *chave: str) -> Grade:
    rng = semente(material, *chave)
    if material in ("latao", "cobre", "ferro", "adamantino", "prata_lunar"):
        return _chapa(material, w, h, rng, rebites=True)
    if material in ("escama", "quitina", "lagarto"):
        return _escama(material, w, h, rng)
    if material == "carapaca":
        return _chapa("carapaca", w, h, rng, rebites=False)
    if material == "ventre":
        return _ventre(w, h)
    if material == "couro":
        return _couro(w, h, rng)
    if material == "parte":
        return _parte(w, h)
    if material == "pedra":
        return _pedra(w, h, rng)
    if material == "ardosia":
        return _ardosia(w, h, rng)
    if material == "brasa":
        return _brasa(w, h)
    if material == "olho":
        return _vazia(w, h, BRASA[2])
    if material == "dente":
        luz, base, _ = (hexa(c) for c in RAMPAS["vapor"])
        return [[luz if y == 0 else base for _ in range(w)] for y in range(h)]
    if material == "fuligem":
        return _vazia(w, h, FULIGEM)
    raise KeyError(f"material desconhecido: {material}")


MATERIAIS = ("latao", "cobre", "ferro", "adamantino", "escama", "quitina", "carapaca", "lagarto", "ventre", "couro", "parte", "brasa", "olho", "dente", "fuligem", "pedra", "ardosia")
