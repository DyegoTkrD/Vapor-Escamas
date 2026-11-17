"""Prévia do diário de campo sem abrir o jogo (PLAN-0021): o índice do Guia, cada página do Guia e a página de cada drop.

    uv run previa_diario.py ../.. ../../build/previa-diario [pt_br|en_us]

Compõe o `diario.png`, os ícones do repositório, a silhueta, os pictogramas e o lang gerado nas posições da
`TelaDiario`. É aproximada: bloco aparece pela textura plana (o jogo desenha o cubo 3D); item do jogo base, como caixa
cinza com a sigla; a quebra de linha usa a largura dos caracteres da fonte do jogo (`largura`), mas o desenho usa uma
fonte do sistema. Os usos do drop são lidos dos JSON (reforço, parte, receitas, queima), como o `Usos` faz no jogo.
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

L, A, PAGINA, ESQ, DIR, TOPO, LINHA, USO, SILHUETA, DETALHE = 248, 180, 104, 12, 132, 12, 10, 28, 72, 48
ALTURA, BAIXO, MIUDO = A - TOPO - 30, A - 26, 0.75
SPR = {"seta": (0, 180, 10, 7), "moldura": (12, 180, 18, 18), "vapor": (32, 180, 12, 8), "voltar": (46, 180, 9, 9), "avancar": (56, 180, 9, 9)}
TINTA, APAGADO, ATIVO, BRANCO = (0x2C, 0x20, 0x18), (0x7A, 0x6A, 0x55), (0x3F, 0x6B, 0x2A), (255, 255, 255)
ESCALA = 4  # a imagem final, ampliada como num monitor
# Avanço de cada caractere na fonte do Minecraft (com o espaço entre letras); o resto vale 6.
_AVANCO = {" ": 4, "i": 2, "l": 3, "t": 4, "f": 5, "k": 5, "I": 4, ".": 2, ",": 2, ":": 2, ";": 2, "!": 2, "'": 2,
           "(": 5, ")": 5, "í": 3, "|": 2, "*": 5, "<": 5, ">": 5, "`": 3, '"': 4}


def largura(texto: str) -> int:
    return sum(_AVANCO.get(c, 6) for c in texto)


def quebrar(texto: str, px: float) -> list[str]:
    """Quebra como o jogo: por palavra, na largura em px (a fonte do jogo, em escala 1)."""
    linhas = []
    for paragrafo in texto.split("\n"):
        atual = ""
        for palavra in paragrafo.split(" "):
            tenta = (atual + " " + palavra).strip()
            if largura(tenta) > px and atual:
                linhas.append(atual)
                atual = palavra
            else:
                atual = tenta
        linhas.append(atual)
    return linhas


def fonte(tamanho: float, negrito: bool = False):
    nome = "LiberationSans-Bold.ttf" if negrito else "LiberationSans-Regular.ttf"
    try:
        return ImageFont.truetype(f"/usr/share/fonts/liberation-sans-fonts/{nome}", int(tamanho * ESCALA))
    except OSError:
        return ImageFont.load_default(size=int(tamanho * ESCALA))


class Repo:
    def __init__(self, raiz: Path, lingua: str = "pt_br"):
        self.raiz = raiz
        self.assets = raiz / "src/main/resources/assets/vaporescama"
        self.lang = json.loads((raiz / f"src/generated/resources/assets/vaporescama/lang/{lingua}.json").read_text())
        self.fundo = Image.open(self.assets / "textures/gui/diario.png").convert("RGBA")

    def json(self, caminho: str):
        for base in ("src/generated/resources", "src/main/resources"):
            p = self.raiz / base / caminho
            if p.exists():
                return json.loads(p.read_text())
        return None

    def receita(self, id_: str):
        ns, caminho = id_.split(":")
        return self.json(f"data/{ns}/recipe/{caminho}.json")

    def receitas(self):
        """(id, json) de toda receita do mod (main e gerado)."""
        for base in ("src/generated/resources", "src/main/resources"):
            pasta = self.raiz / base / "data/vaporescama/recipe"
            for p in sorted(pasta.rglob("*.json")):
                yield "vaporescama:" + p.relative_to(pasta).with_suffix("").as_posix(), json.loads(p.read_text())

    def nome(self, item_id: str) -> str:
        ns, n = item_id.split(":")
        return self.lang.get(f"item.{ns}.{n}", self.lang.get(f"block.{ns}.{n}", n))

    def t(self, chave: str, *args) -> str:
        s = self.lang.get(chave, chave).replace("%%", "%")
        for a in args:
            s = s.replace("%s", str(a), 1)
        return s

    def textura(self, item_id: str) -> Image.Image:
        ns, nome = item_id.split(":")
        if ns == "vaporescama":
            for p in (self.assets / f"textures/item/{nome}.png", self.assets / f"textures/block/{nome}_parada.png",
                      self.assets / f"textures/block/{nome}.png", self.assets / f"textures/block/{nome}_lado.png"):
                if p.exists():
                    img = Image.open(p).convert("RGBA")
                    return img if img.size == (16, 16) else img.crop((0, 0, 16, 16))
        img = Image.new("RGBA", (16, 16), (150, 150, 150, 255))
        ImageDraw.Draw(img).text((1, 3), nome[:3], fill=(40, 40, 40, 255))
        return img


class Folha:
    """O livro aberto: desenha em pixels do jogo e escreve o texto depois de ampliar."""

    def __init__(self, repo: Repo):
        self.repo = repo
        self.img = Image.new("RGBA", (L + 20, A + 40), (40, 40, 48, 255))
        self.img.alpha_composite(repo.fundo.crop((0, 0, L, A)), (10, 30))
        self.x0, self.y0 = 10, 30
        self.textos = []

    def sprite(self, nome, x, y, girar=False):
        u, v, w, h = SPR[nome]
        s = self.repo.fundo.crop((u, v, u + w, v + h))
        self.img.alpha_composite(s.rotate(-90, expand=True) if girar else s, (int(x), int(y)))

    def png(self, caminho: Path, x, y, tamanho=None):
        img = Image.open(caminho).convert("RGBA")
        self.img.alpha_composite(img.resize(tamanho, Image.NEAREST) if tamanho else img, (int(x), int(y)))

    def icone(self, item_id, x, y, escala=1, n=1):
        if not item_id:
            return
        self.img.alpha_composite(self.repo.textura(item_id).resize((16 * escala, 16 * escala), Image.NEAREST), (int(x), int(y)))
        if n > 1:
            self.textos.append((x + 11 * escala, y + 8 * escala, str(n), BRANCO, fonte(8, True)))

    def moldura_icone(self, item_id, x, y, n=1):
        self.sprite("moldura", x, y)
        self.icone(item_id, x + 1, y + 1, 1, n)

    def texto(self, s, x, y, cor=TINTA, escala=1.0, ate=None, negrito=False) -> float:
        """Quebra até `ate` (padrão: a borda da página onde está `x`); devolve o y seguinte."""
        if ate is None:
            ate = self.x0 + (ESQ if x < self.x0 + DIR else DIR) + PAGINA
        linhas = quebrar(s, (ate - x) / escala)
        f = fonte(8 * escala, negrito)
        for i, linha in enumerate(linhas):
            self.textos.append((x, y + i * LINHA * escala, linha, cor, f))
        return y + len(linhas) * LINHA * escala

    def pagina(self, titulo, texto, altura=ALTURA) -> float:
        """O título e o texto à direita; devolve onde o texto acaba, em px a partir do topo da página."""
        self.textos.append((self.x0 + DIR, self.y0 + TOPO, titulo, TINTA, fonte(8, True)))
        fim = self.texto(texto, self.x0 + DIR, self.y0 + TOPO + 16) if texto else self.y0 + TOPO + 16
        if fim - self.y0 - TOPO > altura:
            self.textos.append((self.x0 + DIR + PAGINA - 30, self.y0 + BAIXO + 1, "▼", APAGADO, fonte(8)))
        return fim - self.y0 - TOPO

    def navegacao(self):
        self.texto(self.repo.t("vaporescama.diario.voltar"), self.x0 + ESQ + 40, self.y0 + BAIXO + 1, APAGADO)
        self.sprite("voltar", self.x0 + ESQ, self.y0 + BAIXO)
        self.sprite("avancar", self.x0 + DIR + PAGINA - 9, self.y0 + BAIXO)

    def salvar(self, caminho: Path):
        img = self.img.resize((self.img.width * ESCALA, self.img.height * ESCALA), Image.NEAREST)
        d = ImageDraw.Draw(img)
        for x, y, s, cor, f in self.textos:
            d.text((x * ESCALA, y * ESCALA), s, fill=cor, font=f)
        caminho.parent.mkdir(parents=True, exist_ok=True)
        img.save(caminho)


def ingrediente(i) -> str:
    if isinstance(i, list):
        i = i[0]
    if "item" in i:
        return i["item"]
    return {"c:ingots/copper": "minecraft:copper_ingot", "c:raw_materials/iron": "minecraft:raw_iron",
            "c:ingots/iron": "minecraft:iron_ingot"}.get(i["tag"], "minecraft:" + i["tag"].split("/")[-1])


def _grade(f: Folha, r, x, y):
    """Receita de mesa: grade 3x3, seta, resultado (a `TelaDiario.grade`)."""
    if r["type"] == "minecraft:crafting_shapeless":
        celulas = [ingrediente(i) for i in r["ingredients"]]
    else:
        celulas = []
        for linha in r["pattern"]:
            celulas += [ingrediente(r["key"][c]) if c != " " else None for c in linha.ljust(3)]
    for i in range(9):
        f.moldura_icone(celulas[i] if i < len(celulas) else None, x + (i % 3) * 18, y + (i // 3) * 18)
    f.sprite("seta", x + 58, y + 23)
    f.moldura_icone(r["result"]["id"], x + 72, y + 18, r["result"].get("count", 1))


def _estacao(f: Folha, r, estacao, x, y):
    """Entrada → estação → saídas em coluna (a `TelaDiario.estacao`)."""
    saidas = r.get("resultados") or [r["resultado"]]
    meio = y + len(saidas) * 9 - 9
    f.moldura_icone(ingrediente(r["entrada"]), x, meio, r.get("quantidade", 1))
    f.sprite("seta", x + 21, meio + 5)
    f.icone(estacao, x + 34, meio + 1)
    f.sprite("seta", x + 53, meio + 5)
    for i, s in enumerate(saidas):
        f.moldura_icone(s["id"], x + 66, y + i * 18, s.get("count", 1))
    if r.get("chance_extra"):
        f.texto(f"+1 {round(r['chance_extra'] * 100)}%", x + 66, y + len(saidas) * 18 + 2, ATIVO, MIUDO)


def pagina_guia(repo: Repo, p: dict, saida: Path) -> float:
    f = Folha(repo)
    x0, y0 = f.x0, f.y0
    if p["tipo"] == "fluxo":
        for i, item in enumerate(p["fluxo"]):
            x, y = x0 + ESQ + 4, y0 + TOPO + i * 30
            f.moldura_icone(item, x, y)
            f.texto(repo.nome(item), x + 22, y + 5, TINTA, MIUDO)
            if i + 1 < len(p["fluxo"]):
                f.sprite("seta", x + 6, y + 19, girar=True)
                f.sprite("vapor", x + 14, y + 20)
    elif p["tipo"] == "chefe":
        ns, caminho = p["imagem"].split(":")
        f.png(repo.raiz / f"src/main/resources/assets/{ns}/{caminho}", x0 + ESQ, y0 + TOPO)
        for i, a in enumerate(p["avisos"]):
            y = y0 + TOPO + SILHUETA + 2 + i * 16
            f.png(repo.assets / f"textures/gui/diario/aviso/{a}.png", x0 + ESQ, y)
            f.texto(repo.t(f"vaporescama.diario.aviso.{a}"), x0 + ESQ + 19, y + 1, TINTA, MIUDO)
    else:
        abaixo = TOPO + 58
        mesa = repo.receita(p["mesa"]) if "mesa" in p else None
        if mesa:
            _grade(f, mesa, x0 + ESQ + 7, y0 + TOPO)
            abaixo = TOPO + 62
        else:
            f.icone(p["item"], x0 + ESQ + (PAGINA - 48) // 2, y0 + TOPO, 3)
        r = repo.receita(p["receita"]) if "receita" in p else None
        if r and r["type"].startswith("minecraft:crafting"):
            _grade(f, r, x0 + ESQ + 7, y0 + abaixo)
        elif r:
            _estacao(f, r, p["item"], x0 + ESQ + 4, y0 + abaixo)
        for i, rot in enumerate(p.get("rotulos", [])):
            x, y = x0 + ESQ + 4, y0 + abaixo + i * 18
            f.moldura_icone(rot["item"], x, y)
            f.texto(repo.t(f"vaporescama.diario.rotulo.{rot['chave']}"), x + 22, y + 6, TINTA, MIUDO)
    altura = ALTURA - DETALHE if "detalhe" in p else ALTURA
    fim = f.pagina(repo.t(f"vaporescama.diario.guia.{p['id']}.titulo"), repo.t(f"vaporescama.diario.guia.{p['id']}.texto"), altura)
    if "detalhe" in p:
        ns, caminho = p["detalhe"].split(":")
        f.png(repo.raiz / f"src/main/resources/assets/{ns}/{caminho}", x0 + DIR, y0 + TOPO + ALTURA - DETALHE)
    f.navegacao()
    f.salvar(saida)
    return fim


def indice(repo: Repo, paginas: list, saida: Path):
    f = Folha(repo)
    for i, p in enumerate(paginas[:25]):
        f.moldura_icone(p.get("item") or p["fluxo"][0], f.x0 + ESQ + (i % 5) * 21, f.y0 + TOPO + (i // 5) * 21)
    f.pagina(repo.t("vaporescama.diario.aba.guia"), repo.t("vaporescama.diario.indice"))
    f.salvar(saida)


def _efeitos(repo: Repo, lado: dict) -> str:
    """Os efeitos de um lado do reforço, como `Usos.efeitos`: número com sinal; fator vira % ((v - 1) * 100)."""
    partes = []
    for campo, v in lado.items():
        if campo == "habilidades":
            for hab, params in v.items():
                for param, x in params.items():
                    pct = round((x - 1) * 100) if hab in ("folego", "atordoar") else x
                    partes.append(repo.t(f"vaporescama.efeito.{hab}.{param}", f"{'+' if pct > 0 else ''}{pct:g}"))
        elif v:
            partes.append(repo.t(f"vaporescama.efeito.{campo}", f"{'+' if v > 0 else ''}{v:g}"))
    return ", ".join(partes)


def usos(repo: Repo, item: str) -> list:
    """(estação, resultado, quantidade, n do resultado, rótulo) de cada uso, na ordem do `Usos.de`."""
    saida = []
    reforco = repo.json("data/vaporescama/data_maps/item/reforco.json")["values"].get(item)
    for lado, simbolo in (("arma", "minecraft:iron_sword"), ("armadura", "minecraft:iron_chestplate")):
        if reforco and lado in reforco:
            saida.append(("vaporescama:bancada_ajuste", simbolo, 1, 1, _efeitos(repo, reforco[lado])))
    parte = repo.json("data/vaporescama/data_maps/item/parte_arma.json")["values"].get(item)
    if parte:
        saida.append(("vaporescama:montadora", "minecraft:iron_sword", 1, 1, repo.t(f"vaporescama.parte.{parte['parte']}")))
    estacoes = {"vaporescama:triturador": "vaporescama:triturador", "vaporescama:dissecacao": "vaporescama:bancada_de_dissecacao"}
    for _id, r in repo.receitas():
        if r["type"].startswith("minecraft:crafting"):
            ings = r.get("ingredients") or list(r.get("key", {}).values())
            if any(alt.get("item") == item for i in ings for alt in (i if isinstance(i, list) else [i])):
                n = r["result"].get("count", 1)
                saida.append(("minecraft:crafting_table", r["result"]["id"], 1, n, f"×{n}" if n > 1 else ""))
        elif r["type"] in estacoes and r["entrada"].get("item") == item:
            for s in r.get("resultados") or [r["resultado"]]:
                n, chance = s.get("count", 1), r.get("chance_extra", 0)
                rot = " · ".join(([f"×{n}"] if n > 1 else []) + ([f"{chance * 100:g}%"] if chance else []))
                saida.append((estacoes[r["type"]], s["id"], r.get("quantidade", 1), n, rot))
    queima = repo.json("data/neoforge/data_maps/item/furnace_fuels.json")["values"].get(item)
    if queima:
        saida.append(("minecraft:furnace", None, 1, 1, f"{queima['burn_time'] / 20:g} s"))
    return saida


def pagina_drop(repo: Repo, item: str, saida: Path):
    f = Folha(repo)
    x0, y0 = f.x0, f.y0
    f.icone(item, x0 + ESQ + (PAGINA - 48) // 2, y0 + TOPO + (ALTURA - 48) // 2, 3)
    f.pagina(repo.nome(item), "")
    lista = usos(repo, item)
    if not lista:
        f.texto(repo.t("vaporescama.diario.uso.vazio"), x0 + DIR, y0 + TOPO + 16, APAGADO)
    for i, (estacao, resultado, q, n, rot) in enumerate(lista[:(ALTURA - 16) // USO]):
        x, y = x0 + DIR, y0 + TOPO + 16 + i * USO
        f.icone(item, x, y + 1, 1, q)
        f.sprite("seta", x + 18, y + 5)
        f.icone(estacao, x + 30, y + 1)
        if resultado:
            f.sprite("seta", x + 48, y + 5)
            f.icone(resultado, x + 60, y + 1, 1, n)
        f.texto(rot, x, y + 18, ATIVO, MIUDO, negrito=True)
    f.navegacao()
    f.salvar(saida)


def gerar(raiz: Path, saida: Path, lingua: str = "pt_br") -> list[tuple[Path, float | None, int | None]]:
    """Gera todas as prévias de uma língua: (arquivo, onde o texto acaba, quanto cabe), em px do topo da página;
    `None` onde não há texto corrido (índice, drops)."""
    repo = Repo(raiz, lingua)
    paginas = repo.json("assets/vaporescama/diario/guia.json")["paginas"]
    feitos = [(saida / "indice_guia.png", None, None)]
    indice(repo, paginas, feitos[0][0])
    for p in paginas:
        arquivo = saida / f"guia_{p['id']}.png"
        feitos.append((arquivo, pagina_guia(repo, p, arquivo), ALTURA - DETALHE if "detalhe" in p else ALTURA))
    for d in repo.json("data/vaporescama/tags/item/drops_de_monstro.json")["values"]:
        arquivo = saida / f"drop_{d.split(':')[1]}.png"
        pagina_drop(repo, d, arquivo)
        feitos.append((arquivo, None, None))
    return feitos


if __name__ == "__main__":
    lingua = sys.argv[3] if len(sys.argv) > 3 else "pt_br"
    destino = Path(sys.argv[2]) if lingua == "pt_br" else Path(sys.argv[2]) / "en"
    feitos = gerar(Path(sys.argv[1]).resolve(), destino, lingua)
    for arquivo, fim, limite in feitos:
        if fim is not None:
            print(f"{lingua} {arquivo.stem}: texto até {fim:.0f} de {limite} px{'  ESTOURA' if fim > limite else ''}")
    print(f"{len(feitos)} imagens em {destino}")
