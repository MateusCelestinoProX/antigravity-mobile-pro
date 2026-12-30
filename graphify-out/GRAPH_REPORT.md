# Graph Report - antigravity-mobile-pro  (2026-12-30)

## Corpus Check
- 9 files · ~18,328 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 142 nodes · 296 edges · 9 communities (7 shown, 2 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `273fa797`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Google Antigravity Mobile Pro (`v3.1.0-pro`)
- 2. Soluções Implementadas no Antigravity Mobile Pro
- KeepAliveService
- MainActivity.java
- MainActivity
- Override
- .isAntigravityOrigin
- build_apk.sh
- install_apk.sh

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 53 edges
2. `KeepAliveService` - 16 edges
3. `AntigravityWebViewClient` - 8 edges
4. `AntigravityWebChromeClient` - 8 edges
5. `AntigravityNativeBridge` - 6 edges
6. `NetworkStateListener` - 5 edges
7. `2. Soluções Implementadas no Antigravity Mobile Pro` - 5 edges
8. `SessionMigrator` - 4 edges
9. `🏛️ Documentação de Engenharia e Arquitetura: Antigravity Mobile Pro` - 4 edges
10. `1. Análise da Causa Raiz: Por que a WebAPK Original Falha?` - 4 edges

## Surprising Connections (you probably didn't know these)
- `MainActivity` --implements--> `NetworkStateListener`  [EXTRACTED]
  src/com/mateuscelestino/antigravitymobile/MainActivity.java → src/com/mateuscelestino/antigravitymobile/KeepAliveService.java

## Import Cycles
- None detected.

## Communities (9 total, 2 thin omitted)

### Community 0 - "Google Antigravity Mobile Pro (`v3.1.0-pro`)"
Cohesion: 0.29
Nodes (6): Aviso de Segurança, Build, Correções da Auditoria (`v3.1.0-pro`), Google Antigravity Mobile Pro (`v3.1.0-pro`), Login e Autenticação Google, Segurança

### Community 1 - "2. Soluções Implementadas no Antigravity Mobile Pro"
Cohesion: 0.17
Nodes (11): 1. Análise da Causa Raiz: Por que a WebAPK Original Falha?, 2. Soluções Implementadas no Antigravity Mobile Pro, 3. Especificação do Pipeline de Compilação, A. Foreground Service e Locks de Hardware, A. Suspensão de Abas e Congelamento de Timers, B. Interceptação e Watchdog de WebSocket na Camada Web, B. O Problema da Detecção de Queda (`navigator.onLine`), C. Descarte de Tabelas NAT de Operadoras Celulares (RRC Idle State) (+3 more)

### Community 2 - "KeepAliveService"
Cohesion: 0.16
Nodes (11): android.app.Notification, android.app.Service, android.content.Intent, android.net.ConnectivityManager, android.os.IBinder, NetworkCallback, Intent, Override (+3 more)

### Community 3 - "MainActivity.java"
Cohesion: 0.10
Nodes (21): android.app.Activity, android.app.Dialog, android.content.Context, android.graphics.Bitmap, android.net.http.SslError, android.net.Uri, android.os.Handler, android.webkit.ConsoleMessage (+13 more)

### Community 5 - "MainActivity"
Cohesion: 0.15
Nodes (6): android.os.Bundle, android.widget.TextView, OnClickListener, Intent, MainActivity, TextView

### Community 6 - "Override"
Cohesion: 0.14
Nodes (7): android.os.Message, Dialog, NetworkStateListener, Override, WebView, WebChromeClient, WebViewClient

### Community 9 - "build_apk.sh"
Cohesion: 0.50
Nodes (3): JAVA_HOME, PATH, build_apk.sh script

## Knowledge Gaps
- **16 isolated node(s):** `build_apk.sh script`, `JAVA_HOME`, `PATH`, `install_apk.sh script`, `A. Suspensão de Abas e Congelamento de Timers` (+11 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 30 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **2 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `MainActivity` to `KeepAliveService`, `MainActivity.java`, `Override`, `.isAntigravityOrigin`?**
  _High betweenness centrality (0.364) - this node is a cross-community bridge._
- **Why does `KeepAliveService` connect `KeepAliveService` to `Override`?**
  _High betweenness centrality (0.127) - this node is a cross-community bridge._
- **Why does `NetworkStateListener` connect `Override` to `KeepAliveService`, `MainActivity`?**
  _High betweenness centrality (0.093) - this node is a cross-community bridge._
- **What connects `build_apk.sh script`, `JAVA_HOME`, `PATH` to the rest of the system?**
  _16 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `MainActivity.java` be split into smaller, more focused modules?**
  _Cohesion score 0.0957983193277311 - nodes in this community are weakly interconnected._
- **Should `Override` be split into smaller, more focused modules?**
  _Cohesion score 0.13970588235294118 - nodes in this community are weakly interconnected._