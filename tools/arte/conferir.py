"""Imagem de conferência: desenha um modelo da GeckoLib, com textura e pose, em três vistas.

    uv run conferir.py modelo.geo.json textura.png -o saida.png
    uv run conferir.py modelo.geo.json textura.png --anim x.animation.json --nome idle --t 0 --t 0.5 -o saida.png

Projeção ortográfica, algoritmo do pintor por face, sombreamento por direção como no jogo.
É pré-visualização: o jogo é a referência (Arquitetura do Vapor & Escama).
"""
from __future__ import annotations

import argparse
import math
import sys
from pathlib import Path

from PIL import Image, ImageDraw

import geo

VISTAS = {"frente": (180.0, 0.0), "lado": (-90.0, 0.0), "3/4": (215.0, 25.0)}
SOMBRA = {"up": 1.0, "down": 0.5, "north": 0.8, "south": 0.8, "east": 0.6, "west": 0.6}
FUNDO = (96, 96, 104, 255)
PAINEL = 256


def _vista(p: geo.Vec, yaw: float, pitch: float) -> geo.Vec:
    a, b = math.radians(yaw), math.radians(pitch)
    x = p[0] * math.cos(a) + p[2] * math.sin(a)
    z = -p[0] * math.sin(a) + p[2] * math.cos(a)
    y = p[1] * math.cos(b) - z * math.sin(b)
    z2 = p[1] * math.sin(b) + z * math.cos(b)
    return (x, y, z2)


def _sombra(cantos) -> float:
    """Sombreamento pela direção real da face no modelo (após a pose), como o jogo faz."""
    a = [cantos[1][i] - cantos[0][i] for i in range(3)]
    b = [cantos[3][i] - cantos[0][i] for i in range(3)]
    n = (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])
    eixo = max(range(3), key=lambda i: abs(n[i]))
    if eixo == 1:
        return SOMBRA["up"] if n[1] < 0 else SOMBRA["down"]
    return SOMBRA["north"] if eixo == 2 else SOMBRA["east"]


def _quads(modelo: geo.Modelo, textura: Image.Image, poses, yaw: float, pitch: float):
    """Lista de (profundidade, [pontos 2D antes da escala], cor) por texel visível."""
    saida = []
    px = textura.load()
    for _osso, cubo, face, cantos in geo.faces_mundo(modelo, poses):
        v = [_vista(c, yaw, pitch) for c in cantos]
        e1 = [v[1][i] - v[0][i] for i in range(3)]
        e2 = [v[3][i] - v[0][i] for i in range(3)]
        normal_z = e1[0] * e2[1] - e1[1] * e2[0]
        # Vista de fora, tl→tr→bl gira no sentido horário na tela (y para cima): normal aponta para -z.
        if normal_z >= 0:
            continue
        rx, ry, rw, rh = geo.regioes_uv(cubo)[face]
        if rw <= 0 or rh <= 0:
            continue
        profundidade = sum(p[2] for p in v) / 4
        f = _sombra(cantos)
        tl, tr, br, bl = v
        for j in range(rh):
            for i in range(rw):
                tx, ty = rx + i, ry + j
                if not (0 <= tx < textura.width and 0 <= ty < textura.height):
                    continue
                cor = px[tx, ty]
                if cor[3] == 0:
                    continue

                def ponto(s: float, t: float):
                    topo = [tl[k] + (tr[k] - tl[k]) * s for k in range(2)]
                    base = [bl[k] + (br[k] - bl[k]) * s for k in range(2)]
                    return (topo[0] + (base[0] - topo[0]) * t, topo[1] + (base[1] - topo[1]) * t)

                quad = [ponto(i / rw, j / rh), ponto((i + 1) / rw, j / rh),
                        ponto((i + 1) / rw, (j + 1) / rh), ponto(i / rw, (j + 1) / rh)]
                saida.append((profundidade, quad, (int(cor[0] * f), int(cor[1] * f), int(cor[2] * f), 255)))
    return saida


def desenhar(modelo: geo.Modelo, textura: Image.Image, poses, yaw: float, pitch: float, tamanho: int = PAINEL) -> Image.Image:
    quads = _quads(modelo, textura, poses, yaw, pitch)
    img = Image.new("RGBA", (tamanho, tamanho), FUNDO)
    if not quads:
        return img
    xs = [p[0] for _, q, _ in quads for p in q]
    ys = [p[1] for _, q, _ in quads for p in q]
    largura, altura = max(xs) - min(xs), max(ys) - min(ys)
    escala = (tamanho * 0.85) / max(largura, altura, 1e-6)
    cx, cy = (max(xs) + min(xs)) / 2, (max(ys) + min(ys)) / 2
    d = ImageDraw.Draw(img)
    for _, quad, cor in sorted(quads, key=lambda q: q[0]):
        pts = [(tamanho / 2 + (x - cx) * escala, tamanho / 2 - (y - cy) * escala) for x, y in quad]
        d.polygon(pts, fill=cor, outline=cor)
    return img


def conferir(modelo_p: Path, textura_p: Path, anim_p: Path | None, nome: str | None, tempos: list[float],
             tocos: bool = False) -> Image.Image:
    for p in (modelo_p, textura_p, anim_p):
        if p is not None and not p.is_file():
            raise FileNotFoundError(f"arquivo não encontrado: {p}")
    modelo = geo.ler_modelo(modelo_p)
    if not tocos:
        # Tocos só aparecem quando a parte quebra; o jogo os esconde por código.
        modelo.ossos = {n: o for n, o in modelo.ossos.items() if not n.endswith("_toco")}
    textura = Image.open(textura_p).convert("RGBA")
    if textura.size != (modelo.largura_textura, modelo.altura_textura):
        raise ValueError(f"textura {textura.size} difere do modelo ({modelo.largura_textura}, {modelo.altura_textura})")
    animacao = None
    if anim_p is not None:
        animacoes = geo.ler_animacoes(anim_p)
        if nome not in animacoes:
            raise KeyError(f"animação {nome!r} não existe; há: {', '.join(animacoes)}")
        animacao = animacoes[nome]
    linhas = tempos or [0.0]
    folha = Image.new("RGBA", (PAINEL * len(VISTAS), PAINEL * len(linhas)), FUNDO)
    d = ImageDraw.Draw(folha)
    for li, t in enumerate(linhas):
        poses = geo.pose(animacao, t)
        for ci, (rotulo, (yaw, pitch)) in enumerate(VISTAS.items()):
            folha.paste(desenhar(modelo, textura, poses, yaw, pitch), (ci * PAINEL, li * PAINEL))
            d.text((ci * PAINEL + 4, li * PAINEL + 4), f"{rotulo}  {nome or 'repouso'} t={t:.2f}s", fill=(255, 255, 255, 255))
    return folha


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("modelo", type=Path)
    ap.add_argument("textura", type=Path)
    ap.add_argument("--anim", type=Path)
    ap.add_argument("--nome")
    ap.add_argument("--t", type=float, action="append", default=[])
    ap.add_argument("--tocos", action="store_true", help="mostra os ossos *_toco (parte quebrada)")
    ap.add_argument("-o", "--saida", type=Path, required=True)
    a = ap.parse_args(argv)
    if a.anim is not None and a.nome is None:
        ap.error("--anim exige --nome")
    try:
        folha = conferir(a.modelo, a.textura, a.anim, a.nome, a.t, a.tocos)
    except (FileNotFoundError, ValueError, KeyError) as e:
        print(f"conferir: {e}", file=sys.stderr)
        return 2
    a.saida.parent.mkdir(parents=True, exist_ok=True)
    folha.save(a.saida)
    print(f"conferir: {a.saida} ({geo.ler_modelo(a.modelo).total_cubos} cubos)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
