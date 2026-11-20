import json
import math

import pytest
from PIL import Image

import conferir
import geo

CORES = {"north": (200, 0, 0), "east": (0, 200, 0), "south": (0, 0, 200),
         "west": (200, 200, 0), "up": (200, 0, 200), "down": (0, 200, 200)}


def _modelo(tmp_path, rotacao=(0, 0, 0)):
    m = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.t", "texture_width": 64, "texture_height": 32},
        "bones": [{"name": "b", "pivot": [0, 8, 0], "rotation": list(rotacao),
                   "cubes": [{"origin": [-8, 0, -8], "size": [16, 16, 16], "uv": [0, 0]}]}]}]}
    caminho = tmp_path / "t.geo.json"
    caminho.write_text(json.dumps(m))
    tex = Image.new("RGBA", (64, 32), (0, 0, 0, 0))
    cubo = geo.ler_modelo(caminho).ossos["b"].cubos[0]
    for face, (x, y, w, h) in geo.regioes_uv(cubo).items():
        for i in range(w):
            for j in range(h):
                tex.putpixel((x + i, y + j), (*CORES[face], 255))
    tp = tmp_path / "t.png"
    tex.save(tp)
    return caminho, tp


def _centro(caminho, tp, vista):
    yaw, pitch = conferir.VISTAS[vista]
    img = conferir.desenhar(geo.ler_modelo(caminho), Image.open(tp).convert("RGBA"), {}, yaw, pitch)
    return img.getpixel((img.width // 2, img.height // 2))[:3]


def _sombreada(face):
    f = conferir.SOMBRA[face]
    return tuple(int(c * f) for c in CORES[face])


def test_frente_mostra_a_face_norte(tmp_path):
    assert _centro(*_modelo(tmp_path), "frente") == _sombreada("north")


def test_lado_mostra_a_face_leste(tmp_path):
    assert _centro(*_modelo(tmp_path), "lado") == _sombreada("east")


def test_osso_girado_90_em_y_mostra_face_lateral_de_frente(tmp_path):
    cor = _centro(*_modelo(tmp_path, (0, 90, 0)), "frente")
    # A face lateral chega à frente com o sombreamento de quem está de frente.
    assert cor in {tuple(int(c * conferir.SOMBRA["north"]) for c in CORES[f]) for f in ("east", "west")}


def test_tres_quartos_mostra_topo(tmp_path):
    caminho, tp = _modelo(tmp_path)
    yaw, pitch = conferir.VISTAS["3/4"]
    img = conferir.desenhar(geo.ler_modelo(caminho), Image.open(tp).convert("RGBA"), {}, yaw, pitch)
    cores = {img.getpixel((x, y))[:3] for x in range(0, img.width, 4) for y in range(0, img.height, 4)}
    assert _sombreada("up") in cores and _sombreada("north") in cores and _sombreada("east") in cores


def test_textura_inexistente_da_erro_sem_imagem(tmp_path):
    caminho, _ = _modelo(tmp_path)
    saida = tmp_path / "s.png"
    assert conferir.main([str(caminho), str(tmp_path / "nao.png"), "-o", str(saida)]) == 2
    assert not saida.exists()


def test_animacao_interpola_rotacao():
    anim = {"bones": {"b": {"rotation": {"0.0": [0, 0, 0], "1.0": [0, 90, 0]}}}}
    assert geo.pose(anim, 0.5)["b"].rotacao == pytest.approx((0, 45, 0))


def _geckolib(ossos, ponta, nome):
    """Ponto no mundo como a GeckoLib 4.9.3 o desenha: pivô e cubo com X espelhado, osso girado por (-x, -y, z) em Z·Y·X
    destro; o espelho volta no fim para comparar no espaço do arquivo."""
    def rot(eixo, a):
        c, s = math.cos(math.radians(a)), math.sin(math.radians(a))
        return {"x": [[1, 0, 0], [0, c, -s], [0, s, c]], "y": [[c, 0, s], [0, 1, 0], [-s, 0, c]],
                "z": [[c, -s, 0], [s, c, 0], [0, 0, 1]]}[eixo]

    def mul(m, p):
        return [sum(m[i][k] * p[k] for k in range(3)) for i in range(3)]

    p = [-ponta[0], ponta[1], ponta[2]]
    while nome is not None:
        b = ossos[nome]
        piv = [-b["pivot"][0], b["pivot"][1], b["pivot"][2]]
        rx, ry, rz = b.get("rotation", (0, 0, 0))
        q = [p[i] - piv[i] for i in range(3)]
        q = mul(rot("z", rz), mul(rot("y", -ry), mul(rot("x", -rx), q)))
        p = [q[i] + piv[i] for i in range(3)]
        nome = b.get("parent")
    return (-p[0], p[1], p[2])


def test_rotacao_do_osso_bate_com_a_geckolib(tmp_path):
    # PLAN-0024, jogo 1: a prévia girava Y e Z ao contrário do jogo e escondeu as pernas cruzadas da aranha.
    ossos = {"pai": {"name": "pai", "pivot": [3, 10, -2], "rotation": [20, -30, 40]},
             "filho": {"name": "filho", "parent": "pai", "pivot": [8, 14, 1], "rotation": [-15, 50, 35],
                       "cubes": [{"origin": [8, 13, 0], "size": [12, 2, 2], "uv": [0, 0]}]}}
    caminho = tmp_path / "r.geo.json"
    caminho.write_text(json.dumps({"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.r", "texture_width": 64, "texture_height": 32},
        "bones": list(ossos.values())}]}))
    m = geo.matrizes_ossos(geo.ler_modelo(caminho), {})["filho"]
    for ponta in ((20, 15, 2), (8, 13, 0), (14, 13, 2)):
        assert geo.aplicar(m, ponta) == pytest.approx(_geckolib(ossos, ponta, "filho"))


def test_z_positivo_abaixa_osso_do_lado_esquerdo(tmp_path):
    # Braço ao longo de +X (lado esquerdo) com Z +35: no jogo a ponta desce, não sobe.
    caminho = tmp_path / "z.geo.json"
    caminho.write_text(json.dumps({"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.z", "texture_width": 64, "texture_height": 32},
        "bones": [{"name": "b", "pivot": [0, 10, 0], "rotation": [0, 0, 35], "cubes": []}]}]}))
    m = geo.matrizes_ossos(geo.ler_modelo(caminho), {})["b"]
    assert geo.aplicar(m, (16, 10, 0))[1] < 10
