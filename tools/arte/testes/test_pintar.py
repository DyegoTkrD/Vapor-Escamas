import hashlib
import json

import geo
import materiais
import pintar


def _geo(tmp_path, cubos):
    m = {"format_version": "1.12.0", "minecraft:geometry": [{
        "description": {"identifier": "geometry.t", "texture_width": 16, "texture_height": 16},
        "bones": [{"name": f"b{i}", "pivot": [0, 0, 0], "cubes": [{"origin": [0, 0, 0], "size": s, "uv": [0, 0]}]}
                  for i, s in enumerate(cubos)]}]}
    p = tmp_path / "t.geo.json"
    p.write_text(json.dumps(m))
    return p


def test_mesma_semente_mesma_face():
    a = materiais.face("latao", 16, 16, "b", "0", "north")
    b = materiais.face("latao", 16, 16, "b", "0", "north")
    assert hashlib.sha256(repr(a).encode()).digest() == hashlib.sha256(repr(b).encode()).digest()


def test_todo_material_cobre_a_face_inteira():
    for m in materiais.MATERIAIS:
        g = materiais.face(m, 7, 5, "x")
        assert len(g) == 5 and all(len(l) == 7 and all(c[3] == 255 for c in l) for l in g), m


def test_auto_uv_sem_sobreposicao_e_textura_cheia(tmp_path):
    p = _geo(tmp_path, [[8, 8, 8], [4, 12, 2], [16, 2, 6], [1, 1, 1], [3, 0, 9]])
    pintar.auto_uv(p)
    modelo = geo.ler_modelo(p)
    assert pintar.checar_sobreposicao(modelo) == []
    tex, _ = pintar.pintar(modelo, {"padrao": "escama"})
    for _nome, _ci, _face, (x, y, w, h) in pintar._regioes(modelo):
        assert all(tex.getpixel((x + i, y + j))[3] == 255 for i in range(w) for j in range(h))


def test_uv_sobreposto_e_detectado(tmp_path):
    modelo = geo.ler_modelo(_geo(tmp_path, [[4, 4, 4], [4, 4, 4]]))
    assert pintar.checar_sobreposicao(modelo)


def test_brasa_vai_para_a_mascara_de_brilho(tmp_path):
    p = _geo(tmp_path, [[4, 4, 4], [4, 4, 4]])
    pintar.auto_uv(p)
    modelo = geo.ler_modelo(p)
    _, brilho = pintar.pintar(modelo, {"padrao": "escama", "ossos": {"b1": "brasa"}})
    assert brilho is not None
    acesos = {n for n, _, _, (x, y, w, h) in pintar._regioes(modelo) if brilho.getpixel((x, y))[3] == 255}
    assert acesos == {"b1"}


def test_estagio_2_contem_o_1(tmp_path):
    p = _geo(tmp_path, [[6, 6, 6]])
    pintar.auto_uv(p)
    c1, c2 = pintar.rachaduras(geo.ler_modelo(p), ["b0"], 2, "chifre")
    pts1 = {(x, y) for x in range(c1.width) for y in range(c1.height) if c1.getpixel((x, y))[3]}
    pts2 = {(x, y) for x in range(c2.width) for y in range(c2.height) if c2.getpixel((x, y))[3]}
    assert pts1 and pts1 < pts2
