package br.teamima;

import java.io.*;
import java.net.*;
import org.json.*;

/**
 * Baixa a Teamima 2 em pedaços e continua de onde parou.
 * {"versao":1,"arquivos":[{"nome":"pintor.bin","tamanho":9,"sha256":"...","partes":[{"url":"x.00","tamanho":9,"sha256":"..."}]}]}
 */
public class Baixador {
    final File raiz; final String url;
    public Baixador(File raiz, String url) { this.raiz = raiz; this.url = url; }
    public File pasta(int v) { return new File(raiz, "g" + v); }
    public int instalada() { int v = 0; File[] fs = raiz.listFiles(); if (fs != null) for (File f : fs) if (f.getName().matches("g\\d{1,9}")) v = Math.max(v, Integer.parseInt(f.getName().substring(1))); return v; }
    HttpURLConnection abrir(URL u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setUseCaches(false);
        int k = c.getResponseCode(); if (k != 200) { c.disconnect(); throw new IOException("servidor respondeu " + k); } return c;
    }
    public JSONObject manifesto() throws IOException, JSONException { HttpURLConnection c = abrir(new URL(url)); try (InputStream i = c.getInputStream()) { return Atualizador.ler(i); } finally { c.disconnect(); } }
    static long total(JSONObject m) throws JSONException { long t = 0; JSONArray a = m.getJSONArray("arquivos"); for (int i = 0; i < a.length(); i++) t += a.getJSONObject(i).getLong("tamanho"); return t; }
    File parcial(JSONObject m) throws JSONException { return new File(raiz, "baixando-g" + m.getInt("versao")); }
    public long falta(JSONObject m) throws JSONException { long t = total(m); File[] fs = parcial(m).listFiles(); if (fs != null) for (File f : fs) t -= f.length(); return Math.max(0, t); }

    public File baixar(JSONObject m, Atualizador.Progresso p) throws IOException, JSONException {
        File tmp = parcial(m), fim = pasta(m.getInt("versao")); if (fim.exists()) return fim;
        File[] fs = raiz.listFiles(); if (fs != null) for (File f : fs) if (f.getName().startsWith("baixando-g") && !f.equals(tmp)) Atualizador.apagar(f);
        tmp.mkdirs(); long total = total(m), feito = 0; if (raiz.getUsableSpace() < falta(m) + (100L << 20)) throw new IOException("faltam " + ((falta(m) + (100L << 20)) >> 20) + " MB livres no celular");
        JSONArray a = m.getJSONArray("arquivos");
        for (int i = 0; i < a.length(); i++) {
            JSONObject x = a.getJSONObject(i); String n = x.getString("nome"); if (!java.util.Arrays.asList(Motor2.NOMES).contains(n)) continue;
            File f = new File(tmp, n); JSONArray ps = x.getJSONArray("partes"); long ini = 0;
            for (int k = 0; k < ps.length(); k++) {
                JSONObject y = ps.getJSONObject(k); long t = y.getLong("tamanho");
                if (f.length() < ini + t) parte(f, ini, y, feito, total, p);
                ini += t; feito += t; if (p != null) p.bytes(feito, total);
            }
            if (!Atualizador.igual(f, x)) { f.delete(); throw new IOException("download corrompido"); }
        }
        for (String n : Motor2.NOMES) if (!new File(tmp, n).isFile()) throw new IOException("falta " + n);
        if (!tmp.renameTo(fim)) throw new IOException("não consegui instalar"); return fim;
    }
    void parte(File f, long ini, JSONObject y, long feito, long total, Atualizador.Progresso p) throws IOException, JSONException {
        IOException ult = null;
        for (int t = 0; t < 4; t++) {
            if (t > 0) try { Thread.sleep(1000L << t); } catch (InterruptedException e) { throw new InterruptedIOException(); }
            HttpURLConnection c = null; boolean ok = false;
            try (RandomAccessFile r = new RandomAccessFile(f, "rw")) {
                r.setLength(ini); r.seek(ini); c = abrir(new URL(new URL(url), y.getString("url"))); long[] b = {0};
                OutputStream o = new OutputStream() { @Override public void write(int v) throws IOException { r.write(v); } @Override public void write(byte[] v, int d, int n) throws IOException { r.write(v, d, n); } };
                try (InputStream in = c.getInputStream()) {
                    String h = Atualizador.copiar(in, o, y.getLong("tamanho"), n -> { b[0] += n; if (p != null) p.bytes(feito + b[0], total); });
                    if (!h.equalsIgnoreCase(y.getString("sha256"))) throw new IOException("pedaço corrompido"); ok = true; return;
                } finally { if (!ok) r.setLength(ini); }
            } catch (IOException e) { ult = e; if (Thread.currentThread().isInterrupted()) break; } finally { if (c != null) c.disconnect(); }
        }
        throw ult;
    }
    public void limpar(int manter) { File[] fs = raiz.listFiles(); if (fs != null) for (File f : fs) if (f.getName().matches("g\\d+") && !f.equals(pasta(manter))) Atualizador.apagar(f); }
}
