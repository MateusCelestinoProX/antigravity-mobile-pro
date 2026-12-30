package com.mateuscelestino.antigravitymobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.net.http.SslError;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.webkit.ConsoleMessage;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.SslErrorHandler;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

public class MainActivity extends Activity implements KeepAliveService.NetworkStateListener {
    private static final String TAG = "AntigravityMainActivity";
    private static final String BASE_URL = "https://antigravity.google.com/";
    private static final String SERVICE_LOGIN_URL = "https://accounts.google.com/ServiceLogin?continue=";
    private static final String ACCOUNT_CHOOSER_URL = "https://accounts.google.com/AccountChooser?continue=";
    private static final String ADD_SESSION_URL = "https://accounts.google.com/AddSession?continue=";

    private static final String PREFS_NAME = "antigravity_prefs";
    private static final String KEY_LAST_URL = "last_workspace_url";
    private static final String KEY_LAST_ACCOUNT_EMAIL = "last_account_email";
    private static final String KEY_ALL_ACCOUNTS = "all_saved_accounts";
    private static final String KEY_PILL_X = "pill_pos_x";
    private static final String KEY_PILL_Y = "pill_pos_y";

    private static final String[] ALLOWED_IN_APP_DOMAINS = new String[]{
            "google.com",
            "google.com.br",
            "googleapis.com",
            "googleusercontent.com",
            "gstatic.com",
            "accounts.youtube.com",
            "youtube.com",
            "withgoogle.com",
            "ggpht.com",
            "1e100.net"
    };

    private static final int FILE_CHOOSER_REQUEST_CODE = 2026;
    private static final float PULL_THRESHOLD_DP = 130f;
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}$"
    );

    private RelativeLayout rootLayout;
    private WebView webView;
    private ProgressBar progressBar;
    private TextView accountSwitcherButton;
    private ValueCallback<Uri[]> filePathCallback;
    private Dialog popupDialog;
    private WebView popupWebView;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean isActivityVisible = false;
    private boolean pendingReconnectOnResume = false;
    private boolean isReconnecting = false;
    private boolean isInitialStartup = true;
    private boolean isKeyboardVisible = false;
    private long lastReconnectTime = 0L;
    private String pendingSwitchTargetEmail = null;

    private float touchStartX = 0f;
    private float touchStartY = 0f;
    private boolean isPulling = false;
    private float pullThresholdPx = 0f;
    private long lastBridgeEventMs = 0L;

    private Runnable pendingSocketReconnectRunnable;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        rootLayout = findViewById(R.id.root_layout);
        webView = findViewById(R.id.webview);
        progressBar = findViewById(R.id.progress_bar);
        pullThresholdPx = dpToPx((int) PULL_THRESHOLD_DP);

        configureWindowDecorations();
        configureWebView();
        configureTouchAndGestures();
        setupAccountSwitcherButton();
        setupKeyboardVisibilityListener();
        startPersistentService();
        KeepAliveService.setNetworkListener(this);

        boolean migrated = SessionMigrator.migrateLegacyBrokenSessionIfNeeded(this, webView, () -> {
            if (isFinishing() || isDestroyed() || webView == null) return;
            Toast.makeText(this, "Sessão corrigida — faça login na sua conta Google.", Toast.LENGTH_LONG).show();
            webView.loadUrl(buildLoginUrl());
        });
        if (!migrated) {
            String initialUrl = resolveInitialUrl();
            Log.i(TAG, "Carregando URL inicial: " + initialUrl);
            webView.loadUrl(initialUrl);
        }

        startStealthRadioKeepAlive();
    }

    @Override
    protected void onResume() {
        super.onResume();
        isActivityVisible = true;
        if (webView != null) {
            webView.onResume();
            webView.resumeTimers();
        }
        if (pendingReconnectOnResume) {
            pendingReconnectOnResume = false;
            Log.i(TAG, "Executando reconexão pendente ao retornar ao primeiro plano.");
            performSmartReconnect();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        isActivityVisible = false;
        if (webView != null) {
            webView.onPause();
        }
        CookieManager.getInstance().flush();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        clampPillIntoBounds();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        KeepAliveService.clearNetworkListenerIfMatches(this);
        closePopupDialog();
        if (webView != null) {
            webView.destroy();
        }
    }

    @Override
    public void onBackPressed() {
        if (popupWebView != null && popupWebView.canGoBack()) {
            popupWebView.goBack();
            return;
        }
        if (popupDialog != null && popupDialog.isShowing()) {
            closePopupDialog();
            return;
        }
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            moveTaskToBack(true);
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (filePathCallback == null) return;
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                String dataString = data.getDataString();
                if (dataString != null) {
                    results = new Uri[]{Uri.parse(dataString)};
                } else if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
        }
    }

    private void configureWindowDecorations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            getWindow().setStatusBarColor(Color.parseColor("#0D1117"));
            getWindow().setNavigationBarColor(Color.parseColor("#0D1117"));
        }
    }

    private void applyHardenedWebSettings(WebView targetWebView) {
        WebSettings settings = targetWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(true);
        settings.setAllowFileAccessFromFileURLs(false);
        settings.setAllowUniversalAccessFromFileURLs(false);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(false);
        settings.setBuiltInZoomControls(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setSupportMultipleWindows(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        }

        // Remove "; wv" e "Version/x.y" para evitar falsos bloqueios disallowed_useragent no OAuth Google
        String ua = settings.getUserAgentString();
        if (ua != null) {
            String cleaned = ua
                    .replace("; wv", "")
                    .replaceAll("Version/\\d+\\.\\d+\\s*", "")
                    .replaceAll("\\s{2,}", " ")
                    .trim();
            settings.setUserAgentString(cleaned);
        }

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(targetWebView, true);
    }

    private void configureWebView() {
        applyHardenedWebSettings(webView);
        webView.setBackgroundColor(Color.parseColor("#0D1117"));
        webView.addJavascriptInterface(new AntigravityNativeBridge(), "AntigravityNative");
        webView.setWebViewClient(new AntigravityWebViewClient());
        webView.setWebChromeClient(new AntigravityWebChromeClient());
    }

    private void configureTouchAndGestures() {
        webView.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    touchStartX = event.getRawX();
                    touchStartY = event.getRawY();
                    isPulling = !isKeyboardVisible
                            && webView.getScrollY() == 0
                            && isAntigravityOrigin(webView.getUrl());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (isPulling && (webView.getScrollY() > 0 || isKeyboardVisible)) {
                        isPulling = false;
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if (isPulling && !isKeyboardVisible && webView.getScrollY() == 0
                            && isAntigravityOrigin(webView.getUrl())) {
                        float deltaY = event.getRawY() - touchStartY;
                        float deltaX = Math.abs(event.getRawX() - touchStartX);
                        if (deltaY > pullThresholdPx && deltaY > deltaX * 2f) {
                            Log.i(TAG, "Pull-to-refresh disparado pelo usuário.");
                            triggerHapticFeedback();
                            webView.reload();
                        }
                    }
                    isPulling = false;
                    break;
                case MotionEvent.ACTION_CANCEL:
                    isPulling = false;
                    break;
            }
            return false;
        });
    }

    private void clampPillIntoBounds() {
        if (accountSwitcherButton == null || rootLayout == null) return;
        accountSwitcherButton.post(() -> {
            if (rootLayout.getWidth() <= 0 || rootLayout.getHeight() <= 0) return;
            float maxX = Math.max(dpToPx(8), rootLayout.getWidth() - accountSwitcherButton.getWidth() - dpToPx(8));
            float maxY = Math.max(dpToPx(8), rootLayout.getHeight() - accountSwitcherButton.getHeight() - dpToPx(8));
            accountSwitcherButton.setX(Math.min(Math.max(dpToPx(8), accountSwitcherButton.getX()), maxX));
            accountSwitcherButton.setY(Math.min(Math.max(dpToPx(8), accountSwitcherButton.getY()), maxY));
        });
    }

    private void setupAccountSwitcherButton() {
        accountSwitcherButton = new TextView(this);
        updateAccountSwitcherButtonText();
        accountSwitcherButton.setTextColor(Color.WHITE);
        accountSwitcherButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        accountSwitcherButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        accountSwitcherButton.setElevation(dpToPx(8));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#E61A1D24"));
        bg.setCornerRadius(dpToPx(20));
        bg.setStroke(dpToPx(1), Color.parseColor("#FF3B82F6"));
        accountSwitcherButton.setBackground(bg);

        int padH = dpToPx(12);
        int padV = dpToPx(7);
        accountSwitcherButton.setPadding(padH, padV, padH, padV);

        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.addRule(RelativeLayout.ALIGN_PARENT_TOP);
        params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        params.topMargin = dpToPx(58);
        params.rightMargin = dpToPx(12);
        accountSwitcherButton.setLayoutParams(params);

        rootLayout.addView(accountSwitcherButton);

        accountSwitcherButton.post(() -> {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            if (prefs.contains(KEY_PILL_X) && prefs.contains(KEY_PILL_Y)) {
                float savedX = prefs.getFloat(KEY_PILL_X, -1f);
                float savedY = prefs.getFloat(KEY_PILL_Y, -1f);
                if (savedX >= 0 && savedY >= 0 && rootLayout.getWidth() > 0 && rootLayout.getHeight() > 0) {
                    float maxX = Math.max(dpToPx(8), rootLayout.getWidth() - accountSwitcherButton.getWidth() - dpToPx(8));
                    float maxY = Math.max(dpToPx(8), rootLayout.getHeight() - accountSwitcherButton.getHeight() - dpToPx(8));
                    accountSwitcherButton.setX(Math.min(Math.max(dpToPx(8), savedX), maxX));
                    accountSwitcherButton.setY(Math.min(Math.max(dpToPx(8), savedY), maxY));
                }
            }
        });

        accountSwitcherButton.setOnTouchListener(new View.OnTouchListener() {
            private float dX, dY;
            private float downRawX, downRawY;
            private boolean isDragging = false;
            private final float touchSlop = dpToPx(8);

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        dX = view.getX() - event.getRawX();
                        dY = view.getY() - event.getRawY();
                        isDragging = false;
                        return true;

                    case MotionEvent.ACTION_MOVE:
                        float moveX = Math.abs(event.getRawX() - downRawX);
                        float moveY = Math.abs(event.getRawY() - downRawY);
                        if (!isDragging && (moveX > touchSlop || moveY > touchSlop)) {
                            isDragging = true;
                        }
                        if (isDragging) {
                            float newX = event.getRawX() + dX;
                            float newY = event.getRawY() + dY;
                            float maxX = Math.max(dpToPx(6), rootLayout.getWidth() - view.getWidth() - dpToPx(6));
                            float maxY = Math.max(dpToPx(6), rootLayout.getHeight() - view.getHeight() - dpToPx(6));
                            view.setX(Math.min(Math.max(dpToPx(6), newX), maxX));
                            view.setY(Math.min(Math.max(dpToPx(6), newY), maxY));
                        }
                        return true;

                    case MotionEvent.ACTION_UP:
                        if (!isDragging) {
                            triggerHapticFeedback();
                            showAccountSelectorDialog();
                        } else {
                            float parentWidth = rootLayout.getWidth();
                            float centerX = view.getX() + view.getWidth() / 2f;
                            float targetX = centerX < parentWidth / 2f
                                    ? dpToPx(10)
                                    : Math.max(dpToPx(10), parentWidth - view.getWidth() - dpToPx(10));
                            float finalY = view.getY();
                            view.animate().x(targetX).setDuration(180).start();
                            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                                    .putFloat(KEY_PILL_X, targetX)
                                    .putFloat(KEY_PILL_Y, finalY)
                                    .apply();
                        }
                        return true;
                }
                return false;
            }
        });
    }

    private void setupKeyboardVisibilityListener() {
        rootLayout.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private final Rect visibleFrame = new Rect();

            @Override
            public void onGlobalLayout() {
                if (accountSwitcherButton == null || rootLayout == null) return;
                rootLayout.getWindowVisibleDisplayFrame(visibleFrame);
                int screenHeight = rootLayout.getRootView().getHeight();
                int keypadHeight = screenHeight - visibleFrame.bottom;
                boolean keyboardNowVisible = keypadHeight > screenHeight * 0.15f;

                if (keyboardNowVisible != isKeyboardVisible) {
                    isKeyboardVisible = keyboardNowVisible;
                    accountSwitcherButton.setVisibility(isKeyboardVisible ? View.GONE : View.VISIBLE);
                }
            }
        });
    }

    private void updateAccountSwitcherButtonText() {
        if (accountSwitcherButton == null) return;
        String email = getLastAccountEmail();
        if (email == null || email.isEmpty()) {
            accountSwitcherButton.setText("Conta ▾");
            return;
        }
        String label = email.contains("@") ? email.substring(0, email.indexOf('@')) : email;
        if (label.length() > 16) {
            label = label.substring(0, 15) + "…";
        }
        accountSwitcherButton.setText(label + " ▾");
    }

    private void showAccountSelectorDialog() {
        String activeEmail = getLastAccountEmail();
        List<String> accounts = getSavedAccountsList();

        ScrollView scrollView = new ScrollView(this);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        int pad = dpToPx(16);
        container.setPadding(pad, dpToPx(8), pad, dpToPx(8));
        scrollView.addView(container);

        AlertDialog dialog = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Google Antigravity")
                .setMessage(SessionMigrator.hasGoogleSessionCookies()
                        ? "Sessão Google ativa. Selecione ou gerencie suas contas:"
                        : "Nenhuma sessão Google ativa. Toque em Entrar / Adicionar Conta:")
                .setView(scrollView)
                .setNegativeButton("Fechar", null)
                .create();

        for (String acc : accounts) {
            boolean isActive = acc.equalsIgnoreCase(activeEmail);
            TextView item = new TextView(this);
            item.setText((isActive ? "● " : "○ ") + acc + (isActive ? "  [ATIVA]" : ""));
            item.setTextColor(isActive ? Color.parseColor("#60A5FA") : Color.WHITE);
            item.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
            item.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));

            GradientDrawable itemBg = new GradientDrawable();
            itemBg.setColor(Color.parseColor(isActive ? "#263B82F6" : "#161B22"));
            itemBg.setCornerRadius(dpToPx(10));
            item.setBackground(itemBg);

            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
            );
            lp.bottomMargin = dpToPx(8);
            item.setLayoutParams(lp);

            item.setOnClickListener(v -> {
                dialog.dismiss();
                selectAndLoadAccount(acc);
            });
            item.setOnLongClickListener(v -> {
                removeSavedAccount(acc);
                dialog.dismiss();
                Toast.makeText(this, "Conta removida da lista: " + acc, Toast.LENGTH_SHORT).show();
                showAccountSelectorDialog();
                return true;
            });
            container.addView(item);
        }

        // Botão oficial Google Account Chooser
        container.addView(createDialogActionButton(
                "⇄ Escolher Conta Google",
                "#60A5FA",
                "#1E293B",
                v -> {
                    dialog.dismiss();
                    pendingSwitchTargetEmail = null;
                    webView.loadUrl(buildAccountChooserUrl());
                }
        ));

        // Botão + Adicionar / Login de outra conta
        container.addView(createDialogActionButton(
                "+ Entrar / Adicionar Conta Google",
                "#93C5FD",
                "#172554",
                v -> {
                    dialog.dismiss();
                    showAddAccountInputDialog();
                }
        ));

        // Botão Login no Chrome (para Passkeys / FIDO2)
        container.addView(createDialogActionButton(
                "Abrir no Chrome (Passkey / Fallback)",
                "#D1FAE5",
                "#064E3B",
                v -> {
                    dialog.dismiss();
                    openInExternalBrowser(BASE_URL);
                }
        ));

        // Ações rápidas de recuperação
        LinearLayout actionsRow = new LinearLayout(this);
        actionsRow.setOrientation(LinearLayout.HORIZONTAL);
        actionsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        rowLp.topMargin = dpToPx(6);
        actionsRow.setLayoutParams(rowLp);

        TextView reloadBtn = new TextView(this);
        reloadBtn.setText("↻ Recarregar");
        reloadBtn.setTextColor(Color.parseColor("#E5E7EB"));
        reloadBtn.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10));
        reloadBtn.setOnClickListener(v -> {
            dialog.dismiss();
            webView.reload();
        });

        TextView resetPillBtn = new TextView(this);
        resetPillBtn.setText("⌖ Pílula");
        resetPillBtn.setTextColor(Color.parseColor("#E5E7EB"));
        resetPillBtn.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10));
        resetPillBtn.setOnClickListener(v -> {
            dialog.dismiss();
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .remove(KEY_PILL_X)
                    .remove(KEY_PILL_Y)
                    .apply();
            float targetX = Math.max(dpToPx(10), rootLayout.getWidth() - accountSwitcherButton.getWidth() - dpToPx(12));
            accountSwitcherButton.animate().x(targetX).y(dpToPx(58)).setDuration(180).start();
        });

        TextView cleanLoginBtn = new TextView(this);
        cleanLoginBtn.setText("Login Limpo");
        cleanLoginBtn.setTextColor(Color.parseColor("#FCA5A5"));
        cleanLoginBtn.setPadding(dpToPx(10), dpToPx(10), dpToPx(10), dpToPx(10));
        cleanLoginBtn.setOnClickListener(v -> {
            dialog.dismiss();
            Toast.makeText(this, "Limpando sessão para login limpo...", Toast.LENGTH_SHORT).show();
            SessionMigrator.clearAllSessionData(this, webView, true, () -> {
                updateAccountSwitcherButtonText();
                webView.loadUrl(buildLoginUrl());
            });
        });

        actionsRow.addView(reloadBtn);
        actionsRow.addView(resetPillBtn);
        actionsRow.addView(cleanLoginBtn);
        container.addView(actionsRow);

        dialog.show();
    }

    private TextView createDialogActionButton(String label, String textColorHex, String bgColorHex, View.OnClickListener listener) {
        TextView btn = new TextView(this);
        btn.setText(label);
        btn.setTextColor(Color.parseColor(textColorHex));
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dpToPx(12), dpToPx(12), dpToPx(12), dpToPx(12));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(bgColorHex));
        bg.setCornerRadius(dpToPx(10));
        btn.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        lp.bottomMargin = dpToPx(8);
        btn.setLayoutParams(lp);
        btn.setOnClickListener(listener);
        return btn;
    }

    private void showAddAccountInputDialog() {
        EditText input = new EditText(this);
        input.setHint("seu-email@gmail.com (opcional)");
        input.setInputType(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(Color.GRAY);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Adicionar Conta Google")
                .setMessage("Informe o e-mail para pré-preencher ou deixe em branco para abrir o login oficial do Google:")
                .setView(input)
                .setPositiveButton("Continuar", (d, w) -> {
                    String email = input.getText().toString().trim();
                    if (email.contains("@")) {
                        pendingSwitchTargetEmail = email;
                        webView.loadUrl(ADD_SESSION_URL + Uri.encode(BASE_URL) + "&Email=" + Uri.encode(email));
                    } else {
                        pendingSwitchTargetEmail = null;
                        webView.loadUrl(ADD_SESSION_URL + Uri.encode(BASE_URL));
                    }
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    private void selectAndLoadAccount(String email) {
        if (!SessionMigrator.hasGoogleSessionCookies()) {
            pendingSwitchTargetEmail = email;
            webView.loadUrl(SERVICE_LOGIN_URL + Uri.encode(BASE_URL) + "&Email=" + Uri.encode(email));
            return;
        }
        Log.i(TAG, "Alternando para conta: " + email);
        pendingSwitchTargetEmail = email;
        saveLastAccountEmail(email);
        addSavedAccount(email);
        updateAccountSwitcherButtonText();
        webView.loadUrl(buildSelectorUrl(email));
    }

    private void openInExternalBrowser(String url) {
        try {
            Intent chromeIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            chromeIntent.setPackage("com.android.chrome");
            startActivity(chromeIntent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception ex) {
                Toast.makeText(this, "Nenhum navegador externo encontrado.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private String resolveInitialUrl() {
        if (!SessionMigrator.hasGoogleSessionCookies()) {
            return buildLoginUrl();
        }
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String lastUrl = prefs.getString(KEY_LAST_URL, "");
        if (isAntigravityOrigin(lastUrl)
                && !lastUrl.contains("error") && !lastUrl.contains("instance-disconnected")) {
            return lastUrl;
        }
        return buildSelectorUrl(getLastAccountEmail());
    }

    private String buildLoginUrl() {
        return SERVICE_LOGIN_URL + Uri.encode(BASE_URL);
    }

    private String buildAccountChooserUrl() {
        return ACCOUNT_CHOOSER_URL + Uri.encode(BASE_URL);
    }

    private String buildSelectorUrl(String email) {
        if (email != null && !email.isEmpty()) {
            return "https://antigravity.google.com/?authuser=" + Uri.encode(email);
        }
        return BASE_URL;
    }

    private String getLastAccountEmail() {
        return getSharedPreferences(PREFS_NAME, MODE_PRIVATE)
                .getString(KEY_LAST_ACCOUNT_EMAIL, "");
    }

    private boolean isValidEmail(String email) {
        return email != null && email.length() <= 254 && EMAIL_PATTERN.matcher(email).matches();
    }

    private void saveLastAccountEmail(String email) {
        if (!isValidEmail(email)) return;
        getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putString(KEY_LAST_ACCOUNT_EMAIL, email)
                .apply();
    }

    private List<String> getSavedAccountsList() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String raw = prefs.getString(KEY_ALL_ACCOUNTS, "");
        List<String> list = new ArrayList<>();
        if (raw != null && !raw.isEmpty()) {
            for (String s : raw.split(";")) {
                String trimmed = s.trim();
                if (trimmed.contains("@") && !list.contains(trimmed)) {
                    list.add(trimmed);
                }
            }
        }
        return list;
    }

    private void addSavedAccount(String email) {
        if (!isValidEmail(email)) return;
        List<String> list = getSavedAccountsList();
        if (!list.contains(email)) {
            list.add(email);
            getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                    .putString(KEY_ALL_ACCOUNTS, String.join(";", list))
                    .apply();
        }
    }

    private void removeSavedAccount(String email) {
        List<String> list = getSavedAccountsList();
        list.remove(email);
        SharedPreferences.Editor editor = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                .putString(KEY_ALL_ACCOUNTS, String.join(";", list));
        if (email.equalsIgnoreCase(getLastAccountEmail())) {
            editor.putString(KEY_LAST_ACCOUNT_EMAIL, list.isEmpty() ? "" : list.get(0));
        }
        editor.apply();
        updateAccountSwitcherButtonText();
    }

    private boolean isAllowedInAppHost(String host) {
        if (host == null || host.isEmpty()) return false;
        String lower = host.toLowerCase(Locale.US);
        for (String domain : ALLOWED_IN_APP_DOMAINS) {
            if (lower.equals(domain) || lower.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    private boolean isAntigravityOrigin(String url) {
        if (url == null) return false;
        try {
            Uri uri = Uri.parse(url);
            return "https".equalsIgnoreCase(uri.getScheme())
                    && "antigravity.google.com".equalsIgnoreCase(uri.getHost());
        } catch (Exception e) {
            return false;
        }
    }

    private void startPersistentService() {
        try {
            Intent intent = new Intent(this, KeepAliveService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao iniciar KeepAliveService: " + e.getMessage());
        }
    }

    private void startStealthRadioKeepAlive() {
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (isActivityVisible && webView != null && isNetworkConnected()
                        && isAntigravityOrigin(webView.getUrl())) {
                    webView.evaluateJavascript(
                            "(function(){"
                                    + "fetch('https://antigravity.google.com/generate_204',{mode:'no-cors',cache:'no-store'}).catch(function(){});"
                                    + "})();",
                            null
                    );
                }
                handler.postDelayed(this, 30000);
            }
        }, 30000);
    }

    @Override
    public void onNetworkAvailable() {
        handler.post(() -> {
            if (isInitialStartup) {
                isInitialStartup = false;
                return;
            }
            if (!isActivityVisible) {
                pendingReconnectOnResume = true;
                return;
            }
            performSmartReconnect();
        });
    }

    @Override
    public void onNetworkLost() {
        Log.w(TAG, "Notificação de rede perdida recebida.");
    }

    private void performSmartReconnect() {
        long now = System.currentTimeMillis();
        if (isReconnecting || (now - lastReconnectTime < 15000)) return;
        if (!isNetworkConnected()) return;
        if (webView == null || !isAntigravityOrigin(webView.getUrl())) return;

        isReconnecting = true;
        lastReconnectTime = now;
        Log.i(TAG, "Executando reconexão resiliente...");
        webView.evaluateJavascript(
                "(function(){"
                        + "var t=(document.body?document.body.innerText:'');"
                        + "if(t.includes('Instance disconnected')||t.includes('no longer connected')||t.includes('Upstream proxy error')){"
                        + "  location.reload();"
                        + "}"
                        + "})();",
                null
        );
        handler.postDelayed(() -> isReconnecting = false, 5000);
    }

    private boolean isNetworkConnected() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return false;
            Network active = cm.getActiveNetwork();
            if (active == null) return false;
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            return caps != null && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
        } catch (Exception e) {
            return false;
        }
    }

    private void injectWatchdogScript(String url) {
        if (webView == null || !isAntigravityOrigin(url)) return;
        String js = "(function() {"
                + "if (window.__antigravitySentinelInjected) return;"
                + "window.__antigravitySentinelInjected = true;"
                + "console.log('[Sentinel Pro v3.1] Ativo exclusivamente em antigravity.google.com');"

                // 1. Retry apenas em GET idempotente fora de rotas de autenticação
                + "if (window.fetch) {"
                + "  const origFetch = window.fetch.bind(window);"
                + "  window.fetch = async function(input, init) {"
                + "    const reqUrl = (typeof input === 'string') ? input : (input && input.url ? input.url : '');"
                + "    const reqMethod = ((init && init.method) || (input && input.method) || 'GET').toUpperCase();"
                + "    const isAuthPath = /accounts\\.google|oauth|login|logout|signin|token/i.test(reqUrl);"
                + "    const isTarget = reqUrl.includes('antigravity.google.com') && !reqUrl.includes('generate_204');"
                + "    const canRetry = isTarget && !isAuthPath && reqMethod === 'GET' && !(input instanceof Request);"
                + "    if (!canRetry) return origFetch(input, init);"
                + "    let lastErr;"
                + "    const delays = [0, 800, 2000];"
                + "    for (let i = 0; i < delays.length; i++) {"
                + "      if (delays[i] > 0) await new Promise(r => setTimeout(r, delays[i]));"
                + "      try {"
                + "        const res = await origFetch(input, init);"
                + "        if (res.status >= 502 && res.status <= 504 && i < delays.length - 1) continue;"
                + "        return res;"
                + "      } catch (err) {"
                + "        lastErr = err;"
                + "        if (i === delays.length - 1) throw err;"
                + "      }"
                + "    }"
                + "    throw lastErr;"
                + "  };"
                + "}"

                // 2. Auto-draft para não perder prompts
                + "const DRAFT_KEY = '__ag_mobile_draft';"
                + "document.addEventListener('input', function(e) {"
                + "  const el = e.target;"
                + "  if (!el) return;"
                + "  const isInput = el.tagName === 'TEXTAREA' || el.isContentEditable;"
                + "  if (!isInput) return;"
                + "  const val = el.tagName === 'TEXTAREA' ? el.value : (el.innerText || '');"
                + "  if (val && val.trim().length > 0) localStorage.setItem(DRAFT_KEY, val);"
                + "  else localStorage.removeItem(DRAFT_KEY);"
                + "}, true);"

                + "setTimeout(function() {"
                + "  try {"
                + "    const saved = localStorage.getItem(DRAFT_KEY);"
                + "    if (!saved) return;"
                + "    const box = document.querySelector('textarea, [contenteditable=\"true\"]');"
                + "    if (box) {"
                + "      const cur = box.tagName === 'TEXTAREA' ? box.value : (box.innerText || '');"
                + "      if (!cur.trim()) {"
                + "        if (box.tagName === 'TEXTAREA') { box.value = saved; box.dispatchEvent(new Event('input', {bubbles:true})); }"
                + "        else { box.innerText = saved; box.dispatchEvent(new Event('input', {bubbles:true})); }"
                + "      }"
                + "    }"
                + "  } catch(e) {}"
                + "}, 2500);"

                // 3. Watchdog calibrado apenas para estados de instância do Antigravity
                + "setInterval(function() {"
                + "  if (document.hidden || location.hostname !== 'antigravity.google.com') return;"
                + "  try {"
                + "    const accountElem = document.querySelector('[aria-label*=\"Conta Google\"] , [aria-label*=\"Google Account\"]');"
                + "    if (accountElem) {"
                + "      const label = accountElem.getAttribute('aria-label') || '';"
                + "      const match = label.match(/([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})/);"
                + "      if (match && match[1] && window.AntigravityNative) {"
                + "        window.AntigravityNative.onAccountDetected(match[1]);"
                + "      }"
                + "    }"
                + "  } catch(e) {}"

                + "  const text = document.body ? document.body.innerText : '';"
                + "  if (text.includes('Instance disconnected') || text.includes('This instance is no longer connected') || text.includes('Instância desconectada')) {"
                + "    let clicked = false;"
                + "    const btns = document.querySelectorAll('button, [role=\"button\"], a');"
                + "    for (let i = 0; i < btns.length; i++) {"
                + "      const bt = (btns[i].innerText || btns[i].getAttribute('aria-label') || '').toLowerCase();"
                + "      if (bt.includes('instance selector') || bt.includes('seletor de inst') || bt.includes('pick another') || bt.includes('escolher outra')) {"
                + "        btns[i].click(); clicked = true; break;"
                + "      }"
                + "    }"
                + "    if (window.AntigravityNative) window.AntigravityNative.onInstanceDisconnected(clicked);"
                + "    return;"
                + "  }"

                + "  if (text.includes('Connecting to instance') || text.includes('Conectando à instância')) {"
                + "    window.__connectingHangCount = (window.__connectingHangCount || 0) + 1;"
                + "    if (window.__connectingHangCount >= 50) {"
                + "      window.__connectingHangCount = 0;"
                + "      if (window.AntigravityNative) window.AntigravityNative.onConnectingHangDetected();"
                + "    }"
                + "  } else {"
                + "    window.__connectingHangCount = 0;"
                + "  }"
                + "}, 2000);"
                + "})();";

        webView.evaluateJavascript(js, null);
    }

    private void closePopupDialog() {
        if (popupWebView != null) {
            try {
                popupWebView.stopLoading();
                popupWebView.destroy();
            } catch (Exception ignored) {}
            popupWebView = null;
        }
        if (popupDialog != null) {
            try {
                if (popupDialog.isShowing()) {
                    popupDialog.dismiss();
                }
            } catch (Exception ignored) {}
            popupDialog = null;
        }
    }

    private void triggerHapticFeedback() {
        try {
            Vibrator v = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(18);
                }
            }
        } catch (Exception ignored) {}
    }

    private int dpToPx(int dp) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, dp, getResources().getDisplayMetrics()));
    }

    private boolean allowBridgeEvent() {
        long now = System.currentTimeMillis();
        if (now - lastBridgeEventMs < 1500L) {
            return false;
        }
        lastBridgeEventMs = now;
        return true;
    }

    private class AntigravityNativeBridge {
        @JavascriptInterface
        public void onAccountDetected(String email) {
            if (!isValidEmail(email)) return;
            handler.post(() -> {
                if (isFinishing() || isDestroyed() || !isAntigravityOrigin(webView != null ? webView.getUrl() : null)) return;
                if (pendingSwitchTargetEmail != null) {
                    String target = pendingSwitchTargetEmail;
                    pendingSwitchTargetEmail = null;
                    if (!email.equalsIgnoreCase(target)) {
                        Toast.makeText(MainActivity.this,
                                "Use '+ Entrar / Adicionar Conta Google' na pílula para logar em " + target,
                                Toast.LENGTH_LONG).show();
                    }
                }
                if (!email.equalsIgnoreCase(getLastAccountEmail())) {
                    saveLastAccountEmail(email);
                    addSavedAccount(email);
                    updateAccountSwitcherButtonText();
                }
            });
        }

        @JavascriptInterface
        public void onSocketClosed(int code) {
            if (!allowBridgeEvent()) return;
            handler.post(() -> {
                if (isFinishing() || isDestroyed() || !isAntigravityOrigin(webView != null ? webView.getUrl() : null)) return;
                Log.w(TAG, "[Bridge] WebSocket fechado (code=" + code + ").");
                if (pendingSocketReconnectRunnable != null) {
                    handler.removeCallbacks(pendingSocketReconnectRunnable);
                }
                pendingSocketReconnectRunnable = () -> performSmartReconnect();
                handler.postDelayed(pendingSocketReconnectRunnable, 6000);
            });
        }

        @JavascriptInterface
        public void onInstanceDisconnected(boolean clicked) {
            if (!allowBridgeEvent()) return;
            handler.post(() -> {
                if (isFinishing() || isDestroyed() || !isAntigravityOrigin(webView != null ? webView.getUrl() : null)) return;
                Log.w(TAG, "[Bridge] Instance disconnected detectado. Auto-clicado: " + clicked);
                if (!clicked) {
                    webView.loadUrl(buildSelectorUrl(getLastAccountEmail()));
                }
            });
        }

        @JavascriptInterface
        public void onConnectingHangDetected() {
            if (!allowBridgeEvent()) return;
            handler.post(() -> {
                if (isFinishing() || isDestroyed() || !isAntigravityOrigin(webView != null ? webView.getUrl() : null)) return;
                Log.w(TAG, "[Bridge] Handshake travado por 100s. Voltando ao seletor.");
                webView.loadUrl(buildSelectorUrl(getLastAccountEmail()));
            });
        }
    }

    private class AntigravityWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            Uri uri = request.getUrl();
            String url = uri.toString();
            String scheme = uri.getScheme();
            if ("about:blank".equals(url)) return false;
            if (!"https".equalsIgnoreCase(scheme)) {
                Log.w(TAG, "Esquema bloqueado na WebView principal: " + scheme);
                return true;
            }
            String host = uri.getHost();
            if (isAllowedInAppHost(host)) {
                return false;
            }
            openInExternalBrowser(url);
            return true;
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            if (progressBar != null) progressBar.setVisibility(View.VISIBLE);
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (progressBar != null) progressBar.setVisibility(View.GONE);
            if (isAntigravityOrigin(url) && !url.contains("error") && !url.contains("instance-disconnected")) {
                getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit()
                        .putString(KEY_LAST_URL, url)
                        .apply();
            }
            CookieManager.getInstance().flush();
            injectWatchdogScript(url);
        }

        @Override
        public void onReceivedSslError(WebView view, SslErrorHandler handler, SslError error) {
            Log.e(TAG, "Erro SSL bloqueado: " + error.toString());
            handler.cancel();
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            super.onReceivedError(view, request, error);
            if (request.isForMainFrame()) {
                Log.e(TAG, "Erro de rede no frame principal: " + error.getErrorCode() + " - " + error.getDescription());
            }
        }
    }

    private class AntigravityWebChromeClient extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            if (progressBar != null) {
                if (newProgress < 100) {
                    progressBar.setVisibility(View.VISIBLE);
                    progressBar.setProgress(newProgress);
                } else {
                    progressBar.setVisibility(View.GONE);
                }
            }
        }

        @Override
        public boolean onConsoleMessage(ConsoleMessage consoleMessage) {
            Log.d("AntigravityWebConsole",
                    consoleMessage.messageLevel() + ": " + consoleMessage.message()
                            + " (" + consoleMessage.sourceId() + ":" + consoleMessage.lineNumber() + ")");
            return true;
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            closePopupDialog();
            popupWebView = new WebView(MainActivity.this);
            applyHardenedWebSettings(popupWebView);
            popupWebView.setBackgroundColor(Color.parseColor("#0D1117"));

            popupWebView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                    Uri uri = req.getUrl();
                    String url = uri.toString();
                    String scheme = uri.getScheme();
                    if ("about:blank".equals(url)) return false;
                    if (!"https".equalsIgnoreCase(scheme)) {
                        Log.w(TAG, "Esquema bloqueado no popup OAuth: " + scheme);
                        return true;
                    }
                    if (isAllowedInAppHost(uri.getHost())) {
                        return false;
                    }
                    openInExternalBrowser(url);
                    return true;
                }

                @Override
                public void onPageFinished(WebView v, String url) {
                    CookieManager.getInstance().flush();
                }

                @Override
                public void onReceivedSslError(WebView v, SslErrorHandler h, SslError e) {
                    h.cancel();
                }
            });

            popupWebView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onCloseWindow(WebView window) {
                    closePopupDialog();
                    CookieManager.getInstance().flush();
                    if (webView != null) {
                        webView.reload();
                    }
                }
            });

            popupDialog = new Dialog(MainActivity.this, android.R.style.Theme_Material_NoActionBar);
            popupDialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            FrameLayout wrapper = new FrameLayout(MainActivity.this);
            wrapper.addView(popupWebView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
            ));

            TextView closeBtn = new TextView(MainActivity.this);
            closeBtn.setText("✕ Fechar");
            closeBtn.setTextColor(Color.WHITE);
            closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
            GradientDrawable closeBg = new GradientDrawable();
            closeBg.setColor(Color.parseColor("#CC1F2937"));
            closeBg.setCornerRadius(dpToPx(16));
            closeBtn.setBackground(closeBg);
            closeBtn.setPadding(dpToPx(12), dpToPx(6), dpToPx(12), dpToPx(6));
            FrameLayout.LayoutParams closeLp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP | Gravity.END
            );
            closeLp.topMargin = dpToPx(16);
            closeLp.rightMargin = dpToPx(16);
            closeBtn.setOnClickListener(v -> closePopupDialog());
            wrapper.addView(closeBtn, closeLp);

            popupDialog.setContentView(wrapper);
            popupDialog.setOnDismissListener(d -> {
                if (popupWebView != null) {
                    try { popupWebView.destroy(); } catch (Exception ignored) {}
                    popupWebView = null;
                }
            });
            popupDialog.show();

            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(popupWebView);
            resultMsg.sendToTarget();
            return true;
        }

        @Override
        public void onCloseWindow(WebView window) {
            closePopupDialog();
        }

        @Override
        public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
            if (MainActivity.this.filePathCallback != null) {
                MainActivity.this.filePathCallback.onReceiveValue(null);
            }
            MainActivity.this.filePathCallback = filePathCallback;
            try {
                Intent intent = fileChooserParams.createIntent();
                startActivityForResult(intent, FILE_CHOOSER_REQUEST_CODE);
                return true;
            } catch (Exception e) {
                MainActivity.this.filePathCallback = null;
                return false;
            }
        }
    }
}
