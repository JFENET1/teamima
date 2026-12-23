package br.teamima;

import ai.onnxruntime.*;
import java.nio.*;
import java.util.*;

/** A Teamima em si: difusão no próprio aparelho, sem internet. */
public class Motor implements AutoCloseable {
    public interface Progresso { void passo(int i, int n); }
    static final int N = 4 * 16 * 16;
    final OrtEnvironment env = OrtEnvironment.getEnvironment();
    final OrtSession unet, dec;

    public Motor(String unetPath, String decPath) throws OrtException {
        OrtSession.SessionOptions o = new OrtSession.SessionOptions();
        o.setIntraOpNumThreads(Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors())));
        unet = env.createSession(unetPath, o); dec = env.createSession(decPath, o);
    }
    /** Devolve 128x128 pixels ARGB. */
    public int[] gerar(int suj, int atr, long semente, int passos, float cfg, Progresso prog) throws OrtException {
        Random r = new Random(semente);
        float[] z = new float[N];
        for (int i = 0; i < N; i++) z[i] = (float) r.nextGaussian();
        for (int k = 0; k < passos; k++) {
            float a = 1f - (float) k / passos, b = 1f - (float) (k + 1) / passos;
            FloatBuffer x = FloatBuffer.allocate(2 * N); x.put(z).put(z).rewind();
            Map<String, OnnxTensor> in = new HashMap<>();
            in.put("x", OnnxTensor.createTensor(env, x, new long[]{2, 4, 16, 16}));
            in.put("t", OnnxTensor.createTensor(env, FloatBuffer.wrap(new float[]{a, a}), new long[]{2}));
            in.put("suj", OnnxTensor.createTensor(env, LongBuffer.wrap(new long[]{suj, 0}), new long[]{2}));
            in.put("atr", OnnxTensor.createTensor(env, LongBuffer.wrap(new long[]{atr, 0}), new long[]{2}));
            try (OrtSession.Result res = unet.run(in)) {
                FloatBuffer v = ((OnnxTensor) res.get(0)).getFloatBuffer();
                for (int i = 0; i < N; i++) { float u = v.get(N + i); z[i] += (b - a) * (u + cfg * (v.get(i) - u)); }
            } finally { for (OnnxTensor t : in.values()) t.close(); }
            if (prog != null) prog.passo(k + 1, passos);
        }
        int[] px = new int[128 * 128];
        try (OnnxTensor t = OnnxTensor.createTensor(env, FloatBuffer.wrap(z), new long[]{1, 4, 16, 16});
             OrtSession.Result res = dec.run(Collections.singletonMap("z", t))) {
            FloatBuffer o = ((OnnxTensor) res.get(0)).getFloatBuffer();
            int q = px.length;
            for (int i = 0; i < q; i++) px[i] = 0xFF000000 | c(o.get(i)) << 16 | c(o.get(q + i)) << 8 | c(o.get(2 * q + i));
        }
        return px;
    }
    static int c(float f) { return Math.max(0, Math.min(255, Math.round(f * 255))); }
    @Override public void close() throws OrtException { unet.close(); dec.close(); }
}
