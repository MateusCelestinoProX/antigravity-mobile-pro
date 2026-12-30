package com.mateuscelestino.antigravitymobile;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.webkit.CookieManager;
import android.webkit.WebStorage;
import android.webkit.WebView;

/**
 * Gerenciador seguro de sessão do Google Antigravity.
 *
 * A partir da v3.1.0-pro / v3.2.0-pro:
 * - Nenhum cookie é embutido ou injetado a partir de assets.
 * - Uma migração única limpa cookies legados corrompidos e aguarda o callback
 *   assíncrono na main thread antes de carregar a tela de login (evita race condition).
 * - Todo login ocorre de forma oficial e interativa via accounts.google.com.
 */
public class SessionMigrator {
    private static final String TAG = "AntigravitySession";
    private static final String PREFS_NAME = "antigravity_prefs";
    private static final String KEY_AUTH_SCHEMA_VERSION = "auth_schema_version";
    private static final String KEY_LAST_URL = "last_workspace_url";
    private static final String KEY_LAST_ACCOUNT_EMAIL = "last_account_email";
    private static final int CURRENT_AUTH_SCHEMA = 320;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    /**
     * Garante estado limpo na primeira execução da v3.2.0-pro para eliminar
     * cookies corrompidos injetados por versões antigas.
     * Sempre executa {@code onComplete} na main thread após concluir a limpeza.
     */
    public static boolean migrateLegacyBrokenSessionIfNeeded(
            Context context,
            WebView webView,
            Runnable onComplete
    ) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        int savedVersion = prefs.getInt(KEY_AUTH_SCHEMA_VERSION, 0);
        if (savedVersion >= CURRENT_AUTH_SCHEMA) {
            return false;
        }

        Log.i(TAG, "Executando migração única v3.2.0: limpando jar legado de cookies.");
        prefs.edit()
                .putInt(KEY_AUTH_SCHEMA_VERSION, CURRENT_AUTH_SCHEMA)
                .remove(KEY_LAST_URL)
                .apply();
        clearAllSessionData(context, webView, false, onComplete);
        return true;
    }

    /**
     * Limpa completamente cookies, WebStorage e cache para um login Google limpo.
     * Garante que {@code onComplete} seja invocado na main thread.
     */
    public static void clearAllSessionData(
            Context context,
            WebView webView,
            boolean clearSavedAccountLabel,
            Runnable onComplete
    ) {
        try {
            SharedPreferences.Editor editor = context
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .remove(KEY_LAST_URL);
            if (clearSavedAccountLabel) {
                editor.remove(KEY_LAST_ACCOUNT_EMAIL);
            }
            editor.apply();

            try {
                WebStorage.getInstance().deleteAllData();
            } catch (Exception e) {
                Log.w(TAG, "Falha ao limpar WebStorage: " + e.getMessage());
            }

            if (webView != null) {
                try {
                    webView.clearCache(true);
                    webView.clearHistory();
                } catch (Exception e) {
                    Log.w(TAG, "Falha ao limpar cache/histórico da WebView: " + e.getMessage());
                }
            }

            CookieManager cm = CookieManager.getInstance();
            cm.setAcceptCookie(true);
            cm.removeAllCookies(value -> {
                cm.flush();
                Log.i(TAG, "Cookies e armazenamento limpos com sucesso (removed=" + value + ").");
                postToMain(onComplete);
            });
        } catch (Exception e) {
            Log.e(TAG, "Erro ao limpar sessão: " + e.getMessage());
            postToMain(onComplete);
        }
    }

    private static void postToMain(Runnable runnable) {
        if (runnable == null) return;
        if (Looper.myLooper() == Looper.getMainLooper()) {
            runnable.run();
        } else {
            MAIN_HANDLER.post(runnable);
        }
    }

    /**
     * Verifica se já existe algum cookie de sessão Google presente para o domínio.
     */
    public static boolean hasGoogleSessionCookies() {
        try {
            String cookies = CookieManager.getInstance().getCookie("https://antigravity.google.com");
            if (cookies == null || cookies.isEmpty()) {
                return false;
            }
            return cookies.contains("SID=")
                    || cookies.contains("__Secure-1PSID=")
                    || cookies.contains("__Secure-3PSID=")
                    || cookies.contains("OSID=");
        } catch (Exception e) {
            return false;
        }
    }
}
