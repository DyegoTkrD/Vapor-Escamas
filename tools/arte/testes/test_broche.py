"""Broches das classes (PLAN-0011): densidade do corpo, um por classe, silhuetas diferentes."""
import itertools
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
    assert all(broche.broche(c).size == (5, 5) for c in broche.DESENHOS)
    assert all(len(linha) == 5 for d in broche.DESENHOS.values() for linha in d) and all(len(d) == 5 for d in broche.DESENHOS.values())
    for a, b in itertools.combinations(broche.DESENHOS, 2):  # PLAN-0032: com o Artilheiro, todo par
        sa, sb = _silhueta(broche.broche(a)), _silhueta(broche.broche(b))
        assert len(sa ^ sb) >= 8, f"silhuetas de {a} e {b} parecidas demais para distinguir de longe"
