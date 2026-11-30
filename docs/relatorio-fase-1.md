# Leleu Player — Relatório da Fase 1 (diagnóstico)

Data: 2026-11-30
Versão analisada: `0.9.7` (versionCode 18) — código em `app/src/main`
Nenhuma alteração de código foi feita nesta fase.

---

## 1. Ambiente

| Item | Estado |
|---|---|
| Build de referência | `:app:assembleDebug` + `:app:testDebugUnitTest` — **BUILD SUCCESSFUL** (34 s, tarefas em cache) |
| Dispositivo físico | **nenhum conectado** (`adb devices` só lista emulador) |
| Emulador usado | `Medium_Phone_API_37.0` — 1080×2400 px, densidade 420 (411×914 dp retrato / 914×411 dp paisagem), GPU por software (swiftshader) |
| Git | **não instalado** (`git` não está no PATH) e **não existe repositório** (`.git` ausente na pasta do projeto e na raiz do workspace) |
| Ferramentas de design | ver seção 2 |

Consequência direta: `git status`, `git log --oneline -30`, `git branch -a`, `git log --all` e os diffs das tentativas v0.9.1–0.9.4 **não puderam ser executados**. O que existe é `versoes/` com 19 APKs (v0.9.1 … v0.9.7) — artefatos, sem histórico. A causa de cada falha foi reconstruída por (a) notas de regressão deixadas no próprio código e (b) reprodução empírica no emulador.

---

## 2. Fase 0 — skills de design

| Skill pedida | Situação |
|---|---|
| Impeccable (impeccable.style) | **Instalado** em `.opencode/skills/impeccable` (+ `/impeccable` em `.opencode/commands/`), com `reference/android.md`, `animate.md`, `polish.md` etc. |
| Emil Design Engineering (github.com/emilkowalski) | **Instalado** — 28 skills (`emil-design-eng`, `gestures`, `animate`, `animation-performance`, `choreograph`, `learn-taste`…) |
| Taste Skill (github.com/Leonxlnx) | **Instalado** como `.opencode/skills/design-taste-frontend` |
| Vercel Web Design Guidelines | A URL informada (`github.com/vercel-labs2`) devolve 404. Instalado o equivalente oficial: `vercel-labs/agent-skills` → `web-design-guidelines` |
| "Faça as interfaces ficarem melhores" | Coberto por `emil/improve-animations`, `emil/find-animation-opportunities`, `emil/learn-taste` e `impeccable/polish` |
| ThinkUI (thinkui.xyz) | **Não instalável**: MCP hospedado que exige conta e API key (paga, trial de 3 dias). Nenhuma chave disponível. |
| Anti UI Slop (uizze.com) | **Não instalável**: MCP/coleção com login. |

Instalações feitas por download do repositório (o `npx skills add` depende de `git`, que não existe na máquina) e copiadas para `.opencode/skills`.

---

## 3. Stack detectado

- **Kotlin** puro (70 arquivos `.kt`, ~562 KB), **Jetpack Compose** (nenhum layout XML de tela; só o widget usa `res/layout`).
- AGP 9.5.2 / Kotlin 2.4.21 / Compose BOM 2026.09.00 (Compose 1.12.1, Material3 1.4.0).
- `minSdk 26`, `compileSdk/targetSdk 37`, Java 17.
- Media3 1.11.1 (ExoPlayer + MediaSession + `MediaSessionService`), **Palette 1.0.0 já em uso**, Navigation Compose 2.10.2, DataStore.
- Tema próprio (`LeleuTheme`) sobre Material3, 9 paletas + dinâmica (Android 12+), tipografia SansSerif com display Black.

---

## 4. Mapa da UI atual

| Peça | Onde | Como |
|---|---|---|
| Player fullscreen | `feature/playback/PlayerScreen.kt` (1.373 linhas) | **Destino de navegação** (`LeleuDestinations.Player`), não é Activity/Dialog/BottomSheet. Entrada: `fadeIn(200) + slideInVertically(200) { it/14 }`. Saída: `fadeOut(140)`, com `ExitTransition.None` quando a saída vem do swipe. |
| Mini-player | `components/MiniPlayer.kt` | Barra dentro da `Column` da `LibraryScreen`; clique → `navController.navigate(Player)`. Sem shared element (a transição é o fade+slide acima). |
| Letras — retrato | `PlayerScreen` → `AnimatedContent` → `SynchronizedLyricsPanel` | Alterna com a capa pelo ícone da top bar; caixa `aspectRatio(1f)`; `LazyColumn` com auto-scroll e seek por toque. |
| Letras — paisagem | `LandscapePlayerContent` (coluna direita) | **Sempre visível**, `snapToCurrentOnMount = true` (posiciona na linha atual no 1º frame), vinil girando à esquerda. |
| Detecção de orientação | `BoxWithConstraints` + `LocalConfiguration.orientation` ou `maxWidth > maxHeight` | Sem `layout-land`: é Compose. |
| Rotação | `AndroidManifest` já tem `configChanges="orientation|screenSize|screenLayout|smallestScreenSize"` | Activity **não** é recriada; `LyricsCache` (singleton) evita reler/re-parsear. |
| Arrastar para baixo | `PlayerScreen` — `pointerInput` + `mutableFloatStateOf` + `graphicsLayer{ translationY }` | Só retrato; fecha por distância (>35% da altura) ou fling (>650 dp/s). |

### Por que as tentativas antigas falharam (reconstruído)

1. **v0.9.1/0.9.2 — letras "sumindo"**: `LyricsCache` guardava resultado vazio; uma leitura transitória marcava a faixa como "sem letra" e a letra só voltava reiniciando o app. O código atual documenta e corrige isso em `LyricsCache.kt` e `LyricsLoader.kt` ("Regras que evitam a regressão da v0.9.2").
2. **Paisagem — painel montando do início**: sem `snapToCurrentOnMount`, o `LazyColumn` nascia na linha 0 e o `animateScrollToItem` "passeava" até a linha atual; na prática o usuário via o começo da letra e concluía que não funcionava.
3. **Paisagem — altura zero/reuso do layout retrato**: o painel retrato vive dentro de um `AnimatedContent` com `aspectRatio(1f)`; reaproveitá-lo em paisagem (altura ~300 dp) esmaga o painel. Hoje existe um ramo dedicado (`LandscapePlayerContent`).
4. **Recriação de Activity**: antes do `configChanges`, girar destruía a tela e o `MediaController` reconectava; a letra piscava. Hoje não recria.
5. **Arrastar (2 tentativas)**: a implementação atual é funcional, mas é "pós-toque" (ver D5–D9). As tentativas anteriores provavelmente morreram em conflito de gestos (o `pointerInput` de tela inteira disputa com o `Slider` e com o `LazyColumn` das letras) e em animação não interrompível.

---

## 5. O que foi verificado no emulador (evidência)

Áudio de teste: `Leleu Teste.wav` (96 s) + `Leleu Teste.lrc` (14 linhas sincronizadas) empurrados para `/sdcard/Music`.

| # | Teste | Resultado |
|---|---|---|
| 1 | Abrir player (retrato) | OK — capa/placeholder, título, artista, progresso, transporte, dock de velocidade, fila 1/102 |
| 2 | Tocar ícone de letras (retrato) | **OK** — linha ativa destacada e sincronizada, auto-scroll funcionando |
| 3 | Girar para paisagem | **OK nas letras** — painel à direita, linha ativa correta, sem perder estado |
| 4 | Girar de volta para retrato | **OK** — letra e posição preservadas (cache) |
| 5 | Fila em paisagem | Abre como *side sheet* (comportamento M3 para telas largas) e permite trocar de faixa |
| 6 | Flink para baixo (retrato) | Fecha e volta para a biblioteca; mini-player presente e reproduzindo |
| 7 | Arrasto curto (retrato) | Volta para o topo (spring), como esperado |

### Defeitos reais encontrados em paisagem (comprovados por screenshot)

- **D1 — Vinil transborda o próprio slot.** O disco (~330 dp) ultrapassa a área disponível (~290 dp), invade a top bar, fica por baixo da barra de progresso e é cortado pelas bordas da tela. Causa: `SpinningVinylCover` recebe `Modifier.fillMaxSize()` e aplica `.aspectRatio(1f)` **depois** de `fillMaxSize` — as restrições chegam tensas (min == max), o `aspectRatio` não consegue honrar 1:1 e cai no fallback `maxWidth × maxHeight`; o disco interno usa `fillMaxSize(0.84f)` dessa caixa inflada. A coluna ainda tem `graphicsLayer()` sem clip, então o excesso aparece.
- **D2 — Botão de letras morto em paisagem**: `onLyricsClick` só age se `!isLandscape`, mas o botão aparece ativo (destacado). Controle que não faz nada.
- **D3 — Hierarquia apertada**: com 411 dp de altura, metadados (título 24 sp), progresso, transporte e painel competem; falta uma variante compacta por altura.
- **D4 — Insets duplicados**: `LeleuApp` aplica `windowInsetsPadding(WindowInsets.safeDrawing)` e `PlayerScreen` aplica `statusBarsPadding()` + `navigationBarsPadding()` de novo → ~96 dp perdidos de 411 dp, o que agrava D1.

### Defeitos reais no arrastar (leitura de código)

- **D5** Sem física de velocidade: decide fechar/voltar por limiar e anima com `tween(180, FastOutSlowInEasing)` — exatamente a "animação pós-touch" que o briefing proíbe.
- **D6** Não é interrompível: não há `Animatable`; um novo toque durante o assentamento não cancela a animação em curso.
- **D7** `pointerInput(showQueueSheet)` reinicia o detector quando a fila abre/fecha (gesto em andamento é perdido); `onDragStart` não cancela animações pendentes.
- **D8** `swipeDragState.isDragging` é lido dentro do visualizador e do painel de letras → recomposição dessas subárvores no início/fim do gesto, e o `LaunchedEffect` de auto-scroll reinicia em cada borda.
- **D9** Zero feedback de progresso do descarte: o fundo não escurece/encolhe, não se vê a biblioteca por baixo — o gesto parece desconectado.
- **D10** Só existe em retrato e só quando `showBackButton`; o `pointerInput` cobre também o `Slider` e os botões (vertical, então quase sempre ok, mas é frágil).

### Medição de jank — ressalva importante

`dumpsys gfxinfo` no emulador com GPU por software reporta 100% de frames "janky" (mediana 300 ms, picos de 1.450 ms) — número **não representativo** de hardware real. Um ANR ocorreu uma vez ao abrir o player logo após instalar (log: capa `LARGE` 1024×1024 decodificada em 1.446 ms no emulador); não se repetiu. Conclusão: jank deve ser medido no aparelho físico (Redmi Note 12S) com `Profile GPU rendering`/`gfxinfo framestats`; no emulador só serve comparação relativa A/B.

---

## 6. Arquivos que serão modificados

### Fase 2 — letras em paisagem (correção da causa raiz)
| Arquivo | Mudança |
|---|---|
| `feature/playback/components/LyricsAndVinyl.kt` | `SpinningVinylCover`: dimensionar por `min(largura, altura)` (BoxWithConstraints/`size(side)`), sem `fillMaxSize()` + `aspectRatio` conflitantes; `clipToBounds` na área do vinil. |
| `feature/playback/PlayerScreen.kt` | `LandscapePlayerContent`: rebalancear colunas (vinil com peso limitado, controles fixos), remover insets duplicados (`statusBarsPadding/navigationBarsPadding`), botão de letras coerente em paisagem (oculto ou com ação real), variante compacta por altura. |
| `feature/playback/components/AudioVisualizer.kt` | Nenhuma mudança prevista (verificar altura 0 em paisagem). |

### Fase 3 — arrastar para baixo (zero jank)
| Arquivo | Mudança |
|---|---|
| `feature/playback/PlayerScreen.kt` | Trocar o bloco de swipe por `Animatable<Float>` + `Modifier.draggable(orientation = Vertical, startDragImmediately)` com `velocityTracker`; `animateTo`/`animateDecay` com `spring(stiffness = MediumLow)` e "velocity inheritance"; `onDragStarted` cancela animação em curso; offset lido só dentro de `graphicsLayer`; estado `isDragging` isolado em `State<Boolean>` lido apenas por folhas. |
| `navigation/LeleuNavHost.kt` | Manter `skipPlayerExitTransition` e o pop; eventualmente mover o gatilho de dismiss para um callback estável. |
| (novo) `feature/playback/components/PlayerSheetDrag.kt` | Opcional: encapsular o gesto (estado + modifier) para testabilidade e reuso retrato/paisagem. |

### Fase 4 — redesign visual + motion
| Arquivo | Mudança |
|---|---|
| `core/design/theme/Motion.kt` (novo) | Tokens: `LeleuEasing = CubicBezierEasing(0.82f, 0f, 0.18f, 1f)`, durações 280–450 ms, `spring` padrão; respeitar "remover animações" do sistema. |
| `feature/playback/PlayerScreen.kt` | Troca de faixa (capa com scale/slide via `AnimatedContent`), micro-interações de toque, morph Play/Pause, seekbar customizada, tipografia (título bold / artista 70%), gradiente da capa com contraste. |
| `feature/playback/components/MiniPlayer.kt` | `SharedTransitionLayout`/`AnimatedContent`-style expansão contínua da capa+título para o player (ou MotionLayout equivalente em Compose). |
| `feature/playback/components/PlaybackModeControls.kt` | Micro-interações dos toggles. |
| `core/design/theme/Theme.kt`, `Color.kt` | Tokens de gradiente/blur e opacidades (sem trocar as paletas existentes). |
| `core/design/component/LeleuIconButton.kt` | Feedback de toque (scale 0.94 com spring curto). |

**Não serão tocados:** `PlaybackService.kt`, `PlaybackViewModel.kt`, `PlaybackSessionTracker.kt`, `ListeningProgress.kt`, `data/lyrics/*`, `SmartShuffleEngine`, `Equalizer*`, `widget/*`, manifest, `strings.xml` (a menos que surja texto novo).

---

## 7. Riscos

| Risco | Impacto | Mitigação |
|---|---|---|
| Sem git/repositório | Sem rollback nem commits por fase | Instalar Git portátil e `git init` + commit de baseline (decisão pendente) |
| Sem aparelho físico | Jank e "Profile GPU rendering" não validáveis de verdade | Validar no emulador (relativo) + checklist para o Redmi; nenhuma mudança de lógica de áudio |
| Emulador lento (GPU software) | Falsos positivos de jank/ANR | A/B com o mesmo build base; medir no device quando disponível |
| `SharedTransitionLayout` + Navigation Compose | Pode conflitar com o `ExitTransition.None` do swipe | Implementar a expansão dentro da própria rota do player (sem depender do NavHost) se houver conflito |
| Palette/blur no main thread | ANR (já observado 1×) | Manter `Palette` em `Dispatchers.Default`, bitmap reduzido (256 px), cache por faixa; blur via `RenderEffect` (API 31+) com fallback de gradiente |
| Gestos (slider × drag vertical × LazyColumn) | Regressão de usabilidade | `draggable` só na área do "corpo" (não nos controles) e nested scroll preservado |
| Comportamento M3 `ModalBottomSheet` em paisagem | Side sheet inesperado na fila/velocidade | Fora do escopo, mas anotado; não alterar nesta rodada |

---

## 8. Plano de validação (por fase, antes de cada commit)

1. `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.
2. Emulador: instalar, abrir biblioteca → tocar faixa de teste → **retrato** (capa, letras, transporte) → **paisagem** (letras sincronizadas, vinil contido, sem sobreposição) → voltar a retrato (estado preservado).
3. Swipe: arrasto curto (volta), arrasto longo (fecha), fling (fecha), toque durante o assentamento (interrompe e volta).
4. Reprodução: play/pause, próxima/anterior, seek, fila, notificação, tela de bloqueio (inalterados).
5. `dumpsys gfxinfo` A/B no emulador; no aparelho, ativar "Profile GPU rendering" e comparar.

---

## 9. Conclusão

- As **letras em paisagem já funcionam** em 0.9.7 (comprovado). O que resta em paisagem é **layout**: o vinil transborda e atropela a top bar/seekbar (D1), há insets duplicados (D4) e um botão morto (D2).
- O **arrastar para baixo funciona**, mas é pós-toque e não interrompível (D5–D9) — é aqui que está o jank percebido.
- Nada em `PlaybackService`, `PlaybackViewModel` ou no pipeline de letras precisa mudar.

Aguardando aprovação para iniciar a Fase 2.
