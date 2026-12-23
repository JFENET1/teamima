"""Servidor da Teamima: uma fila, um desenhista. Só escuta em 127.0.0.1; quem publica é o Tailscale Funnel.
python servidor.py [porta]"""
import io, json, os, re, secrets, sys, threading, time, collections
import numpy as np, onnxruntime as ort, torch
from PIL import Image
from fastapi import FastAPI, Request
from fastapi.responses import JSONResponse, Response, FileResponse
from fastapi.staticfiles import StaticFiles
R = os.path.dirname(os.path.abspath(__file__)); sys.path.insert(0, R + "/.."); import teamima2 as T
FILA_MAX, POR_PESSOA, POR_MINUTO, VALIDADE, GUARDAR = 40, 2, 12, 1800, 400
class Pedido:
    def __init__(s, texto, ip): s.id = secrets.token_urlsafe(12); s.texto, s.ip, s.estado, s.erro, s.img, s.t = texto, ip, "fila", None, None, time.time()
fila, pedidos, cond = collections.deque(), collections.OrderedDict(), threading.Condition(); recentes = collections.defaultdict(collections.deque); media = [6.0]; atual = [None]; visitas = [0]
RECUSA = "Esse tipo de imagem a Teamima não faz. Tente outra ideia."
class Desenhista:
    def __init__(s):
        d = T.montar(); o = ort.SessionOptions(); o.intra_op_num_threads = os.cpu_count(); s.s = {f: ort.InferenceSession(f"{d}/{f}.onnx", o) for f in ("mtenc", "mtdec", "texto", "pintor")}
        s.tr, s.le = T.Tradutor(), T.Leitor()
        from transformers import AutoModelForImageClassification as M, AutoImageProcessor as P
        n = "Falconsai/nsfw_image_detection"; s.vp, s.vm = P.from_pretrained(n), M.from_pretrained(n, use_safetensors=True).eval(); s.ruim = int(s.vm.config.label2id["nsfw"])
    def __call__(s, texto):
        en = s.tr(texto, s.s.get) or texto
        if T.bloqueia(en): raise ValueError(RECUSA)
        e = s.s["texto"].run(None, dict(ids=s.le(en)))[0]; z = np.random.default_rng().standard_normal((1, 4, 64, 64)).astype("f4")
        im = Image.fromarray((s.s["pintor"].run(None, dict(z=z, emb=e))[0][0].transpose(1, 2, 0) * 255).round().astype("u1"))
        with torch.inference_mode(): p = s.vm(**s.vp(im, return_tensors="pt")).logits.softmax(-1)[0, s.ruim].item()
        if p > .5: raise ValueError("A imagem saiu imprópria e foi descartada. Tente de novo ou mude o pedido.")
        b = io.BytesIO(); im.save(b, "JPEG", quality=93, subsampling=0); return b.getvalue()
def trabalhar(d):
    while True:
        with cond:
            while not fila: cond.wait()
            p = fila.popleft(); p.estado = "criando"; atual[0] = p
        t = time.time()
        try: p.img = d(p.texto); p.estado = "pronta"; media[0] = .8 * media[0] + .2 * (time.time() - t)
        except ValueError as e: p.erro, p.estado = str(e), "erro"
        except Exception as e: print("falha:", type(e).__name__, e, flush=True); p.erro, p.estado = "Algo falhou ao criar a imagem. Tente de novo.", "erro"
        p.texto = ""; atual[0] = None   # o pedido não fica guardado
def limpar():
    ag = time.time()
    for i in [i for i, p in pedidos.items() if p.estado in ("pronta", "erro") and (ag - p.t > VALIDADE or len(pedidos) > GUARDAR)][:50]: del pedidos[i]
    if len(recentes) > 5000: [recentes.pop(k) for k in [k for k, v in recentes.items() if not v or ag - v[-1] > 60]]
app = FastAPI(docs_url=None, redoc_url=None, openapi_url=None)
def erro(m, c): return JSONResponse(dict(erro=m), c)
@app.middleware("http")
async def cabecalhos(q: Request, prox):
    if q.url.path == "/" and "x-forwarded-for" in q.headers: visitas[0] += 1   # só a contagem, sem guardar quem é
    r = await prox(q); h = r.headers
    h["X-Content-Type-Options"] = "nosniff"; h["Referrer-Policy"] = "no-referrer"; h["X-Frame-Options"] = "DENY"
    h["Content-Security-Policy"] = "default-src 'self'; img-src 'self' data: blob:; style-src 'self' 'unsafe-inline'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'"
    if not q.url.path.startswith("/api/"): h["Cache-Control"] = "public, max-age=86400" if re.search(r"\.(woff2|jpg)$", q.url.path) else "no-cache"
    return r
@app.post("/api/criar")
async def criar(q: Request):
    corpo = b""
    async for c in q.stream():
        corpo += c
        if len(corpo) > 4096: return erro("Pedido grande demais.", 413)
    try: texto = json.loads(corpo)["texto"]; assert isinstance(texto, str)
    except Exception: return erro("Pedido inválido.", 400)
    texto = " ".join(texto.split())
    if not texto: return erro("Escreva o que você quer ver.", 400)
    if len(texto) > 300: return erro("Use no máximo 300 letras.", 400)
    if T.bloqueia(texto): return erro(RECUSA, 422)
    ip = q.headers.get("x-forwarded-for", q.client.host).split(",")[-1].strip(); ag = time.time()   # o Tailscale põe o endereço de quem visita
    with cond:
        limpar(); r = recentes[ip]
        while r and ag - r[0] > 60: r.popleft()
        if len(r) >= POR_MINUTO: return erro("Muitos pedidos seguidos. Espere um minuto.", 429)
        if sum(p.ip == ip for p in fila) + (atual[0] is not None and atual[0].ip == ip) >= POR_PESSOA: return erro("Você já tem duas imagens na fila. Espere uma ficar pronta.", 429)
        if len(fila) >= FILA_MAX: return erro("A fila está cheia. Tente daqui a pouco.", 503)
        r.append(ag); p = Pedido(texto, ip); pedidos[p.id] = p; fila.append(p); cond.notify()
    return dict(id=p.id)
@app.get("/api/pedido/{i}")
def estado(i: str):
    p = pedidos.get(i)
    if not p: return erro("Essa imagem expirou.", 404)
    with cond: n = fila.index(p) + (atual[0] is not None) if p in fila else 0
    return dict(estado=p.estado, na_frente=n, espera=round((n + 1) * media[0]), erro=p.erro)
@app.get("/api/imagem/{i}.jpg")
def imagem(i: str):
    p = pedidos.get(i)
    if not p or not p.img: return erro("Essa imagem expirou.", 404)
    return Response(p.img, media_type="image/jpeg", headers={"Cache-Control": "private, max-age=1800", "Content-Disposition": 'inline; filename="teamima.jpg"'})
@app.get("/api/saude")
def saude(): return dict(ok=True, fila=len(fila), segundos=round(media[0], 1), visitas=visitas[0])
@app.get("/Teamima.apk")
def apk(): return FileResponse(R + "/../Teamima.apk", media_type="application/vnd.android.package-archive", filename="Teamima.apk") if os.path.exists(R + "/../Teamima.apk") else erro("O app ainda não está aqui.", 404)
app.mount("/", StaticFiles(directory=R + "/web", html=True))
if __name__ == "__main__":
    import uvicorn; threading.Thread(target=trabalhar, args=(Desenhista(),), daemon=True).start()
    uvicorn.run(app, host="127.0.0.1", port=int(sys.argv[1]) if len(sys.argv) > 1 else 8088, access_log=False, proxy_headers=False, limit_concurrency=200)
