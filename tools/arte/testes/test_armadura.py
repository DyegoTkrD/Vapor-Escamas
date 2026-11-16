"""Camadas vestidas da armadura (PLAN-0009): o UV bate com o modelo humanoide do jogo e nada vaza para fora dele."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import armadura  # noqa: E402


def test_uv_do_modelo_humanoide_do_jogo():
    # Faces da frente conhecidas da textura de armadura do jogo base (64x32).
    assert armadura.regioes("cabeca")["north"] == (8, 8, 8, 8)
    assert armadura.regioes("corpo")["north"] == (20, 20, 8, 12)
    assert armadura.regioes("braco")["north"] == (44, 20, 4, 12)
    assert armadura.regioes("perna")["north"] == (4, 20, 4, 12)


def _usados(partes):
    px = set()
    for p in partes:
        for x, y, w, h in armadura.regioes(p).values():
            px |= {(x + dx, y + dy) for dx in range(w) for dy in range(h)}
    return px


def test_camadas_so_pintam_dentro_das_partes():
    for img, partes in ((armadura.camada_1(), ("cabeca", "corpo", "braco", "perna")), (armadura.camada_2(), ("corpo", "perna"))):
        assert img.size == (64, 32)
        dentro = _usados(partes)
        pintados = {(x, y) for x in range(64) for y in range(32) if img.getpixel((x, y))[3] > 0}
        assert pintados, "camada vazia"
        assert pintados <= dentro, sorted(pintados - dentro)[:5]


def test_bota_e_cinto_deixam_o_resto_vazio():
    x, y, w, h = armadura.regioes("perna")["north"]
    c1 = armadura.camada_1()
    assert c1.getpixel((x, y))[3] == 0, "a bota pintou o alto da perna"
    assert c1.getpixel((x, y + h - 1))[3] > 0, "a bota não pintou o pé"
    x, y, w, h = armadura.regioes("corpo")["north"]
    c2 = armadura.camada_2()
    assert c2.getpixel((x, y))[3] == 0, "a calça pintou o peito"
    assert c2.getpixel((x, y + h - 1))[3] > 0, "a calça não pintou o cinto"


def test_elmo_deixa_os_olhos_de_fora():
    x, y, w, h = armadura.regioes("cabeca")["north"]
    c1 = armadura.camada_1()
    for dx in range(1, w - 1):
        assert c1.getpixel((x + dx, y + armadura.OLHOS))[3] == 0, f"a viseira cobre o olho em x={dx}"
    assert c1.getpixel((x, y + armadura.OLHOS))[3] > 0, "a fresta vazou a borda do elmo"
    assert c1.getpixel((x + 1, y + armadura.OLHOS - 1))[3] > 0, "sem a aba acima da fresta"


def test_costas_tem_detalhe_proprio():
    # Relato do Dyego: as costas eram "tudo uma coisa só". Peitoral com válvula de latão, cinta de ferro estelar e juntas.
    x, y, w, h = armadura.regioes("corpo")["south"]
    c1 = armadura.camada_1()
    cores = {c1.getpixel((x + dx, y + dy)) for dx in range(w) for dy in range(h)}
    for cor, nome in ((armadura.LAT, "latão da válvula"), (armadura.EST, "cinta de ferro estelar"), (armadura.MORNO, "brasa do manômetro")):
        assert cor in cores, f"costas do peitoral sem {nome}"
    x, y, w, h = armadura.regioes("perna")["south"]
    c2 = armadura.camada_2()
    assert armadura.EST in {c2.getpixel((x + dx, y + dy)) for dx in range(w) for dy in range(h)}, "costas da calça sem cinta"
