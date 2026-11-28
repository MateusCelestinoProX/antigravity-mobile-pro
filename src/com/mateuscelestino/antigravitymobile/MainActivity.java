package com.mateuscelestino.antigravitymobile;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.Toast;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.ScrollView;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import com.mateuscelestino.antigravitymobile.KeepAliveService;
import com.mateuscelestino.antigravitymobile.MainActivity;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/* loaded from: classes.dex */
public class MainActivity extends Activity implements KeepAliveService.NetworkStateListener {
    private static final String BASE_URL = "https://antigravity.google.com/";
    private static final String DEFAULT_ACCOUNT_EMAIL = "mateuscelestinopro@gmail.com";
    private static final String KEY_ALL_ACCOUNTS = "all_saved_accounts";
    private static final String DEFAULT_ACCOUNTS_SEED = "mateuscelestinopro@gmail.com;mateusgomes6667@gmail.com;serjaoberranteiro0111@gmail.com;carlinhosamacavalos19@gmail.com;drogadinhoodaalameda@gmail.com;senhorelrond@gmail.com;senhoragaladriel3@gmail.com;mcp6667@proton.me";
    private static final int FILE_CHOOSER_REQUEST_CODE = 2026;
    private static final String KEY_LAST_ACCOUNT_EMAIL = "last_account_email";
    private static final String KEY_LAST_AUTHUSER = "last_authuser";
    private static final String KEY_LAST_URL = "last_workspace_url";
    private static final String PREFS_NAME = "antigravity_prefs";
    private static final float PULL_THRESHOLD_DP = 130.0f;
    private static final String TAG = "AntigravityMainActivity";
    private ValueCallback<Uri[]> filePathCallback;
    private Handler handler;
    private ProgressBar progressBar;
    private float pullThresholdPx;
    private Vibrator vibrator;
    private WebView webView;
    private TextView accountSwitcherButton;
    private float touchStartY = 0.0f;
    private boolean isPulling = false;
    private boolean isReconnecting = false;
    private long lastReconnectTime = 0;
    private boolean isInitialStartup = true;
    private boolean isActivityVisible = false;
    private boolean pendingReconnectOnResume = false;

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        super.onCreate(bundle);
        configureWindowDecorations();
        setContentView(R.layout.activity_main);
        this.pullThresholdPx = getResources().getDisplayMetrics().density * PULL_THRESHOLD_DP;
        this.vibrator = (Vibrator) getSystemService("vibrator");
        this.webView = (WebView) findViewById(R.id.webview);
        this.progressBar = (ProgressBar) findViewById(R.id.progress_bar);
        this.handler = new Handler(Looper.getMainLooper());
        startPersistentService();
        configureWebView();
        configureTouchAndGestures();
        setupAccountSwitcherButton();
        if (bundle == null) {
            String resolveInitialUrl = resolveInitialUrl();
            Log.i(TAG, "Carregando URL inicial com última conta ativa: " + resolveInitialUrl);
            this.webView.loadUrl(resolveInitialUrl);
            this.handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (MainActivity.this.isActivityVisible) {
                        MainActivity.this.showAccountSelectorDialog(true);
                    }
                }
            }, 500L);
        } else {
            this.webView.restoreState(bundle);
        }
        startWatchdogLoop();
        startStealthRadioKeepAlive();
    }

    private int dpToPx(int dp) {
        return (int) (getResources().getDisplayMetrics().density * dp);
    }

    private void setupAccountSwitcherButton() {
        RelativeLayout rootLayout = (RelativeLayout) findViewById(R.id.root_layout);
        if (rootLayout == null) return;

        this.accountSwitcherButton = new TextView(this);
        updateAccountSwitcherButtonText(getLastAccountEmail());
        this.accountSwitcherButton.setTextColor(0xFFF8FAFC);
        this.accountSwitcherButton.setTextSize(12.5f);
        this.accountSwitcherButton.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));

        // Formato elegante em Widget de cápsula com cor secundária vermelha
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.RECTANGLE);
        bg.setColor(0xF00D1117);
        bg.setCornerRadius(dpToPx(22));
        bg.setStroke(dpToPx(2), 0xFFEF4444);
        this.accountSwitcherButton.setBackground(bg);

        int padH = dpToPx(16);
        int padV = dpToPx(9);
        this.accountSwitcherButton.setPadding(padH, padV, padH, padV);

        // Posicionamento no cantinho inferior direito com margem de segurança
        RelativeLayout.LayoutParams params = new RelativeLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
        params.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
        params.bottomMargin = dpToPx(32);
        params.rightMargin = dpToPx(16);
        this.accountSwitcherButton.setLayoutParams(params);
        if (Build.VERSION.SDK_INT >= 21) {
            this.accountSwitcherButton.setElevation(dpToPx(10));
        }

        this.accountSwitcherButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                triggerHapticFeedback();
                showAccountSelectorDialog(false);
            }
        });

        rootLayout.addView(this.accountSwitcherButton);
    }

    private void updateAccountSwitcherButtonText(String email) {
        if (this.accountSwitcherButton == null) return;
        String display = email;
        if (display.contains("@")) {
            display = display.substring(0, display.indexOf("@"));
        }
        if (display.length() > 14) {
            display = display.substring(0, 14) + "…";
        }
        String icon = "👤 ";
        String arrow = " ▾";
        String fullText = icon + display + arrow;
        SpannableString spannable = new SpannableString(fullText);
        int iconLen = icon.length();
        int arrowLen = arrow.length();
        // Ícone e seta na cor secundária vermelha, texto em branco acetinado
        spannable.setSpan(new ForegroundColorSpan(0xFFEF4444), 0, iconLen, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        spannable.setSpan(new ForegroundColorSpan(0xFFF8FAFC), iconLen, fullText.length() - arrowLen, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        spannable.setSpan(new ForegroundColorSpan(0xFFEF4444), fullText.length() - arrowLen, fullText.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        this.accountSwitcherButton.setText(spannable);
    }

    private List<String> getSavedAccountsList() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, 0);
        String raw = prefs.getString(KEY_ALL_ACCOUNTS, DEFAULT_ACCOUNTS_SEED);
        Set<String> set = new LinkedHashSet<>();

        String last = getLastAccountEmail();
        if (last != null && !last.isEmpty()) {
            set.add(last.trim().toLowerCase());
        }

        if (raw != null) {
            String[] parts = raw.split(";");
            for (String p : parts) {
                String clean = p.trim().toLowerCase();
                if (!clean.isEmpty() && clean.contains("@")) {
                    set.add(clean);
                }
            }
        }
        return new ArrayList<>(set);
    }

    public void addSavedAccount(String email) {
        if (email == null || !email.contains("@")) return;
        String clean = email.trim().toLowerCase();
        List<String> list = getSavedAccountsList();
        if (!list.contains(clean)) {
            list.add(clean);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(";");
            sb.append(list.get(i));
        }
        getSharedPreferences(PREFS_NAME, 0).edit().putString(KEY_ALL_ACCOUNTS, sb.toString()).apply();
    }

    public void selectAndLoadAccount(String email) {
        if (email == null || email.trim().isEmpty()) return;
        String clean = email.trim().toLowerCase();
        saveLastAccountEmail(clean);
        addSavedAccount(clean);
        updateAccountSwitcherButtonText(clean);
        String targetUrl = buildSelectorUrl(clean);
        Log.i(TAG, "Alternando para conta: " + clean + " -> " + targetUrl);
        this.webView.loadUrl(targetUrl);
    }

    public void showAccountSelectorDialog(final boolean isInitial) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setBackgroundColor(0xFF0B0F19);
        int p = dpToPx(18);
        container.setPadding(p, p, p, p);

        TextView titleView = new TextView(this);
        titleView.setText("Google Antigravity");
        titleView.setTextColor(0xFFFFFFFF);
        titleView.setTextSize(20.0f);
        titleView.setTypeface(null, Typeface.BOLD);
        container.addView(titleView);

        TextView subView = new TextView(this);
        subView.setText("Selecione a conta para acessar o workspace:");
        subView.setTextColor(0xFF94A3B8);
        subView.setTextSize(13.5f);
        subView.setPadding(0, dpToPx(4), 0, dpToPx(14));
        container.addView(subView);

        ScrollView scrollView = new ScrollView(this);
        LinearLayout listLayout = new LinearLayout(this);
        listLayout.setOrientation(LinearLayout.VERTICAL);

        final String currentActive = getLastAccountEmail();
        final List<String> accounts = getSavedAccountsList();
        final AlertDialog dialog = builder.setView(container).create();

        for (final String acc : accounts) {
            final boolean isCurrent = acc.equalsIgnoreCase(currentActive);
            LinearLayout itemLayout = new LinearLayout(this);
            itemLayout.setOrientation(LinearLayout.HORIZONTAL);
            itemLayout.setGravity(Gravity.CENTER_VERTICAL);

            GradientDrawable itemBg = new GradientDrawable();
            if (isCurrent) {
                itemBg.setColor(0xFF1E293B);
                itemBg.setStroke(dpToPx(1), 0xFFEF4444);
            } else {
                itemBg.setColor(0xFF131C2E);
                itemBg.setStroke(dpToPx(1), 0xFF243248);
            }
            itemBg.setCornerRadius(dpToPx(12));
            itemLayout.setBackground(itemBg);

            int itemPad = dpToPx(12);
            itemLayout.setPadding(itemPad, itemPad, itemPad, itemPad);

            LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            );
            itemLp.bottomMargin = dpToPx(8);
            itemLayout.setLayoutParams(itemLp);

            TextView emailView = new TextView(this);
            emailView.setText(acc);
            emailView.setTextColor(isCurrent ? 0xFFEF4444 : 0xFFF1F5F9);
            emailView.setTextSize(13.5f);
            emailView.setTypeface(null, isCurrent ? Typeface.BOLD : Typeface.NORMAL);

            LinearLayout.LayoutParams emailLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.0f);
            emailView.setLayoutParams(emailLp);
            itemLayout.addView(emailView);

            if (isCurrent) {
                TextView badge = new TextView(this);
                badge.setText("ÚLTIMA USADA");
                badge.setTextColor(0xFFEF4444);
                badge.setTextSize(9.5f);
                badge.setTypeface(null, Typeface.BOLD);

                GradientDrawable badgeBg = new GradientDrawable();
                badgeBg.setColor(0x33EF4444);
                badgeBg.setCornerRadius(dpToPx(6));
                badge.setBackground(badgeBg);
                badge.setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(2));
                itemLayout.addView(badge);
            }

            itemLayout.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    triggerHapticFeedback();
                    dialog.dismiss();
                    selectAndLoadAccount(acc);
                }
            });

            listLayout.addView(itemLayout);
        }

        TextView addBtn = new TextView(this);
        addBtn.setText("+ Conectar com outro e-mail");
        addBtn.setTextColor(0xFFEF4444);
        addBtn.setTextSize(13.5f);
        addBtn.setGravity(Gravity.CENTER);
        addBtn.setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10));
        addBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
                showAddAccountInputDialog();
            }
        });
        listLayout.addView(addBtn);

        scrollView.addView(listLayout);
        container.addView(scrollView);

        dialog.show();
    }

    private void showAddAccountInputDialog() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert);
        builder.setTitle("Adicionar Conta Google");

        final EditText input = new EditText(this);
        input.setHint("exemplo@gmail.com");
        input.setTextColor(0xFFFFFFFF);
        input.setHintTextColor(0xFF64748B);
        input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        int p = dpToPx(16);
        input.setPadding(p, p, p, p);
        builder.setView(input);

        builder.setPositiveButton("Acessar", new DialogInterface.OnClickListener() {
            @Override
            public void onClick(DialogInterface dialog, int which) {
                String val = input.getText().toString();
                if (val != null && val.contains("@")) {
                    selectAndLoadAccount(val.trim());
                }
            }
        });
        builder.setNegativeButton("Cancelar", null);
        builder.show();
    }

    private String resolveInitialUrl() {
        String string = getSharedPreferences(PREFS_NAME, 0).getString(KEY_LAST_URL, null);
        String lastAccountEmail = getLastAccountEmail();
        if (string != null && !string.isEmpty()) {
            if (string.contains("error") || string.contains("instance-disconnected")) {
                return buildSelectorUrl(lastAccountEmail);
            }
            return string;
        }
        return buildSelectorUrl(lastAccountEmail);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String buildSelectorUrl(String str) {
        if (str != null && !str.trim().isEmpty()) {
            try {
                return "https://antigravity.google.com/?authuser=" + URLEncoder.encode(str.trim(), StandardCharsets.UTF_8.toString());
            } catch (Exception e) {
                return "https://antigravity.google.com/?authuser=" + str.trim();
            }
        }
        return BASE_URL;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public String getLastAccountEmail() {
        return getSharedPreferences(PREFS_NAME, 0).getString(KEY_LAST_ACCOUNT_EMAIL, DEFAULT_ACCOUNT_EMAIL);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void saveLastAccountEmail(String str) {
        if (str == null || str.trim().isEmpty() || !str.contains("@")) {
            return;
        }
        String trim = str.trim().toLowerCase();
        SharedPreferences sharedPreferences = getSharedPreferences(PREFS_NAME, 0);
        if (!trim.equalsIgnoreCase(sharedPreferences.getString(KEY_LAST_ACCOUNT_EMAIL, ""))) {
            Log.i(TAG, "Última conta atualizada e persistida: " + trim);
            sharedPreferences.edit().putString(KEY_LAST_ACCOUNT_EMAIL, trim).apply();
            addSavedAccount(trim);
            updateAccountSwitcherButtonText(trim);
        }
    }

    private void configureWindowDecorations() {
        Window window = getWindow();
        window.clearFlags(67108864);
        window.addFlags(Integer.MIN_VALUE);
        window.setStatusBarColor(-16777216);
        window.setNavigationBarColor(-16777216);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(true);
        }
    }

    private void startPersistentService() {
        try {
            KeepAliveService.setNetworkListener(this);
            Intent intent = new Intent(this, (Class<?>) KeepAliveService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } catch (Exception e) {
            Log.e(TAG, "Falha ao iniciar KeepAliveService: " + e.getMessage());
        }
    }

    /* JADX WARN: Multi-variable type inference failed */
    private void configureWebView() {
        WebSettings settings = this.webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(-1);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= 26) {
            settings.setSafeBrowsingEnabled(true);
        }
        this.webView.setLayerType(2, null);
        if (Build.VERSION.SDK_INT >= 21) {
            settings.setMixedContentMode(0);
            settings.setOffscreenPreRaster(true);
        }
        settings.setUserAgentString(settings.getUserAgentString().replace("; wv", ""));
        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) {
            cookieManager.setAcceptThirdPartyCookies(this.webView, true);
        }
        SessionMigrator.applySessionCookies(this);
        this.webView.setBackgroundColor(-16777216);
        this.webView.addJavascriptInterface(new AntigravityNativeBridge(), "AntigravityNative");
        this.webView.setWebViewClient(new AntigravityWebViewClient());
        this.webView.setWebChromeClient(new AntigravityWebChromeClient());
    }

    private void configureTouchAndGestures() {
        this.webView.setOnTouchListener(new View.OnTouchListener() { // from class: com.mateuscelestino.antigravitymobile.MainActivity$$ExternalSyntheticLambda1
            @Override // android.view.View.OnTouchListener
            public final boolean onTouch(View view, MotionEvent motionEvent) {
                boolean lambda$configureTouchAndGestures$0;
                lambda$configureTouchAndGestures$0 = MainActivity.this.lambda$configureTouchAndGestures$0(view, motionEvent);
                return lambda$configureTouchAndGestures$0;
            }
        });
    }

    public /* synthetic */ boolean lambda$configureTouchAndGestures$0(android.view.View view, android.view.MotionEvent event) {
        int action = event.getAction();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
                if (this.webView.getScrollY() == 0) {
                    this.touchStartY = event.getY();
                    this.isPulling = true;
                } else {
                    this.isPulling = false;
                }
                break;
            case MotionEvent.ACTION_MOVE:
                if (this.isPulling && this.webView.getScrollY() == 0) {
                    float diff = event.getY() - this.touchStartY;
                    if (diff > 0.0f) {
                        float progress = Math.min(100.0f, (diff / this.pullThresholdPx) * 100.0f);
                        this.progressBar.setVisibility(View.VISIBLE);
                        this.progressBar.setProgress((int) progress);
                        if (diff >= this.pullThresholdPx) {
                            triggerHapticFeedback();
                        }
                    }
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (this.isPulling) {
                    float diff = event.getY() - this.touchStartY;
                    if (diff >= this.pullThresholdPx && this.webView.getScrollY() == 0) {
                        Log.i(TAG, "Pull-to-refresh disparado pelo usuário.");
                        triggerHapticFeedback();
                        performSmartReconnect(true);
                    } else {
                        this.progressBar.setVisibility(View.GONE);
                    }
                    this.isPulling = false;
                }
                break;
        }
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void triggerHapticFeedback() {
        Vibrator vibrator;
        try {
            if (Build.VERSION.SDK_INT >= 26 && (vibrator = this.vibrator) != null) {
                vibrator.vibrate(VibrationEffect.createOneShot(20L, -1));
            } else {
                WebView webView = this.webView;
                if (webView != null) {
                    webView.performHapticFeedback(4);
                }
            }
        } catch (Exception e) {
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* loaded from: classes.dex */
    public class AntigravityWebViewClient extends WebViewClient {
        private AntigravityWebViewClient() {
        }

        @Override // android.webkit.WebViewClient
        public void onPageStarted(WebView webView, String str, Bitmap bitmap) {
            super.onPageStarted(webView, str, bitmap);
            MainActivity.this.progressBar.setVisibility(0);
            extractAccountFromUrl(str);
        }

        @Override // android.webkit.WebViewClient
        public void onPageFinished(WebView webView, String str) {
            super.onPageFinished(webView, str);
            MainActivity.this.progressBar.setVisibility(8);
            extractAccountFromUrl(str);
            if (str != null && str.startsWith("https://antigravity.google.com") && !str.contains("error")) {
                MainActivity.this.getSharedPreferences(MainActivity.PREFS_NAME, 0).edit().putString(MainActivity.KEY_LAST_URL, str).apply();
            }
            CookieManager.getInstance().flush();
            MainActivity.this.injectWatchdogScript();
        }

        private void extractAccountFromUrl(String str) {
            if (str == null) {
                return;
            }
            try {
                String queryParameter = Uri.parse(str).getQueryParameter("authuser");
                if (queryParameter != null && queryParameter.contains("@")) {
                    MainActivity.this.saveLastAccountEmail(queryParameter);
                }
            } catch (Exception e) {
            }
        }

        @Override // android.webkit.WebViewClient
        public void onReceivedError(WebView webView, WebResourceRequest webResourceRequest, WebResourceError webResourceError) {
            super.onReceivedError(webView, webResourceRequest, webResourceError);
            if (webResourceRequest.isForMainFrame()) {
                Log.w(MainActivity.TAG, "Erro de rede no frame principal: " + String.valueOf(webResourceError.getDescription()));
            }
        }

        @Override // android.webkit.WebViewClient
        public boolean shouldOverrideUrlLoading(WebView webView, WebResourceRequest webResourceRequest) {
            Uri url = webResourceRequest.getUrl();
            String host = url.getHost();
            if (host != null && (host.endsWith("google.com") || host.endsWith("googleusercontent.com") || host.endsWith("googleapis.com"))) {
                return false;
            }
            try {
                MainActivity.this.startActivity(new Intent("android.intent.action.VIEW", url));
                return true;
            } catch (Exception e) {
                return false;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* loaded from: classes.dex */
    public class AntigravityWebChromeClient extends WebChromeClient {
        private AntigravityWebChromeClient() {
        }

        @Override // android.webkit.WebChromeClient
        public void onProgressChanged(WebView webView, int i) {
            if (i < 100) {
                MainActivity.this.progressBar.setProgress(i);
            } else {
                MainActivity.this.progressBar.setVisibility(8);
            }
        }

        @Override // android.webkit.WebChromeClient
        public boolean onShowFileChooser(WebView webView, ValueCallback<Uri[]> valueCallback, WebChromeClient.FileChooserParams fileChooserParams) {
            if (MainActivity.this.filePathCallback != null) {
                MainActivity.this.filePathCallback.onReceiveValue(null);
            }
            MainActivity.this.filePathCallback = valueCallback;
            try {
                MainActivity.this.startActivityForResult(fileChooserParams.createIntent(), MainActivity.FILE_CHOOSER_REQUEST_CODE);
                return true;
            } catch (Exception e) {
                MainActivity.this.filePathCallback = null;
                return false;
            }
        }
    }

    @Override // android.app.Activity
    protected void onActivityResult(int i, int i2, Intent intent) {
        Uri[] uriArr = null;
        if (i == FILE_CHOOSER_REQUEST_CODE) {
            if (this.filePathCallback != null) {
                if (i2 == -1 && intent != null) {
                    if (intent.getData() != null) {
                        uriArr = new Uri[]{intent.getData()};
                    } else if (intent.getClipData() != null) {
                        int itemCount = intent.getClipData().getItemCount();
                        Uri[] uriArr2 = new Uri[itemCount];
                        for (int i3 = 0; i3 < itemCount; i3++) {
                            uriArr2[i3] = intent.getClipData().getItemAt(i3).getUri();
                        }
                        uriArr = uriArr2;
                    }
                    this.filePathCallback.onReceiveValue(uriArr);
                    this.filePathCallback = null;
                    return;
                }
                uriArr = null;
                this.filePathCallback.onReceiveValue(uriArr);
                this.filePathCallback = null;
                return;
            }
            return;
        }
        super.onActivityResult(i, i2, intent);
    }

    /* loaded from: classes.dex */
    public class AntigravityNativeBridge {
        public AntigravityNativeBridge() {
        }

        @JavascriptInterface
        public void onInstanceDisconnected(boolean z) {
            Log.w(MainActivity.TAG, "[Bridge] Notificação 'Instance disconnected' recebida. Botão auto-clicado: " + z);
            MainActivity.this.triggerHapticFeedback();
            MainActivity mainActivity = MainActivity.this;
            final String buildSelectorUrl = mainActivity.buildSelectorUrl(mainActivity.getLastAccountEmail());
            MainActivity.this.getSharedPreferences(MainActivity.PREFS_NAME, 0).edit().putString(MainActivity.KEY_LAST_URL, buildSelectorUrl).apply();
            MainActivity.this.handler.postDelayed(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity$AntigravityNativeBridge$$ExternalSyntheticLambda2
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.AntigravityNativeBridge.this.lambda$onInstanceDisconnected$0(buildSelectorUrl);
                }
            }, 1500L);
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$onInstanceDisconnected$0(String str) {
            String url = MainActivity.this.webView.getUrl();
            if (url != null) {
                if (url.contains("instance-disconnected") || url.contains("/instance/")) {
                    Log.i(MainActivity.TAG, "Forçando navegação para o Seletor de Instâncias...");
                    MainActivity.this.webView.loadUrl(str);
                }
            }
        }

        @JavascriptInterface
        public void onAccountDetected(String str) {
            if (str != null && !str.trim().isEmpty()) {
                MainActivity.this.saveLastAccountEmail(str);
            }
        }

        @JavascriptInterface
        public void openAccountSelector() {
            MainActivity.this.handler.post(new Runnable() {
                @Override
                public void run() {
                    MainActivity.this.showAccountSelectorDialog(false);
                }
            });
        }

        @JavascriptInterface
        public void onConnectingHangDetected() {
            Log.w(MainActivity.TAG, "[Bridge] Travamento no handshake 'Connecting to instance' detectado.");
            MainActivity.this.handler.post(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity$AntigravityNativeBridge$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.AntigravityNativeBridge.this.lambda$onConnectingHangDetected$1();
                }
            });
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$onConnectingHangDetected$1() {
            MainActivity.this.performSmartReconnect(true);
        }

        @JavascriptInterface
        public void onSocketClosed(int i) {
            Log.w(MainActivity.TAG, "[Bridge] WebSocket fechado: " + i);
            if (i == 1006 || i == 1001 || i == 1005) {
                MainActivity.this.handler.postDelayed(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity$AntigravityNativeBridge$$ExternalSyntheticLambda1
                    @Override // java.lang.Runnable
                    public final void run() {
                        MainActivity.AntigravityNativeBridge.this.lambda$onSocketClosed$2();
                    }
                }, 800L);
            }
        }

        /* JADX INFO: Access modifiers changed from: private */
        public /* synthetic */ void lambda$onSocketClosed$2() {
            MainActivity.this.performSmartReconnect(false);
        }

        @JavascriptInterface
        public void log(String str) {
            Log.d(MainActivity.TAG, "[JS] " + str);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void injectWatchdogScript() {
        this.webView.evaluateJavascript("(function() {\n  if (window.__antigravitySentinelInjected) return;\n  window.__antigravitySentinelInjected = true;\n  console.log('[Sentinel Pro v3.0] Ativado com auto-cura de instâncias, conta persistente e keep-alive.');\n  \n  // 1. Interceptor de WebSocket nativo\n  if (window.WebSocket) {\n    const OriginalWS = window.WebSocket;\n    window.WebSocket = function(...args) {\n      const ws = new OriginalWS(...args);\n      ws.addEventListener('close', function(e) {\n        if (window.AntigravityNative) window.AntigravityNative.onSocketClosed(e.code);\n      });\n      return ws;\n    };\n    window.WebSocket.prototype = OriginalWS.prototype;\n  }\n  \n  // 2. Loop de verificação periódica de integridade e auto-recuperação\n  setInterval(function() {\n    if (document.hidden) return;\n    // A. Detecção ativa de conta logada no DOM do Google\n    try {\n      const accountElem = document.querySelector('[aria-label*=\"@\"], [data-email*=\"@\"], img[alt*=\"@\"]');\n      if (accountElem) {\n        const label = accountElem.getAttribute('aria-label') || accountElem.getAttribute('data-email') || accountElem.getAttribute('alt') || '';\n        const match = label.match(/([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})/);\n        if (match && match[1] && window.AntigravityNative) {\n          window.AntigravityNative.onAccountDetected(match[1]);\n        }\n      }\n    } catch(e) {}\n    \n    // B. Tratamento cirúrgico de 'Instance disconnected' / 'This instance is no longer connected'\n    const text = document.body ? document.body.innerText : '';\n    const isDisconnected = text.includes('Instance disconnected') || \n                           text.includes('This instance is no longer connected') || \n                           text.includes('Pick another one to continue') ||\n                           text.includes('Instância desconectada');\n    \n    if (isDisconnected) {\n      console.log('[Sentinel] Tela de Instância Desconectada detectada. Localizando seletor...');\n      let buttonClicked = false;\n      const buttons = document.querySelectorAll('button, [role=\"button\"], a');\n      for (let i = 0; i < buttons.length; i++) {\n        const bText = (buttons[i].innerText || buttons[i].getAttribute('aria-label') || '').toLowerCase();\n        if (bText.includes('instance selector') || bText.includes('seletor de inst') || bText.includes('pick another') || bText.includes('escolher outra')) {\n          console.log('[Sentinel] Auto-clicando em Go to Instance Selector...');\n          buttons[i].click();\n          buttonClicked = true;\n          break;\n        }\n      }\n      if (window.AntigravityNative) {\n        window.AntigravityNative.onInstanceDisconnected(buttonClicked);\n      }\n      return;\n    }\n    \n    // C. Auto-clique em botões tradicionais de Reconectar / Retry\n    const buttons = document.querySelectorAll('button, [role=\"button\"]');\n    for (let i = 0; i < buttons.length; i++) {\n      const label = (buttons[i].innerText || buttons[i].getAttribute('aria-label') || '').toLowerCase();\n      if (label.includes('reconnect') || label.includes('retry') || label.includes('reconectar') || label.includes('tentar novamente')) {\n        console.log('[Sentinel] Auto-clicando no botão de reconexão...');\n        buttons[i].click();\n        return;\n      }\n    }\n    \n    // D. Prevenção de travamento no handshake 'Connecting to instance...'\n    if (text.includes('Connecting to instance') || text.includes('Conectando à instância')) {\n      window.__connectingHangCount = (window.__connectingHangCount || 0) + 1;\n      if (window.__connectingHangCount >= 25) {\n        console.log('[Sentinel] Travamento em Connecting to instance detectado. Forçando renegociação...');\n        window.__connectingHangCount = 0;\n        if (window.AntigravityNative) {\n          window.AntigravityNative.onConnectingHangDetected();\n        }\n      }\n    } else {\n      window.__connectingHangCount = 0;\n    }\n  }, 1800);\n})();", null);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void performSmartReconnect(boolean z) {
        if (!this.isActivityVisible) {
            Log.i(TAG, "App em segundo plano. Postergando reconexão para o retorno ao primeiro plano.");
            this.pendingReconnectOnResume = true;
            return;
        }
        long currentTimeMillis = System.currentTimeMillis();
        if (currentTimeMillis - this.lastReconnectTime < (z ? 2500L : 5000L)) {
            return;
        }
        this.lastReconnectTime = currentTimeMillis;
        if (isNetworkConnected()) {
            Log.i(TAG, "Rede ativa e app visível. Executando reconexão resiliente...");
            this.webView.reload();
            return;
        }
        Log.w(TAG, "Sem conectividade física. Aguardando recuperação do sistema.");
    }

    private void startStealthRadioKeepAlive() {
        this.handler.postDelayed(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity.1
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.isActivityVisible && MainActivity.this.webView != null && MainActivity.this.isNetworkConnected()) {
                    MainActivity.this.webView.evaluateJavascript("(function() {\n  fetch('https://antigravity.google.com/generate_204', { mode: 'no-cors', cache: 'no-store' }).catch(function(){});\n  fetch('https://jetski-webchannel.googleapis.com/generate_204', { mode: 'no-cors', cache: 'no-store' }).catch(function(){});\n})();", null);
                }
                MainActivity.this.handler.postDelayed(this, 15000L);
            }
        }, 8000L);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean isNetworkConnected() {
        NetworkInfo activeNetworkInfo;
        try {
            ConnectivityManager connectivityManager = (ConnectivityManager) getSystemService("connectivity");
            if (connectivityManager == null || (activeNetworkInfo = connectivityManager.getActiveNetworkInfo()) == null) {
                return false;
            }
            return activeNetworkInfo.isConnected();
        } catch (Exception e) {
        }
        return false;
    }

    private void startWatchdogLoop() {
        this.handler.postDelayed(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity.2
            @Override // java.lang.Runnable
            public void run() {
                if (MainActivity.this.isActivityVisible && MainActivity.this.webView != null) {
                    MainActivity.this.injectWatchdogScript();
                }
                MainActivity.this.handler.postDelayed(this, 10000L);
            }
        }, 10000L);
    }

    @Override // com.mateuscelestino.antigravitymobile.KeepAliveService.NetworkStateListener
    public void onNetworkAvailable() {
        Log.i(TAG, "Notificação de rede disponível recebida do KeepAliveService.");
        if (this.isInitialStartup) {
            this.isInitialStartup = false;
        } else {
            this.handler.post(new Runnable() { // from class: com.mateuscelestino.antigravitymobile.MainActivity$$ExternalSyntheticLambda0
                @Override // java.lang.Runnable
                public final void run() {
                    MainActivity.this.lambda$onNetworkAvailable$1();
                }
            });
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public /* synthetic */ void lambda$onNetworkAvailable$1() {
        String url = this.webView.getUrl();
        if (url == null || url.isEmpty() || url.startsWith("data:") || url.startsWith("about:blank")) {
            this.webView.loadUrl(buildSelectorUrl(getLastAccountEmail()));
        } else {
            performSmartReconnect(true);
        }
    }

    @Override // com.mateuscelestino.antigravitymobile.KeepAliveService.NetworkStateListener
    public void onNetworkLost() {
        Log.w(TAG, "Notificação de rede perdida recebida.");
    }

    @Override // android.app.Activity
    public void onBackPressed() {
        if (this.webView.canGoBack()) {
            this.webView.goBack();
        } else {
            moveTaskToBack(true);
        }
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        this.isActivityVisible = true;
        WebView webView = this.webView;
        if (webView != null) {
            webView.onResume();
            CookieManager.getInstance().flush();
        }
        if (this.pendingReconnectOnResume) {
            this.pendingReconnectOnResume = false;
            Log.i(TAG, "Executando reconexão pendente ao retornar para o primeiro plano.");
            performSmartReconnect(true);
        }
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        this.isActivityVisible = false;
        if (this.webView != null) {
            this.webView.onPause();
            CookieManager.getInstance().flush();
        }
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        super.onDestroy();
        KeepAliveService.setNetworkListener(null);
    }
}
