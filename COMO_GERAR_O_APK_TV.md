# Como Gerar e Instalar o APK — PHPlayer Android TV

Este projeto gera o aplicativo nativo **PHPlayer TV** (Kotlin + Jetpack Compose + Media3 ExoPlayer), totalmente adaptado para **controle remoto (D-Pad)** em Android TV, Google TV, Xiaomi Mi Box/Stick, Nvidia Shield, Fire TV e TV Boxes Android.

## Recursos Inclusos (100% via `api.php`)
- **Músicas**: Início, Artistas com salto A–Z e Top 10, Álbuns, Todas as Músicas, Favoritas sincronizadas, Playlists, Busca global, Letras em tempo real (`route=lyrics`), Fila de reprodução, Aleatório e Repetir.
- **Rádios e Podcasts**: Streaming de rádios on-line (`route=radios` com fallback `proxy_radio`) e episódios de podcasts (`route=podcasts`).
- **Vídeos (Shows e Clipes) com Capítulos e Legendas**:
  - Player Media3 ExoPlayer em tela cheia com navegação por **Capítulos** (painel lateral + teclas `CH+`/`CH-` ou botões no controle).
  - **Legendas sincronizadas em tempo real** (`.SRT` do show inteiro e legendas por capítulo `.SRT`/`.VTT`/`.LRC`/texto) com botão **Legenda ON/OFF**.
  - **Proporção de tela**: Original, Stretch e Zoom.
  - **Áudio AC-3 / E-AC-3**: troca de faixas de áudio e transcodificação automática/manual via FFmpeg do servidor (`route=video_stream&transcode=audio`).
  - **Marcar Capítulo na TV** (para usuários administradores): adiciona capítulo no tempo atual e grava direto via `route=video_chapters_save`.

## Opção 1 — Android Studio (Recomendado)
1. Instale o **Android Studio** (JDK 17 incluso).
2. Clique em **Open** e selecione esta pasta (`android-tv` ou `PHPlayerAndroidTV`).
3. Aguarde o Gradle sincronizar as dependências.
4. No menu superior: **Build > Build Bundle(s) / APK(s) > Build APK(s)**.
5. O arquivo gerado estará em `app/build/outputs/apk/debug/app-debug.apk`.

## Opção 2 — Linha de Comando (Windows / Linux / Mac)
Com JDK 17 instalado (o Gradle Wrapper 8.5 já está incluído no projeto):
```bash
# Linux / Mac / GitHub Actions
chmod +x gradlew
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```
No Windows você também pode dar duplo clique em `GERAR_APK_TV_WINDOWS.bat`.

## Como Instalar na Android TV / TV Box / Fire TV
- **Via Pen Drive ou App "Send Files to TV"**: copie o `app-debug.apk` e abra com um gerenciador de arquivos na TV.
- **Via ADB pela rede Wi-Fi**:
  ```bash
  adb connect 192.168.0.100:5555
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  ```
