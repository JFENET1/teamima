const $ = i => document.getElementById(i), corpo = document.body, App = window.TeamimaApp, espere = ms => new Promise(r => setTimeout(r, ms));
const IDEIAS = ["um gato usando roupa de astronauta na lua", "um castelo flutuando nas nuvens", "um robô tomando café na padaria", "uma casa na árvore, desenho", "um dragão azul na neve"];
const minhas = []; let atual = null; corpo.classList.add("exemplo");
if (App) $("app").hidden = true;
for (const s of IDEIAS) { const b = document.createElement("button"); b.type = "button"; b.textContent = s; b.onclick = () => { $("texto").value = s; $("texto").focus(); }; $("ideias").append(b); }
/* capa: um exemplo diferente a cada visita */
{ const [f, t] = [["peixe", "um peixe laranja num aquário"], ["barco", "um barco num rio ao amanhecer"], ["lagoa", "uma lagoa entre dunas de areia"]][Math.floor(Math.random() * 3)];
  $("quadro").src = $("fundo").src = `exemplos/${f}.jpg`; $("quadro").alt = $("texto").placeholder = t; }
function mostrar(m) {
  atual = m; corpo.classList.remove("exemplo"); $("quadro").src = $("fundo").src = m.url; $("quadro").alt = m.texto;
  [...$("minhas").children].forEach((b, i) => i === minhas.indexOf(m) ? b.setAttribute("aria-current", "true") : b.removeAttribute("aria-current"));
}
function guardar(m) {
  minhas.unshift(m); const b = document.createElement("button"), i = new Image(); b.type = "button"; i.src = m.url; i.alt = m.texto; b.append(i); b.onclick = () => mostrar(m); $("minhas").prepend(b);
  if (minhas.length > 24) { URL.revokeObjectURL(minhas.pop().url); $("minhas").lastChild.remove(); }
}
async function api(u, o) {
  let r; try { r = await fetch(u, o); } catch { throw Error("Sem conexão com a Teamima. Confira a internet e tente de novo."); }
  if (!r.ok) { const j = await r.json().catch(() => ({})); const e = Error(j.erro || "A Teamima está fora do ar agora. Tente mais tarde."); e.fim = r.status < 500; throw e; }
  return r;
}
function gota(s) { $("conta").textContent = s; $("gota").classList.toggle("longa", String(s).length > 3); }
async function criar(texto) {
  $("criar").disabled = true; $("aviso").textContent = ""; gota(""); $("gota").hidden = false; corpo.classList.add("criando"); let ritmo;
  try {
    const { id } = await (await api("api/criar", { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify({ texto }) })).json();
    let fim = 0, falhas = 0; ritmo = setInterval(() => { if (fim) gota(Math.max(1, Math.ceil((fim - Date.now()) / 1000))); }, 250);
    for (;;) {
      let e; try { e = await (await api("api/pedido/" + id)).json(); falhas = 0; } catch (x) { if (x.fim || ++falhas > 5) throw x; await espere(1500); continue; }
      if (e.estado === "erro") throw Error(e.erro); if (e.estado === "pronta") break;
      if (!fim || e.na_frente) fim = Date.now() + e.espera * 1000;
      $("aviso").textContent = e.na_frente ? (e.na_frente === 1 ? "Tem 1 pedido na sua frente." : `Tem ${e.na_frente} pedidos na sua frente.`) : "Criando sua imagem…";
      await espere(700);
    }
    const blob = await (await api(`api/imagem/${id}.jpg`)).blob(), m = { url: URL.createObjectURL(blob), blob, texto };
    await new Promise(r => { const i = new Image(); i.onload = i.onerror = r; i.src = m.url; }); guardar(m); mostrar(m); $("aviso").textContent = "Pronta. Crie de novo para ver outra versão.";
  } catch (e) { $("aviso").textContent = e.message; }
  clearInterval(ritmo); $("gota").hidden = true; corpo.classList.remove("criando"); $("criar").disabled = false;
}
$("pedido").onsubmit = e => { e.preventDefault(); const t = $("texto").value.trim(); if ($("criar").disabled) return; if (!t) { $("aviso").textContent = "Escreva o que você quer ver."; $("texto").focus(); return; } $("texto").blur(); criar(t); };
$("texto").onkeydown = e => { if (e.key === "Enter" && !e.shiftKey && !e.isComposing) { e.preventDefault(); $("pedido").requestSubmit(); } };
const base64 = b => new Promise((ok, no) => { const l = new FileReader(); l.onload = () => ok(l.result.split(",")[1]); l.onerror = no; l.readAsDataURL(b); });
const nome = () => `teamima-${Date.now()}.jpg`;
$("salvar").onclick = async () => {
  if (!atual) return; if (App) { App.salvar(await base64(atual.blob)); return; }
  const a = document.createElement("a"); a.href = atual.url; a.download = nome(); a.click(); $("aviso").textContent = "Imagem salva.";
};
$("enviar").onclick = async () => {
  if (!atual) return; if (App) { App.compartilhar(await base64(atual.blob)); return; }
  const f = new File([atual.blob], nome(), { type: "image/jpeg" });
  if (navigator.canShare?.({ files: [f] })) navigator.share({ files: [f] }).catch(() => {}); else $("aviso").textContent = "Este navegador não compartilha imagens. Use Salvar.";
};
