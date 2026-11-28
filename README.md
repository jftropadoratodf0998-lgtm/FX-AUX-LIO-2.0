# Auxílio FX — App Android nativo

App Android que abre o Auxílio FX em tela cheia, mantém o painel flutuante sobre outros apps,
grava a tela do jogo e aplica ajustes de sistema pelo Shizuku (sem cabo e sem ADB no PC).

## O que já vem pronto

- WebView em tela cheia apontando para https://auxilio-fx-pro.base44.app
- Painel flutuante (SYSTEM_ALERT_WINDOW) arrastável, com minimizar e os botões
  SENSI 100%, TIRA LAG, GRAVAR / PARAR, ABRIR FF e FECHAR
- Gravação de tela com a voz do microfone (MediaProjection + MediaRecorder),
  salva em Filmes/AuxilioFX (Android 10+)
- Ponte JavaScript `AndroidFx`: overlay, stopOverlay, shizukuStatus, requestShizuku,
  runCommand, boostSensi, optimize, openGame, recordStart, recordStop, recordStatus, keepAwake
- Permissões pedidas na abertura: notificações, microfone e sobrepor outros apps
- Integração Shizuku (dev.rikka.shizuku) com execução de comandos de shell
- Workflow do GitHub Actions que compila o APK a cada envio de código e publica na release `latest`

## Passo a passo: o GitHub gera o APK sozinho

1. Crie um repositório no GitHub (pode ser privado).
2. Descompacte o ZIP e envie **o conteúdo** para a **raiz** do repositório
   (a pasta `app`, os arquivos `build.gradle`, `settings.gradle`, `gradle.properties`
   e a pasta oculta `.github`). A pasta `.github` é a que liga a automação.
3. Abra a aba **Actions**. O workflow **Build APK** roda sozinho a cada commit na main
   (ou clique em **Run workflow** para rodar na hora).
4. Quando terminar, a release **latest** já tem o `auxilio-fx.apk`.
   O APK também fica em **Actions > Build APK > Artifacts > auxilio-fx-apk**.

Depois disso, o botão **Baixar app (APK)** dentro do Auxílio FX aponta sempre para o
build mais novo: basta colar `usuario/repositorio` na tela ADB do app.

## Como compilar no Android Studio

1. Abra a pasta descompactada como projeto.
2. Aguarde o Gradle sincronizar (usa AGP 8.5.2, Kotlin 2.0.20, compileSdk 34).
3. Rode `./gradlew assembleDebug` ou clique em Run.

## Permissões no aparelho

- **Sobrepor outros apps**: pedido na abertura do app (ou na tela de configurações do Android).
- **Notificações**: para o painel continuar ativo em segundo plano.
- **Microfone**: para gravar a sua voz junto com a tela.
- **Gravação de tela**: o Android pede autorização a cada nova gravação.
- **Shizuku**: instale o Shizuku, ative via ADB sem fio uma única vez,
  depois abra o app e toque em "Autorizar Shizuku".

## Como gravar uma partida

1. Abra o Auxílio FX e toque em **Gravar tela** (aceite a autorização do Android).
2. Toque em **Abrir FF** e jogue.
3. No painel flutuante sobre o jogo, toque em **PARAR** — o vídeo fica em Filmes/AuxilioFX.

## Comandos aplicados

Sensi 100%:
```
settings put system pointer_speed 7
settings put system accelerometer_rotation 0
cmd game set --mode performance --downscale 0.85 com.dts.freefireth
```

Tira lag / otimizar:
```
settings put global window_animation_scale 0.5
settings put global transition_animation_scale 0.5
settings put global animator_duration_scale 0.5
cmd power set-fixed-performance-mode-enabled true
cmd game set --mode performance --downscale 0.8 com.dts.freefireth
am kill-all
```

## Aviso

Nenhum app altera a sensibilidade interna do Free Fire nem injeta mira — isso é do jogo.
O que este app faz de verdade: painel sobre outros apps, gravação de tela, atalhos e
ajustes de sistema via Shizuku.
