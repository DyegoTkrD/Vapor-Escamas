"""Helpers dos modelos de criatura (PLAN-0010): ossos, lado espelhado e gravação do .geo.json.

Mesmo formato do caldrax.py (que tem os seus inline): pixels, 16 px = 1 bloco, frente para -Z, lado esquerdo em +X.
"""
import json


class Esqueleto:
    def __init__(self, nome: str):
        self.nome = nome
        self.ossos = []

    def osso(self, nome, pivo, pai=None, rot=None, cubos=()):
        b = {"name": nome, "pivot": list(pivo)}
        if pai:
            b["parent"] = pai
        if rot:
            b["rotation"] = list(rot)
        b["cubes"] = [dict(origin=list(o), size=list(s), uv=[0, 0], **(resto[0] if resto else {})) for o, s, *resto in cubos]
        self.ossos.append(b)

    def lado(self, nome, pivo, pai, rot, cubos):
        """Osso do lado esquerdo (+X) e o espelho no direito (-X); pai *_esq vira *_dir no espelho."""
        self.osso(nome + "_esq", pivo, pai, rot, cubos)
        px, py, pz = pivo
        esp = [((-(o[0] + s[0]), o[1], o[2]), s, {"mirror": True}) for o, s, *_ in cubos]
        r = None if rot is None else (rot[0], -rot[1], -rot[2])
        self.osso(nome + "_dir", (-px, py, pz), pai.replace("_esq", "_dir") if pai else None, r, esp)

    def cubos(self) -> int:
        return sum(len(b["cubes"]) for b in self.ossos)

    def gravar(self, caminho, largura=2, altura=2):
        geo = {"format_version": "1.12.0", "minecraft:geometry": [{
            "description": {"identifier": f"geometry.{self.nome}", "texture_width": 64, "texture_height": 64,
                            "visible_bounds_width": largura, "visible_bounds_height": altura,
                            "visible_bounds_offset": [0, altura / 2, 0]},
            "bones": self.ossos}]}
        with open(caminho, "w", encoding="utf-8") as f:
            json.dump(geo, f, indent=2, ensure_ascii=False)
            f.write("\n")
        print(f"{self.nome}: {self.cubos()} cubos, {len(self.ossos)} ossos")


def k(*pares):
    """Keyframes {tempo: [x, y, z]}."""
    return {f"{t:.2f}": list(v) for t, v in pares}


def segura(t_fim, *pares):
    """Keyframes que chegam na pose e seguram até t_fim."""
    return k(*pares, (t_fim, pares[-1][1]))


def anim(dur, ossos, loop=False):
    a = {"animation_length": dur, "bones": ossos}
    if loop:
        a["loop"] = loop
    return a


def gravar_animacoes(caminho, nome, animacoes):
    with open(caminho, "w", encoding="utf-8") as f:
        json.dump({"format_version": "1.8.0", "animations": animacoes}, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print(f"{nome}: {len(animacoes)} animações")


Z = (0, 0, 0)
