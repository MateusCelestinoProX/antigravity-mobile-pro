# Arquitetura Técnica — Google Antigravity Mobile Pro (`v3.2.0-pro`)

## Visão Geral

Cliente Android nativo (SDK 26–34, zero dependências Gradle/AndroidX) para `https://antigravity.google.com/` com foco em autenticação Google OAuth confiável, estabilidade de conexão em segundo plano e isolamento de segurança.

## Componentes

- [`MainActivity.java`](src/com/mateuscelestino/antigravitymobile/MainActivity.java): WebView endurecida, allowlist estrita de domínios SSO Google, suporte a popups OAuth (`onCreateWindow`), seletor/gerenciador de contas via pílula arrastável, bridge nativa com validação de origem e rate limiting, e watchdog isolado em `antigravity.google.com`.
- [`SessionMigrator.java`](src/com/mateuscelestino/antigravitymobile/SessionMigrator.java): migração única de limpeza do jar legado de cookies corrompidos (`v3.2.0`, schema `320`) com callback sincronizado na main thread. Nenhum cookie é embutido ou injetado via `assets/`.
- [`KeepAliveService.java`](src/com/mateuscelestino/antigravitymobile/KeepAliveService.java): Foreground Service (`dataSync`) com `PARTIAL_WAKE_LOCK` (teto de 6h), `WIFI_MODE_FULL_LOW_LATENCY` e `NetworkCallback` com limpeza segura do listener.

## Segurança

- `android:allowBackup="false"`, `android:fullBackupContent="false"`, `android:usesCleartextTraffic="false"`.
- `res/xml/network_security_config.xml`: HTTPS obrigatório com âncoras de sistema.
- `shouldOverrideUrlLoading` (principal e popup OAuth): permite apenas `https://` em domínios Google permitidos (e `about:blank` transitório); bloqueia `data:`, `javascript:` e esquemas desconhecidos.
- `setAllowFileAccess(false)`, `setAllowFileAccessFromFileURLs(false)`, `setAllowUniversalAccessFromFileURLs(false)`, `MIXED_CONTENT_NEVER_ALLOW`.
- `build_apk.sh` usa variáveis de ambiente via `env:KS_PASS` / `env:KEY_PASS` (sem senhas visíveis na linha de comando nem keystore no repositório).

## Build e Instalação

```bash
./build_apk.sh
./install_apk.sh -s <adb-serial>
```
