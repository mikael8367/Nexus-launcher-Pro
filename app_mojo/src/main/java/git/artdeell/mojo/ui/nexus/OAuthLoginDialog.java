package git.artdeell.mojo.ui.nexus;

import android.app.Activity;
import android.net.Uri;
import android.os.Build;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AlertDialog;

import git.artdeell.mojo.R;
import git.artdeell.mojo.authenticator.AuthType;
import git.artdeell.mojo.authenticator.listener.LoginListener;

/** WebView de login OAuth (authorization code) para Microsoft e Ely.by. */
public final class OAuthLoginDialog {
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

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle(R.string.nx_dialog_login_title)
                .setView(web)
                .setNegativeButton(R.string.nx_cancel, null)
                .create();

        web.setWebViewClient(new WebViewClient() {
            private boolean handle(Uri uri) {
                if (uri == null || !uri.toString().startsWith(redirect)) return false;
                String code = uri.getQueryParameter("code");
                String error = uri.getQueryParameter("error_description");
                web.post(() -> {
                    dialog.dismiss();
                    if (code != null) {
                        authType.createAuth().createAccount(listener, code);
                    } else {
                        listener.onLoginError(new RuntimeException(error));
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
        });

        dialog.setOnDismissListener(d -> web.destroy());
        dialog.show();
        web.loadUrl(authUrl);
        return dialog;
    }
}
