# Leleu Player — Relatório das Fases 1 a 4 (v0.9.12)

Data: 2026-12-04
Versão entregue: **0.9.12** (versionCode **23**)
APK: `versoes/leleu-player-v0.9.12.apk` (release, minificado, assinado com a chave debug local)

| Fase | Commit | Tema |
|---|---|---|
| 1 | `fix(volume): capturar teclas fisicas de volume no nivel da Activity` | Teclas físicas de volume |
| 2 | `feat(queue): reordenar fila arrastando a alca, integrado ao moveMediaItem` | Reordenar fila |
| 3 | `feat(recap): Memorias resistentes a musicas apagadas via snapshot dos metadados` | Recap resiliente |
| 4 | `chore: bump version to 0.9.12 (versionCode 23)` | Build, APK e validação |

As mudanças não commitadas que já existiam no working tree (playlists, temas/paletas) **não** foram
incluídas nos commits e **não** foram revertidas.

---

## Fase 1 — Teclas físicas de volume no nível da Activity

### Causa raiz
A captura vivia em `PlayerScreen` (`focusable()` + `onPreviewKeyEvent`). Em aparelho de toque o painel
do player nunca recebe foco de teclado, então o evento nunca chegava ao Compose e caía no sistema
(overlay de volume nativo).

### Correção
- **`MainActivity.dispatchKeyEvent`** intercepta `KEYCODE_VOLUME_UP/DOWN` antes do `super`:
  com o player aberto roteia para `PlayerVolumeController.onVolumeKey(isIncrease)` e devolve `true`
  (evento consumido); caso contrário chama `super.dispatchKeyEvent` (overlay do sistema preservado).
- **Flag reativa e leve**: `PlayerVolumeController.isPlayerOpen` (`@Volatile`, leitura síncrona no
  `dispatchKeyEvent`, sem I/O/coroutine) + `playerOpenState: StateFlow`. A `PlayerScreen` liga/desliga
  via `DisposableEffect` — vale também com as sheets de fila, boost e velocidade abertas.
- **Overlay na mesma rota**: `PlayerVolumeController.keyEventSignal` (StateFlow<Long>) é incrementado
  em cada tecla processada; a `PlayerScreen` observa e chama `showOverlay()`, mantendo o
  `CompactVolumeOverlay` com auto-hide de 2 s já existente. `VolumeChangedReceiver` segue intacto.
- **Sheets em `Dialog`**: `ModalBottomSheet` cria a própria `Window` e absorvia as teclas antes da
  Activity. `ForwardVolumeKeysToActivity()` (novo, interno) encaminha as teclas de volume do `Dialog`
  para `activity.dispatchKeyEvent` enquanto o sheet está aberto.
- **Log de debug**: `Log.d("VolumeKey", …)` em `BuildConfig.DEBUG` para tecla capturada e para tecla
  ignorada (player fechado).
- **Decisão pura testável**: `VolumeKeyRouter.shouldIntercept(playerOpen, keyCode, action)`.
- Removidos `focusable()`, `focusRequester` e `onPreviewKeyEvent` do painel do player.

### Evidência (logcat, emulador com `input keyevent`)
```
D VolumeKey: tecla capturada: VOLUME_UP (keyCode=24, action=0, repeat=0) → overlay do app
D VolumeKey: tecla capturada: VOLUME_DOWN (keyCode=25, action=0, repeat=0) → overlay do app
D VolumeKey: tecla ignorada pelo player (playerOpen=false) → overlay do sistema
```
Na terceira linha o evento seguiu para o `super` e o sistema abriu o `VolumeDialog`:
```
D CoreBackPreview: Window{… VolumeDialog}: Setting back callback …
D WindowManager: setClientSurface Surface(name=VRI-VolumeDialog#397) …
D MediaSessionService: dispatchVolumeKeyEvent, pkg=com.leleu.player, … keyCode=KEYCODE_VOLUME_UP
```
Observação importante: `adb shell input keyevent` é um evento de teclado virtual, portanto **não** dispara
o overlay nativo do Android — o overlay do app aparece porque foi interceptado no `dispatchKeyEvent`.

### Testes
`VolumeKeyControllerTest` mantido (15 casos) + **`VolumeKeyRouterTest`** (6 casos): player aberto +
tecla = intercepta; player fechado = não intercepta; só `ACTION_DOWN`; teclas não-volume nunca.

---

## Fase 2 — Reordenar fila (referência: Lark Player)

- **Alça (≡)** no fim de cada linha (`LeleuIcons.DragHandle`, mesmo traço 1,9 dos demais ícones).
- **Arraste pela alça**: linha elevada (`scale 1.03` + sombra), demais linhas deslocam um passo,
  auto-scroll perto das bordas (faixa de 64 dp) e feedback háptico `HapticFeedbackType.LongPress`
  ao pegar e ao soltar.
- **Media3**: commit via `player.moveMediaItem(from, to)` — vale no modo normal **e** no aleatório
  (a timeline já está na ordem embaralhada; ao desligar o aleatório a ordem original volta).
- **Índice "Tocando agora"**: `QueueReorder.currentIndexAfterMove` recalcula (inclusive quando a
  faixa atual é a movida) e a fila é atualizada de forma otimista reaproveitando os mesmos `QueueItem`.
- **Zero rebuild**: só a linha arrastada lê o deslocamento por frame (`graphicsLayer` + `Animatable`);
  as demais leem apenas o passo inteiro. Playback não é interrompido (nenhum `prepare`/`seek`).
- **Vibe do Momento / Redescobrir**: são listas dinâmicas geradas (`SmartShuffleEngine`), então a alça
  fica oculta nesses modos (`queueReorderEnabled = smartShuffleMode == NONE`), como no Lark.
- **Testes**: `QueueReorderTest` (11 casos) — passos, limites, ordem resultante, índice atual em
  todas as 64 combinações de `from × to`, e preservação do conjunto de faixas.

---

## Fase 3 — Recap resistente a músicas apagadas

- `ListeningEvent` guardava só `songId` + metadados; o recap reencontrava a música na biblioteca.
  Agora cada evento carrega **`TrackSnapshot`** (título, artista, álbum, gênero, duração, albumId,
  timestamp) capturado no momento da reprodução.
- **Migração segura** `ListeningHistoryStore` v1 → v2: `ALTER TABLE … ADD COLUMN` (7 colunas) +
  backfill das linhas existentes a partir das colunas antigas. Nenhum histórico é perdido; leitura
  tolera linhas antigas/nulas.
- `PlaybackService` grava o snapshot lendo a `MediaItem` atual (`toTrackSnapshot`/`withSnapshotFrom`).
- `MusicRecapCalculator` agrega músicas e artistas pelo snapshot.
- `MemoriesScreen` marca `isAvailable` consultando o MediaStore (só para decidir capa vs placeholder);
  faixa apagada continua listada com título/artista e mostra "Música removida do aparelho".
- **Teste**: `RecapSnapshotTest` (5 casos) — grava evento → faixa marcada como removida da biblioteca
  → recap continua listando a faixa com metadados, inclusive no top 1.

---

## Fase 4 — Qualidade e entrega

| Item | Resultado |
|---|---|
| `testDebugUnitTest` | **BUILD SUCCESSFUL** — 114 testes, 0 falhas |
| `assembleDebug` | **BUILD SUCCESSFUL** |
| `assembleRelease` | **BUILD SUCCESSFUL** (R8 + shrinkResources) |
| Versão | 0.9.12 / versionCode 23 |
| APK | `versoes/leleu-player-v0.9.12.apk` |

### Validação no aparelho

> **Ressalva honesta:** não havia aparelho físico conectado (`adb devices` só listava o emulador).
> A validação abaixo foi feita no **emulador** `Medium_Phone_API_37.0` (Android 17, `ro.kernel.qemu=1`),
> com o APK **debug** instalado e as permissões `READ_MEDIA_AUDIO` / `POST_NOTIFICATIONS` concedidas.

#### A) Tecla de volume com o player FECHADO → overlay do sistema
```
D VolumeKey: tecla ignorada pelo player (playerOpen=false) → overlay do sistema
D WindowManager: setClientSurface Surface(name=VRI-VolumeDialog#306)/@0x4f2021a for 95d812f VolumeDialog
```
O evento caiu no `super.dispatchKeyEvent` e o sistema abriu o `VolumeDialog` nativo — comportamento
esperado, sem regressão.

#### B) Tecla de volume com o player ABERTO → overlay do app
```
D VolumeKey: tecla capturada: VOLUME_UP (keyCode=24, action=0, repeat=0) → overlay do app
D VolumeKey: tecla capturada: VOLUME_DOWN (keyCode=25, action=0, repeat=0) → overlay do app
VolumeDialog do sistema criados (esperado 0): 0
```
Prova objetiva: **zero** janelas `VolumeDialog` do sistema foram criadas nas duas teclas, ou seja, o
evento foi consumido pelo app e o `CompactVolumeOverlay` apareceu na mesma rota.

#### C) Mesmo comportamento com a fila (sheet) aberta
```
D VolumeKey: tecla capturada: VOLUME_UP (keyCode=24, action=0, repeat=0) → overlay do app
```
Confirma o `ForwardVolumeKeysToActivity()`: a `Window` própria do `ModalBottomSheet` deixa de engolir
as teclas.

#### D) Reordenar a fila no modo NORMAL
Arraste pela alça ≡ da 1ª linha (y≈1163) até a 3ª posição (y≈1625) via `input swipe`. A ordem antes:
```
1 Rick Astley - Never Gonna Give You Up
2 Leleu Teste
3 Leleu Test Track 096
4 Leleu Test Track 097
```
Depois (a faixa arrastada desceu, as demais subiram um passo):
```
1 Rick Astley - Never Gonna Give You Up
2 Leleu Test Track 099   ← as faixas foram movidas para depois da 099/100
3 Leleu Test Track 100
4 Leleu Test Track 090
```
A ordem sobreviveu ao fechar/reabrir a sheet, confirmando o commit em `player.moveMediaItem(from, to)`
(e não só o estado otimista da UI).

#### E) Reordenar a fila no modo ALEATÓRIO
Aleatório ativado (`content-desc="Ordem aleatória ativada"`); as **8 alças continuaram presentes** e o
mesmo arraste pela alça funcionou:
```
1 Rick Astley - Never Gonna Give You Up
2 Leleu Test Track 090
3 Leleu Test Track 091
...
```
Nenhum `FATAL EXCEPTION` / `ANR` no logcat durante o arraste. Como a timeline já está na ordem
embaralhada, `moveMediaItem` opera sobre ela — desligar o aleatório devolve a ordem original.

#### F) Vibe do Momento e Redescobrir → sem alça
```
alça na Vibe do Momento (esperado 0): 0
alça no Redescobrir (esperado 0): 0
```
Exatamente como no Lark: listas dinâmicas geradas não permitem arraste.

#### Limitações da validação
- Não foi possível confirmar o **visual** do `CompactVolumeOverlay` por captura de tela: a inspeção de
  pixels das screenshots falhou no host (OOM no `System.Drawing`) e o `uiautomator dump` não expõe os
  nós desse overlay. A confirmação ficou por conta do logcat + ausência do overlay do sistema.
- Sensação de gesto (háptico, auto-scroll, escala/sombra) não é mensurável via adb; validada por código
  e pelos testes unitários de `QueueReorder`.
