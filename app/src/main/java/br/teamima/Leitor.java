package br.teamima;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.*;

/** Divide o texto em inglês nos 77 códigos que o CLIP entende (BPE). */
public class Leitor {
    static final Pattern P = Pattern.compile("'s|'t|'re|'ve|'m|'ll|'d|\\p{L}+|\\p{N}|[^\\s\\p{L}\\p{N}]+");
    final Map<String, Integer> voc = new HashMap<>(), ordem = new HashMap<>(); final String[] byt = new String[256];
    public Leitor(InputStream in) throws IOException {
        List<Integer> bs = new ArrayList<>(); for (int[] f : new int[][]{{33, 126}, {161, 172}, {174, 255}}) for (int i = f[0]; i <= f[1]; i++) bs.add(i);
        for (int i : bs) byt[i] = String.valueOf((char) i);
        int n = 0; for (int i = 0; i < 256; i++) if (byt[i] == null) { byt[i] = String.valueOf((char) (256 + n++)); bs.add(i); }
        for (int i : bs) voc.put(byt[i], voc.size()); for (int i : bs) voc.put(byt[i] + "</w>", voc.size());
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8)); r.readLine();
        for (String l; (l = r.readLine()) != null && ordem.size() < 48894; ) { if (l.isEmpty()) continue; ordem.put(l, ordem.size()); voc.put(l.replace(" ", ""), voc.size()); }
    }
    public long[] ler(String s) {
        long[] o = new long[77]; Arrays.fill(o, 49407); o[0] = 49406; int k = 1;
        Matcher m = P.matcher(java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFC).toLowerCase(Locale.ROOT).trim());
        while (m.find()) {
            List<String> w = new ArrayList<>(); for (byte b : m.group().getBytes(StandardCharsets.UTF_8)) w.add(byt[b & 255]);
            w.set(w.size() - 1, w.get(w.size() - 1) + "</w>");
            while (w.size() > 1) {
                int b = -1, mr = Integer.MAX_VALUE; for (int i = 0; i + 1 < w.size(); i++) { Integer q = ordem.get(w.get(i) + " " + w.get(i + 1)); if (q != null && q < mr) { mr = q; b = i; } }
                if (b < 0) break; w.set(b, w.get(b) + w.remove(b + 1));
            }
            for (String x : w) { if (k == 76) return o; o[k++] = voc.get(x); }
        }
        return o;
    }
}
