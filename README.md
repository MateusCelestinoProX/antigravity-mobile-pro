# Google Antigravity Mobile Pro (`v3.2.0-pro`)

Cliente Android nativo endurecido para **Google Antigravity** (`https://antigravity.google.com/`), com suporte completo a login Google OAuth/SSO, popups de autenticação, gerenciamento seguro de contas e `KeepAliveService`.

## Correções da Auditoria (`v3.2.0-pro`)

- **Eliminada race condition no startup:** `SessionMigrator.migrateLegacyBrokenSessionIfNeeded()` agora só carrega `ServiceLogin` após concluir `CookieManager.removeAllCookies()` na main thread.
- **Hardening de WebView & popups OAuth:** bloqueado esquema `data:` no frame principal e esquemas não-HTTPS no popup OAuth (mantendo `about:blank` transitório).
- **Bridge nativa endurecida:** validação estrita de e-mail por regex, rate limiting e proteção contra callbacks após `onDestroy()`.
- **UX & estabilidade:** pull-to-refresh restrito a `antigravity.google.com` com filtro de direção vertical, reposicionamento da pílula em `onConfigurationChanged`, limpeza segura de `NetworkStateListener` e `install_apk.sh` exigindo `-s <serial>` quando há múltiplos dispositivos ADB.
- **Pipeline seguro:** `build_apk.sh` usa `env:KS_PASS` / `env:KEY_PASS` (sem senhas nos argumentos do processo).

## Correções da Auditoria (`v3.1.0-pro`)

### Login e Autenticação Google
- **Fim da injeção de cookies estáticos corrompidos:** versões anteriores injetavam `assets/session_cookies.json` com cookies expirados e atributo `Domain=` em cookies `__Host-*` (violando RFC 6265 e travando o jar de autenticação do Chromium/WebView). A v3.1.0-pro realiza migração única para limpar o jar legado e usa apenas login oficial interativo.
- **Domínios SSO completos:** `shouldOverrideUrlLoading` agora mantém no app `google.com`, `google.com.br`, `accounts.youtube.com`, `googleapis.com`, `googleusercontent.com`, `gstatic.com`, `withgoogle.com`, `ggpht.com` e `1e100.net` com validação estrita de subdomínio (`equals` / `.domain`), impedindo que o fluxo de login escape para o navegador externo ou aceite domínios falsos (ex.: `evilgoogle.com`).
- **Suporte a popups OAuth (`window.open`):** `setSupportMultipleWindows(true)` + `onCreateWindow()` / `onCloseWindow()` em diálogo nativo.
- **User-Agent compatível:** remove `; wv` e `Version/x.y` para reduzir falsos bloqueios `disallowed_useragent`.
- **Fluxos oficiais de conta na pílula:** `Escolher Conta Google` (`AccountChooser`), `+ Entrar / Adicionar Conta Google` (`AddSession`), `Login Limpo` (limpa cookies + `WebStorage` + cache) e `Abrir no Chrome` (fallback para Passkey/FIDO2).
- **Watchdog isolado:** injetado exclusivamente em `https://antigravity.google.com/` (nunca interfere em `accounts.google.com`), sem retries em requisições `POST`/auth.

### Segurança
- `android:allowBackup="false"` e `android:fullBackupContent="false"`.
- `android:usesCleartextTraffic="false"` com `res/xml/network_security_config.xml` HTTPS-only.
- `setAllowFileAccess(false)`, `setAllowFileAccessFromFileURLs(false)`, `setAllowUniversalAccessFromFileURLs(false)`, `MIXED_CONTENT_NEVER_ALLOW`.
- Validação estrita de origem (`https://antigravity.google.com`) na bridge `AntigravityNative`.
- Removidos e-mails pessoais hardcoded, `assets/session_cookies.json`, `antigravity.keystore` e senhas de assinatura do repositório.
- `KeepAliveService` com teto de segurança no WakeLock e limpeza garantida em `onDestroy`.

## Build

Defina as variáveis `KS_PATH`, `KS_ALIAS`, `KS_PASS`, `KEY_PASS` (ou crie `~/.android/antigravity-mobile.env` localmente — nunca versione esse arquivo):

```bash
./build_apk.sh
```

O APK assinado é gerado em `dist/antigravity-mobile-pro.apk`.

## Aviso de Segurança

Versões antigas deste repositório público incluíam um arquivo `antigravity.keystore` com senha hardcoded. Essa chave foi removida do repositório atual; recomenda-se não confiar em APKs assinados com a chave antiga. O `Antigravity Tools Android` foi migrado para uma nova keystore privada exclusiva.
