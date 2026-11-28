# Graph Report - antigravity-mobile-pro  (2026-11-27)

## Corpus Check
- 9 files · ~18,438 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 142 nodes · 245 edges · 11 communities (7 shown, 4 thin omitted)
- Extraction: 99% EXTRACTED · 1% INFERRED · 0% AMBIGUOUS · INFERRED: 2 edges (avg confidence: 0.8)
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `9c692216`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- 🚀 Antigravity Mobile Pro
- 2. Soluções Implementadas no Antigravity Mobile Pro
- KeepAliveService
- Override
- .configureWebView
- MainActivity
- NetworkStateListener
- AntigravityNativeBridge
- build_apk.sh
- install_apk.sh
- MainActivity.java

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 45 edges
2. `KeepAliveService` - 17 edges
3. `AntigravityNativeBridge` - 11 edges
4. `AntigravityWebViewClient` - 8 edges
5. `🚀 Antigravity Mobile Pro` - 8 edges
6. `✨ Principais Diferenciais e Otimizações` - 7 edges
7. `NetworkStateListener` - 5 edges
8. `AntigravityWebChromeClient` - 5 edges
9. `2. Soluções Implementadas no Antigravity Mobile Pro` - 5 edges
10. `🏛️ Documentação de Engenharia e Arquitetura: Antigravity Mobile Pro` - 4 edges

## Surprising Connections (you probably didn't know these)
- `MainActivity` --implements--> `NetworkStateListener`  [EXTRACTED]
  src/com/mateuscelestino/antigravitymobile/MainActivity.java → src/com/mateuscelestino/antigravitymobile/KeepAliveService.java

## Import Cycles
- None detected.

## Communities (11 total, 4 thin omitted)

### Community 0 - "🚀 Antigravity Mobile Pro"
Cohesion: 0.11
Nodes (17): 1. Compilar o APK, 1. Daemon Permanente de Hardware (`KeepAliveService`), 2. Auto-Cura de Conexão e Auto-Clicker de DOM, 2. Instalar e Blindar no Celular via ADB, 3. Stealth Radio Keep-Alive (Prevenção de Queda da Torre/Roteador), 4. Sanitização de User-Agent & Isolamento de Contas, 5. Pull-to-Refresh Nativo com Resposta Háptica, 6. Prevenção de Fechamento Acidental (+9 more)

### Community 1 - "2. Soluções Implementadas no Antigravity Mobile Pro"
Cohesion: 0.17
Nodes (11): 1. Análise da Causa Raiz: Por que a WebAPK Original Falha?, 2. Soluções Implementadas no Antigravity Mobile Pro, 3. Especificação do Pipeline de Compilação, A. Foreground Service e Locks de Hardware, A. Suspensão de Abas e Congelamento de Timers, B. Interceptação e Watchdog de WebSocket na Camada Web, B. O Problema da Detecção de Queda (`navigator.onLine`), C. Descarte de Tabelas NAT de Operadoras Celulares (RRC Idle State) (+3 more)

### Community 2 - "KeepAliveService"
Cohesion: 0.16
Nodes (11): android.app.Notification, android.app.Service, android.content.Intent, android.net.ConnectivityManager, android.os.IBinder, NetworkCallback, Intent, Override (+3 more)

### Community 3 - "Override"
Cohesion: 0.13
Nodes (12): android.net.Uri, android.webkit.ValueCallback, android.webkit.WebChromeClient, android.webkit.WebResourceError, android.webkit.WebResourceRequest, android.webkit.WebView, android.webkit.WebViewClient, FileChooserParams (+4 more)

### Community 5 - "MainActivity"
Cohesion: 0.17
Nodes (3): Handler, MainActivity, TextView

### Community 9 - "build_apk.sh"
Cohesion: 0.50
Nodes (3): JAVA_HOME, PATH, build_apk.sh script

### Community 13 - "MainActivity.java"
Cohesion: 0.18
Nodes (9): android.app.Activity, android.graphics.Bitmap, android.os.Bundle, android.os.Handler, android.os.Vibrator, android.view.MotionEvent, android.view.View, android.widget.ProgressBar (+1 more)

## Knowledge Gaps
- **26 isolated node(s):** `build_apk.sh script`, `JAVA_HOME`, `PATH`, `install_apk.sh script`, `A. Suspensão de Abas e Congelamento de Timers` (+21 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 40 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **4 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `MainActivity` to `KeepAliveService`, `Override`, `.configureWebView`, `NetworkStateListener`, `AntigravityNativeBridge`, `MainActivity.java`?**
  _High betweenness centrality (0.342) - this node is a cross-community bridge._
- **Why does `KeepAliveService` connect `KeepAliveService` to `MainActivity.java`, `NetworkStateListener`?**
  _High betweenness centrality (0.124) - this node is a cross-community bridge._
- **Why does `AntigravityNativeBridge` connect `AntigravityNativeBridge` to `.configureWebView`, `MainActivity`?**
  _High betweenness centrality (0.067) - this node is a cross-community bridge._
- **What connects `build_apk.sh script`, `JAVA_HOME`, `PATH` to the rest of the system?**
  _26 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `🚀 Antigravity Mobile Pro` be split into smaller, more focused modules?**
  _Cohesion score 0.1111111111111111 - nodes in this community are weakly interconnected._
- **Should `Override` be split into smaller, more focused modules?**
  _Cohesion score 0.12681159420289856 - nodes in this community are weakly interconnected._