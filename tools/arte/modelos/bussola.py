"""Bússola de vapor (PLAN-0014): 32 quadros do ponteiro e os modelos de item com os overrides de "angle".
A bússola de pressão (PLAN-0025) é a mesma com o aro de cinábrio, a cor do tier 2 (a do aparato médio do PLAN-0022).

Mesma convenção da bússola do jogo: o quadro 16 aponta para cima (o alvo à frente), cada quadro seguinte gira 1/32 de
volta no sentido horário; o override de ângulo a usa o quadro (16 + round(32·a)) mod 32.

    uv run modelos/bussola.py ../../src/main/resources/assets/vaporescama
"""
import json
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

NOME = "bussola_de_vapor"
PRESSAO = "bussola_de_pressao"
QUADROS = 32
VAZIO = (0, 0, 0, 0)
LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
FER_L, FER, FER_S = (m.hexa(c) for c in m.RAMPAS["ferro"])
FUL = m.FULIGEM
PONTA, AGULHA = m.BRASA[1], m.BRASA[0]
CIN_L, CIN, CIN_S = (m.hexa(c) for c in m.RAMPAS["cinabrio"])
AROS = {NOME: (LAT_L, LAT, LAT_S), PRESSAO: (CIN_L, CIN, CIN_S)}
CX, CY, R = 7.5, 8.5, 6.4  # mostrador redondo, um pouco abaixo do meio (a válvula fica em cima)


def caixa(nome=NOME):
    """Caixa (aro de latão, ou de cinábrio na de pressão) com mostrador escuro, rebites e a válvula de cima; sem o ponteiro."""
    ARO_L, ARO, ARO_S = AROS[nome]
    img = Image.new("RGBA", (16, 16), VAZIO)
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - CX, y - CY)
            if d <= R:
                if d > R - 1.3:  # aro: luz em cima à esquerda, sombra embaixo à direita
                    lado = (x - CX) + (y - CY)
                    c = ARO_L if lado < -2 else ARO_S if lado > 2 else ARO
                elif d > R - 1.9:
                    c = FUL
                else:
                    c = FER_S if (x + y) % 7 else FER  # mostrador de ferro escuro, marcas leves
                img.putpixel((x, y), c)
    for x, y in ((7, 0), (8, 0), (7, 1), (8, 1)):  # válvula de cima
        img.putpixel((x, y), LAT_L if y == 0 else LAT_S)
    for x, y in ((CX, CY - R + 1.6), (CX + R - 1.6, CY), (CX, CY + R - 1.6), (CX - R + 1.6, CY)):  # marcas dos quatro pontos
        img.putpixel((round(x), round(y)), LAT)
    return img


def quadro(i, nome=NOME):
    """Quadro i: o ponteiro de brasa a (i − 16)/32 de volta, horário a partir de cima, com a cauda curta de ferro."""
    img = caixa(nome)
    th = (i - 16) / QUADROS * 2 * math.pi
    dx, dy = math.sin(th), -math.cos(th)
    for k in range(1, 9):
        t = k * 0.5
        x, y = round(CX + dx * t), round(CY + dy * t)
        img.putpixel((x, y), PONTA if t > 2.5 else AGULHA)
    x, y = round(CX - dx * 1.5), round(CY - dy * 1.5)
    img.putpixel((x, y), FER_L)
    img.putpixel((round(CX), round(CY)), LAT_L)  # eixo
    return img


def quadro_do_angulo(k):
    return (16 + k) % QUADROS


def modelos(nome=NOME):
    """Modelo principal (quadro 16, overrides de angle como a bússola do jogo) e um modelo por quadro."""
    base = {"parent": "minecraft:item/generated", "textures": {"layer0": f"vaporescama:item/{nome}_16"}, "overrides": []}
    for k in range(QUADROS + 1):
        a = max(0.0, (k - 0.5) / QUADROS)
        f = quadro_do_angulo(k)
        alvo = f"vaporescama:item/{nome}" if f == 16 else f"vaporescama:item/{nome}_{f:02d}"
        base["overrides"].append({"predicate": {"angle": a}, "model": alvo})
    quadros = {f"{nome}_{i:02d}": {"parent": "minecraft:item/generated", "textures": {"layer0": f"vaporescama:item/{nome}_{i:02d}"}}
               for i in range(QUADROS) if i != 16}
    return base, quadros


def main(raiz: Path):
    tex, mod = raiz / "textures" / "item", raiz / "models" / "item"
    tex.mkdir(parents=True, exist_ok=True)
    mod.mkdir(parents=True, exist_ok=True)
    for nome in AROS:
        for i in range(QUADROS):
            quadro(i, nome).save(tex / f"{nome}_{i:02d}.png")
        base, quadros = modelos(nome)
        (mod / f"{nome}.json").write_text(json.dumps(base, indent=2) + "\n")
        for q, m_ in quadros.items():
            (mod / f"{q}.json").write_text(json.dumps(m_, indent=2) + "\n")
    print(f"bussola: {QUADROS} quadros de {len(AROS)} bússolas em {raiz}")


if __name__ == "__main__":
    main(Path(sys.argv[1]))
