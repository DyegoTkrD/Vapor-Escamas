"""Texturas 16x16 dos blocos de vapor, pelo kit de materiais. Provisórias até a Fase 5 do PLAN-0002.
O aparato de média pressão (PLAN-0022) é o do tier 1 com cinta de cinábrio: o reforçado se distingue de longe.

    uv run modelos/blocos_vapor.py ../../src/main/resources/assets/vaporescama/textures
    uv run modelos/blocos_vapor.py --previa <png>   # folha do tier 1 ao lado do médio, 8x, para aprovar
    uv run modelos/blocos_vapor.py --previa-fluido <png>   # fluido e lavadora (PLAN-0026), ao lado da peça de vapor
    uv run modelos/blocos_vapor.py --previa-gas <png>   # bancada do tier 2, reagente e gás (PLAN-0030)
    uv run modelos/blocos_vapor.py --previa-logistica <png>   # tubos de item, filtro e extrator (PLAN-0027)
"""
import math
import sys
from pathlib import Path

from PIL import Image

sys.path.insert(0, str(Path(__file__).resolve().parent.parent))
import materiais as m  # noqa: E402

FUL = m.FULIGEM
MORNO, QUENTE, INCAND = m.BRASA
VERDE = m.hexa("#4FA38A")
# Cinábrio, o metal do aparato médio (GDD, seção 2; o minério é do PLAN-0023): a cinta vermelha do reforçado.
CIN_L, CIN, CIN_S = m.hexa("#D9574A"), m.hexa("#A8322A"), m.hexa("#6E1F1A")
# Fluido (PLAN-0026): azinhavre da paleta (Estilo Visual) marca o que leva água; a paleta não tem azul.
AZI_L, AZI, AZI_S = m.hexa("#7CC4AB"), m.hexa("#4FA38A"), m.hexa("#2F6B5C")
# Gás reagente (PLAN-0030): verde-amarelado pálido, longe do azinhavre da água e do cinza do vapor. A paleta não tem;
# proposta para o Dyego. A textura do gás é cinza e esta cor vem da tinta (cliente/GasesCliente).
GAS_L, GAS, GAS_S = m.hexa("#DCE3A0"), m.hexa("#B5C26A"), m.hexa("#7C8743")


def base(material, chave):
    img = Image.new("RGBA", (16, 16))
    g = m.face(material, 16, 16, chave)
    for y in range(16):
        for x in range(16):
            img.putpixel((x, y), g[y][x])
    return img


def ret(img, x0, y0, x1, y1, cor):
    for y in range(y0, y1):
        for x in range(x0, x1):
            img.putpixel((x, y), cor)


def caldeira(estado):
    """Caldeira: chapa de cobre, janela da fornalha que acende; perigo acende inteira e racha."""
    img = base("cobre", "caldeira")
    ret(img, 4, 8, 12, 13, FUL)
    if estado == "funcionando":
        ret(img, 5, 10, 11, 13, MORNO); ret(img, 6, 11, 10, 13, QUENTE)
    if estado == "perigo":
        ret(img, 5, 9, 11, 13, QUENTE); ret(img, 6, 10, 10, 13, INCAND)
        for x, y in ((3, 3), (4, 4), (5, 4), (6, 5), (12, 2), (11, 3)):
            img.putpixel((x, y), INCAND)
    ret(img, 6, 2, 10, 4, m.hexa("#7A5524"))  # boca da tubulação
    return img


def fornalha_vapor(estado):
    """Fornalha a vapor: chapa de ferro com boca larga em arco e grelha; acesa, brasa na boca; perigo, boca
    incandescente e rachaduras. Ferro e boca grande a separam da caldeira (cobre, janela baixa)."""
    img = base("ferro", "fornalha_vapor")
    for y in range(5, 14):  # boca em arco: cantos de cima recortados
        x0, x1 = (4, 12) if y > 5 else (5, 11)
        ret(img, x0, y, x1, y + 1, FUL)
    fogo = {"parada": None, "funcionando": (MORNO, QUENTE), "perigo": (QUENTE, INCAND)}[estado]
    if fogo:
        ret(img, 5, 9, 11, 13, fogo[0]); ret(img, 6, 10, 10, 13, fogo[1])
    for x in (5, 7, 9):  # grelha
        ret(img, x, 12, x + 1, 13, m.hexa("#5C6068"))
    if estado == "perigo":
        for x, y in ((2, 3), (3, 4), (13, 2), (12, 3), (12, 4), (2, 12)):
            img.putpixel((x, y), INCAND)
    ret(img, 6, 1, 10, 3, m.hexa("#7A5524"))  # boca da tubulação de vapor
    return img


def tanque_vapor():
    """Tanque de vapor: chapa de cobre rebitada, cintas de latão e visor de vidro."""
    img = base("cobre", "tanque_vapor")
    for y in (2, 13):  # cintas
        ret(img, 0, y, 16, y + 1, m.hexa("#B8893A"))
        ret(img, 0, y + 1, 16, y + 2, m.hexa("#7A5524"))
    ret(img, 6, 4, 10, 12, m.hexa("#7A5524"))  # moldura do visor
    ret(img, 7, 5, 9, 11, m.hexa("#BDB8AC"))
    ret(img, 7, 5, 8, 8, m.hexa("#E8E4DA"))  # brilho do vidro
    return img


def bancada_de_dissecacao(estado):
    """Bancada de Dissecação (PLAN-0007): chapa de ferro com uma pele de escama presa por cintas de couro e uma serra
    circular de latão; funcionando, os dentes brilham e escorre óleo; perigo, serra incandescente e rachaduras."""
    img = base("ferro", "bancada_de_dissecacao")
    esc_l, esc, esc_s = (m.hexa(c) for c in m.RAMPAS["escama"])
    for y in range(3, 12):  # pele esticada, à esquerda
        for x in range(1, 9):
            img.putpixel((x, y), esc_l if (x + 2 * y) % 5 == 0 else esc_s if y == 11 else esc)
    for x in (2, 6):  # cintas de couro
        ret(img, x, 2, x + 1, 13, m.hexa("#6B4630"))
    serra = {"parada": m.hexa("#B8893A"), "funcionando": m.hexa("#E0B860"), "perigo": INCAND}[estado]
    for y in range(16):  # serra circular, à direita
        for x in range(16):
            d = math.hypot(x - 11.5, y - 9.5)
            if 2.5 <= d < 3.6:
                img.putpixel((x, y), serra)
            elif d < 1.2:
                img.putpixel((x, y), m.hexa("#7A5524"))
    if estado != "parada":
        for x, y in ((11, 5), (15, 9), (11, 13), (8, 10)):  # dentes
            img.putpixel((x, y), QUENTE if estado == "funcionando" else INCAND)
        ret(img, 3, 12, 5, 15, m.hexa("#2C2018"))  # óleo escorrendo da pele
    if estado == "perigo":
        for x, y in ((1, 1), (2, 2), (13, 1), (14, 2), (14, 14)):
            img.putpixel((x, y), INCAND)
    ret(img, 6, 13, 10, 15, m.hexa("#7A5524"))  # boca da tubulação de vapor
    return img


def montadora(estado):
    """Montadora a vapor (PLAN-0009): chapa de ferro com uma armação de chassi em H no meio e um pistão de latão que
    desce sobre ela; funcionando, o pistão está embaixo e sai vapor dos lados; perigo, pistão incandescente e rachaduras."""
    img = base("ferro", "montadora")
    lat_l, lat, lat_s = (m.hexa(c) for c in m.RAMPAS["latao"])
    fer_l = m.hexa(m.RAMPAS["ferro"][0])
    for y in range(9, 15):  # armação do chassi (H), presa na base
        for x in (4, 11):
            img.putpixel((x, y), fer_l)
    ret(img, 4, 11, 12, 12, fer_l)
    ret(img, 6, 11, 10, 12, m.hexa("#B5613C"))  # tubo de cobre do chassi
    ret(img, 2, 14, 14, 15, FUL)  # bancada
    desce = estado != "parada"
    topo = 7 if desce else 4
    ret(img, 7, 1, 9, topo, lat_s)  # haste
    ret(img, 5, topo, 11, topo + 2, lat)  # cabeça do pistão
    ret(img, 5, topo, 11, topo + 1, lat_l)
    if estado == "funcionando":
        for x, y in ((2, 9), (3, 8), (13, 9), (12, 8), (2, 7), (13, 7)):
            img.putpixel((x, y), m.hexa("#E8E4DA"))
    if estado == "perigo":
        ret(img, 5, topo, 11, topo + 2, INCAND)
        for x, y in ((1, 2), (2, 3), (13, 2), (14, 3), (1, 12), (14, 12)):
            img.putpixel((x, y), INCAND)
    ret(img, 6, 0, 10, 1, m.hexa("#7A5524"))  # boca da tubulação de vapor
    return img


def bancada_ajuste(estado):
    """Bancada de ajuste (PLAN-0009): chapa de latão com uma bigorna de ferro no meio e um bico de óleo em cima, que
    pinga sobre ela; funcionando, gota e faísca; perigo, bigorna incandescente e rachaduras."""
    img = base("latao", "bancada_ajuste")
    fer_l, fer, fer_s = (m.hexa(c) for c in m.RAMPAS["ferro"])
    ret(img, 3, 8, 13, 10, fer)  # bigorna: mesa
    ret(img, 3, 8, 13, 9, fer_l)
    ret(img, 1, 8, 3, 9, fer)  # bico da bigorna
    ret(img, 6, 10, 10, 12, fer_s)  # cintura
    ret(img, 4, 12, 12, 14, fer)  # pé
    if estado == "perigo":
        ret(img, 3, 8, 13, 10, INCAND)
        for x, y in ((1, 1), (2, 2), (14, 1), (13, 2), (1, 14), (14, 14)):
            img.putpixel((x, y), INCAND)
    ret(img, 7, 1, 9, 4, m.hexa("#7A3B25"))  # bico de óleo (cobre)
    img.putpixel((8, 4), m.hexa("#2C2018"))
    if estado == "funcionando":
        img.putpixel((8, 6), m.hexa("#2C2018"))  # gota
        for x, y in ((5, 6), (11, 7), (12, 5)):
            img.putpixel((x, y), QUENTE)
    ret(img, 6, 15, 10, 16, m.hexa("#7A5524"))  # boca da tubulação de vapor
    return img


ARD_L, ARD, ARD_S = m.hexa("#5A5A60"), m.hexa("#3E3E44"), m.hexa("#26262B")  # ardósia funda


def ardosia():
    """Pedra de ardósia em lajes desencontradas: o lado do respiradouro e a casca do covil (PLAN-0007)."""
    img = Image.new("RGBA", (16, 16), ARD)
    for y in range(16):
        for x in range(16):
            linha, dy = divmod(y, 4)
            dx = (x + (4 if linha % 2 else 0)) % 8
            img.putpixel((x, y), ARD_S if dy == 3 or dx == 7 else ARD_L if dy == 0 and dx < 3 else ARD)
    return img


def respiradouro():
    """Topo do respiradouro: boca redonda de ardósia com grelha de latão e brasa lá no fundo."""
    img = ardosia()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 4.6:
                img.putpixel((x, y), FUL if d > 2 else MORNO if d > 1 else QUENTE)
            elif d < 5.6:
                img.putpixel((x, y), ARD_S)
    for x in range(4, 12):  # grelha
        if x % 2 == 0:
            for y in range(4, 12):
                if math.hypot(x - 7.5, y - 7.5) < 4.6:
                    img.putpixel((x, y), m.hexa("#7A5524"))
    return img


def nucleo_covil():
    """Núcleo do covil: ardósia rachada com um coração de brasa."""
    img = ardosia()
    for x, y in ((7, 2), (7, 3), (8, 4), (3, 7), (4, 8), (12, 8), (11, 9), (8, 12), (7, 13)):
        img.putpixel((x, y), MORNO)
    for y in range(5, 11):
        for x in range(5, 11):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 3:
                img.putpixel((x, y), INCAND if d < 1.2 else QUENTE if d < 2.2 else MORNO)
    return img


def triturador(estado):
    img = base("ferro", "triturador")
    dentes = QUENTE if estado == "perigo" else m.hexa("#BDB8AC")
    for i, x in enumerate(range(3, 13, 2)):
        h = 4 if (i + (estado == "funcionando")) % 2 else 6
        ret(img, x, 5, x + 1, 5 + h, dentes)
    if estado == "funcionando":
        ret(img, 3, 12, 13, 13, m.hexa("#E8E4DA"))
    return img


def conversor(estado):
    img = base("latao", "conversor")
    bobina = {"parada": m.hexa("#7A3B25"), "funcionando": m.hexa("#5CC8FF"), "perigo": INCAND}[estado]
    for y in range(4, 12, 2):
        ret(img, 4, y, 12, y + 1, bobina)
    return img


def manometro(ponteiro):
    """Mostrador de vidro com ponteiro de 0 (esquerda) a 7 (direita, vermelho)."""
    img = base("latao", "manometro")
    cx, cy, r = 7.5, 8.5, 5.5
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - cx, y - cy)
            if d <= r:
                img.putpixel((x, y), m.hexa("#E8E4DA"))
            if r < d <= r + 1:
                img.putpixel((x, y), m.hexa("#7A5524"))
    for x in range(10, 14):  # zona vermelha
        img.putpixel((x, 6), MORNO)
    ang = math.radians(210 - ponteiro * (240 / 7))
    for t in range(0, 6):
        img.putpixel((round(cx + math.cos(ang) * t), round(cy - math.sin(ang) * t)), FUL if ponteiro < 6 else MORNO)
    return img


def valvula(aberta):
    img = base("latao", "valvula")
    ret(img, 3, 7, 13, 9, m.hexa("#7A3B25"))
    ret(img, 7, 3, 9, 13, m.hexa("#7A3B25"))
    ret(img, 6, 6, 10, 10, VERDE if not aberta else m.hexa("#E8E4DA"))
    return img


def glandula():
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 8)
            if d < 6:
                img.putpixel((x, y), m.hexa("#4A3F3C") if d > 4 else (QUENTE if d > 2 else INCAND))
            if 5 < d < 6 and (x + y) % 3 == 0:
                img.putpixel((x, y), m.hexa("#66574C"))
    return img


def cinta_h(img, y):
    """Cinta de cinábrio de lado a lado, com rebites claros e sombra embaixo."""
    ret(img, 0, y, 16, y + 1, CIN)
    ret(img, 0, y + 1, 16, y + 2, CIN_S)
    for x in (1, 7, 14):
        img.putpixel((x, y), CIN_L)
    return img


def moldura(img):
    """Borda de cinábrio de 1 px, para peça pequena (válvula, manômetro) em que a cinta cobriria o mostrador."""
    for i in range(16):
        for x, y in ((i, 0), (i, 15), (0, i), (15, i)):
            img.putpixel((x, y), CIN_S if y == 15 or x == 15 else CIN)
    return img


def tubo_reforcado():
    """Tubo de cobre com cintas de cinábrio nas bordas da área que o modelo mostra (5 a 10): de qualquer lado, o
    tubo aparece cercado de vermelho."""
    img = base("cobre", "tubo_reforcado")
    for i in (5, 10):
        ret(img, 0, i, 16, i + 1, CIN)
        ret(img, i, 0, i + 1, 16, CIN)
    return img


def caldeira_media(estado):
    return cinta_h(cinta_h(caldeira(estado), 0), 14)


def triturador_medio(estado):
    return cinta_h(cinta_h(triturador(estado), 1), 13)


def fornalha_media(estado):
    img = fornalha_vapor(estado)
    for x in (0, 14):  # cintas verticais: em cima fica a boca da tubulação
        ret(img, x, 0, x + 1, 16, CIN)
        ret(img, x + 1, 0, x + 2, 16, CIN_S)
    return img


def redutor(face):
    """Redutor de pressão (PLAN-0022): costas de cinábrio (entra a média), frente de latão com bocal estreito (sai a
    baixa) e lados de latão com meia cinta do lado das costas, para ler o sentido de longe."""
    img = base("latao", f"redutor_{face}")
    if face == "costas":
        moldura(img)
        ret(img, 5, 5, 11, 11, CIN_S)  # boca larga
        ret(img, 6, 6, 10, 10, FUL)
    elif face == "frente":
        ret(img, 6, 6, 10, 10, m.hexa("#7A5524"))  # bocal estreito
        ret(img, 7, 7, 9, 9, FUL)
    else:
        ret(img, 12, 0, 16, 16, CIN)  # costas à direita no modelo
        ret(img, 12, 0, 13, 16, CIN_S)
        ret(img, 3, 7, 10, 9, m.hexa("#7A5524"))  # corpo do redutor, afinando para a frente
        ret(img, 1, 7, 3, 9, m.hexa("#7A3B25"))
    return img


def coracao_de_pressao():
    """Coração de pressão, núcleo da caldeira média (fonte: Aranha-caldeira, PLAN-0025): maior que a glândula, casca
    de cinábrio em gomos e brasa no centro."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5)
            if d < 7:
                img.putpixel((x, y), (CIN_S if d > 6 else CIN if d > 4.5 else QUENTE if d > 2.5 else INCAND))
                if 4.5 < d <= 6 and (x - y) % 4 == 0:
                    img.putpixel((x, y), CIN_L)  # gomos
    ret(img, 6, 0, 10, 2, m.hexa("#B8893A"))  # bocal de latão
    return img


def tubo_fluido():
    """Tubo de fluido: ferro escuro com faixas de azinhavre nas bordas da área que o modelo mostra (5 a 10). Cobre é
    vapor; ferro e verde-água é fluido, para não confundir de longe."""
    img = base("ferro", "tubo_fluido")
    for i in (5, 10):
        ret(img, 0, i, 16, i + 1, AZI)
        ret(img, i, 0, i + 1, 16, AZI)
    ret(img, 7, 7, 9, 9, AZI_L)
    return img


def tanque_fluido():
    """Tanque de fluido: chapa de ferro, cintas de azinhavre e visor alto com a água pela metade."""
    img = base("ferro", "tanque_fluido")
    for y in (1, 14):
        ret(img, 0, y, 16, y + 1, AZI)
    ret(img, 5, 3, 11, 13, m.hexa("#7A5524"))  # moldura de latão do visor
    ret(img, 6, 4, 10, 12, m.hexa("#BDB8AC"))  # vidro
    ret(img, 6, 8, 10, 12, AZI)  # a água
    ret(img, 6, 8, 10, 9, AZI_L)
    ret(img, 6, 4, 7, 7, m.hexa("#E8E4DA"))  # brilho do vidro
    return img


def lavadora(estado):
    """Lavadora de minério (PLAN-0026): chapa de ferro com cintas de cinábrio (média pressão) e um tambor de vidro com
    água; funcionando, a água gira com espuma de vapor; perigo, o tambor ferve em brasa."""
    img = cinta_h(cinta_h(base("ferro", "lavadora"), 0), 14)
    cx, cy = 7.5, 7.5
    for y in range(2, 14):
        for x in range(2, 14):
            d = math.hypot(x - cx, y - cy)
            if 4.5 < d <= 5.5:
                img.putpixel((x, y), m.hexa("#7A5524"))  # aro de latão
            elif d <= 4.5:
                agua = AZI if y >= 7 else m.hexa("#BDB8AC")
                if estado == "funcionando" and d <= 4.5 and (x + y) % 3 == 0:
                    agua = AZI_L if y >= 7 else m.hexa("#E8E4DA")  # redemoinho e espuma
                if estado == "perigo":
                    agua = QUENTE if d < 2 else MORNO if y >= 7 else INCAND
                img.putpixel((x, y), agua)
    return img


def bomba(face):
    """Bomba a vapor (PLAN-0026): moldura de cinábrio (média pressão). Costas: boca larga de azinhavre (puxa); frente:
    bocal estreito (empurra); lado: o pistão de latão, a peça móvel, com a seta da frente."""
    img = moldura(base("latao", f"bomba_{face}"))
    if face == "costas":
        ret(img, 4, 4, 12, 12, AZI_S)
        ret(img, 5, 5, 11, 11, FUL)
    elif face == "frente":
        ret(img, 6, 6, 10, 10, AZI)
        ret(img, 7, 7, 9, 9, FUL)
    else:
        ret(img, 3, 6, 11, 10, m.hexa("#3A3D42"))  # cilindro
        ret(img, 4, 7, 10, 9, m.hexa("#E0B860"))  # haste do pistão
        ret(img, 11, 7, 14, 9, AZI)  # bocal: a frente fica à direita no modelo
    return img


def fluidos():
    """As texturas do fluido e da lavadora (PLAN-0026), nome e imagem."""
    saida = [("tubo_fluido", tubo_fluido()), ("tanque_fluido", tanque_fluido())]
    saida += [(f"lavadora_{e}", lavadora(e)) for e in ("parada", "funcionando", "perigo")]
    saida += [(f"bomba_{f}", bomba(f)) for f in ("frente", "costas", "lado")]
    return saida


def bancada_media(estado):
    """Bancada do tier 2 (PLAN-0030): a do tier 1 com as cintas de cinábrio da média pressão e um visor de gás no canto,
    para se distinguir de longe."""
    img = cinta_h(cinta_h(bancada_de_dissecacao(estado), 0), 14)
    ret(img, 6, 13, 10, 14, m.hexa("#7A5524"))  # boca da tubulação, por cima da cinta
    ret(img, 11, 2, 15, 6, m.hexa("#7A5524"))  # moldura de latão do visor
    ret(img, 12, 3, 14, 5, GAS if estado != "perigo" else MORNO)
    img.putpixel((12, 3), GAS_L)
    return img


def gas_reagente():
    """Textura do gás: nuvem cinza-clara em volutas sobre fundo semitransparente; a cor vem da tinta do tipo de fluido."""
    img = Image.new("RGBA", (16, 16))
    for y in range(16):
        for x in range(16):
            onda = math.sin(x * 0.8 + y * 0.35) + math.sin(y * 0.9 - x * 0.3)
            v = 200 + int(28 * onda)
            img.putpixel((x, y), (v, v, v, 150 + int(40 * onda)))
    return img


def reagente():
    """Bolsa de reagente: a bexiga do sapo, uma membrana de couro com o gás verde-amarelado dentro e o gargalo amarrado."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    couro_l, couro, couro_s = (m.hexa(c) for c in m.RAMPAS["couro"])
    for y in range(16):
        for x in range(16):
            d = math.hypot((x - 7.5) / 5.5, (y - 9.5) / 5.5)
            if d <= 1:
                cor = couro_s if d > 0.85 else GAS_L if d < 0.35 and x < 8 and y < 10 else GAS if y < 11 else GAS_S
                img.putpixel((x, y), cor)
    ret(img, 6, 2, 10, 4, couro)  # gargalo
    ret(img, 5, 4, 11, 5, couro_l)  # amarra
    img.putpixel((7, 1), couro_s)
    return img


def gases():
    """As texturas do PLAN-0030, nome e imagem: (pasta, nome, imagem)."""
    saida = [("block", f"bancada_de_dissecacao_media_{e}", bancada_media(e)) for e in ("parada", "funcionando", "perigo")]
    saida += [("block", "gas_reagente", gas_reagente()), ("item", "reagente", reagente())]
    return saida


def previa_gas(destino: Path, escala=8):
    """Folha do PLAN-0030: a bancada do tier 2 ao lado da do tier 1, nos três estados; o reagente ao lado do gás tingido."""
    pares = [(bancada_de_dissecacao(e), bancada_media(e)) for e in ("parada", "funcionando", "perigo")]
    tingido = gas_reagente()
    tingido.putdata([(r * GAS[0] // 255, g * GAS[1] // 255, b * GAS[2] // 255, 255) for r, g, b, _ in tingido.getdata()])
    pares.append((reagente(), tingido))
    folha(pares, destino, escala)


def previa_fluido(destino: Path, escala=8):
    """Folha do PLAN-0026: cada peça de fluido ao lado da de vapor que mais lembra (tubo, tanque, triturador)."""
    pares = [(base("cobre", "tubo"), tubo_fluido()), (tanque_vapor(), tanque_fluido())]
    pares += [(triturador_medio(e), lavadora(e)) for e in ("parada", "funcionando", "perigo")]
    pares += [(bomba("costas"), bomba("frente")), (bomba("lado"), redutor("lado"))]
    folha(pares, destino, escala)


def folha(pares, destino: Path, escala):
    t = 16 * escala
    img_folha = Image.new("RGBA", (4 * t + 3 * escala, ((len(pares) + 1) // 2) * (t + escala)), (40, 40, 44, 255))
    for n, (a, b) in enumerate(pares):
        x0, y0 = (n % 2) * (2 * t + 3 * escala), (n // 2) * (t + escala)
        for img, x in ((a, x0), (b, x0 + t)):
            g = img.resize((t, t), Image.NEAREST)
            img_folha.paste(g, (x, y0), g)  # a própria imagem como máscara: o item transparente fica sobre o fundo
    img_folha.save(destino)
    print(f"blocos_vapor: prévia em {destino}")


LAT_L, LAT, LAT_S = (m.hexa(c) for c in m.RAMPAS["latao"])
VIDRO, VIDRO_S = m.hexa(m.RAMPAS["vapor"][0]), m.hexa(m.RAMPAS["vapor"][1])
FER_S = m.hexa(m.RAMPAS["ferro"][2])


def tubo_item():
    """Tubo de itens (PLAN-0027): latão, mais fino que o de vapor (o modelo mostra 6 a 9), com janelas de vidro em
    fileira: de longe, amarelo e vazado, onde o de vapor é cobre liso."""
    img = base("latao", "tubo_item")
    ret(img, 0, 6, 16, 10, LAT)
    ret(img, 0, 6, 16, 7, LAT_L)
    ret(img, 0, 9, 16, 10, LAT_S)
    for x in range(0, 16, 4):  # janelas
        ret(img, x + 1, 7, x + 3, 9, VIDRO_S)
        img.putpixel((x + 1, 7), VIDRO)
    return img


def tubo_filtro():
    """Tubo de filtro: o tubo de itens com uma grade de ferro escuro sobre as janelas."""
    img = tubo_item()
    for y in range(6, 10):
        for x in range(16):
            if x % 2 == 0 or y in (6, 9):
                img.putpixel((x, y), FER_S)
    return img


def extrator(face, estado="parada"):
    """Extrator a vapor (PLAN-0027), máquina média: frente (no modelo, em cima) com boca de funil e grade; costas com a
    boca do tubo de itens; lados de ferro com moldura de cinábrio e seta da frente para as costas (para baixo na
    textura), que acende funcionando. Perigo: boca incandescente e rachaduras."""
    if face == "costas":
        img = moldura(base("ferro", "extrator_costas"))
        ret(img, 5, 5, 11, 11, LAT_S)
        ret(img, 6, 6, 10, 10, FUL)
        return img
    if face == "frente":
        img = moldura(base("latao", f"extrator_frente_{estado}"))
        boca = {"parada": FUL, "funcionando": MORNO, "perigo": INCAND}[estado]
        ret(img, 3, 3, 13, 13, LAT_S)
        ret(img, 4, 4, 12, 12, boca)
        for x in (5, 8, 11):  # grade
            ret(img, x, 4, x + 1, 12, FER_S)
    else:
        img = moldura(base("ferro", f"extrator_lado_{estado}"))
        seta = {"parada": LAT_S, "funcionando": QUENTE, "perigo": INCAND}[estado]
        ret(img, 7, 2, 9, 10, seta)  # haste
        for i, y in enumerate(range(10, 14)):  # ponta, para baixo
            ret(img, 4 + i, y, 12 - i, y + 1, seta)
    if estado == "perigo":
        for x, y in ((2, 2), (3, 3), (12, 2), (13, 3), (2, 13)):
            img.putpixel((x, y), INCAND)
    return img


def logistica():
    """As texturas da logística (PLAN-0027), nome e imagem."""
    saida = [("tubo_item", tubo_item()), ("tubo_filtro", tubo_filtro()), ("extrator_costas", extrator("costas"))]
    for e in ("parada", "funcionando", "perigo"):
        saida += [(f"extrator_frente_{e}", extrator("frente", e)), (f"extrator_lado_{e}", extrator("lado", e))]
    return saida


def previa_logistica(destino: Path, escala=8):
    """Folha para o Dyego aprovar: tubo de vapor, tubo de itens e filtro; costas do extrator; frente e lado nos três
    estados."""
    linhas = [[base("cobre", "tubo"), tubo_item(), tubo_filtro(), extrator("costas")]]
    for e in ("parada", "funcionando", "perigo"):
        linhas.append([extrator("frente", e), extrator("lado", e)])
    t = 16 * escala
    folha = Image.new("RGBA", (4 * (t + escala), len(linhas) * (t + escala)), (40, 40, 44, 255))
    for j, linha in enumerate(linhas):
        for n, img in enumerate(linha):
            folha.paste(img.resize((t, t), Image.NEAREST), (n * (t + escala), j * (t + escala)))
    folha.save(destino)
    print(f"blocos_vapor: prévia da logística em {destino}")


def forja_a_vapor(estado):
    """Forja a vapor (PLAN-0041): chapa de ferro com cintas verticais de cinábrio (média pressão), um molde de cinábrio
    embaixo e um cadinho de latão em cima; funcionando, o cadinho verte metal quente na cavidade; perigo, tudo
    incandescente e rachaduras."""
    img = base("ferro", "forja_a_vapor")
    for x in (0, 14):  # cintas da média pressão, como a fornalha média
        ret(img, x, 0, x + 1, 16, CIN)
        ret(img, x + 1, 0, x + 2, 16, CIN_S)
    ret(img, 3, 10, 13, 14, CIN)  # molde
    ret(img, 3, 10, 13, 11, CIN_L)
    ret(img, 3, 13, 13, 14, CIN_S)
    metal = {"parada": FUL, "funcionando": QUENTE, "perigo": INCAND}[estado]
    ret(img, 5, 11, 11, 12, CIN_S)  # cavidade: borda de cima na sombra
    ret(img, 5, 12, 11, 13, metal)
    lat_l, lat, lat_s = (m.hexa(c) for c in m.RAMPAS["latao"])
    ret(img, 8, 3, 13, 7, lat)  # cadinho, inclinado para a esquerda
    ret(img, 8, 3, 13, 4, lat_l)
    ret(img, 9, 6, 13, 7, lat_s)
    ret(img, 7, 4, 8, 6, lat_s)  # bico
    if estado != "parada":
        ret(img, 9, 4, 12, 5, metal)  # metal no cadinho
        ret(img, 7, 6, 8, 12, metal)  # o fio que verte no molde
    if estado == "perigo":
        ret(img, 8, 3, 13, 7, INCAND)
        for x, y in ((2, 2), (3, 3), (12, 9), (13, 8), (2, 14), (3, 13)):
            img.putpixel((x, y), INCAND)
    ret(img, 6, 0, 10, 1, m.hexa("#7A5524"))  # boca da tubulação de vapor
    return img


def main(raiz: Path):
    b, i = raiz / "block", raiz / "item"
    b.mkdir(parents=True, exist_ok=True); i.mkdir(parents=True, exist_ok=True)
    for e in ("parada", "funcionando", "perigo"):
        caldeira(e).save(b / f"caldeira_{e}.png")
        fornalha_vapor(e).save(b / f"fornalha_vapor_{e}.png")
        bancada_de_dissecacao(e).save(b / f"bancada_de_dissecacao_{e}.png")
        montadora(e).save(b / f"montadora_{e}.png")
        bancada_ajuste(e).save(b / f"bancada_ajuste_{e}.png")
        triturador(e).save(b / f"triturador_{e}.png")
        conversor(e).save(b / f"conversor_{e}.png")
    for p in range(8):
        manometro(p).save(b / f"manometro_{p}.png")
    valvula(False).save(b / "valvula.png")
    valvula(True).save(b / "valvula_aberta.png")
    base("cobre", "tubo").save(b / "tubo.png")
    tanque_vapor().save(b / "tanque_vapor.png")
    ardosia().save(b / "respiradouro_lado.png")
    respiradouro().save(b / "respiradouro.png")
    nucleo_covil().save(b / "nucleo_covil.png")
    glandula().save(i / "glandula_de_pressao.png")
    for nome, img in medias():
        img.save((i if nome == "coracao_de_pressao" else b) / f"{nome}.png")
    for nome, img in fluidos():
        img.save(b / f"{nome}.png")
    for pasta, nome, img in gases():
        img.save((b if pasta == "block" else i) / f"{nome}.png")
    for nome, img in logistica():
        img.save(b / f"{nome}.png")
    print(f"blocos_vapor: texturas em {raiz}")


def medias():
    """As texturas do aparato médio (PLAN-0022), nome e imagem."""
    saida = [("tubo_reforcado", tubo_reforcado()), ("valvula_reforcada", moldura(valvula(False))),
             ("valvula_reforcada_aberta", moldura(valvula(True)))]
    saida += [(f"manometro_reforcado_{p}", moldura(manometro(p))) for p in range(8)]
    for e in ("parada", "funcionando", "perigo"):
        saida += [(f"caldeira_media_{e}", caldeira_media(e)), (f"triturador_medio_{e}", triturador_medio(e)),
                  (f"fornalha_media_{e}", fornalha_media(e))]
    saida += [(f"redutor_{f}", redutor(f)) for f in ("frente", "costas", "lado")]
    saida.append(("coracao_de_pressao", coracao_de_pressao()))
    saida += [(f"forja_a_vapor_{e}", forja_a_vapor(e)) for e in ("parada", "funcionando", "perigo")]  # PLAN-0041
    return saida


def previa(destino: Path, escala=8):
    """Folha para o Dyego aprovar: cada peça média ao lado da do tier 1, e o redutor e o coração sozinhos."""
    pares = [(base("cobre", "tubo"), tubo_reforcado()), (valvula(False), moldura(valvula(False))),
             (valvula(True), moldura(valvula(True))), (manometro(3), moldura(manometro(3)))]
    for e in ("parada", "funcionando", "perigo"):
        pares += [(caldeira(e), caldeira_media(e)), (triturador(e), triturador_medio(e)), (fornalha_vapor(e), fornalha_media(e))]
    pares += [(redutor("costas"), redutor("frente")), (redutor("lado"), coracao_de_pressao())]
    folha(pares, destino, escala)


if __name__ == "__main__":
    if sys.argv[1] == "--previa-logistica":
        previa_logistica(Path(sys.argv[2]))
    elif sys.argv[1] == "--previa":
        previa(Path(sys.argv[2]))
    elif sys.argv[1] == "--previa-fluido":
        previa_fluido(Path(sys.argv[2]))
    elif sys.argv[1] == "--previa-gas":
        previa_gas(Path(sys.argv[2]))
    else:
        main(Path(sys.argv[1]))
