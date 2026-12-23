/* Vidro líquido: calcula, para cada peça, um mapa que entorta a imagem de trás perto da borda, como uma lente.
   Só o motor do Chrome aceita esse filtro no fundo; nos outros fica o vidro fosco do CSS. */
(() => {
  if (!/Chrom(e|ium)\//.test(navigator.userAgent)) return;
  const NS = "http://www.w3.org/2000/svg", lentes = document.getElementById("lentes"); let n = 0;
  const el = (t, a) => { const e = document.createElementNS(NS, t); for (const k in a) e.setAttribute(k, a[k]); return e; };
  function mapa(w, h, r, borda) {
    const c = document.createElement("canvas"); c.width = w; c.height = h; const g = c.getContext("2d"), d = g.createImageData(w, h);
    for (let y = 0, i = 0; y < h; y++) for (let x = 0; x < w; x++, i += 4) {
      const px = x + .5 - w / 2, py = y + .5 - h / 2, qx = Math.abs(px) - w / 2 + r, qy = Math.abs(py) - h / 2 + r;
      const mx = Math.max(qx, 0), my = Math.max(qy, 0), l = Math.hypot(mx, my), dist = -(l + Math.min(Math.max(qx, qy), 0) - r);
      let nx = 0, ny = 0; if (l > 0) { nx = mx / l; ny = my / l; } else if (qx > qy) nx = 1; else ny = 1;
      const t = Math.max(0, 1 - dist / borda), f = 1 - Math.sqrt(Math.max(0, 1 - t * t));   // perfil de meia-lua
      d.data[i] = 128 - 127 * f * nx * Math.sign(px); d.data[i + 1] = 128 - 127 * f * ny * Math.sign(py); d.data[i + 2] = 128; d.data[i + 3] = 255;
    }
    g.putImageData(d, 0, 0); return c.toDataURL();
  }
  function lente(e) {
    const w = Math.round(e.offsetWidth), h = Math.round(e.offsetHeight); if (!w || !h || e._m === w + "x" + h) return; e._m = w + "x" + h;
    const r = Math.min(parseFloat(getComputedStyle(e).borderRadius) || 0, w / 2, h / 2) || 0, redonda = getComputedStyle(e).borderRadius === "50%", raio = redonda ? w / 2 : r;
    const borda = redonda ? raio * .95 : Math.min(raio, 30), forca = redonda ? 120 : borda * 2.6, id = e._id || (e._id = "lente" + n++);
    document.getElementById(id)?.remove();
    const f = el("filter", { id, x: 0, y: 0, width: w, height: h, filterUnits: "userSpaceOnUse", primitiveUnits: "userSpaceOnUse", "color-interpolation-filters": "sRGB" });
    f.append(el("feImage", { href: mapa(w, h, raio, borda), x: 0, y: 0, width: w, height: h, result: "m", preserveAspectRatio: "none" }),
      el("feGaussianBlur", { in: "SourceGraphic", stdDeviation: redonda ? .3 : 3, result: "s" }),
      el("feDisplacementMap", { in: "s", in2: "m", scale: forca, xChannelSelector: "R", yChannelSelector: "G" }));
    lentes.append(f); e.style.backdropFilter = `url(#${id}) saturate(1.45)`;
  }
  const ro = new ResizeObserver(l => l.forEach(x => lente(x.target))); document.querySelectorAll(".vidro").forEach(e => ro.observe(e));
})();
