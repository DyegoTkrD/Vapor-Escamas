"""Molde de GameTest da Leviatã de rio (PLAN-0034): uma lagoa redonda com praia, em NBT de estrutura.

    python3 tools/moldes/lagoa_leviata.py src/main/resources/data/vaporescama/structure/lagoa_leviata.nbt

Só a biblioteca padrão. O GameTest só lê molde em NBT binário (armadilha do repositório); a lagoa vem pronta no molde,
com água parada (fonte em todo bloco), em vez de montada no teste: a água não precisa assentar, e o molde limpa o que
outro teste deixou. Medidas no molde (29 × 10 × 29), centro em x = z = 14:
- y 0: pedra em tudo;
- até RAIO da coluna do centro: água de y 1 a FUNDO (a superfície fica em y = FUNDO);
- fora disso, a praia: terra de y 1 a FUNDO - 1 e areia em y = FUNDO (o jogador fica de pé em y = FUNDO + 1);
- acima, ar (o GameTest limpa a caixa do molde antes de pôr).
No teste tudo fica um bloco acima: o GameTest põe o molde no y 1 relativo (pedra em 1, água de 2 a 5, de pé em 6).
"""
import gzip
import math
import struct
import sys

LADO, ALTURA, CENTRO, RAIO, FUNDO = 29, 10, 14, 7.5, 4
DATA_VERSION = 3955  # a do piso_9x9.nbt (1.21.1)


def _s(t: str) -> bytes:
    b = t.encode()
    return struct.pack(">H", len(b)) + b


def _int(nome, v):
    return b"\x03" + _s(nome) + struct.pack(">i", v)


def _lista(nome, tipo, itens):
    return b"\x09" + _s(nome) + bytes([tipo]) + struct.pack(">i", len(itens)) + b"".join(itens)


def _comp(campos: bytes) -> bytes:
    return campos + b"\x00"


def _texto(nome, v):
    return b"\x08" + _s(nome) + _s(v)


def blocos():
    """(x, y, z) → nome do bloco; ar fica de fora."""
    out = {}
    for x in range(LADO):
        for z in range(LADO):
            out[(x, 0, z)] = "minecraft:stone"
            agua = math.hypot(x - CENTRO, z - CENTRO) <= RAIO
            for y in range(1, FUNDO + 1):
                out[(x, y, z)] = "minecraft:water" if agua else ("minecraft:sand" if y == FUNDO else "minecraft:dirt")
    return out


def nbt() -> bytes:
    b = blocos()
    nomes = sorted(set(b.values()))
    paleta = [_comp(_texto("Name", n) + (b"\x0a" + _s("Properties") + _comp(_texto("level", "0")) if n == "minecraft:water" else b""))
              for n in nomes]
    lista = [_comp(_int("state", nomes.index(n)) + _lista("pos", 3, [struct.pack(">i", c) for c in p]))
             for p, n in sorted(b.items())]
    raiz = (_int("DataVersion", DATA_VERSION) + _lista("size", 3, [struct.pack(">i", v) for v in (LADO, ALTURA, LADO)])
            + _lista("palette", 10, paleta) + _lista("blocks", 10, lista) + _lista("entities", 10, []))
    return b"\x0a" + _s("") + _comp(raiz)


if __name__ == "__main__":
    # mtime fixo: o mesmo arquivo a cada geração
    with open(sys.argv[1], "wb") as f, gzip.GzipFile(filename="", fileobj=f, mode="wb", mtime=0) as g:
        g.write(nbt())
    print(f"lagoa_leviata: {len(blocos())} blocos")
