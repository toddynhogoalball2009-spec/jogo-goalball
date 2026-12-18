package br.kaua.goalball;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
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

/**
 * Jogo de Goalball — aplicativo que abre o site atualizado do jogo por dentro.
 *
 * Assim, toda atualização publicada no site aparece no aplicativo sozinha,
 * sem precisar gerar um APK novo a cada vez. O mecanismo de atualização do
 * próprio aplicativo continua existindo (update.json) para o caso de um dia
 * ser necessário trocar o aplicativo em si.
 */
public class MainActivity extends Activity {

    /** Site publicado do jogo (GitHub Pages do repositório oficial). */
    private static final String URL_DO_JOGO =
            "https://toddynhogoalball2009-spec.github.io/jogo-goalball/";

    /** Arquivo que avisa se existe uma versão nova do aplicativo. */
    private static final String URL_UPDATE_JSON =
            "https://raw.githubusercontent.com/toddynhogoalball2009-spec/jogo-goalball/main/update.json";

    private WebView webView;
    private LinearLayout telaDeErro;
    private boolean paginaCarregou = false;
    private boolean verificouAtualizacao = false;
    private PermissionRequest pedidoMicrofone = null;
    private static final int PEDIDO_MICROFONE = 41;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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

    private void configurarWebView() {
        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);          // localStorage: carreira, desafio, configurações
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false); // sons do jogo sem travar
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(PermissionRequest request) {
                // Chat de voz do jogo: libera só o microfone, só para o site do jogo.
                String origem = request.getOrigin() == null ? "" : request.getOrigin().toString();
                boolean audio = false;
                for (String r : request.getResources()) {
                    if (PermissionRequest.RESOURCE_AUDIO_CAPTURE.equals(r)) audio = true;
                }
                if (!audio || !origem.contains("toddynhogoalball2009-spec.github.io")) {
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
                // O jogo mora no GitHub Pages: continua dentro do aplicativo.
                if (host.endsWith("github.io")) {
                    return false;
                }
                // Links externos (YouTube, etc.) abrem no aplicativo certo, fora do jogo.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, uri));
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this,
                            "Não consegui abrir esse link.", Toast.LENGTH_LONG).show();
                }
                return true;
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                paginaCarregou = true;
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

    // ------------------------------------------------------------------
    // Atualização do próprio aplicativo (mesmo fluxo de sempre):
    // lê o update.json, compara a versão e, se houver uma maior,
    // oferece baixar e instalar por dentro do jogo.
    // ------------------------------------------------------------------

    private void verificarAtualizacaoDoAplicativo() {
        new Thread(() -> {
            try {
                String json = baixarTexto(URL_UPDATE_JSON);
                JSONObject obj = new JSONObject(json);
                int versaoNova = obj.optInt("versionCode", 0);
                String nomeNovo = obj.optString("versionName", "");
                String apkUrl = obj.optString("apkUrl", "");
                int versaoAtual = versaoInstalada();
                if (versaoNova > versaoAtual && !apkUrl.isEmpty()) {
                    runOnUiThread(() -> oferecerAtualizacao(nomeNovo, apkUrl));
                }
            } catch (Exception ignored) {
                // Sem internet ou arquivo indisponível: o jogo continua normal.
            }
        }).start();
    }

    private int versaoInstalada() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                return (int) getPackageManager()
                        .getPackageInfo(getPackageName(), 0).getLongVersionCode();
            }
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (PackageManager.NameNotFoundException e) {
            return 0;
        }
    }

    private void oferecerAtualizacao(String nomeNovo, String apkUrl) {
        String rotulo = nomeNovo.isEmpty() ? "nova" : nomeNovo;
        new AlertDialog.Builder(this)
                .setTitle("Atualização disponível")
                .setMessage("Tem uma atualização do jogo. Quer atualizar agora?")
                .setPositiveButton("Atualizar",
                        (d, w) -> baixarEInstalar(apkUrl))
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void baixarEInstalar(String apkUrl) {
        Toast.makeText(this, "Baixando a atualização...", Toast.LENGTH_LONG).show();
        new Thread(() -> {
            try {
                File pasta = new File(getCacheDir(), "atualizacoes");
                if (!pasta.exists()) pasta.mkdirs();
                File arquivo = new File(pasta, "jogo-de-goalball.apk");

                HttpURLConnection conn =
                        (HttpURLConnection) new URL(apkUrl).openConnection();
                conn.setInstanceFollowRedirects(true);
                conn.setConnectTimeout(30000);
                conn.setReadTimeout(120000);
                try (InputStream in = conn.getInputStream();
                     FileOutputStream out = new FileOutputStream(arquivo)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) != -1) {
                        out.write(buf, 0, n);
                    }
                }

                // Confere se o arquivo baixado é mesmo uma versão mais nova.
                android.content.pm.PackageInfo info = getPackageManager()
                        .getPackageArchiveInfo(arquivo.getAbsolutePath(), 0);
                int versaoBaixada = 0;
                if (info != null) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        versaoBaixada = (int) info.getLongVersionCode();
                    } else {
                        versaoBaixada = info.versionCode;
                    }
                }
                if (info == null || !getPackageName().equals(info.packageName)
                        || versaoBaixada <= versaoInstalada()) {
                    runOnUiThread(() -> new AlertDialog.Builder(this)
                            .setTitle("Não consegui atualizar")
                            .setMessage("O arquivo que baixou não serve para atualizar. "
                                    + "Tente de novo com internet boa.")
                            .setPositiveButton("Entendi", null)
                            .show());
                    return;
                }

                runOnUiThread(() -> instalar(arquivo));
            } catch (Exception e) {
                runOnUiThread(() -> new AlertDialog.Builder(this)
                        .setTitle("Não consegui atualizar")
                        .setMessage("Não consegui baixar a atualização. "
                                + "Confira a internet e tente de novo.")
                        .setPositiveButton("Entendi", null)
                        .show());
            }
        }).start();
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
