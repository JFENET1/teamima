package br.teamima;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/**
 * Baixa modelos novos. O servidor tem um modelo.json:
 * {"versao":2,"arquivos":[{"nome":"teamima.onnx","url":"teamima-2.onnx","tamanho":123,"sha256":"..."}]}
 * Cada versão fica numa pasta própria e só passa a valer depois de conferida por inteiro.
 */
public class Atualizador {
    public interface Progresso { void bytes(long feito, long total); }
    static final String[] NOMES = {"teamima.onnx", "decoder.onnx", "vocab.txt"};
    final File raiz; final String url;
    public Atualizador(File raiz, String url) { this.raiz = raiz; this.url = url; }

    public static JSONObject ler(InputStream in) throws IOException, JSONException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] b = new byte[8192];
        for (int k; (k = in.read(b)) > 0; ) { o.write(b, 0, k); if (o.size() > 1 << 20) throw new IOException("resposta grande demais"); }
        return new JSONObject(new String(o.toByteArray(), StandardCharsets.UTF_8));
    }
    public File pasta(int versao) { return new File(raiz, "m" + versao); }

    /** Maior versão completa já baixada (0 = nenhuma). */
    public int baixada() {
        int v = 0; File[] fs = raiz.listFiles(); if (fs == null) return 0;
        for (File f : fs) if (f.getName().matches("m\\d{1,9}")) v = Math.max(v, Integer.parseInt(f.getName().substring(1)));
        return v;
    }
    HttpURLConnection abrir(URL u) throws IOException {
        HttpURLConnection c = (HttpURLConnection) u.openConnection(); c.setConnectTimeout(15000); c.setReadTimeout(30000); c.setUseCaches(false);
        if (c.getResponseCode() != 200) { int k = c.getResponseCode(); c.disconnect(); throw new IOException("servidor respondeu " + k); }
        return c;
    }
    /** Devolve o manifesto se houver versão maior que a atual; senão null. */
    public JSONObject procurar(int atual) throws IOException, JSONException {
        HttpURLConnection c = abrir(new URL(url));
        try (InputStream in = c.getInputStream()) { JSONObject m = ler(in); return m.getInt("versao") > atual ? m : null; } finally { c.disconnect(); }
    }
    public static long tamanho(JSONObject m, File atual) throws JSONException, IOException {
        long t = 0; JSONArray a = m.getJSONArray("arquivos");
        for (int i = 0; i < a.length(); i++) { JSONObject x = a.getJSONObject(i); if (!igual(new File(atual, x.getString("nome")), x)) t += x.getLong("tamanho"); }
        return t;
    }
    static boolean igual(File f, JSONObject x) throws IOException, JSONException {
        if (f.length() != x.getLong("tamanho") || !f.isFile()) return false;
        try (InputStream in = new FileInputStream(f)) { return copiar(in, null, Long.MAX_VALUE, null).equalsIgnoreCase(x.getString("sha256")); }
    }
    interface Conta { void mais(int n); }
    static String copiar(InputStream in, OutputStream out, long max, Conta c) throws IOException {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256"); byte[] b = new byte[1 << 16]; long t = 0;
            for (int k; (k = in.read(b)) > 0; ) { t += k; if (t > max) throw new IOException("arquivo maior que o esperado"); d.update(b, 0, k); if (out != null) out.write(b, 0, k); if (c != null) c.mais(k); }
            StringBuilder s = new StringBuilder(); for (byte x : d.digest()) s.append(String.format("%02x", x)); return s.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }
    /** Baixa e confere tudo; a pasta final só aparece se cada arquivo bater com o sha256. */
    public File baixar(JSONObject m, File atual, Progresso p) throws IOException, JSONException {
        File tmp = new File(raiz, "baixando"), fim = pasta(m.getInt("versao")); apagar(tmp);
        if (!tmp.mkdirs()) throw new IOException("sem espaço");
        try {
            long total = tamanho(m, atual); long[] feito = {0}; Set<String> faltam = new HashSet<>(Arrays.asList(NOMES)); JSONArray a = m.getJSONArray("arquivos");
            if (raiz.getUsableSpace() < total + (20 << 20)) throw new IOException("sem espaço no celular");
            for (int i = 0; i < a.length(); i++) {
                JSONObject x = a.getJSONObject(i); String n = x.getString("nome"); if (!faltam.remove(n)) continue;
                File velho = new File(atual, n), novo = new File(tmp, n);
                if (igual(velho, x)) { Files.copy(velho.toPath(), novo.toPath()); continue; }
                HttpURLConnection c = abrir(new URL(new URL(url), x.getString("url")));
                try (InputStream in = c.getInputStream(); OutputStream o = new FileOutputStream(novo)) {
                    String h = copiar(in, o, x.getLong("tamanho"), k -> { feito[0] += k; if (p != null) p.bytes(feito[0], total); });
                    if (!h.equalsIgnoreCase(x.getString("sha256"))) throw new IOException("download corrompido");
                } finally { c.disconnect(); }
            }
            if (!faltam.isEmpty()) throw new IOException("faltam arquivos: " + faltam);
            apagar(fim); if (!tmp.renameTo(fim)) throw new IOException("não consegui instalar o modelo"); return fim;
        } finally { apagar(tmp); }
    }
    /** Remove as outras versões. */
    public void limpar(int manter) { File[] fs = raiz.listFiles(); if (fs != null) for (File f : fs) if (f.getName().matches("m\\d+") && !f.equals(pasta(manter))) apagar(f); }
    public static void apagar(File f) { File[] fs = f.listFiles(); if (fs != null) for (File x : fs) apagar(x); f.delete(); }
}
