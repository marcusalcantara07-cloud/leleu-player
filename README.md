# Leleu Player

Player de música local para Android, com identidade visual própria inspirada em
interfaces escuras, anime e jogos. Sem anúncios, sem cadastro, sem servidores e
sem acesso à internet: a reprodução acontece inteiramente no aparelho.

## Capturas de tela

| Biblioteca | Player | Configurações |
| :---: | :---: | :---: |
| <img src="docs/screenshots/library.png" alt="Biblioteca" width="240" /> | <img src="docs/screenshots/player.png" alt="Player" width="240" /> | <img src="docs/screenshots/settings.png" alt="Configurações" width="240" /> |

## Estado atual — versão 0.9.13 (`versionCode 24`)

Biblioteca real lendo o MediaStore, com permissão de áudio tratada, capas
incorporadas nos arquivos, busca, ordenação, mesclagem de aliases de artistas e
estados vazios honestos.

**Reprodução real com Media3/ExoPlayer:** tocar em uma música inicia a
reprodução, abre a tela do player e monta a fila com as músicas visíveis na
biblioteca. Há play/pause, próxima, anterior, barra de progresso com seek, fila
reordenável, crossfade, notificação e controle na tela de bloqueio. O áudio
continua em segundo plano, responde ao foco de áudio e pausa ao desconectar o fone.

**Acelerador:** `0,50x`, `0,75x`, `1,00x`, `1,25x`, `1,50x`, `1,75x`, `2,00x`.
A escolha aparece no player e nas configurações, é aplicada na hora, fica salva
no aparelho e é mantida ao trocar de música. O tom é preservado pelo
processador Sonic do ExoPlayer.

**Auto-EQ, Autoplay inteligente e Visualizador:** equalizador automático por
faixa (Auto-EQ), continuação automática com músicas semelhantes ao fim da fila
(Autoplay inteligente) e ondas reativas na tela do player durante a reprodução.

**Contagem persistente:** uma música entra em "Mais tocadas" somente depois que
metade da duração foi realmente ouvida. Pausa, buffering, seek e avanço manual
não somam; o máximo é uma contagem por sessão de reprodução.

**Playlists locais:** a aba Playlists traz "Músicas curtidas" e as playlists
criadas no aparelho, com capa da galeria (recorte quadrado) ou automática,
seleção múltipla de músicas, reprodução na ordem ou aleatória e edição completa.
Tudo fica no armazenamento privado do app; excluir uma playlist nunca apaga os
arquivos de áudio do aparelho.

**Volume integrado (estilo Lark Player):** com a tela do player aberta, as teclas
físicas de volume controlam o volume do sistema **e** o amplificador (100%–300%)
de forma contínua, sem abrir o overlay do sistema. Um overlay compacto
("Volume 85% • Boost 150%") aparece com `LeleuEasing` e some sozinho em ~2s.
Subir eleva primeiro o `STREAM_MUSIC`; em 100% do sistema, sobe o boost. Descer
reduz o boost primeiro; em 100%, volta a reduzir o volume do sistema. O overlay
também é acionável por toque (área de metadados e ícone de volume) e acompanha
mudanças externas de volume via `AUDIO_VOLUME_CHANGED_ACTION`. O sheet completo
de 100%–300% continua disponível no toque longo do ícone de volume.

## Requisitos

- Android Studio 2026.2.2 (ou compatível com AGP 9.5)
- JDK 17+ para compilar
- Android SDK Platform 37.0 + Build Tools 36.0.0

## Compilar e testar

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

APK gerado em `app\build\outputs\apk\debug\app-debug.apk`.

## Stack

| Item | Versão |
|---|---|
| Android Gradle Plugin | 9.5.2 |
| Gradle | 9.9.2 |
| Kotlin (KGP) | 2.4.21 |
| Compose BOM | 2026.09.00 (Compose 1.12.1 / Material3 1.4.0) |
| Media3 (ExoPlayer + Session) | 1.11.1 |
| JUnit (testes JVM) | 4.13.2 |
| compileSdk / targetSdk | 37 / 37 |
| minSdk | 26 |
| Navegação | Navigation Compose 2.10.2 |

O AGP 9 usa Kotlin embutido: o plugin `kotlin-android` **não** é aplicado. O KGP
é elevado no `build.gradle.kts` raiz para acompanhar o Compose Compiler.
O Media3 1.11.1 exige `compileSdk` 36 ou superior.

## Permissões

- `READ_MEDIA_AUDIO` no Android 13+.
- `READ_EXTERNAL_STORAGE` com `maxSdkVersion="32"` no Android 12 e anteriores.
- `FOREGROUND_SERVICE` e `FOREGROUND_SERVICE_MEDIA_PLAYBACK` para tocar em
  segundo plano com notificação.
- `POST_NOTIFICATIONS` (pedido ao abrir no Android 13+; se negado, a reprodução
  continua e apenas a notificação fica oculta).
- `WAKE_LOCK` para manter o áudio estável com a tela desligada.
- Nenhuma permissão de internet ou de acesso total ao armazenamento.

O pedido de áudio é explicado antes de aparecer e, se negado, a tela oferece
tentar de novo ou abrir as configurações do app.

## Organização

```
app/src/main/java/com/leleu/player/
├── MainActivity.kt          # entrada, edge-to-edge, permissão de notificação
├── LeleuApp.kt              # fundo, insets, capas, player compartilhado, navegação
├── core/design/
│   ├── theme/               # cores, tipografia, formas
│   ├── component/           # fundo, logo, capa (real e placeholder), botões
│   └── modifier/            # textura halftone em uma chamada nativa
├── data/
│   ├── MediaStoreAudioRepository.kt  # consulta única, campos já derivados
│   ├── LibraryPreferences.kt         # preferência de ordenação
│   ├── PlayCountProvider.kt          # contrato da contagem
│   ├── PlayCountStore.kt             # contagem persistida em SharedPreferences
│   └── cover/CoverRepository.kt      # capas com cache e decodificação limitada
├── domain/model/            # Song, ArtistGroup, AlbumGroup, FolderGroup
├── playback/
│   ├── PlaybackService.kt        # ExoPlayer, MediaSession, notificação, foco
│   ├── PlaybackPreferences.kt    # velocidade persistida
│   ├── PlaybackSpeeds.kt         # velocidades e rótulos
│   ├── ListeningProgress.kt      # regra dos 50% (pura, testável)
│   └── PlaybackSessionTracker.kt # uma sessão por música (puro, testável)
├── navigation/
└── feature/
    ├── library/             # tela, ViewModel, LibraryDerivation, abas, busca
    ├── playback/            # tela do player, ViewModel, mini player, fila
    └── settings/            # configurações com velocidade real
```

## Desempenho

- A consulta ao MediaStore roda em `Dispatchers.IO` e acontece uma vez por
  abertura; campos de busca e ordenação são calculados junto da leitura.
- `LibraryDerivation` faz filtro, ordenação e agrupamento em uma única passagem,
  em `Dispatchers.Default`, com cancelamento do cálculo anterior e atraso curto
  na digitação.
- Listas usam `LazyColumn` com chaves estáveis e `contentType`.
- O fundo desenha o meio-tom em uma única chamada ao canvas nativo.
- Capas: acerto de cache imediato, no máximo 2 decodificações simultâneas, uma
  por álbum, `ImageDecoder`/`inSampleSize` com alvo de 512 px, cache em memória
  e registro de músicas sem capa. Itens que saem da tela cancelam a espera sem
  interromper um bitmap já em processamento.

Para medir no aparelho (build de debug):

```powershell
adb logcat -s LeleuPerf
```

Aparecem o tempo da consulta ao MediaStore, o tempo de
filtro/agrupamento/ordenação e o custo de cada capa decodificada.

## Testes automatizados (JVM, sem aparelho)

```powershell
.\gradlew.bat :app:testDebugUnitTest
```

- `ListeningProgressTest`: 50%, pausa, buffering, seek, avanço manual, volta na
  música e reprodução em 2x.
- `PlaybackSessionTrackerTest`: contagem única por sessão, retomada após pausa,
  nova faixa, tocar a mesma faixa de novo e sem `mediaId`.
- `LibraryDerivationTest`: 500 e 1000 músicas simuladas (nenhuma inserida na
  biblioteca real), busca, todas as ordenações, agrupamento e uso da contagem.
- `VolumeBoostMathTest`: ganho em mB, limites 100%–300% e aviso de distorção.
- `VolumeKeyControllerTest`: transição volume↔boost das teclas físicas — sistema
  em 100% → boost sobe; boost em 100% → sistema desce; varreduras completas de
  subida e descida; rótulo "Volume 85% • Boost 150%".

Resultado da última execução (0.9.11): **92 testes, 0 falhas, 0 erros**.

Verificações de build: `assembleDebug` OK, `lintDebug` com **0 erros e 5 avisos**
(apenas versões mais novas de bibliotecas disponíveis, que exigem compileSdk
maior). Métricas do Compose Compiler regeneradas com `--rerun`:
**34 composables, 34 skippable, 0 não-skippable** (linha de base 0.2.0:
29/29 — cresceu com as novas telas, sem perder skippability).

## Testes que dependem do aparelho (Redmi Note 12S)

Ainda não executados aqui — nenhum dispositivo estava conectado. Confirme no
aparelho antes de considerar a Etapa D validada:

1. Biblioteca com ~100 músicas, com e sem capa: rolagem nas cinco abas, busca,
   troca de ordenação, abertura/fechamento do teclado.
2. Toque em uma música: início da reprodução, tela do player, capa, título e
   duração corretos.
3. Play/pause, próxima, anterior, arrastar a barra, abrir e selecionar na fila.
4. Ir para segundo plano, notificação, tela de bloqueio, voltar ao app.
5. Foco de áudio (notificação/chamada) e desconexão do fone.
6. `0,50x` e `2,00x`: velocidade aplicada imediatamente e tonalidade preservada;
   escolha persistida ao trocar de música e ao reabrir o app.
7. Escutar mais da metade com pausas e buffering; avançar manualmente para
   perto do fim e conferir que **não** conta; ouvir de novo e conferir a nova
   contagem; conferir a ordem de "Mais tocadas".

## Textos

Todo texto de interface está em `res/values/strings.xml` (pt-BR). Para adicionar
inglês basta criar `res/values-en/strings.xml`.

## Decisões de design

- Tema padrão **Music Listen** (inspirado em pôster de show): fundo azul
  cobalto `#0B1240`, azul elétrico `#5B7CFF`, vermelho `#FF3D4F` e tipografia
  creme `#F2E6C9`. Também disponíveis: Padrão Leleu (`#0B1426` + ciano
  `#00E5FF`), Dourado, Azul, Verde, Laranja, Rosa, Roxo, Boruto (neon magenta
  `#FF2E88` + ciano `#7DE8F5` sobre plum escuro), Gojo (azul elétrico
  `#2F9BFF` + branco gelo sobre azul-marinho), Chevalier (ciano `#35D6F0` +
  âmbar `#FFB020` + magenta `#FF6BE0`) e Dinâmica (Android 12+), além dos modos
  escuro, claro e sistema.
- Capas reais vêm dos metadados dos arquivos; sem capa, o placeholder da
  identidade visual assume, com o mesmo formato.
- Efeitos estáticos (sem blur nem animação contínua) para poupar bateria e RAM.
- O serviço de reprodução não é exportado: somente o próprio app conecta via
  `SessionToken`.
