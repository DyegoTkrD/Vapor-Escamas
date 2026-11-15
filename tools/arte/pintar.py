"""Pinta a textura de um modelo com o kit de materiais.

    uv run pintar.py modelo.geo.json modelo.materiais.json -o textura.png [--auto-uv]

`modelo.materiais.json`:
    {"padrao": "escama",
     "ossos": {"chifre": "parte", "corpo.down": "ventre", "cabeca#2": "olho"},
     "partes": {"chifre": ["chifre"], "cauda": ["cauda", "cauda_ponta"]},
     "estagios": 2}

Saídas, ao lado de `textura.png`:
- `textura.png` — a textura
- `textura_glowmask.png` — só os texels emissivos (a GeckoLib acende pelo sufixo), se houver
- `textura_<parte>_rachado<N>.png` — rachaduras de cada parte quebrável, por estágio (camadas transparentes)

`--auto-uv` reorganiza o UV de caixa de todos os cubos e reescreve o `.geo.json` (largura e altura da textura incluídas).
"""
from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

from PIL import Image

import geo
import materiais


def _tamanho_caixa(cubo: geo.Cubo) -> tuple[int, int]:
    w, h, d = (int(math.floor(t)) for t in cubo.tamanho)
    return 2 * (w + d), h + d


def auto_uv(caminho: Path) -> None:
    """Prateleiras, do cubo mais alto para o mais baixo; textura em potência de 2."""
    dados = json.loads(caminho.read_text(encoding="utf-8"))
    g = dados["minecraft:geometry"][0]
    cubos = [c for b in g["bones"] for c in b.get("cubes", [])]
    medidas = []
    for c in cubos:
        cb = geo.Cubo(tuple(c["origin"]), tuple(c["size"]), (0, 0))
        medidas.append(_tamanho_caixa(cb))
    largura = 64
    while True:
        x = y = alt_linha = 0
        posicoes = {}
        for i in sorted(range(len(cubos)), key=lambda k: -medidas[k][1]):
            w, h = medidas[i]
            if w > largura:
                break
            if x + w > largura:
                x, y, alt_linha = 0, y + alt_linha, 0
            posicoes[i] = (x, y)
            x += w
            alt_linha = max(alt_linha, h)
        altura_usada = y + alt_linha
        if len(posicoes) == len(cubos) and altura_usada <= largura:
            break
        largura *= 2
    altura = 1 << max(0, math.ceil(math.log2(max(1, altura_usada))))
    for i, c in enumerate(cubos):
        c["uv"] = list(posicoes[i])
    g["description"]["texture_width"], g["description"]["texture_height"] = largura, max(altura, 16)
    caminho.write_text(json.dumps(dados, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def _material(config: dict, osso: str, ci: int, face: str) -> str:
    """Do mais específico ao mais geral: osso#cubo.face, osso#cubo, osso.face, osso, padrão."""
    ossos = config.get("ossos", {})
    for chave in (f"{osso}#{ci}.{face}", f"{osso}#{ci}", f"{osso}.{face}", osso):
        if chave in ossos:
            return ossos[chave]
    return config.get("padrao", "escama")


def _regioes(modelo: geo.Modelo):
    for nome, osso in modelo.ossos.items():
        for ci, c in enumerate(osso.cubos):
            for face, r in geo.regioes_uv(c).items():
                if r[2] > 0 and r[3] > 0:
                    yield nome, ci, face, r


def checar_sobreposicao(modelo: geo.Modelo) -> list[str]:
    dono: dict[tuple[int, int], str] = {}
    erros = []
    for nome, ci, face, (x, y, w, h) in _regioes(modelo):
        if x + w > modelo.largura_textura or y + h > modelo.altura_textura:
            erros.append(f"{nome}[{ci}].{face} sai da textura")
            continue
        for i in range(w):
            for j in range(h):
                quem = dono.setdefault((x + i, y + j), f"{nome}[{ci}]")
                if quem != f"{nome}[{ci}]":
                    erros.append(f"{nome}[{ci}].{face} sobrepõe {quem} em ({x + i},{y + j})")
                    break
            else:
                continue
            break
    return erros


def pintar(modelo: geo.Modelo, config: dict) -> tuple[Image.Image, Image.Image | None]:
    tex = Image.new("RGBA", (modelo.largura_textura, modelo.altura_textura), (0, 0, 0, 0))
    brilho = Image.new("RGBA", tex.size, (0, 0, 0, 0))
    acendeu = False
    for nome, ci, face, (x, y, w, h) in _regioes(modelo):
        mat = _material(config, nome, ci, face)
        grade = materiais.face(mat, w, h, nome, str(ci), face)
        for j in range(h):
            for i in range(w):
                tex.putpixel((x + i, y + j), grade[j][i])
                if mat in materiais.EMISSIVOS:
                    brilho.putpixel((x + i, y + j), grade[j][i])
                    acendeu = True
    return tex, (brilho if acendeu else None)


def rachaduras(modelo: geo.Modelo, ossos: list[str], estagios: int, parte: str) -> list[Image.Image]:
    """Estágio N contém o N-1 e mais rachaduras: linhas de fuligem em passos de pixel."""
    rng = materiais.semente("racha", parte)
    regioes = [r for nome, _, _, r in _regioes(modelo) if nome in ossos]
    camadas, atual = [], Image.new("RGBA", (modelo.largura_textura, modelo.altura_textura), (0, 0, 0, 0))
    for _ in range(estagios):
        for (x, y, w, h) in regioes:
            if w < 2 or h < 2:
                continue
            px, py = x + rng.randrange(w), y + rng.randrange(h)
            for _passo in range(max(2, (w + h) // 3)):
                atual.putpixel((px, py), materiais.FULIGEM)
                px = min(x + w - 1, max(x, px + rng.choice((-1, 0, 1))))
                py = min(y + h - 1, max(y, py + rng.choice((0, 1))))
        camadas.append(atual.copy())
    return camadas


def main(argv: list[str] | None = None) -> int:
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument("modelo", type=Path)
    ap.add_argument("config", type=Path)
    ap.add_argument("-o", "--saida", type=Path, required=True)
    ap.add_argument("--auto-uv", action="store_true")
    a = ap.parse_args(argv)
    if a.auto_uv:
        auto_uv(a.modelo)
    modelo = geo.ler_modelo(a.modelo)
    config = json.loads(a.config.read_text(encoding="utf-8"))
    desconhecidos = {m for m in [config.get("padrao", "escama"), *config.get("ossos", {}).values()] if m not in materiais.MATERIAIS}
    sem_osso = {k.split(".")[0].split("#")[0] for k in config.get("ossos", {})} - set(modelo.ossos)
    if desconhecidos or sem_osso:
        print(f"pintar: material desconhecido {sorted(desconhecidos)}; osso inexistente {sorted(sem_osso)}", file=sys.stderr)
        return 2
    if erros := checar_sobreposicao(modelo):
        print("pintar: UV inválido (use --auto-uv):\n  " + "\n  ".join(erros[:10]), file=sys.stderr)
        return 2
    tex, brilho = pintar(modelo, config)
    a.saida.parent.mkdir(parents=True, exist_ok=True)
    tex.save(a.saida)
    base = a.saida.with_suffix("")
    if brilho is not None:
        brilho.save(f"{base}_glowmask.png")
    for parte, ossos in config.get("partes", {}).items():
        for n, camada in enumerate(rachaduras(modelo, ossos, int(config.get("estagios", 2)), parte), 1):
            camada.save(f"{base}_{parte}_rachado{n}.png")
    print(f"pintar: {a.saida} {tex.size[0]}x{tex.size[1]}, {modelo.total_cubos} cubos")
    return 0


if __name__ == "__main__":
    sys.exit(main())
