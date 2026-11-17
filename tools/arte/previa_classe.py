"""Prévia da aba Classe do diário (PLAN-0021), nas posições da `TelaDiario.bloco`: as duas classes nas duas páginas,
com e sem os botões "Escolher", e onde o texto de cada bloco acaba.

    uv run previa_classe.py ../.. ../../build/previa-diario

Os degraus de cada perk ficam na dica do mouse (revisão, rodada 1), não na página. A quebra de linha usa a largura da
fonte do jogo (`previa_diario.largura`).
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import ImageDraw

from previa_diario import ESQ, DIR, TOPO, A, PAGINA, MIUDO, TINTA, APAGADO, ATIVO, BRANCO, Folha, Repo

BOTAO_Y = A - 30
FRACOES = {"dano_parte", "tombo_extra", "recarga_esquiva", "folego_esquiva", "economia_vapor", "manometro_exato"}
NIVEL, TETO = 7, 5


def _valor(perk: str, v: float) -> str:
    if perk == "manometro_exato":
        return ""
    return f"{round(v * 100)}%" if perk in FRACOES else f"{v:g}"


def _bloco(f: Folha, classe: str, perks: dict, x: int, y: float, sufixo: str) -> float:
    f.png(f.repo.assets / f"textures/entity/broche/{classe}.png", x, y, (15, 15))
    y = max(f.texto(f.repo.t(f"vaporescama.classe.{classe}") + sufixo, x + 18, y + 4, negrito=True), y + 15) + 2
    y = f.texto(f.repo.t(f"vaporescama.classe.{classe}.foco"), x, y, APAGADO, MIUDO) + 4
    for perk, degraus in sorted(perks.items()):
        d = sorted((int(n), v) for n, v in degraus.items())
        ativos = [v for n, v in d if n <= NIVEL]
        v = ativos[-1] if ativos else d[0][1]
        y = f.texto(f.repo.t(f"vaporescama.perk.{perk}", _valor(perk, v)), x, y, ATIVO if ativos else TINTA, MIUDO) + 2
    return y


def gerar(raiz: Path, saida: Path) -> list[tuple[Path, str, float, int]]:
    """(arquivo, classe, fim do bloco, limite) de cada caso: língua, ordem das classes, com e sem botões."""
    casos = []
    for lingua in ("pt_br", "en_us"):
        repo = Repo(raiz, lingua)
        classes = {c: repo.json(f"data/vaporescama/rpg/classe/{c}.json")["perks"] for c in ("cacador", "engenheiro")}
        for ordem in (("cacador", "engenheiro"), ("engenheiro", "cacador")):
            for botoes in (True, False):
                f = Folha(repo)
                f.texto(repo.t("vaporescama.diario.nivel", NIVEL), f.x0 + ESQ, f.y0 + TOPO, negrito=True)
                ImageDraw.Draw(f.img).rectangle((f.x0 + ESQ, f.y0 + TOPO + 11, f.x0 + ESQ + 60, f.y0 + TOPO + 14), fill=(0xB8, 0x89, 0x3A))
                arquivo = saida / f"classe_{lingua}_{ordem[0]}_{'com' if botoes else 'sem'}_botoes.png"
                for i, classe in enumerate(ordem):
                    x = f.x0 + (ESQ if i == 0 else DIR)
                    sufixo = "" if botoes else " · " + (repo.t("vaporescama.diario.principal") if i == 0 else repo.t("vaporescama.diario.secundaria", TETO))
                    fim = _bloco(f, classe, classes[classe], x, f.y0 + TOPO + (24 if i == 0 else 0), sufixo) - f.y0
                    if botoes:
                        ImageDraw.Draw(f.img).rectangle((x, f.y0 + BOTAO_Y, x + PAGINA - 1, f.y0 + BOTAO_Y + 17), fill=(110, 110, 110), outline=(0, 0, 0))
                        f.texto(repo.t("vaporescama.diario.escolher_principal"), x + 4, f.y0 + BOTAO_Y + 5, BRANCO)
                    casos.append((arquivo, classe, fim, BOTAO_Y if botoes else A - 7))
                f.salvar(arquivo)
    return casos


if __name__ == "__main__":
    for arquivo, classe, fim, limite in gerar(Path(sys.argv[1]).resolve(), Path(sys.argv[2])):
        print(f"{arquivo.name}: {classe} até y={fim:.0f} (limite {limite}, folga {limite - fim:.0f})")
