"""Leitura de modelo (.geo.json) e animação (.animation.json) da GeckoLib, e cálculo da pose.

Coordenadas em pixels de modelo (16 = 1 bloco): X direita, Y cima, Z para trás; a frente
da criatura olha para -Z (norte), como no Blockbench.
"""
from __future__ import annotations

import json
import math
from dataclasses import dataclass, field
from pathlib import Path

Vec = tuple[float, float, float]

# Ordem das faces e posição de cada uma no UV de caixa (Blockbench, formato Bedrock).
FACES = ("north", "east", "south", "west", "up", "down")


@dataclass
class Cubo:
    origem: Vec
    tamanho: Vec
    uv: tuple[int, int]
    inflate: float = 0.0
    pivo: Vec | None = None
    rotacao: Vec = (0.0, 0.0, 0.0)
    espelhado: bool = False


@dataclass
class Osso:
    nome: str
    pai: str | None
    pivo: Vec
    rotacao: Vec
    cubos: list[Cubo] = field(default_factory=list)


@dataclass
class Modelo:
    largura_textura: int
    altura_textura: int
    ossos: dict[str, Osso]

    @property
    def total_cubos(self) -> int:
        return sum(len(o.cubos) for o in self.ossos.values())


def _vec(v, padrao=(0.0, 0.0, 0.0)) -> Vec:
    return tuple(float(x) for x in v) if v is not None else padrao  # type: ignore[return-value]


def ler_modelo(caminho: str | Path) -> Modelo:
    dados = json.loads(Path(caminho).read_text(encoding="utf-8"))
    geo = dados["minecraft:geometry"][0]
    desc = geo["description"]
    ossos: dict[str, Osso] = {}
    for b in geo.get("bones", []):
        osso = Osso(b["name"], b.get("parent"), _vec(b.get("pivot")), _vec(b.get("rotation")))
        for c in b.get("cubes", []):
            uv = c.get("uv", [0, 0])
            if isinstance(uv, dict):
                raise ValueError(f"{caminho}: osso {b['name']} usa UV por face; só UV de caixa é suportado")
            osso.cubos.append(Cubo(_vec(c["origin"]), _vec(c["size"]), (int(uv[0]), int(uv[1])),
                                   float(c.get("inflate", 0.0)), _vec(c.get("pivot"), None) if "pivot" in c else None,
                                   _vec(c.get("rotation")), bool(c.get("mirror", False))))
        ossos[osso.nome] = osso
    for o in ossos.values():
        if o.pai is not None and o.pai not in ossos:
            raise ValueError(f"{caminho}: osso {o.nome} aponta para pai inexistente {o.pai}")
    return Modelo(int(desc["texture_width"]), int(desc["texture_height"]), ossos)


def regioes_uv(cubo: Cubo) -> dict[str, tuple[int, int, int, int]]:
    """Retângulo (x, y, largura, altura) de cada face no UV de caixa."""
    u, v = cubo.uv
    w, h, d = (int(math.floor(t)) for t in cubo.tamanho)
    return {
        "east": (u, v + d, d, h),
        "north": (u + d, v + d, w, h),
        "west": (u + d + w, v + d, d, h),
        "south": (u + d + w + d, v + d, w, h),
        "up": (u + d, v, w, d),
        "down": (u + d + w, v, w, d),
    }


# ---------------------------------------------------------------- animação

def _valor_chave(k) -> Vec:
    if isinstance(k, dict):
        k = k.get("post", k.get("vector", k.get("pre")))
    if isinstance(k, (int, float)):
        return (float(k),) * 3  # type: ignore[return-value]
    # shortcut: expressão Molang vira 0; a conferência é estática
    return tuple(float(x) if isinstance(x, (int, float)) else 0.0 for x in k)  # type: ignore[return-value]


def _amostrar(canal, t: float) -> Vec | None:
    if canal is None:
        return None
    if isinstance(canal, list) or isinstance(canal, (int, float)) or (isinstance(canal, dict) and "vector" in canal):
        return _valor_chave(canal)
    chaves = sorted((float(k), _valor_chave(v)) for k, v in canal.items())
    if t <= chaves[0][0]:
        return chaves[0][1]
    for (t0, a), (t1, b) in zip(chaves, chaves[1:]):
        if t0 <= t <= t1:
            f = 0.0 if t1 == t0 else (t - t0) / (t1 - t0)
            # shortcut: catmullrom e bezier interpolados como linear; basta para conferir pose
            return tuple(x + (y - x) * f for x, y in zip(a, b))  # type: ignore[return-value]
    return chaves[-1][1]


@dataclass
class PoseOsso:
    rotacao: Vec = (0.0, 0.0, 0.0)
    posicao: Vec = (0.0, 0.0, 0.0)
    escala: Vec = (1.0, 1.0, 1.0)


def ler_animacoes(caminho: str | Path) -> dict:
    return json.loads(Path(caminho).read_text(encoding="utf-8"))["animations"]


def duracao(animacao: dict) -> float:
    return float(animacao.get("animation_length", 0.0))


def pose(animacao: dict | None, t: float) -> dict[str, PoseOsso]:
    if animacao is None:
        return {}
    saida = {}
    for nome, canais in animacao.get("bones", {}).items():
        p = PoseOsso()
        if (r := _amostrar(canais.get("rotation"), t)) is not None:
            p.rotacao = r
        if (q := _amostrar(canais.get("position"), t)) is not None:
            p.posicao = q
        if (s := _amostrar(canais.get("scale"), t)) is not None:
            p.escala = s
        saida[nome] = p
    return saida


# ---------------------------------------------------------------- transformação

Mat = list[list[float]]  # 4x4


def _mul(a: Mat, b: Mat) -> Mat:
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def _trans(x: float, y: float, z: float) -> Mat:
    return [[1, 0, 0, x], [0, 1, 0, y], [0, 0, 1, z], [0, 0, 0, 1]]


def _esc(x: float, y: float, z: float) -> Mat:
    return [[x, 0, 0, 0], [0, y, 0, 0], [0, 0, z, 0], [0, 0, 0, 1]]


def _rot(rx: float, ry: float, rz: float) -> Mat:
    """Rotação em graus, aplicada X, depois Y, depois Z (ordem da GeckoLib)."""
    x, y, z = (math.radians(a) for a in (rx, ry, rz))
    cx, sx, cy, sy, cz, sz = math.cos(x), math.sin(x), math.cos(y), math.sin(y), math.cos(z), math.sin(z)
    mx = [[1, 0, 0, 0], [0, cx, -sx, 0], [0, sx, cx, 0], [0, 0, 0, 1]]
    my = [[cy, 0, sy, 0], [0, 1, 0, 0], [-sy, 0, cy, 0], [0, 0, 0, 1]]
    mz = [[cz, -sz, 0, 0], [sz, cz, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]
    return _mul(mz, _mul(my, mx))


def _rot_bedrock(rx: float, ry: float, rz: float) -> Mat:
    """Rotação de um osso do .geo.json/.animation.json como a GeckoLib a desenha, no espaço do arquivo.

    A GeckoLib 4.9.3 espelha o X do pivô (BakedModelFactory.Builtin.constructBone) e da origem dos cubos
    (constructCube) e gira o osso por (-x, -y, z), em Z·Y·X destro (RenderUtil.rotateMatrixAroundBone). Desfeito o espelho, no espaço do arquivo isso é (-x, +y, -z): só o X sai invertido.
    Até a rodada de jogo 1 do PLAN-0024 a prévia usava (-x, -y, z) sem o espelho, e mostrava Y e Z ao contrário do jogo.
    """
    return _rot(-rx, ry, -rz)


def _em_torno(pivo: Vec, m: Mat) -> Mat:
    return _mul(_trans(*pivo), _mul(m, _trans(-pivo[0], -pivo[1], -pivo[2])))


def aplicar(m: Mat, p: Vec) -> Vec:
    return tuple(m[i][0] * p[0] + m[i][1] * p[1] + m[i][2] * p[2] + m[i][3] for i in range(3))  # type: ignore[return-value]


def matrizes_ossos(modelo: Modelo, poses: dict[str, PoseOsso]) -> dict[str, Mat]:
    """Matriz de cada osso no espaço do modelo, compondo a cadeia de pais."""
    cache: dict[str, Mat] = {}

    def de(nome: str) -> Mat:
        if nome in cache:
            return cache[nome]
        o = modelo.ossos[nome]
        p = poses.get(nome, PoseOsso())
        rx, ry, rz = (o.rotacao[0] + p.rotacao[0], o.rotacao[1] + p.rotacao[1], o.rotacao[2] + p.rotacao[2])
        local = _mul(_trans(*p.posicao), _em_torno(o.pivo, _mul(_rot_bedrock(rx, ry, rz), _esc(*p.escala))))
        m = local if o.pai is None else _mul(de(o.pai), local)
        cache[nome] = m
        return m

    for nome in modelo.ossos:
        de(nome)
    return cache


def faces_mundo(modelo: Modelo, poses: dict[str, PoseOsso]):
    """Gera (osso, cubo, face, [4 cantos no espaço do modelo]). Cantos em ordem: topo-esq, topo-dir, baixo-dir, baixo-esq
    da face vista de fora, que é a ordem da textura (u para a direita, v para baixo)."""
    mats = matrizes_ossos(modelo, poses)
    for nome, osso in modelo.ossos.items():
        for c in osso.cubos:
            i = c.inflate
            x0, y0, z0 = (c.origem[k] - i for k in range(3))
            x1, y1, z1 = (c.origem[k] + c.tamanho[k] + i for k in range(3))
            m = mats[nome]
            if c.pivo is not None and any(c.rotacao):
                m = _mul(m, _em_torno(c.pivo, _rot_bedrock(*c.rotacao)))
            cantos = {
                "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
                "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
                "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
                "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
                "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
                "down": [(x1, y0, z0), (x0, y0, z0), (x0, y0, z1), (x1, y0, z1)],
            }
            if c.espelhado:
                cantos["east"], cantos["west"] = cantos["west"], cantos["east"]
            for face in FACES:
                yield nome, c, face, [aplicar(m, p) for p in cantos[face]]
