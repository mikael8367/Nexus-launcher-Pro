package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Message;
import android.util.Log;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;

import java.io.IOException;

import git.artdeell.mojo.R;
import git.artdeell.mojo.Tools;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.listener.LoginListener;

/** WebView de login OAuth (authorization code) para Microsoft e Ely.by. */
public final class OAuthLoginDialog {
    private static final String TAG = "OAuthLogin";

    private static final String MS_REDIRECT = "https://login.live.com/oauth20_desktop.srf";
    private static final String MS_AUTH_URL = "https://login.live.com/oauth20_authorize.srf?client_id=00000000402b5328"
            + "&response_type=code&redirect_uri=" + Uri.encode(MS_REDIRECT)
            + "&scope=" + Uri.encode("service::user.auth.xboxlive.com::MBI_SSL");

    private static final String ELY_REDIRECT = "internalredirect://complete";
    private static final String ELY_AUTH_URL = "https://account.ely.by/oauth2/v1?client_id=mojolauncher2"
            + "&redirect_uri=" + Uri.encode(ELY_REDIRECT)
            + "&response_type=code&scope=account_info";

    private OAuthLoginDialog() {
    }

    public static AlertDialog showMicrosoft(Activity activity, LoginListener listener) {
        return show(activity, MS_AUTH_URL, MS_REDIRECT, AuthType.MICROSOFT, listener);
    }

    public static AlertDialog showElyBy(Activity activity, LoginListener listener) {
        return show(activity, ELY_AUTH_URL, ELY_REDIRECT, AuthType.ELY_BY, listener);
    }

    private static AlertDialog show(Activity activity, String authUrl, String redirect,
                                    AuthType authType, LoginListener listener) {
        WebView web = new WebView(activity);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.getSettings().setDatabaseEnabled(true);
        // Alguns fluxos OAuth abrem o retorno em uma popup; carregamos na mesma WebView.
        web.getSettings().setSupportMultipleWindows(true);

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.nx_dialog_login_title)
                .setView(web)
                .setNegativeButton(R.string.nx_cancel, null)
                .create();

        Window window = dialog.getWindow();
        if (window != null) {
            // Permite que o teclado virtual abra dentro do diálogo.
            window.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                    | WindowManager.LayoutParams.SOFT_INPUT_STATE_UNSPECIFIED);
        }

        // Sai do modo imersivo enquanto o login está aberto: em várias versões do Android
        // o teclado não aparece por causa do modo imersivo "sticky" da Activity.
        int previousUi = Tools.enterImeFriendlyMode(activity);

        web.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) return;
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(web, InputMethodManager.SHOW_IMPLICIT);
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
        });

        web.setWebViewClient(new WebViewClient() {
            private boolean finished;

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
                final String finalCode = code;
                final String finalError = error;
                web.post(() -> {
                    dialog.dismiss();
                    if (finalCode != null) {
                        authType.createAuth().createAccount(listener, finalCode);
                    } else {
                        listener.onLoginError(new IOException(
                                finalError != null ? finalError : "OAuth redirect without code"));
                    }
                });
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

        dialog.setOnDismissListener(d -> {
            web.destroy();
            Tools.exitImeFriendlyMode(activity, previousUi);
        });
        dialog.show();
        web.requestFocus();
        web.loadUrl(authUrl);
        return dialog;
    }
}
