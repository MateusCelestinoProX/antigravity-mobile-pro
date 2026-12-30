# Graph Report - antigravity-mobile-pro  (2026-12-30)

## Corpus Check
- 9 files · ~17,877 words
- Verdict: corpus is large enough that graph structure adds value.

## Summary
- 146 nodes · 317 edges · 9 communities (7 shown, 2 thin omitted)
- Extraction: 100% EXTRACTED · 0% INFERRED · 0% AMBIGUOUS
- Token cost: 0 input · 0 output

## Graph Freshness
- Built from commit: `ee85229d`
- Run `git rev-parse HEAD` and compare to check if the graph is stale.
- Run `graphify update .` after code changes (no API cost).

## Community Hubs (Navigation)
- Google Antigravity Mobile Pro (`v3.2.0-pro`)
- Arquitetura Técnica — Google Antigravity Mobile Pro (`v3.2.0-pro`)
- KeepAliveService
- android.webkit.WebView
- MainActivity
- Override
- .showAccountSelectorDialog
- build_apk.sh
- install_apk.sh

## God Nodes (most connected - your core abstractions)
1. `MainActivity` - 58 edges
2. `KeepAliveService` - 17 edges
3. `AntigravityWebViewClient` - 8 edges
4. `AntigravityWebChromeClient` - 8 edges
5. `NetworkStateListener` - 6 edges
6. `AntigravityNativeBridge` - 6 edges
7. `SessionMigrator` - 6 edges
8. `Arquitetura Técnica — Google Antigravity Mobile Pro (`v3.2.0-pro`)` - 5 edges
9. `Google Antigravity Mobile Pro (`v3.2.0-pro`)` - 5 edges
10. `Correções da Auditoria (`v3.1.0-pro`)` - 3 edges

## Surprising Connections (you probably didn't know these)
- `MainActivity` --implements--> `NetworkStateListener`  [EXTRACTED]
  src/com/mateuscelestino/antigravitymobile/MainActivity.java → src/com/mateuscelestino/antigravitymobile/KeepAliveService.java

## Import Cycles
- None detected.

## Communities (9 total, 2 thin omitted)

### Community 0 - "Google Antigravity Mobile Pro (`v3.2.0-pro`)"
Cohesion: 0.25
Nodes (7): Aviso de Segurança, Build, Correções da Auditoria (`v3.1.0-pro`), Correções da Auditoria (`v3.2.0-pro`), Google Antigravity Mobile Pro (`v3.2.0-pro`), Login e Autenticação Google, Segurança

### Community 1 - "Arquitetura Técnica — Google Antigravity Mobile Pro (`v3.2.0-pro`)"
Cohesion: 0.33
Nodes (5): Arquitetura Técnica — Google Antigravity Mobile Pro (`v3.2.0-pro`), Build e Instalação, Componentes, Segurança, Visão Geral

### Community 2 - "KeepAliveService"
Cohesion: 0.13
Nodes (12): android.app.Notification, android.app.Service, android.content.Intent, android.net.ConnectivityManager, android.os.IBinder, NetworkCallback, Intent, Override (+4 more)

### Community 3 - "android.webkit.WebView"
Cohesion: 0.12
Nodes (12): android.content.Context, android.graphics.Bitmap, android.net.http.SslError, android.os.Handler, android.webkit.SslErrorHandler, android.webkit.WebResourceError, android.webkit.WebResourceRequest, android.webkit.WebView (+4 more)

### Community 5 - "MainActivity"
Cohesion: 0.12
Nodes (14): android.app.Activity, android.app.Dialog, android.content.res.Configuration, android.net.Uri, android.os.Bundle, android.webkit.ValueCallback, android.widget.ProgressBar, android.widget.RelativeLayout (+6 more)

### Community 6 - "Override"
Cohesion: 0.13
Nodes (9): android.os.Message, android.webkit.ConsoleMessage, android.webkit.WebChromeClient, Dialog, AntigravityWebChromeClient, Override, WebView, WebChromeClient (+1 more)

### Community 9 - "build_apk.sh"
Cohesion: 0.40
Nodes (4): JAVA_HOME, KEY_PASS, PATH, build_apk.sh script

## Knowledge Gaps
- **14 isolated node(s):** `build_apk.sh script`, `JAVA_HOME`, `PATH`, `KEY_PASS`, `install_apk.sh script` (+9 more)
  These have ≤1 connection - possible missing edges or undocumented components. (Counts symbols only; 28 node(s) total have ≤1 connection when file, concept and rationale nodes are included.)
- **2 thin communities (<3 nodes) omitted from report** — run `graphify query` to explore isolated nodes.

## Suggested Questions
_Questions this graph is uniquely positioned to answer:_

- **Why does `MainActivity` connect `MainActivity` to `KeepAliveService`, `android.webkit.WebView`, `Override`, `.showAccountSelectorDialog`?**
  _High betweenness centrality (0.406) - this node is a cross-community bridge._
- **Why does `KeepAliveService` connect `KeepAliveService` to `Override`?**
  _High betweenness centrality (0.130) - this node is a cross-community bridge._
- **Why does `NetworkStateListener` connect `KeepAliveService` to `MainActivity`, `Override`?**
  _High betweenness centrality (0.100) - this node is a cross-community bridge._
- **What connects `build_apk.sh script`, `JAVA_HOME`, `PATH` to the rest of the system?**
  _14 weakly-connected nodes found - possible documentation gaps or missing edges._
- **Should `KeepAliveService` be split into smaller, more focused modules?**
  _Cohesion score 0.13 - nodes in this community are weakly interconnected._
- **Should `android.webkit.WebView` be split into smaller, more focused modules?**
  _Cohesion score 0.12 - nodes in this community are weakly interconnected._
- **Should `MainActivity` be split into smaller, more focused modules?**
  _Cohesion score 0.12258064516129032 - nodes in this community are weakly interconnected._