"""Gera a marca SobreVia: SVGs, PNGs e o icone do Android. Uso: python marca/gerar.py

Requer fonttools e, para os PNGs, Google Chrome ou Chromium.
"""
import shutil
import subprocess
import tempfile
from pathlib import Path

from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont

AQUI = Path(__file__).resolve().parent
RES = AQUI.parent / "app-android/app/src/main/res"
PLACA, ASFALTO, FAIXA = "#FFC20E", "#16181A", "#F4F1EA"

# Grade de 108, a do icone adaptativo do Android. Tela da pulseira + seta num so
# caminho "evenodd": onde a seta passa sobre a tela, as cores se invertem.
TELA = "M31,37a13,13 0 0 1 26,0v34a13,13 0 0 1 -26,0z"
SETA = ("M39.5,71V49a9,9 0 0 1 9,-9H63V33.5L78,44.5L63,55.5V49H50.5a2,2 0 0 0 -2,2V71"
        "a4.5,4.5 0 0 1 -9,0z")
SIMBOLO = TELA + SETA


def fonte(peso):
    return instantiateVariableFont(TTFont(AQUI / "fonte/Overpass.ttf"), {"wght": peso})


def texto(f, s, x, y, corpo, espaco=0.0):
    """Texto convertido em curvas; devolve (caminho, x final)."""
    glifos, mapa, k = f.getGlyphSet(), f.getBestCmap(), corpo / f["head"].unitsPerEm
    pen = SVGPathPen(glifos, lambda n: f"{n:.2f}".rstrip("0").rstrip("."))
    for c in s:
        g = glifos[mapa[ord(c)]]
        g.draw(TransformPen(pen, (k, 0, 0, -k, x, y)))
        x += g.width * k + espaco * corpo
    return pen.getCommands(), x


def svg(l, a, corpo, titulo="SobreVia"):
    return (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {l:g} {a:g}" width="{l:g}" height="{a:g}" '
            f'role="img" aria-label="{titulo}"><title>{titulo}</title>{corpo}</svg>\n')


def simbolo(cor, tx=0, ty=0, k=1):
    return f'<path transform="translate({tx:g} {ty:g}) scale({k:g})" fill="{cor}" fill-rule="evenodd" d="{SIMBOLO}"/>'


def png(nome, l, a):
    chrome = next((c for c in ("google-chrome", "chromium", "chromium-browser") if shutil.which(c)), None)
    if not chrome:
        return print("Chrome nao encontrado: PNG", nome, "nao gerado")
    fonte_svg = (AQUI / f"{nome}.svg").read_text()
    with tempfile.TemporaryDirectory() as d:
        pag = Path(d) / "p.html"
        pag.write_text("<style>*{margin:0}svg{display:block;width:100vw;height:100vh}</style>" + fonte_svg)
        subprocess.run([chrome, "--headless=new", "--disable-gpu", "--hide-scrollbars", f"--user-data-dir={d}/u",
                        "--default-background-color=00000000", f"--window-size={l},{a}",
                        f"--screenshot={AQUI / 'png' / (nome + '.png')}", pag.as_uri()],
                       check=True, capture_output=True, timeout=40)


def main():
    pesado, medio = fonte(800), fonte(600)
    (AQUI / "png").mkdir(exist_ok=True)
    arq = {"simbolo": svg(50, 64, simbolo(ASFALTO, -29.5, -22)),
           "icone": svg(108, 108, f'<rect width="108" height="108" rx="24" fill="{PLACA}"/>' + simbolo(ASFALTO))}
    for nome, cor in (("logo-claro", ASFALTO), ("logo-escuro", PLACA)):
        t, fim = texto(pesado, "SobreVia", 64, 49.5, 48, -0.015)
        arq[nome] = svg(round(fim + 4), 68, simbolo(cor, -27, -20) + f'<path fill="{cor}" d="{t}"/>')
    nome_, _ = texto(pesado, "SobreVia", 84, 330, 138, -0.02)
    l1, _ = texto(medio, "Sua pulseira velha,", 90, 410, 40)
    l2, _ = texto(medio, "de volta à estrada.", 90, 462, 40)
    arq["capa"] = svg(1280, 640, f'<rect width="1280" height="640" fill="{PLACA}"/>'
                      + simbolo(ASFALTO, 498, -166, 9) + f'<path fill="{ASFALTO}" d="{nome_}{l1}{l2}"/>')
    for n, s in arq.items():
        (AQUI / f"{n}.svg").write_text(s)
    for n, l, a in (("icone", 512, 512), ("capa", 1280, 640), ("logo-claro", 1100, 280), ("logo-escuro", 1100, 280)):
        png(n, l, a)

    vetor = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Gerado por marca/gerar.py -->\n'
             '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="108dp"\n'
             '    android:height="108dp" android:viewportWidth="108" android:viewportHeight="108">\n'
             f'    <path android:fillColor="{ASFALTO}" android:fillType="evenOdd"\n'
             f'        android:pathData="{SIMBOLO}" />\n</vector>\n')
    icone = ('<?xml version="1.0" encoding="utf-8"?>\n<!-- Gerado por marca/gerar.py -->\n'
             '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
             '    <background android:drawable="@color/placa" />\n'
             '    <foreground android:drawable="@drawable/icone_frente" />\n'
             '    <monochrome android:drawable="@drawable/icone_frente" />\n</adaptive-icon>\n')
    cores = ('<?xml version="1.0" encoding="utf-8"?>\n<resources>\n'
             + "".join(f'    <color name="{n}">{c}</color>\n' for n, c in
                       (("placa", PLACA), ("asfalto", ASFALTO), ("faixa", FAIXA))) + "</resources>\n")
    for rel, s in (("drawable/icone_frente.xml", vetor), ("mipmap-anydpi/icone.xml", icone), ("values/cores.xml", cores)):
        d = RES / rel
        d.parent.mkdir(parents=True, exist_ok=True)
        d.write_text(s)


if __name__ == "__main__":
    main()
