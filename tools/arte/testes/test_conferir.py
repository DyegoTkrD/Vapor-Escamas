import json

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
