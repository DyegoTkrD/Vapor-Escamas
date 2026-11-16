"""Broches das classes (PLAN-0011): um por classe, presos no peito do jogador e vistos por todos.

    uv run modelos/broche.py ../../src/main/resources/assets/vaporescama/textures/entity/broche

5x5 pixels, a densidade do corpo do jogador (16 por bloco): a camada desenha a principal com 5/16 de bloco. Silhuetas
diferentes para se distinguirem de longe: o Caçador é um chifre (rampa da parte quebrável), o Engenheiro uma
engrenagem de latão com o vidro do manômetro no meio. Sem brasa: ela é reservada para calor e perigo.
"""
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

VAZIO = (0, 0, 0, 0)
LADO = 5
CORES = {
    "L": m.hexa(m.RAMPAS["latao"][0]), "A": m.hexa(m.RAMPAS["latao"][1]), "S": m.hexa(m.RAMPAS["latao"][2]),
    "p": m.hexa("#E8E4DA"), "q": m.hexa("#BDB8AC"), "r": m.hexa(m.RAMPAS["parte"][0]),  # chifre: osso claro até a base
    "V": m.hexa(m.RAMPAS["vapor"][0]), "F": m.FULIGEM,
}
DESENHOS = {
    # chifre curvo subindo para a direita, ponta clara, base mais escura
    "cacador": (
        "....p",
        "...pq",
        "..qq.",
        "rrq..",
        "rr...",
    ),
    # engrenagem de latão (dentes nos cantos de cada lado) com o vidro do manômetro e o ponteiro
    "engenheiro": (
        ".L.A.",
        "LAAAS",
        ".AVF.",
        "LASSS",
        ".S.S.",
    ),
}


def broche(classe: str) -> Image.Image:
    img = Image.new("RGBA", (LADO, LADO), VAZIO)
    for y, linha in enumerate(DESENHOS[classe]):
        for x, c in enumerate(linha):
            if c != ".":
                img.putpixel((x, y), CORES[c])
    return img


def main(saida: Path):
    saida.mkdir(parents=True, exist_ok=True)
    for classe in DESENHOS:
        broche(classe).save(saida / f"{classe}.png")
    print(f"broches: {', '.join(DESENHOS)} em {saida}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
