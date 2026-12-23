package br.teamima;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Base64;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.io.*;
import java.net.*;

/** Tela inicial: abre a Teamima que roda no servidor. O endereço vem de servidor.json, então pode mudar sem trocar o app. */
public class SiteActivity extends Activity {
    static final int FUNDO = 0xFF0C2A38;
    WebView web; LinearLayout falha; TextView motivo; ProgressBar roda; String base; boolean deuErro;

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    SharedPreferences prefs() { return getSharedPreferences("teamima", MODE_PRIVATE); }

    @SuppressLint("SetJavaScriptEnabled") @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout raiz = new FrameLayout(this); raiz.setBackgroundColor(FUNDO);
        raiz.setOnApplyWindowInsetsListener((v, i) -> {
            int baixo = i.getSystemWindowInsetBottom(); v.setPadding(i.getSystemWindowInsetLeft(), i.getSystemWindowInsetTop(), i.getSystemWindowInsetRight(), baixo); return i.consumeSystemWindowInsets();
        });
        web = new WebView(this); web.setBackgroundColor(FUNDO); raiz.addView(web, new FrameLayout.LayoutParams(-1, -1));
        WebSettings s = web.getSettings(); s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setTextZoom(100);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER); web.addJavascriptInterface(new Ponte(), "TeamimaApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return base == null || !r.getUrl().toString().startsWith(base + "/"); }   // só o site da Teamima
            @Override public void onReceivedError(WebView v, WebResourceRequest r, WebResourceError e) { if (r.isForMainFrame()) erro("Não consegui falar com a Teamima. Ela pode estar desligada ou você está sem internet."); }
            @Override public void onReceivedHttpError(WebView v, WebResourceRequest r, WebResourceResponse e) { if (r.isForMainFrame()) erro("A Teamima está fora do ar agora."); }
            @Override public void onPageFinished(WebView v, String u) { roda.setVisibility(View.GONE); if (!deuErro) { web.setVisibility(View.VISIBLE); falha.setVisibility(View.GONE); } }
            @Override public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
        });
        roda = new ProgressBar(this); raiz.addView(roda, new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.CENTER));
        falha = new LinearLayout(this); falha.setOrientation(LinearLayout.VERTICAL); falha.setGravity(Gravity.CENTER); falha.setPadding(dp(28), 0, dp(28), 0); falha.setVisibility(View.GONE);
        motivo = new TextView(this); motivo.setTextColor(0xFFF4FBFC); motivo.setTextSize(18); motivo.setGravity(Gravity.CENTER); motivo.setPadding(0, 0, 0, dp(20)); falha.addView(motivo);
        botao("Tentar de novo", 0xFFFFA463, 0xFF08222E, v -> abrir()); botao("Criar sem internet", 0xFF1B4354, 0xFFF4FBFC, v -> startActivity(new Intent(this, MainActivity.class)));
        raiz.addView(falha, new FrameLayout.LayoutParams(-1, -1)); setContentView(raiz); abrir();
    }
    void botao(String t, int cor, int letra, View.OnClickListener c) {
        Button x = new Button(this); x.setText(t); x.setAllCaps(false); x.setTextSize(17); x.setTextColor(letra); x.setTypeface(Typeface.DEFAULT_BOLD); x.setStateListAnimator(null);
        GradientDrawable g = new GradientDrawable(); g.setColor(cor); g.setCornerRadius(dp(27)); x.setBackground(g); x.setOnClickListener(c);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(54)); p.topMargin = dp(10); falha.addView(x, p);
    }
    void erro(String m) { deuErro = true; web.setVisibility(View.INVISIBLE); roda.setVisibility(View.GONE); motivo.setText(m); falha.setVisibility(View.VISIBLE); }

    static String valido(String u) {
        try { URI x = new URI(u); return "https".equals(x.getScheme()) && x.getHost() != null && x.getHost().endsWith(".ts.net") && x.getUserInfo() == null ? "https://" + x.getHost() + (x.getPort() > 0 ? ":" + x.getPort() : "") : null; } catch (Exception e) { return null; }
    }
    void abrir() {
        deuErro = false; falha.setVisibility(View.GONE); roda.setVisibility(View.VISIBLE);
        new Thread(() -> {
            String u = null; HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(BuildConfig.SERVIDOR_URL).openConnection(); c.setConnectTimeout(8000); c.setReadTimeout(8000); c.setUseCaches(false);
                if (c.getResponseCode() == 200) try (InputStream i = c.getInputStream()) { u = valido(Atualizador.ler(i).optString("url")); }
            } catch (Exception ignored) { } finally { if (c != null) c.disconnect(); }
            if (u != null) prefs().edit().putString("servidor", u).apply(); else u = valido(prefs().getString("servidor", ""));
            final String f = u; runOnUiThread(() -> { if (isDestroyed()) return; if (f == null) erro("Não achei o endereço da Teamima. Confira a internet e tente de novo."); else { base = f; web.loadUrl(f + "/"); } });
        }).start();
    }
    class Ponte {
        @JavascriptInterface public void salvar(String b64) { fazer(b64, false); }
        @JavascriptInterface public void compartilhar(String b64) { fazer(b64, true); }
        void fazer(String b64, boolean mandar) {
            try {
                if (b64 == null || b64.length() > 8 << 20) return; byte[] d = Base64.decode(b64, Base64.DEFAULT);
                ContentValues c = new ContentValues(); c.put(MediaStore.Images.Media.DISPLAY_NAME, "teamima-" + System.currentTimeMillis() + ".jpg");
                c.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg"); c.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Teamima");
                Uri u = getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, c); if (u == null) throw new IOException("galeria indisponível");
                try (OutputStream o = getContentResolver().openOutputStream(u)) { o.write(d); }
                runOnUiThread(() -> {
                    if (mandar) startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Compartilhar"));
                    else Toast.makeText(SiteActivity.this, "Salva em Imagens/Teamima", Toast.LENGTH_SHORT).show();
                });
            } catch (Exception e) { runOnUiThread(() -> Toast.makeText(SiteActivity.this, "Não consegui salvar: " + e.getMessage(), Toast.LENGTH_LONG).show()); }
        }
    }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
