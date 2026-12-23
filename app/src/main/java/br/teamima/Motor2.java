package br.teamima;

import ai.onnxruntime.*;
import java.io.*;
import java.nio.*;
import java.util.*;

/** Teamima 2: gera qualquer pedido em 512x512, num passo só, no próprio aparelho. */
public class Motor2 implements AutoCloseable {
    static final String[] NOMES = {"mtenc.onnx", "mtenc.bin", "mtdec.onnx", "mtdec.bin", "texto.onnx", "texto.bin", "pintor.onnx", "pintor.bin"};
    public static final int LADO = 512;
    final OrtEnvironment env = OrtEnvironment.getEnvironment(); final OrtSession.SessionOptions o = new OrtSession.SessionOptions();
    final File dir; final Tradutor tr; final Leitor le; OrtSession pintor;
    public Motor2(File dir, InputStream mt, InputStream merges) throws OrtException, IOException {
        this.dir = dir; tr = new Tradutor(mt); le = new Leitor(merges);
        o.setIntraOpNumThreads(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors()))); o.setCPUArenaAllocator(false);
    }
    public String traduzir(String pt) throws OrtException { return tr.traduzir(pt, env, o, dir); }
    /** Texto em inglês -> significado (77x768). A sessão fecha logo, para sobrar memória para o pintor. */
    public float[] entender(String en) throws OrtException {
        try (OrtSession t = env.createSession(new File(dir, "texto.onnx").getPath(), o); OnnxTensor x = OnnxTensor.createTensor(env, LongBuffer.wrap(le.ler(en)), new long[]{1, 77});
             OrtSession.Result r = t.run(Collections.singletonMap("ids", x))) { float[] f = new float[77 * 768]; ((OnnxTensor) r.get(0)).getFloatBuffer().get(f); return f; }
    }
    public int[] gerar(float[] emb, long semente) throws OrtException {
        if (pintor == null) pintor = env.createSession(new File(dir, "pintor.onnx").getPath(), o);
        Random g = new Random(semente); float[] z = new float[4 * 64 * 64]; for (int i = 0; i < z.length; i++) z[i] = (float) g.nextGaussian();
        Map<String, OnnxTensor> in = new HashMap<>(); int q = LADO * LADO; int[] px = new int[q];
        try {
            in.put("z", OnnxTensor.createTensor(env, FloatBuffer.wrap(z), new long[]{1, 4, 64, 64})); in.put("emb", OnnxTensor.createTensor(env, FloatBuffer.wrap(emb), new long[]{1, 77, 768}));
            try (OrtSession.Result r = pintor.run(in)) {
                FloatBuffer f = ((OnnxTensor) r.get(0)).getFloatBuffer();
                for (int i = 0; i < q; i++) px[i] = 0xFF000000 | Motor.c(f.get(i)) << 16 | Motor.c(f.get(q + i)) << 8 | Motor.c(f.get(2 * q + i));
            }
        } finally { for (OnnxTensor t : in.values()) t.close(); }
        return px;
    }
    @Override public void close() throws OrtException { if (pintor != null) pintor.close(); pintor = null; o.close(); }
}
