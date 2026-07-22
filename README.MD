# MultiplatformNavigationApp

### Web Distribution
Build web distribution: `./gradlew :webApp:composeCompatibilityBrowserDistribution`  
Deploy a dir `webApp/build/dist/composeWebCompatibility/productionExecutable` to a web server  

### JS Browser
Run the browser application: `./gradlew :webApp:jsBrowserDevelopmentRun`  

### Wasm Browser
Run the browser application: `./gradlew :webApp:wasmJsBrowserDevelopmentRun`  

## Web routing for Voyager

This project demonstrates a lightweight way to keep [Voyager](https://voyager.adriel.cafe/) navigation in sync with
the browser's address bar on the Compose Multiplatform web target (JS/WasmJs) — deep links, back/forward, nested
tab stacks, and an auth gate for protected screens, all without Compose HTML.

**Where to look:** everything lives under
[`sharedUI/src/commonMain/kotlin/navigation/voyager/web/screens/navigation`](sharedUI/src/commonMain/kotlin/navigation/voyager/web/screens/navigation) —
see that package's own [README.md](sharedUI/src/commonMain/kotlin/navigation/voyager/web/screens/navigation/README.md)
for the full breakdown. The entry point is
[`App.kt`](sharedUI/src/commonMain/kotlin/navigation/voyager/web/App.kt).

### Architecture at a glance

```mermaid
graph TD
    A["window.location / History API"] -->|"WebHistoryController"| B["NavigationTreeHolder"]
    B -->|"navigateTo(path)"| C["parseRoute"]
    C -->|"ParsedRoute"| B
    B -->|"navigator.replaceAll(...)"| D["Voyager Navigator (root)"]
    D -->|"AppNavigator"| E["Voyager Navigator (nested, per tab)"]
    E -->|"addNestedNavigator"| B
    B -->|"onNavigatorsChanged"| A
    F["RouteNode (implemented by each screen)"] -->|"key / create / nestedRegistry"| C
    G["SplashScreen"] -->|"resolveAuthGate"| B
    H["LoginScreen"] -->|"completeLogin"| B
```

### Key classes

| Class | Role |
|---|---|
| `RouteNode` | Interface a `Screen` implements to describe its own URL segment (`key`), how to rebuild itself from segments (`create`), and whether it opens a nested level (`opensNestedLevel`/`nestedRegistry`) or requires auth (`requiresAuth`). |
| `RouteRegistry` | `typealias` for `List<RouteNode>` — the set of screens valid at one navigation level. Built via `routeRegistry(...)`, which fails fast on duplicate keys. |
| `parseRoute` / `buildPath` | Pure functions: URL string ↔ per-level screen stacks (`ParsedRoute`). No Compose, no browser APIs involved. |
| `WebHistoryController` | `expect`/`actual` — the only place touching `window.location`/`History API`. |
| `NavigationTreeHolder` | Single app-wide state holder. Syncs Voyager stacks with the URL in both directions; also owns the async-mount race (`pendingPath`) and the auth-gate redirect flow (`authRedirectTarget`). |
| `NavigationTreeHolderObserver` | `@Composable` that wires the holder to Compose effects and to `WebHistoryController`'s `popstate` listener. |
| `AppNavigator` / `AppTab` | Wraps a nested Voyager `Navigator` (e.g. each tab's own stack) and registers/unregisters it with the holder as it mounts/unmounts. |
| `SplashScreen` / `LoginScreen` / `AuthRepository` | Example auth gate: `SplashScreen` holds a protected deep link until an async session check resolves; unauthorized requests are parked on `/Login` and resumed after `AuthRepository.login()`. |

For the full story — the problems each piece solves and why — see the article
https://medium.com/p/aece7387daf1?postPublishedType=initial
