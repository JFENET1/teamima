#!/usr/bin/env python3
"""Uso: ./teamima "gato laranja" [-n 4] [-o saida.png] [--semente 7] [--passos 20] [--cfg 3]"""
import argparse, os, re, sys, time, unicodedata, numpy as np, onnxruntime as ort
from PIL import Image
AS = os.path.join(os.path.dirname(os.path.abspath(__file__)), "app/src/main/assets/")
def norm(s):
    s = "".join(c for c in unicodedata.normalize("NFD", s.lower()) if not unicodedata.combining(c))
    return " " + re.sub("[^a-z0-9]+", " ", s).strip() + " "
def ler(texto):
    """Mesma lógica de Pedido.java -> (sujeito, atributo, aviso)"""
    V = {"S": [], "A": []}
    for l in open(AS + "vocab.txt", encoding="utf8"):
        if l.strip() and l[0] != "#":
            t, i, n, s, a = l.rstrip("\n").split(";"); V[t].append((int(i), n, s.split(","), {int(x) for x in a.split(",") if x}))
    t = norm(texto); ach = [(t.find(f" {s} "), -len(s), i) for i in V["S"] for s in i[2] if f" {s} " in t]
    if not ach: return None, None, "Ainda não aprendi isso. Temas: " + ", ".join(i[1] for i in V["S"])
    suj = min(ach, key=lambda k: k[:2])[2]; c = [(len(s), i) for i in V["A"] for s in i[2] if f" {s} " in t]
    ok = [k for k in c if k[1][0] in suj[3]]; atr = max(ok, key=lambda k: k[0])[1] if ok else None
    av = f'Ainda não aprendi "{suj[1]}" com "{c[0][1][1]}"; fiz só {suj[1]}.' if c and not ok else ""
    if any(k[2] is not suj for k in ach): av = f"Só sei desenhar uma coisa por vez: fiz {suj[1]}."
    return suj, atr, av
def gerar(suj, atr, n=4, semente=0, passos=20, cfg=3.0):
    u, d = (ort.InferenceSession(AS + f) for f in ("teamima.onnx", "decoder.onnx")); r = np.random.default_rng(semente); out = []
    for _ in range(n):
        z = r.standard_normal((1, 4, 16, 16)).astype("f4")
        for k in range(passos):
            v = u.run(None, dict(x=np.repeat(z, 2, 0), t=np.full(2, 1 - k / passos, "f4"), suj=np.array([suj, 0]), atr=np.array([atr, 0])))[0]
            z = z - (v[1:] + cfg * (v[:1] - v[1:])) / passos
        out.append((d.run(None, dict(z=z))[0][0].transpose(1, 2, 0) * 255).round().astype("u1"))
    return out
if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__); p.add_argument("texto", nargs="+"); p.add_argument("-n", type=int, default=4)
    p.add_argument("-o", default="teamima.png"); p.add_argument("--semente", type=int, default=None)
    p.add_argument("--passos", type=int, default=20); p.add_argument("--cfg", type=float, default=3.0); a = p.parse_args()
    s, at, av = ler(" ".join(a.texto))
    if s is None: sys.exit(av)
    if av: print(av)
    sem = a.semente if a.semente is not None else int(time.time()); t0 = time.time()
    im = gerar(s[0], at[0] if at else 0, a.n, sem, a.passos, a.cfg)
    Image.fromarray(np.concatenate(im, 1)).resize((256 * a.n, 256), Image.BICUBIC).save(a.o)
    print(f"{s[1]}{' · ' + at[1] if at else ''}: {a.n} imagens em {time.time() - t0:.1f}s -> {a.o} (semente {sem})")
