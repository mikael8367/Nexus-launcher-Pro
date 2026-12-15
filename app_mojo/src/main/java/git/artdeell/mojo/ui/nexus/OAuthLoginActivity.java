package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Message;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;

import git.artdeell.mojo.R;
import git.artdeell.mojo.utils.LocaleUtils;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.listener.LoginListener;

/**
 * Tela cheia (não-imersiva) de login OAuth para Microsoft e Ely.by.
 *
 * Antes era um WebView dentro de AlertDialog sobre a NexusActivity imersiva, o que
 * fazia o teclado virtual não aparecer nos campos da página (a janela do diálogo
 * herdava flags de tela cheia da activity e nós forçávamos showSoftInput). Tela
 * própria com adjustResize e barras visíveis: o WebView abre o teclado sozinho ao
 * tocar no campo.
 */
public final class OAuthLoginActivity extends AppCompatActivity {

    @Override
    protected void attachBaseContext(android.content.Context newBase) {
        super.attachBaseContext(LocaleUtils.setLocale(newBase));
    }

    private static final String TAG = "OAuthLogin";

    private static final String MS_REDIRECT = "https://login.live.com/oauth20_desktop.srf";
    private static final String MS_AUTH_URL = "https://login.live.com/oauth20_authorize.srf?client_id=00000000402b5328"
            + "&response_type=code&redirect_uri=" + Uri.encode(MS_REDIRECT)
            + "&scope=" + Uri.encode("service::user.auth.xboxlive.com::MBI_SSL");

    private static final String ELY_REDIRECT = "internalredirect://complete";
    private static final String ELY_AUTH_URL = "https://account.ely.by/oauth2/v1?client_id=mojolauncher2"
            + "&redirect_uri=" + Uri.encode(ELY_REDIRECT)
            + "&response_type=code&scope=account_info";

    private static final String EXTRA_AUTH_TYPE = "authType";

    /** Listener do fluxo iniciado em NexusActivity; limpo ao terminar ou sair da tela. */
    private static LoginListener pendingListener;

    private WebView web;
    private AuthType authType;
    private String redirect;
    private boolean finished;
    private boolean handled;

    public static void start(Activity activity, AuthType type, LoginListener listener) {
        pendingListener = listener;
        Intent intent = new Intent(activity, OAuthLoginActivity.class);
        intent.putExtra(EXTRA_AUTH_TYPE, type.name());
        activity.startActivity(intent);
    }

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Janela comum, sem fullscreen: pré-requisito para o teclado virtual
        // abrir nos campos do WebView (a NexusActivity é imersiva, esta não).
        // ATENÇÃO: getInsetsController() antes do setContentView explode com
        // NPE (a decoração da janela ainda é nula) — por isso ele vai depois.
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(true);
        }
        setContentView(R.layout.activity_nx_oauth_login);
        if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
            getWindow().getInsetsController().setSystemBarsBehavior(
                    WindowInsetsController.BEHAVIOR_DEFAULT);
            getWindow().getInsetsController().show(WindowInsets.Type.systemBars());
        }

        String typeName = getIntent().getStringExtra(EXTRA_AUTH_TYPE);
        authType = typeName != null ? AuthType.valueOf(typeName) : AuthType.ELY_BY;
        boolean microsoft = authType == AuthType.MICROSOFT;
        redirect = microsoft ? MS_REDIRECT : ELY_REDIRECT;
        String authUrl = microsoft ? MS_AUTH_URL : ELY_AUTH_URL;
        TextView title = findViewById(R.id.nx_oauth_title);
        title.setText(microsoft ? R.string.nx_dialog_login_title : R.string.nx_dialog_login_elyby_title);

        web = findViewById(R.id.nx_oauth_web);
        ProgressBar progress = findViewById(R.id.nx_oauth_progress);
        findViewById(R.id.nx_oauth_cancel).setOnClickListener(v -> finish());
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setDatabaseEnabled(true);
        // Alguns fluxos OAuth abrem o retorno em uma popup; carregamos na mesma WebView.
        web.getSettings().setSupportMultipleWindows(true);
        // Garante o caminho padrão de foco do teclado: toque*foca o WebView interno.
        web.setFocusableInTouchMode(true);
        web.setOnTouchListener((v, event) -> {
            v.requestFocusFromTouch();
            return false;
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
                WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
                // Reaproveita a própria WebView em vez de criar uma janela nova.
                transport.setWebView(view);
                resultMsg.sendToTarget();
                return true;
            }

            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progress.setProgress(newProgress);
                progress.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });

        web.setWebViewClient(new WebViewClient() {
            private boolean handle(Uri uri) {
                if (uri == null || finished) return false;
                String url = uri.toString();
                boolean isRedirect = url.startsWith(redirect)
                        || (!url.startsWith("http") && (url.contains("code=") || url.contains("error=")));
                if (!isRedirect) return false;

                String code = uri.getQueryParameter("code");
                String error = uri.getQueryParameter("error_description");
                if (error == null) error = uri.getQueryParameter("error");
                if (code == null && uri.getFragment() != null) {
                    for (String part : uri.getFragment().split("&")) {
                        if (part.startsWith("code=")) code = part.substring("code=".length());
                        else if (part.startsWith("error=")) error = part.substring("error=".length());
                    }
                }
                Log.i(TAG, "Redirect recebido: " + url);
                finished = true;
                handled = true;
                final String finalCode = code;
                final String finalError = error;
                web.post(() -> complete(finalCode, finalError));
                return true;
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handle(Uri.parse(url));
            }

            @RequiresApi(Build.VERSION_CODES.N)
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handle(request.getUrl());
            }

            @Override
            public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                // Rede de segurança: alguns WebViews entregam o esquema customizado aqui.
                if (!handle(Uri.parse(url))) super.onPageStarted(view, url, favicon);
            }

            @Override
            public void onReceivedError(WebView view, int errorCode, String description, String failingUrl) {
                Log.e(TAG, "WebView error " + errorCode + ": " + description + " @ " + failingUrl);
            }

            @RequiresApi(Build.VERSION_CODES.M)
            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                Log.e(TAG, "WebView error " + error.getErrorCode() + ": " + error.getDescription()
                        + " @ " + request.getUrl());
            }
        });

        web.loadUrl(authUrl);
    }

    private void complete(@Nullable String code, @Nullable String error) {
        LoginListener listener = pendingListener;
        pendingListener = null;
        finish();
        if (listener == null) return;
        if (code != null) {
            authType.createAuth().createAccount(listener, code);
        } else {
            listener.onLoginError(new IOException(
                    error != null ? error : "OAuth redirect without code"));
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            ViewGroup parent = (ViewGroup) web.getParent();
            if (parent != null) parent.removeView(web);
            web.removeAllViews();
            web.destroy();
            web = null;
        }
        if (!handled) pendingListener = null;
        super.onDestroy();
    }
}
