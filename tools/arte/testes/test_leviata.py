"""Leviatã de rio (PLAN-0034): ícones, medidas do modelo que o Java usa e as juntas que só o renderizador gira."""
import json
import re
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import drops_leviata  # noqa: E402
import leviata  # noqa: E402
import leviata_animacoes  # noqa: E402

JAVA = Path(__file__).resolve().parents[3] / "src/main/java/io/github/dyegotkrd/vaporescama/entidade/Leviata.java"


def _cores(img):
    return {img.getpixel((x, y)) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3]}


def test_icones_16x16_distintos_e_deterministicos():
    imgs = {n: f() for n, f in drops_leviata.ICONES.items()}
    for n, img in imgs.items():
        assert img.size == (16, 16), n
        assert len(_cores(img)) >= 3, n
        assert list(img.getdata()) == list(drops_leviata.ICONES[n]().getdata()), n
    assert len({tuple(i.getdata()) for i in imgs.values()}) == len(imgs)


def test_segmentos_do_modelo_batem_com_o_java():
    """Leviata.CABECA_TRAS e SEGMENTO (blocos) põem as caixas do corpo; o modelo tem de ter o corpo no mesmo lugar."""
    fonte = JAVA.read_text(encoding="utf-8")
    tras = float(re.search(r"CABECA_TRAS = ([\d.]+)", fonte)[1])
    seg = float(re.search(r"SEGMENTO = ([\d.]+)", fonte)[1])
    n = int(re.search(r"SEGMENTOS = (\d+)", fonte)[1])
    assert (leviata.INICIO, leviata.COMPRIMENTO, leviata.SEGMENTOS) == (tras * 16, seg * 16, n)
    ossos = {b["name"]: b for b in leviata.e.ossos}
    for i in range(1, n + 1):
        corpo = ossos[f"corpo{i}"]
        assert corpo["parent"] == f"curva{i}"
        assert corpo["cubes"][0]["origin"][2] == leviata.INICIO + (i - 1) * leviata.COMPRIMENTO
        assert corpo["cubes"][0]["size"][2] == leviata.COMPRIMENTO


def test_juntas_curva_sem_cubo_e_sem_animacao():
    """O renderizador gira curvaN em valor absoluto a cada quadro: cubo ou animação ali seriam apagados por ele."""
    ossos = {b["name"]: b for b in leviata.e.ossos}
    curvas = [n for n in ossos if n.startswith("curva")]
    assert len(curvas) == leviata.SEGMENTOS
    assert all(not ossos[c]["cubes"] for c in curvas)
    for nome, a in leviata_animacoes.ANIMACOES.items():
        assert not set(a["bones"]) & set(curvas), nome


def test_partes_tem_osso_e_toco():
    ossos = {b["name"] for b in leviata.e.ossos}
    materiais = json.loads((Path(leviata.__file__).with_name("leviata.materiais.json")).read_text(encoding="utf-8"))
    for parte in materiais["partes"]:
        assert {parte, parte + "_toco"} <= ossos, parte
