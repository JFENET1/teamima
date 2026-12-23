package br.teamima;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.LongBuffer;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;

/** Português -> inglês no próprio aparelho (modelo aberto OPUS-MT), porque a base só entende inglês. */
public class Tradutor {
    static final int INICIO = 65000, FIM = 0, UNK = 1, MAX = 80;
    final Map<String, float[]> pecas = new HashMap<>(); final Map<Integer, String> saida = new HashMap<>(); int maior; float pior;
    public Tradutor(InputStream in) throws IOException {
        BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
        for (String l; (l = r.readLine()) != null; ) {
            String[] p = l.split("\t", -1);
            if (p[0].equals("S")) { float s = Float.parseFloat(p[2]); pecas.put(p[1], new float[]{s, Integer.parseInt(p[3])}); maior = Math.max(maior, p[1].length()); pior = Math.min(pior, s); }
            else saida.put(Integer.parseInt(p[2]), p[1]);
        }
    }
    /** "leão de óculos" seria traduzido como "leão feito de óculos". */
    static String ajeitar(String s) {
        return s.replaceAll("[^\\p{L}\\p{M}\\p{N}\\p{P}\\s]+", " ").trim().replaceAll("(?i)(?<!\\p{L})araras?(?!\\p{L})", "papagaio").replaceAll("(?i)(?<!\\p{L})de (óculos|oculos|chapéu|chapeu|boné|bone|capacete|terno|gravata|coroa|capa|cachecol|vestido|uniforme|fantasia|máscara|mascara|botas?|tênis)(?!\\p{L})", "usando $1");
    }
    long[] separar(String s) {
        s = "\u2581" + Normalizer.normalize(s, Normalizer.Form.NFKC).trim().replaceAll("\\s+", "\u2581"); int n = s.length();
        float[] v = new float[n + 1]; int[] de = new int[n + 1]; int[] id = new int[n + 1]; Arrays.fill(v, Float.NEGATIVE_INFINITY); v[0] = 0;
        for (int i = 0; i < n; i++) {
            if (v[i] == Float.NEGATIVE_INFINITY) continue;
            for (int k = i + 1; k <= Math.min(n, i + maior); k++) {
                float[] p = pecas.get(s.substring(i, k)); if (p != null && v[i] + p[0] > v[k]) { v[k] = v[i] + p[0]; de[k] = i; id[k] = (int) p[1]; }
            }
            int k = i + Character.charCount(s.codePointAt(i)); if (v[i] + pior - 10 > v[k]) { v[k] = v[i] + pior - 10; de[k] = i; id[k] = UNK; }
        }
        LinkedList<Long> l = new LinkedList<>(); l.add((long) FIM);
        for (int k = n; k > 0; k = de[k]) if (id[k] != UNK || l.getFirst() != UNK) l.addFirst((long) id[k]);
        return l.stream().mapToLong(Long::longValue).toArray();
    }
    public String traduzir(String pt, OrtEnvironment env, OrtSession.SessionOptions o, File dir) throws OrtException {
        long[] a = separar(ajeitar(pt)); if (a.length > 100) { a = Arrays.copyOf(a, 100); a[99] = FIM; }
        StringBuilder s = new StringBuilder();
        try (OrtSession e = env.createSession(new File(dir, "mtenc.onnx").getPath(), o); OrtSession d = env.createSession(new File(dir, "mtdec.onnx").getPath(), o);
             OnnxTensor x = OnnxTensor.createTensor(env, LongBuffer.wrap(a), new long[]{1, a.length}); OrtSession.Result m = e.run(Collections.singletonMap("ids", x))) {
            long[] y = {INICIO};
            while (y.length < MAX) {
                Map<String, OnnxTensor> in = new HashMap<>(); in.put("mem", (OnnxTensor) m.get(0));
                try (OnnxTensor t = OnnxTensor.createTensor(env, LongBuffer.wrap(y), new long[]{1, y.length})) {
                    in.put("ids", t);
                    try (OrtSession.Result r = d.run(in)) {
                        java.nio.FloatBuffer f = ((OnnxTensor) r.get(0)).getFloatBuffer(); int b = 0; for (int i = 1; i < INICIO; i++) if (f.get(i) > f.get(b)) b = i;
                        if (b == FIM) break; y = Arrays.copyOf(y, y.length + 1); y[y.length - 1] = b; s.append(saida.getOrDefault(b, ""));
                    }
                }
            }
        }
        return s.toString().replace('\u2581', ' ').trim();
    }
}
