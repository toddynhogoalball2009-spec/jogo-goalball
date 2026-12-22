package br.kaua.goalball;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Queue;

/**
 * Jogo de Goalball — aplicativo que abre o site atualizado do jogo por dentro.
 *
 * Correção do narradorzinho (22/12/2026): o WebView do Android não tem a
 * voz do navegador (speechSynthesis), então na partida o narrador do site
 * ficava mudo e aparecia "Narrador não disponível neste aparelho".
 * Agora o aplicativo injeta essa voz ligando o site na voz do próprio
 * celular (TextToSpeech do Android). Nos menus nada muda: o site só pede
 * voz na partida, e quem fala nos menus continua sendo o TalkBack.
 */
public class MainActivity extends Activity implements TextToSpeech.OnInitListener {

    private static final String URL_DO_JOGO =
            "https://toddynhogoalball2009-spec.github.io/jogo-goalball/";
    private static final String HOST_DO_JOGO =
            "toddynhogoalball2009-spec.github.io";
    private static final String URL_UPDATE_JSON =
            "https://raw.githubusercontent.com/toddynhogoalball2009-spec/jogo-goalball/main/update.json";
    private static final int PEDIDO_MICROFONE = 41;

    private WebView webView;
    private LinearLayout telaDeErro;
    private boolean verificouAtualizacao = false;
    private PermissionRequest pedidoMicrofone = null;

    // Voz do celular para o narradorzinho do site.
    private TextToSpeech tts;
    private boolean ttsPronto = false;
    private boolean ttsFalhou = false;
    private final Queue<String[]> falasEsperando = new ArrayDeque<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        try {
            tts = new TextToSpeech(this, this);
        } catch (Exception e) {
            tts = null;
            ttsFalhou = true;
        }

        FrameLayout raiz = new FrameLayout(this);
        raiz.setBackgroundColor(Color.parseColor("#0b3d2e"));

        webView = new WebView(this);
        webView.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        webView.setContentDescription("Jogo de Goalball");
        configurarWebView();
        raiz.addView(webView);

        telaDeErro = criarTelaDeErro();
        telaDeErro.setVisibility(View.GONE);
        raiz.addView(telaDeErro);

        setContentView(raiz);

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
        } else {
            webView.loadUrl(URL_DO_JOGO);
        }
    }

    // ------------------------------------------------------------------
    // Voz do narradorzinho: ponte entre o site e a voz do celular.
    // O site chama speechSynthesis.speak(fala); aqui a fala sai pela
    // voz do Android e o site recebe onstart/onend/onerror de volta,
    // do mesmo jeito que receberia no navegador.
    // ------------------------------------------------------------------

    @Override
    public void onInit(int status) {
        if (status == TextToSpeech.SUCCESS && tts != null) {
            int r = tts.setLanguage(new Locale("pt", "BR"));
            if (r == TextToSpeech.LANG_MISSING_DATA
                    || r == TextToSpeech.LANG_NOT_SUPPORTED) {
                tts.setLanguage(Locale.getDefault());
            }
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override
                public void onStart(String id) {
                    avisarSite(id, "start", "");
                }

                @Override
                public void onDone(String id) {
                    avisarSite(id, "end", "");
                }

                @Override
                public void onError(String id) {
                    avisarSite(id, "error", "synthesis-failed");
                }

                @Override
                public void onError(String id, int codigo) {
                    avisarSite(id, "error",
                            codigo == TextToSpeech.ERROR_INVALID_REQUEST
                                    ? "invalid-argument" : "synthesis-failed");
                }

                @Override
                public void onStop(String id, boolean interrompida) {
                    avisarSite(id, "error", "interrupted");
                }
            });
            ttsPronto = true;
            String[] fala;
            while ((fala = falasEsperando.poll()) != null) {
                falarAgora(fala[0], fala[1],
                        Float.parseFloat(fala[2]), Float.parseFloat(fala[3]));
            }
        } else {
            ttsFalhou = true;
            String[] fala;
            while ((fala = falasEsperando.poll()) != null) {
                avisarSite(fala[0], "error", "synthesis-unavailable");
            }
        }
    }

    private void avisarSite(String id, String evento, String erro) {
        if (webView == null || id == null) return;
        String js = "window.__narradorEvento&&window.__narradorEvento("
                + JSONObject.quote(id) + "," + JSONObject.quote(evento)
                + "," + JSONObject.quote(erro) + ")";
        runOnUiThread(() -> {
            if (webView != null) webView.evaluateJavascript(js, null);
        });
    }

    private void falarAgora(String id, String texto, float velocidade, float volume) {
        if (tts == null || !ttsPronto) {
            avisarSite(id, "error", "synthesis-unavailable");
            return;
        }
        try {
            tts.setSpeechRate(Math.max(0.5f, Math.min(2.0f, velocidade)));
            Bundle params = new Bundle();
            params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,
                    Math.max(0f, Math.min(1f, volume)));
            int r = tts.speak(texto, TextToSpeech.QUEUE_FLUSH, params, id);
            if (r == TextToSpeech.ERROR) {
                avisarSite(id, "error", "synthesis-failed");
            }
        } catch (Exception e) {
            avisarSite(id, "error", "synthesis-failed");
        }
    }

    /** Objeto que o site enxerga como window.NarradorDoCelular. */
    public class PonteDoNarrador {
        @JavascriptInterface
        public void falar(String id, String texto, double velocidade, double volume) {
            runOnUiThread(() -> {
                if (ttsFalhou) {
                    avisarSite(id, "error", "synthesis-unavailable");
                } else if (!ttsPronto) {
                    falasEsperando.add(new String[]{id, texto,
                            String.valueOf(velocidade), String.valueOf(volume)});
                } else {
                    falarAgora(id, texto, (float) velocidade, (float) volume);
                }
            });
        }

        @JavascriptInterface
        public void cancelar() {
            runOnUiThread(() -> {
                falasEsperando.clear();
                try {
                    if (tts != null) tts.stop();
                } catch (Exception ignored) {
                }
            });
        }

        @JavascriptInterface
        public boolean falando() {
            try {
                return tts != null && tts.isSpeaking();
            } catch (Exception e) {
                return false;
            }
        }
    }

    /**
     * Voz do navegador que o WebView não tem, ligada na voz do celular.
     * Só entra se o aparelho ainda não tiver speechSynthesis de verdade.
     */
    private static final String VOZ_DO_NAVEGADOR =
            "(function(){"
            + "if(window.__narradorDoCelular)return;"
            + "window.__narradorDoCelular=true;"
            + "var falas={},seq=0,atual=null;"
            + "window.__narradorEvento=function(id,ev,erro){"
            + "var u=falas[id];if(!u)return;"
            + "if(ev==='start'){if(u.onstart)try{u.onstart({})}catch(e){}return;}"
            + "delete falas[id];if(atual===id)atual=null;"
            + "if(ev==='end'){if(u.onend)try{u.onend({})}catch(e){}}"
            + "else if(u.onerror)try{u.onerror({error:erro||'synthesis-failed'})}catch(e){}"
            + "};"
            + "function Fala(texto){this.text=String(texto==null?'':texto);"
            + "this.lang='pt-BR';this.voice=null;this.rate=1;this.pitch=1;"
            + "this.volume=1;this.onstart=null;this.onend=null;this.onerror=null;}"
            + "if(!window.SpeechSynthesisUtterance)window.SpeechSynthesisUtterance=Fala;"
            + "if(!('speechSynthesis' in window)||!window.speechSynthesis"
            + "||typeof window.speechSynthesis.speak!=='function'){"
            + "window.speechSynthesis={"
            + "get speaking(){return atual!==null;},"
            + "get pending(){return Object.keys(falas).length>1;},"
            + "paused:false,onvoiceschanged:null,"
            + "getVoices:function(){return[{name:'Voz do celular',lang:'pt-BR',"
            + "localService:true,default:true,voiceURI:'celular'}];},"
            + "speak:function(u){var id='fala'+(++seq);falas[id]=u;atual=id;"
            + "try{window.NarradorDoCelular.falar(id,u.text||'',"
            + "u.rate||1,(u.volume==null?1:u.volume));}"
            + "catch(e){window.__narradorEvento(id,'error','synthesis-unavailable');}},"
            + "cancel:function(){var ids=Object.keys(falas);"
            + "try{window.NarradorDoCelular.cancelar();}catch(e){}"
            + "ids.forEach(function(id){window.__narradorEvento(id,'error','canceled');});},"
            + "pause:function(){},resume:function(){}"
            + "};}"
            + "})();";

    private void ligarVozDoNarrador() {
        if (webView != null) {
            webView.evaluateJavascript(VOZ_DO_NAVEGADOR, null);
        }
    }

    // ------------------------------------------------------------------
    // Tela do jogo (site por dentro)
    // ------------------------------------------------------------------

    private void configurarWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        webView.addJavascriptInterface(new PonteDoNarrador(), "NarradorDoCelular");

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                // Chat de voz do jogo: libera só o microfone, só para o site do jogo.
                String origem = request.getOrigin() == null
                        ? "" : request.getOrigin().toString();
                boolean audio = false;
                for (String r : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) audio = true;
                }
                if (!audio || !origem.contains(HOST_DO_JOGO)) {
                    request.deny();
                    return;
                }
                if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)
                        == PackageManager.PERMISSION_GRANTED) {
                    request.grant(new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
                } else {
                    pedidoMicrofone = request;
                    requestPermissions(
                            new String[]{android.Manifest.permission.RECORD_AUDIO},
                            PEDIDO_MICROFONE);
                }
            }
        });
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost() == null ? "" : uri.getHost();
                if (HOST_DO_JOGO.equals(host)) {
                    return false;
                }
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                            "Não consegui abrir esse link.", Toast.LENGTH_LONG).show();
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                ligarVozDoNarrador();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                ligarVozDoNarrador();
                telaDeErro.setVisibility(View.GONE);
                webView.setVisibility(View.VISIBLE);
                if (!verificouAtualizacao) {
                    verificouAtualizacao = true;
                    verificarAtualizacaoDoAplicativo();
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        WebResourceError error) {
                if (request.isForMainFrame()) {
                    mostrarErroDeRede();
                }
            }
        });
    }

    private LinearLayout criarTelaDeErro() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setGravity(Gravity.CENTER);
        layout.setBackgroundColor(Color.parseColor("#0b3d2e"));
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        layout.setPadding(pad, pad, pad, pad);
        layout.setLayoutParams(new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        TextView titulo = new TextView(this);
        titulo.setText("Sem conexão com a internet");
        titulo.setTextColor(Color.WHITE);
        titulo.setTextSize(24);
        titulo.setGravity(Gravity.CENTER);
        layout.addView(titulo);

        TextView texto = new TextView(this);
        texto.setText("Não consegui carregar o Jogo de Goalball. "
                + "Confira se a internet está ligada e toque em tentar de novo.");
        texto.setTextColor(Color.WHITE);
        texto.setTextSize(18);
        texto.setGravity(Gravity.CENTER);
        texto.setPadding(0, pad / 2, 0, pad);
        layout.addView(texto);

        Button tentar = new Button(this);
        tentar.setText("Tentar de novo");
        tentar.setTextSize(20);
        tentar.setContentDescription("Tentar de novo carregar o jogo");
        tentar.setOnClickListener(v -> {
            telaDeErro.setVisibility(View.GONE);
            webView.setVisibility(View.VISIBLE);
            webView.loadUrl(URL_DO_JOGO);
        });
        layout.addView(tentar);
        return layout;
    }

    private void mostrarErroDeRede() {
        runOnUiThread(() -> {
            webView.setVisibility(View.GONE);
            telaDeErro.setVisibility(View.VISIBLE);
            telaDeErro.requestFocus();
            telaDeErro.announceForAccessibility(
                    "Sem conexão com a internet. Toque em tentar de novo.");
        });
    }

    @Override
    public void onRequestPermissionsResult(int codigo, String[] permissoes,
                                           int[] resultados) {
        super.onRequestPermissionsResult(codigo, permissoes, resultados);
        if (codigo == PEDIDO_MICROFONE && pedidoMicrofone != null) {
            if (resultados.length > 0
                    && resultados[0] == PackageManager.PERMISSION_GRANTED) {
                pedidoMicrofone.grant(
                        new String[]{PermissionRequest.RESOURCE_AUDIO_CAPTURE});
            } else {
                pedidoMicrofone.deny();
            }
            pedidoMicrofone = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        if (webView != null) webView.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (webView != null) webView.onResume();
    }

    @Override
    protected void onDestroy() {
        try {
            if (tts != null) {
                tts.stop();
                tts.shutdown();
            }
        } catch (Exception ignored) {
        }
        super.onDestroy();
    }

    // ------------------------------------------------------------------
    // Atualização do próprio aplicativo: lê o update.json, compara a
    // versão e, se houver uma maior, oferece baixar e instalar por
    // dentro do jogo, falando a porcentagem do download.
    // ------------------------------------------------------------------

    private void verificarAtualizacaoDoAplicativo() {
        new Thread(() -> {
            try {
                String json = baixarTexto(URL_UPDATE_JSON);
                JSONObject obj = new JSONObject(json);
                int versaoNova = obj.optInt("versionCode", 0);
                String apkUrl = obj.optString("apkUrl", "");
                if (versaoNova > versaoInstalada() && !apkUrl.isEmpty()) {
                    runOnUiThread(() -> oferecerAtualizacao(apkUrl));
                }
            } catch (Exception ignored) {
                // Sem internet ou arquivo indisponível: o jogo continua normal.
            }
        }).start();
    }

    private int versaoInstalada() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? (int) info.getLongVersionCode() : info.versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    private void oferecerAtualizacao(String apkUrl) {
        new AlertDialog.Builder(this)
                .setTitle("Atualização disponível")
                .setMessage("Tem uma atualização do jogo, versão dois mil e vinte e sete. "
                        + "Quer atualizar agora?")
                .setPositiveButton("Atualizar", (d, w) -> baixarEInstalar(apkUrl))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void baixarEInstalar(String apkUrl) {
        TextView progresso = new TextView(this);
        progresso.setText("Baixando a atualização: 0 por cento.");
        progresso.setTextSize(18);
        int pad = (int) (24 * getResources().getDisplayMetrics().density);
        progresso.setPadding(pad, pad, pad, pad);
        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle("Atualização disponível")
                .setView(progresso)
                .setCancelable(false)
                .create();
        dialogo.show();
        anunciar("Baixando a atualização. Zero por cento.");

        new Thread(() -> {
            try {
                File pasta = new File(getCacheDir(), "update");
                if (!pasta.exists()) pasta.mkdirs();
                File arquivo = new File(pasta, "jogo-de-goalball.apk");

                HttpURLConnection conn =
                        (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(120000);
                long total = conn.getContentLengthLong();
                long baixado = 0;
                int ultimoAnuncio = 0;
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(arquivo)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                        baixado += n;
                        if (total > 0) {
                            int pct = (int) (baixado * 100 / total);
                            if (pct >= ultimoAnuncio + 10) {
                                ultimoAnuncio = pct;
                                final int p = pct;
                                runOnUiThread(() -> {
                                    progresso.setText("Baixando a atualização: "
                                            + p + " por cento.");
                                    progresso.announceForAccessibility(
                                            "Baixando a atualização: " + p + " por cento.");
                                });
                            }
                        }
                    }
                }

                PackageInfo info = getPackageManager()
                        .getPackageArchiveInfo(arquivo.getAbsolutePath(), 0);
                int versaoBaixada = 0;
                if (info != null) {
                    versaoBaixada = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                            ? (int) info.getLongVersionCode() : info.versionCode;
                }
                if (info == null || !getPackageName().equals(info.packageName)
                        || versaoBaixada <= versaoInstalada()) {
                    runOnUiThread(() -> {
                        dialogo.dismiss();
                        anunciar("Não consegui atualizar.");
                        new AlertDialog.Builder(this)
                                .setTitle("Não consegui atualizar")
                                .setMessage("O arquivo que baixou não serve para atualizar. "
                                        + "Tente de novo com internet boa.")
                                .setPositiveButton("Entendi", null)
                                .show();
                    });
                    return;
                }

                runOnUiThread(() -> {
                    progresso.setText("Cem por cento. Instalando a atualização.");
                    anunciar("Cem por cento. Instalando a atualização.");
                    dialogo.dismiss();
                    instalar(arquivo);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    dialogo.dismiss();
                    anunciar("Não consegui baixar a atualização.");
                    new AlertDialog.Builder(this)
                            .setTitle("Não consegui atualizar")
                            .setMessage("Não consegui baixar a atualização. "
                                    + "Confira a internet e tente de novo.")
                            .setPositiveButton("Entendi", null)
                            .show();
                });
            }
        }).start();
    }

    private void anunciar(String texto) {
        try {
            if (tts != null && ttsPronto) {
                tts.speak(texto, TextToSpeech.QUEUE_FLUSH, null, "atualizacao");
            }
        } catch (Exception ignored) {
        }
    }

    private void instalar(File arquivo) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setTitle("Permitir instalação")
                    .setMessage("Para atualizar por dentro do jogo, permita que o "
                            + "Jogo de Goalball instale atualizações. "
                            + "Vou abrir a tela de permissão.")
                    .setPositiveButton("Abrir permissão", (d, w) -> {
                        Intent i = new Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    })
                    .setNegativeButton("Depois", null)
                    .show();
            return;
        }
        Uri uri = Uri.parse(
                "content://br.kaua.goalball.fileprovider/jogo-de-goalball.apk");
        Intent intent = new Intent(Intent.ACTION_VIEW);
        intent.setDataAndType(uri, "application/vnd.android.package-archive");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
    }

    private String baixarTexto(String url) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(
                conn.getInputStream(), StandardCharsets.UTF_8))) {
            String linha;
            while ((linha = r.readLine()) != null) {
                sb.append(linha);
            }
        }
        return sb.toString();
    }
}
