"""Prévia da aba Classe do diário (PLAN-0021), nas posições da `TelaDiario.bloco`: as duas classes nas duas páginas,
com e sem os botões "Escolher", e onde o texto de cada bloco acaba.

    uv run previa_classe.py ../.. ../../build/previa-diario

Os degraus de cada perk ficam na dica do mouse (revisão, rodada 1), não na página. A quebra de linha usa a largura da
fonte do jogo (`previa_diario.largura`). PLAN-0038: até 10 perks por classe; o que não cabe acima do botão (ou da borda)
fica para a roda do mouse, e a última linha do bloco mostra as setas, como a `TelaDiario.bloco`. NIVEL é o 20.
"""
from __future__ import annotations

import sys
from pathlib import Path

from PIL import ImageDraw

from previa_diario import ESQ, DIR, TOPO, A, PAGINA, MIUDO, TINTA, APAGADO, ATIVO, BRANCO, Folha, Repo, quebrar

BOTAO_Y = A - 30
# Perks.FRACOES e Perks.SO_LIGAM (rpg/Perks.java)
FRACOES = {"dano_parte", "tombo_extra", "recarga_esquiva", "folego_esquiva", "economia_vapor", "manometro_exato", "recarga_arma",
           "economia_municao", "tombo_bala", "recarga_rolando", "drone_chamariz", "ler_parte", "folego_golpe", "contra_golpe",
           "tombo_longo", "ver_rede", "economia_fluido", "estouro_contido", "partida_rapida", "aviso_vazamento", "passo_firme",
           "segunda_carga", "bala_marcada"}
SO_LIGAM = {"manometro_exato", "recarga_rolando", "drone_chamariz", "ler_parte", "ver_rede", "estouro_contido", "aviso_vazamento",
            "segunda_carga"}
CLASSES = ("artilheiro", "cacador", "engenheiro")
NIVEL, TETO, LINHA_SETAS = 20, 10, 10


def _valor(perk: str, v: float) -> str:
    if perk in SO_LIGAM:
        return ""
    return f"{round(v * 100)}%" if perk in FRACOES else f"{v:g}"


def _altura(f: Folha, perk: str, x: int) -> float:
    """O que o perk ocupa, como a TelaDiario mede (com "00%" no lugar do valor), mais o espaço de 2."""
    ate = f.x0 + (ESQ if x < f.x0 + DIR else DIR) + PAGINA
    return len(quebrar(f.repo.t(f"vaporescama.perk.{perk}", "00%"), (ate - x) / MIUDO)) * 10 * MIUDO + 2


def _bloco(f: Folha, classe: str, perks: dict, x: int, y: float, sufixo: str, limite: float, nivel: int) -> tuple[float, int]:
    """Desenha o bloco até `limite`; devolve onde acabou e quantos perks ficaram para a roda do mouse."""
    f.png(f.repo.assets / f"textures/entity/broche/{classe}.png", x, y, (15, 15))
    y = max(f.texto(f.repo.t(f"vaporescama.classe.{classe}") + sufixo, x + 18, y + 4, negrito=True), y + 15) + 2
    y = f.texto(f.repo.t(f"vaporescama.classe.{classe}.foco"), x, y, APAGADO, MIUDO) + 4
    lista = sorted(perks.items())
    if y + sum(_altura(f, p, x) for p, _ in lista) > limite:
        limite -= LINHA_SETAS  # a última linha fica para as setas da rolagem
        f.texto("▼", x + PAGINA - 30, limite + 1, APAGADO)
    for i, (perk, degraus) in enumerate(lista):
        if y + _altura(f, perk, x) > limite:
            return y, len(lista) - i
        d = sorted((int(n), v) for n, v in degraus.items())
        ativos = [v for n, v in d if n <= nivel]
        v = ativos[-1] if ativos else d[0][1]
        y = f.texto(f.repo.t(f"vaporescama.perk.{perk}", _valor(perk, v)), x, y, ATIVO if ativos else TINTA, MIUDO) + 2
    return y, 0


def gerar(raiz: Path, saida: Path) -> list[tuple[Path, str, float, int, int]]:
    """(arquivo, classe, fim do bloco, limite, perks fora) de cada caso: língua, par de classes em cada ordem, com e sem botões."""
    casos = []
    for lingua in ("pt_br", "en_us"):
        repo = Repo(raiz, lingua)
        classes = {c: repo.json(f"data/vaporescama/rpg/classe/{c}.json")["perks"] for c in CLASSES}
        for ordem in [(a, b) for a in CLASSES for b in CLASSES if a != b]:
            for botoes in (True, False):
                f = Folha(repo)
                f.texto(repo.t("vaporescama.diario.nivel", NIVEL), f.x0 + ESQ, f.y0 + TOPO, negrito=True)
                ImageDraw.Draw(f.img).rectangle((f.x0 + ESQ, f.y0 + TOPO + 11, f.x0 + ESQ + 60, f.y0 + TOPO + 14), fill=(0xB8, 0x89, 0x3A))
                arquivo = saida / f"classe_{lingua}_{ordem[0]}_{ordem[1]}_{'com' if botoes else 'sem'}_botoes.png"
                for i, classe in enumerate(ordem):
                    x = f.x0 + (ESQ if i == 0 else DIR)
                    sufixo = "" if botoes else " · " + (repo.t("vaporescama.diario.principal") if i == 0 else repo.t("vaporescama.diario.secundaria", TETO))
                    limite = BOTAO_Y if botoes else A - 7
                    # como a TelaDiario: classe por escolher no 0, a principal no NIVEL, a secundária até o TETO
                    nivel = 0 if botoes else NIVEL if i == 0 else min(NIVEL, TETO)
                    fim, fora = _bloco(f, classe, classes[classe], x, f.y0 + TOPO + (24 if i == 0 else 0), sufixo, f.y0 + limite, nivel)
                    fim -= f.y0
                    if botoes:
                        ImageDraw.Draw(f.img).rectangle((x, f.y0 + BOTAO_Y, x + PAGINA - 1, f.y0 + BOTAO_Y + 17), fill=(110, 110, 110), outline=(0, 0, 0))
                        f.texto(repo.t("vaporescama.diario.escolher_principal"), x + 4, f.y0 + BOTAO_Y + 5, BRANCO)
                    casos.append((arquivo, classe, fim, limite, fora))
                f.salvar(arquivo)
    return casos


if __name__ == "__main__":
    for arquivo, classe, fim, limite, fora in gerar(Path(sys.argv[1]).resolve(), Path(sys.argv[2])):
        print(f"{arquivo.name}: {classe} até y={fim:.0f} (limite {limite}, folga {limite - fim:.0f}){f', {fora} perks na rolagem' if fora else ''}")
