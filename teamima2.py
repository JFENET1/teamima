#!/usr/bin/env python3
"""Teamima 2 no shell: ./teamima "um gato usando roupa de astronauta na lua" [-n 4] [-o saida.png] [--semente 1]"""
import argparse, json, hashlib, os, re, sys, time, unicodedata as U, numpy as np, onnxruntime as ort
from PIL import Image
R = os.path.dirname(os.path.abspath(__file__)); AS = R + "/app/src/main/assets/"; J = R + "/app/src/main/java/br/teamima/"
def montar():
    """Junta os pedaços de modelo2/ uma vez só, conferindo cada arquivo."""
    m = json.load(open(R + "/modelo2/modelo.json")); d = os.path.expanduser(f"~/.cache/teamima2/{m['versao']}"); os.makedirs(d, exist_ok=True)
    for a in m["arquivos"]:
        f = f"{d}/{a['nome']}"
        if os.path.exists(f) and os.path.getsize(f) == a["tamanho"]: continue
        b = b"".join(open(f"{R}/modelo2/{p['url']}", "rb").read() for p in a["partes"])
        if hashlib.sha256(b).hexdigest() != a["sha256"]: sys.exit("arquivo corrompido: " + a["nome"])
        open(f + ".tmp", "wb").write(b); os.replace(f + ".tmp", f)
    return d
NAO = re.compile(re.search(r'compile\("(.*)"\);', open(J + "Filtro.java").read()).group(1).replace("\\\\", "\\"))
def bloqueia(s): return NAO.search("".join(c for c in U.normalize("NFD", s.lower()) if not U.combining(c)))
class Tradutor:
    def __init__(s):
        s.p, s.t = {}, {}
        for l in open(AS + "mt.txt", encoding="utf8", newline="\n"):
            l = l.rstrip("\n").split("\t")
            if l[0] == "S": s.p[l[1]] = (float(l[2]), int(l[3]))
            else: s.t[int(l[2])] = l[1]
        s.pior = min(a for a, _ in s.p.values()); s.maior = max(map(len, s.p))
    def separar(s, x):
        x = "".join(c if U.category(c)[0] in "LMNP" or c.isspace() else " " for c in x).strip()
        x = re.sub(r"(?i)\b(arara)s?( azul)?\b", lambda m: "papagaio" + (m[2] or ""), x)   # "arara" virava trator
        x = re.sub(r"(?i)\bde (óculos|oculos|chapéu|chapeu|boné|bone|capacete|terno|gravata|coroa|capa|cachecol|vestido|uniforme|fantasia|máscara|mascara|botas?|tênis)\b", r"usando \1", x)
        x = "▁" + re.sub(r"\s+", "▁", U.normalize("NFKC", x).strip()); n = len(x); v = [0.] + [-1e30] * n; de = [0] * (n + 1); i_ = [0] * (n + 1)
        for i in range(n):
            for k in range(i + 1, min(n, i + s.maior) + 1):
                q = s.p.get(x[i:k])
                if q and v[i] + q[0] > v[k]: v[k], de[k], i_[k] = v[i] + q[0], i, q[1]
            if v[i] + s.pior - 10 > v[i + 1]: v[i + 1], de[i + 1], i_[i + 1] = v[i] + s.pior - 10, i, 1
        o = [0]
        while n: o = o if i_[n] == 1 and o[0] == 1 else [i_[n]] + o; n = de[n]
        return o[:99] + [0] if len(o) > 100 else o
    def __call__(s, x, S):
        e, d = S("mtenc"), S("mtdec"); m = e.run(None, dict(ids=np.array([s.separar(x)])))[0]; y = [65000]
        while len(y) < 80:
            b = int(d.run(None, dict(ids=np.array([y]), mem=m))[0][0][:65000].argmax())
            if b == 0: break
            y.append(b)
        return "".join(s.t[i] for i in y[1:]).replace("▁", " ").strip()
class Leitor:
    def __init__(s):
        bs = [*range(33, 127), *range(161, 173), *range(174, 256)]; cs = [chr(b) for b in bs]; r = [b for b in range(256) if b not in bs]
        bs += r; cs += [chr(256 + i) for i in range(len(r))]; s.b = dict(zip(bs, cs)); L = open(AS + "merges.txt", encoding="utf8").read().split("\n")[1:48895]
        s.o = {tuple(l.split()): i for i, l in enumerate(L)}; s.v = {t: i for i, t in enumerate(cs + [c + "</w>" for c in cs] + ["".join(l.split()) for l in L])}
    def __call__(s, x):
        o = [49406]
        for w in re.findall(r"'s|'t|'re|'ve|'m|'ll|'d|[^\W\d_]+|\d|(?:[^\s\w]|_)+", U.normalize("NFC", x).lower()):
            w = [s.b[b] for b in w.encode()]; w[-1] += "</w>"
            while len(w) > 1:
                k = min(range(len(w) - 1), key=lambda i: s.o.get((w[i], w[i + 1]), 1e9))
                if (w[k], w[k + 1]) not in s.o: break
                w[k:k + 2] = [w[k] + w[k + 1]]
            o += [s.v[t] for t in w]
        return np.array([(o[:76] + [49407] * 77)[:77]])
def gerar(texto, n=4, semente=0, avisa=print):
    if bloqueia(texto): sys.exit("Esse tipo de imagem eu não faço. Tente outra ideia.")
    d = montar(); o = ort.SessionOptions(); o.enable_cpu_mem_arena = False; S = lambda f: ort.InferenceSession(f"{d}/{f}.onnx", o)
    en = Tradutor()(texto, S) or texto; avisa("Entendi como:", en)
    if bloqueia(en): sys.exit("Esse tipo de imagem eu não faço. Tente outra ideia.")
    e = S("texto").run(None, dict(ids=Leitor()(en)))[0]; p = S("pintor"); r = np.random.default_rng(semente)
    return [(p.run(None, dict(z=r.standard_normal((1, 4, 64, 64)).astype("f4"), emb=e))[0][0].transpose(1, 2, 0) * 255).round().astype("u1") for _ in range(n)]
if __name__ == "__main__":
    a = argparse.ArgumentParser(description=__doc__); a.add_argument("texto", nargs="+"); a.add_argument("-n", type=int, default=4); a.add_argument("-o", default="teamima.png"); a.add_argument("--semente", type=int); a = a.parse_args()
    s = a.semente if a.semente is not None else int(time.time()); t = time.time(); im = gerar(" ".join(a.texto), a.n, s); c = 1 if a.n == 1 else 2
    if a.n % c: im.append(np.zeros_like(im[0]))
    Image.fromarray(np.concatenate([np.concatenate(im[i:i + c], 1) for i in range(0, len(im), c)])).save(a.o); print(f"{a.n} imagens em {time.time() - t:.0f}s -> {a.o} (semente {s})")
