"""Broches das classes (PLAN-0011): densidade do corpo, um por classe, silhuetas diferentes."""
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent.parent / "modelos"))
import broche  # noqa: E402

CLASSES = Path(__file__).resolve().parents[3] / "src/main/resources/data/vaporescama/rpg/classe"


def _silhueta(img):
    return {(x, y) for x in range(img.width) for y in range(img.height) if img.getpixel((x, y))[3] > 0}


def test_um_broche_por_classe_do_jogo():
    assert set(broche.DESENHOS) == {p.stem for p in CLASSES.glob("*.json")}


def test_5x5_com_silhuetas_diferentes():
    a, b = (broche.broche(c) for c in ("cacador", "engenheiro"))
    assert a.size == b.size == (5, 5)
    assert all(len(linha) == 5 for d in broche.DESENHOS.values() for linha in d) and all(len(d) == 5 for d in broche.DESENHOS.values())
    sa, sb = _silhueta(a), _silhueta(b)
    assert len(sa ^ sb) >= 8, "silhuetas parecidas demais para distinguir de longe"
