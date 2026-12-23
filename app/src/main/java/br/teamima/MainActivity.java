package br.teamima;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final int FUNDO = 0xFF0F2A2E, CAIXA = 0xFF1A3D42, TXT = 0xFFEAF3F0, FRACO = 0xFFA3BFBD, COR = 0xFFFFB03A;
    static final int QTD = 4;
    static final long INTERVALO = 5 * 60_000;
    final ScheduledExecutorService rede = Executors.newSingleThreadScheduledExecutor(); ScheduledFuture<?> vigia;
    volatile Atualizador atu; File pasta; int versao; TextView linhaModelo; org.json.JSONObject pendente;
    final ExecutorService fila = Executors.newSingleThreadExecutor();
    volatile Motor2 grande; Baixador bx; int versao2; Button baixar; volatile boolean baixando;
    static final String[] IDEIAS = {"um gato usando roupa de astronauta na lua", "um castelo flutuando nas nuvens ao pôr do sol", "um carro esportivo vermelho na chuva", "um robô tomando café na padaria", "uma casa na árvore, desenho", "um dragão azul numa montanha com neve"};
    Motor motor; Pedido.Vocab vocab;
    EditText campo; TextView status; Button botao; ProgressBar barra; LinearLayout chipsSuj, chipsAtr;
    final ImageView[] quadro = new ImageView[QTD]; final Bitmap[] imagem = new Bitmap[QTD];
    String titulo = "teamima"; volatile boolean ocupado, fechando; Pedido.Item sujAtual;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    GradientDrawable forma(int cor, float raio) { GradientDrawable g = new GradientDrawable(); g.setColor(cor); g.setCornerRadius(dp(raio)); return g; }
    TextView texto(String s, float sp, int cor) { TextView t = new TextView(this); t.setText(s); t.setTextSize(sp); t.setTextColor(cor); return t; }
    LinearLayout.LayoutParams lp(int w, int h, int topo) { LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h); p.topMargin = dp(topo); return p; }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        try (InputStream in = getAssets().open("vocab.txt")) { vocab = new Pedido.Vocab(in); } catch (IOException e) { throw new RuntimeException(e); }
        final int M = ViewGroup.LayoutParams.MATCH_PARENT, W = ViewGroup.LayoutParams.WRAP_CONTENT;
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        ScrollView sv = new ScrollView(this); sv.setBackgroundColor(FUNDO); sv.setFillViewport(true); sv.addView(col);
        sv.setOnApplyWindowInsetsListener((v, i) -> { v.setPadding(0, i.getSystemWindowInsetTop(), 0, i.getSystemWindowInsetBottom()); return i; });
        col.setPadding(dp(20), dp(16), dp(20), dp(24));

        TextView nome = texto("Teamima", 30, TXT); nome.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL)); col.addView(nome);
        col.addView(texto("Escreva o que quer ver. Ela cria no seu próprio celular.", 15, FRACO));
        linhaModelo = texto("", 13, FRACO); linhaModelo.setMinHeight(dp(28)); linhaModelo.setGravity(Gravity.CENTER_VERTICAL); col.addView(linhaModelo);
        linhaModelo.setOnLongClickListener(v -> { configurar(); return true; });
        linhaModelo.setOnClickListener(v -> { org.json.JSONObject m = pendente; if (m != null) { pendente = null; rede.execute(() -> instalar(m)); } });

        baixar = new Button(this); baixar.setAllCaps(false); baixar.setTextSize(15); baixar.setTextColor(TXT); baixar.setBackground(forma(CAIXA, 12)); baixar.setStateListAnimator(null);
        baixar.setPadding(dp(14), dp(10), dp(14), dp(10)); baixar.setVisibility(View.GONE); baixar.setOnClickListener(v -> baixarGrande()); col.addView(baixar, lp(M, W, 8));

        campo = new EditText(this); campo.setHint("ex.: gato laranja"); campo.setTextSize(18); campo.setTextColor(TXT); campo.setHintTextColor(FRACO);
        campo.setSingleLine(true); campo.setImeOptions(EditorInfo.IME_ACTION_GO); campo.setBackground(forma(CAIXA, 12)); campo.setPadding(dp(16), dp(14), dp(16), dp(14));
        campo.setOnEditorActionListener((v, a, e) -> { gerar(); return true; });
        col.addView(campo, lp(M, W, 16));

        chipsSuj = linhaChips(col); chipsAtr = linhaChips(col);
        temas();

        botao = new Button(this); botao.setText("Criar 4 imagens"); botao.setAllCaps(false); botao.setTextSize(17); botao.setTextColor(0xFF1B1405);
        botao.setTypeface(Typeface.DEFAULT_BOLD); botao.setBackground(forma(COR, 12)); botao.setStateListAnimator(null); botao.setOnClickListener(v -> gerar());
        col.addView(botao, lp(M, dp(54), 14));
        barra = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal); barra.setProgressTintList(android.content.res.ColorStateList.valueOf(COR));
        barra.setVisibility(View.INVISIBLE); col.addView(barra, lp(M, W, 6));
        status = texto("Toque numa imagem pronta para salvar ou compartilhar.", 14, FRACO); col.addView(status, lp(M, W, 2));

        int lado = (Math.min(getResources().getDisplayMetrics().widthPixels, dp(640)) - dp(48)) / 2;
        for (int l = 0; l < 2; l++) {
            LinearLayout lin = new LinearLayout(this); lin.setGravity(Gravity.CENTER_HORIZONTAL); col.addView(lin, lp(M, W, 8));
            for (int c = 0; c < 2; c++) {
                int n = l * 2 + c; ImageView q = quadro[n] = new ImageView(this); q.setBackground(forma(CAIXA, 10)); q.setClipToOutline(true);
                q.setScaleType(ImageView.ScaleType.FIT_XY); q.setContentDescription("Imagem " + (n + 1)); q.setOnClickListener(v -> opcoes(n, v));
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(lado, lado); if (c == 1) p.leftMargin = dp(8); lin.addView(q, p);
            }
        }
        setContentView(sv); getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        fila.execute(() -> { try { carregar(); } catch (Throwable e) { falha(e); } });
    }
    void temas() {
        chipsSuj.removeAllViews(); chipsAtr.removeAllViews(); sujAtual = null;
        if (grande != null) { for (String s : IDEIAS) chip(chipsSuj, s, () -> { campo.setText(s); campo.setSelection(campo.length()); }); return; }
        for (Pedido.Item i : vocab.suj) chip(chipsSuj, i.nome, () -> { campo.setText(i.nome); campo.setSelection(campo.length()); atributos(i); });
    }
    LinearLayout linhaChips(LinearLayout col) {
        HorizontalScrollView h = new HorizontalScrollView(this); h.setHorizontalScrollBarEnabled(false); LinearLayout l = new LinearLayout(this); h.addView(l);
        col.addView(h, lp(-1, -2, 10)); return l;
    }
    void chip(LinearLayout onde, String s, Runnable r) {
        TextView t = texto(s, 15, TXT); t.setBackground(forma(CAIXA, 22)); t.setGravity(Gravity.CENTER); t.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, dp(44)); p.rightMargin = dp(8); t.setOnClickListener(v -> r.run()); onde.addView(t, p);
    }
    void atributos(Pedido.Item s) {
        chipsAtr.removeAllViews(); sujAtual = s;
        for (Pedido.Item a : vocab.atr) if (s.attr.contains(a.id)) chip(chipsAtr, a.nome, () -> { campo.setText(s.nome + " " + a.nome); campo.setSelection(campo.length()); });
    }
    /** Usa o modelo baixado mais novo; se não houver, o que veio dentro do APK. */
    void carregar() throws Exception {
        if (motor != null || grande != null) return;
        File r2 = new File(getNoBackupFilesDir(), "grande"); r2.mkdirs(); bx = new Baixador(r2, BuildConfig.MODELO2_URL);
        if (bx.instalada() > 0) { ligarGrande(bx.instalada()); return; }
        File raiz = new File(getNoBackupFilesDir(), "modelos"); raiz.mkdirs(); atu = new Atualizador(raiz, endereco());
        for (String n : Atualizador.NOMES) new File(getNoBackupFilesDir(), "1-" + n).delete();   // sobra da versão de teste
        int doApk; try (InputStream i = getAssets().open("modelo.json")) { doApk = Atualizador.ler(i).getInt("versao"); }
        int v = atu.baixada();
        if (v > doApk) try { usar(v, atu.pasta(v)); return; } catch (Exception e) { rejeitar(v); }
        File f = atu.pasta(doApk);
        if (!f.exists()) {
            File tmp = new File(raiz, "extraindo"); Atualizador.apagar(tmp); tmp.mkdirs();
            for (String n : Atualizador.NOMES) try (InputStream i = getAssets().open(n); OutputStream o = new FileOutputStream(new File(tmp, n))) { Atualizador.copiar(i, o, Long.MAX_VALUE, null); }
            if (!tmp.renameTo(f)) throw new IOException("não consegui preparar o modelo");
        }
        usar(doApk, f);
    }
    /** Abre e testa o modelo antes de trocar; se falhar, o atual continua valendo. Só roda na fila. */
    void usar(int v, File f) throws Exception {
        Pedido.Vocab nv; try (InputStream i = new FileInputStream(new File(f, "vocab.txt"))) { nv = new Pedido.Vocab(i); }
        Motor novo = new Motor(new File(f, "teamima.onnx").getPath(), new File(f, "decoder.onnx").getPath());
        try { novo.gerar(nv.suj.get(nv.suj.size() - 1).id, 0, 1, 1, 1f, null); } catch (Exception e) { novo.close(); throw e; }
        Motor velho = motor; motor = novo; versao = v; pasta = f; if (velho != null) velho.close(); atu.limpar(v);
        runOnUiThread(() -> { vocab = nv; temas(); linhaModelo.setText("Modelo " + v); });
    }
    /** Passa a usar a Teamima 2 (gera qualquer coisa). Só roda na fila. */
    void ligarGrande(int v) throws Exception {
        Motor2 n; try (InputStream a = getAssets().open("mt.txt"); InputStream b = getAssets().open("merges.txt")) { n = new Motor2(bx.pasta(v), a, b); }
        Motor2 velho = grande; grande = n; versao2 = v; if (velho != null) velho.close(); if (motor != null) { motor.close(); motor = null; } bx.limpar(v);
        runOnUiThread(() -> { baixar.setVisibility(View.GONE); campo.setHint("ex.: " + IDEIAS[0]); temas(); linhaModelo.setTextColor(FRACO); linhaModelo.setText("Teamima 2 · gera qualquer coisa"); });
    }
    /** Mostra o botão se há uma Teamima 2 para baixar (ou uma mais nova). Nunca baixa sozinha: são centenas de MB. */
    void oferecerGrande() throws Exception {
        if (baixando || BuildConfig.MODELO2_URL.isEmpty()) return;
        org.json.JSONObject m = bx.manifesto(); if (m.getInt("versao") <= versao2) return;
        long mb = bx.falta(m) >> 20, tudo = Baixador.total(m) >> 20; boolean movel = getSystemService(android.net.ConnectivityManager.class).isActiveNetworkMetered();
        String s = (mb < tudo ? "Continuar o download" : versao2 == 0 ? "Baixar a Teamima 2, que gera qualquer coisa" : "Baixar a Teamima 2 atualizada") + " (" + mb + " MB" + (movel ? " de dados móveis" : "") + ")";
        runOnUiThread(() -> { if (!baixando) { baixar.setText(s); baixar.setEnabled(true); baixar.setVisibility(View.VISIBLE); } });
    }
    void baixarGrande() {
        if (baixando) return; baixando = true; baixar.setEnabled(false); baixar.setText("Preparando o download…"); getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        rede.execute(() -> {
            String erro = null;
            try {
                org.json.JSONObject m = bx.manifesto(); int[] ult = {-1};
                bx.baixar(m, (a, t) -> { int k = (int) (100 * a / Math.max(1, t)); if (k != ult[0] && !fechando) { ult[0] = k; runOnUiThread(() -> baixar.setText("Baixando a Teamima 2: " + k + "%. Deixe o app aberto.")); } });
                int v = m.getInt("versao"); fila.submit(() -> { ligarGrande(v); return null; }).get();
            } catch (Exception e) { erro = e.getMessage(); }
            final String f = erro; baixando = false;
            runOnUiThread(() -> { getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON); if (f != null) { baixar.setEnabled(true); baixar.setText("O download parou (" + f + "). Toque para continuar"); } else status.setText("Pronto! Agora escreva qualquer coisa."); });
        });
    }
    SharedPreferences prefs() { return getSharedPreferences("teamima", MODE_PRIVATE); }
    void rejeitar(int v) { prefs().edit().putInt("ruim", v).apply(); Atualizador.apagar(atu.pasta(v)); }
    String endereco() { return prefs().getString("url", BuildConfig.MODELO_URL); }
    /** Toque longo na linha do modelo: de onde vêm as atualizações. */
    void configurar() {
        EditText e = new EditText(this); e.setText(endereco()); e.setHint("https://…/modelo.json"); e.setSingleLine(true); e.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        new android.app.AlertDialog.Builder(this).setTitle("Endereço das atualizações").setView(e).setNegativeButton("Cancelar", null).setPositiveButton("Salvar", (d, w) -> {
            String u = e.getText().toString().trim();
            if (!u.isEmpty() && !u.startsWith("https://")) { Toast.makeText(this, "O endereço precisa começar com https://", Toast.LENGTH_LONG).show(); return; }
            prefs().edit().putString("url", u).apply(); File raiz = new File(getNoBackupFilesDir(), "modelos"); atu = new Atualizador(raiz, u); vigiar();
        }).show();
    }
    void linha(String s) { runOnUiThread(() -> linhaModelo.setText(s)); }

    @Override protected void onStart() { super.onStart(); vigiar(); }
    void vigiar() { if (vigia != null) vigia.cancel(false); if (!endereco().isEmpty()) vigia = rede.scheduleWithFixedDelay(this::verificar, 1000, INTERVALO, TimeUnit.MILLISECONDS); }
    @Override protected void onStop() { if (vigia != null) vigia.cancel(false); super.onStop(); }

    /** A cada abertura e a cada 5 min com o app aberto. Sem internet, só não atualiza. */
    void verificar() {
        try {
            if (pasta == null && grande == null) fila.submit(() -> { carregar(); return null; }).get();
            try { oferecerGrande(); } catch (Exception ignored) { }
            if (grande != null) return;
            org.json.JSONObject m = atu.procurar(versao);
            if (m == null || m.getInt("versao") == prefs().getInt("ruim", 0)) return;
            android.net.ConnectivityManager cm = getSystemService(android.net.ConnectivityManager.class);
            if (cm.isActiveNetworkMetered()) {   // dados móveis: pergunta antes de gastar
                long mb = Math.max(1, Atualizador.tamanho(m, pasta) >> 20);
                runOnUiThread(() -> { pendente = m; linhaModelo.setText("Tem modelo novo. Toque para baixar (" + mb + " MB de dados móveis)"); linhaModelo.setTextColor(COR); });
            } else instalar(m);
        } catch (Exception ignored) { }
    }
    void instalar(org.json.JSONObject m) {
        runOnUiThread(() -> { pendente = null; linhaModelo.setTextColor(FRACO); });
        try {
            int v = m.getInt("versao"); if (v <= versao) return; int[] ult = {-1};
            File f = atu.baixar(m, pasta, (a, t) -> { int k = (int) (100 * a / Math.max(1, t)); if (k != ult[0]) { ult[0] = k; linha("Baixando modelo novo: " + k + "%"); } });
            fila.submit(() -> { try { usar(v, f); } catch (Exception e) { rejeitar(v); throw e; } return null; }).get();
            linha("Atualizada agora para o modelo " + v);
        } catch (Exception e) { linha("Modelo " + versao + " (não consegui atualizar; tento de novo depois)"); }
    }

    void gerar() {
        if (ocupado) { parar = true; botao.setText("Parando…"); return; }
        if (grande != null) { gerarGrande(); return; }
        Pedido p = new Pedido(campo.getText().toString(), vocab);
        if (p.suj == null) { status.setText("Isso eu ainda não aprendi. Escolha um dos temas acima: animais, flor ou paisagens."); return; }
        if (sujAtual != p.suj) atributos(p.suj);
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0); campo.clearFocus();
        ocupado = true; parar = false; botao.setEnabled(false); botao.setText("Criando…"); botao.setAlpha(.6f); titulo = p.resumo();
        final int passos = 20; barra.setMax(QTD * passos); barra.setProgress(0); barra.setVisibility(View.VISIBLE); status.setText("Criando: " + titulo);
        for (int i = 0; i < QTD; i++) { imagem[i] = null; quadro[i].setImageDrawable(null); }
        fila.execute(() -> {
            try {
                carregar(); long t0 = SystemClock.elapsedRealtime(); Random r = new Random();
                for (int i = 0; i < QTD && !fechando; i++) {
                    final int n = i; int[] px = motor.gerar(p.suj.id, p.atr == null ? 0 : p.atr.id, r.nextLong(), passos, 3f, (k, t) -> runOnUiThread(() -> barra.setProgress(n * passos + k)));
                    Bitmap g = Bitmap.createScaledBitmap(Bitmap.createBitmap(px, 128, 128, Bitmap.Config.ARGB_8888), 512, 512, true);
                    runOnUiThread(() -> { imagem[n] = g; quadro[n].setImageBitmap(g); });
                }
                String fim = String.format(Locale.getDefault(), "Pronto em %.1f s: %s. Toque numa imagem para salvar. %s", (SystemClock.elapsedRealtime() - t0) / 1000f, titulo, p.aviso);
                runOnUiThread(() -> { status.setText(fim); livre(); });
            } catch (Throwable e) { falha(e); }
        });
    }
    volatile boolean parar;
    void gerarGrande() {
        String pt = campo.getText().toString().trim(); if (pt.isEmpty()) { status.setText("Escreva o que você quer ver."); return; }
        if (Filtro.bloqueia(pt)) { status.setText("Esse tipo de imagem eu não faço. Tente outra ideia."); return; }
        ((InputMethodManager) getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(campo.getWindowToken(), 0); campo.clearFocus();
        ocupado = true; parar = false; botao.setText("Parar"); titulo = pt; barra.setIndeterminate(true); barra.setVisibility(View.VISIBLE); status.setText("Entendendo o pedido…");
        for (int i = 0; i < QTD; i++) { imagem[i] = null; quadro[i].setImageDrawable(null); }
        fila.execute(() -> {
            try {
                long t0 = SystemClock.elapsedRealtime(); String en = grande.traduzir(pt); if (en.isEmpty()) en = pt;
                if (Filtro.bloqueia(en)) { runOnUiThread(() -> { status.setText("Esse tipo de imagem eu não faço. Tente outra ideia."); livre(); }); return; }
                float[] e = grande.entender(en); Random r = new Random(); int feitas = 0;
                for (int i = 0; i < QTD && !fechando && !parar; i++) {
                    final int n = i; runOnUiThread(() -> status.setText("Criando a imagem " + (n + 1) + " de " + QTD + "…"));
                    int[] px = grande.gerar(e, r.nextLong()); Bitmap g = Bitmap.createBitmap(px, Motor2.LADO, Motor2.LADO, Bitmap.Config.ARGB_8888); feitas++;
                    runOnUiThread(() -> { imagem[n] = g; quadro[n].setImageBitmap(g); });
                }
                String fim = String.format(Locale.getDefault(), "%d prontas em %.0f s. Toque numa imagem para ver grande ou salvar.", feitas, (SystemClock.elapsedRealtime() - t0) / 1000f);
                runOnUiThread(() -> { status.setText(fim); livre(); });
            } catch (Throwable x) { falha(x instanceof OutOfMemoryError ? new Exception("faltou memória no celular. Feche outros apps e tente de novo") : x); }
        });
    }
    void livre() { ocupado = false; barra.setIndeterminate(false); botao.setEnabled(true); botao.setAlpha(1f); botao.setText("Criar 4 imagens"); barra.setVisibility(View.INVISIBLE); }
    void falha(Throwable e) { runOnUiThread(() -> { status.setText("Não deu certo: " + e.getMessage()); livre(); }); }

    void opcoes(int n, View v) {
        if (imagem[n] == null) return;
        PopupMenu m = new PopupMenu(this, v); m.getMenu().add(0, 3, 0, "Ver grande"); m.getMenu().add(0, 1, 0, "Salvar na galeria"); m.getMenu().add(0, 2, 1, "Compartilhar");
        m.setOnMenuItemClickListener(i -> {
            if (i.getItemId() == 3) {
                ImageView g = new ImageView(this); g.setImageBitmap(imagem[n]); g.setAdjustViewBounds(true); g.setContentDescription("Imagem " + (n + 1)); g.setBackgroundColor(FUNDO);
                android.app.Dialog d = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar); d.setContentView(g); g.setOnClickListener(x -> d.dismiss()); d.show(); return true;
            }
            try {
                Uri u = salvar(imagem[n]);
                if (i.getItemId() == 1) Toast.makeText(this, "Salva em Imagens/Teamima", Toast.LENGTH_SHORT).show();
                else startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartilhar"));
            } catch (Exception e) { Toast.makeText(this, "Não consegui salvar: " + e.getMessage(), Toast.LENGTH_LONG).show(); }
            return true;
        }); m.show();
    }
    Uri salvar(Bitmap b) throws IOException {
        ContentValues c = new ContentValues(); c.put(MediaStore.Images.Media.DISPLAY_NAME, "teamima-" + System.currentTimeMillis() + ".png");
        c.put(MediaStore.Images.Media.MIME_TYPE, "image/png"); c.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Teamima");
        Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c); if (u == null) throw new IOException("galeria indisponível");
        try (OutputStream o = getContentResolver().openOutputStream(u)) { b.compress(Bitmap.CompressFormat.PNG, 100, o); } return u;
    }
    @Override protected void onDestroy() {
        fechando = true; fila.execute(() -> { try { if (motor != null) motor.close(); if (grande != null) grande.close(); } catch (Exception ignored) { } }); fila.shutdown(); rede.shutdownNow(); super.onDestroy();
    }
}
