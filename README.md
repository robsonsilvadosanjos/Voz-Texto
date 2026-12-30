# VozTexto

Aplicativo Android desenvolvido em **Kotlin** e **Jetpack Compose (Material 3)** para **transcrever áudio em texto com IA** (identificação de locutores, resumos e pontos principais) e **converter texto em áudio natural** com exportação real em **`.MP3`** (128, 192 ou 320 kbps).

## Principais recursos

- **Áudio → Texto (Transcrever)**
  - Gravação pelo microfone com forma de onda em tempo real, modo **Reunião** (múltiplos locutores) e ditado **Tempo real**.
  - Importação de arquivos (`MP3`, `WAV`, `M4A`, `OGG`, `FLAC`, `MP4` até 20 MB) e links diretos de áudio.
  - Identificação automática de idioma, separação por locutores e geração de resumo e tópicos principais com IA.
  - Edição completa da transcrição, cópia rápida, compartilhamento e exportação em `.TXT`.
- **Texto → Áudio (Falar)**
  - Leitura em voz alta com controle de voz, idioma, velocidade e tom.
  - Refinamento de roteiro para narração natural com IA.
  - Exportação real em **`.MP3`** usando codificador LAME (Jump3r), com qualidade padrão de **320 kbps**.
- **Histórico local privado**
  - Armazenamento local com **Room Database**, busca por texto e filtros (`Todos`, `Áudio → Texto`, `Texto → Áudio`).
- **Ajustes (Configurações)**
  - Tema (**Sistema**, **Claro** ou **Escuro**), idioma padrão, locutores e resumo automáticos, bitrate de exportação MP3, velocidade/tom padrão da voz, limpeza de cache de áudio e gerenciamento do histórico.

## Requisitos para compilar

- **Android Studio** ou linha de comando com **JDK 21**
- **Android SDK** compatível com `compileSdk 37` (`minSdk 24`, `targetSdk 37`)
- **Gradle Wrapper** incluso (`gradle-9.3.1`)

## Como gerar o APK localmente

### Debug APK
```bash
chmod +x gradlew
./gradlew :app:testDebugUnitTest :app:assembleDebug
```
O APK será gerado em:
```
app/build/outputs/apk/debug/app-debug.apk
```

### Release APK (assinado)
Defina as variáveis de ambiente da sua chave de upload antes de compilar:
```bash
export KEYSTORE_PATH=/caminho/para/my-upload-key.jks
export STORE_PASSWORD=sua_senha_keystore
export KEY_PASSWORD=sua_senha_chave
./gradlew :app:assembleRelease
```
> Nunca envie arquivos `.jks`, `.keystore` ou senhas para o GitHub.

## Como publicar o APK no GitHub

Este repositório já inclui o workflow [`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml), que:
1. Executa os testes unitários e gera o `VozTexto-release.apk` automaticamente a cada push em `main` / `master` (ou execução manual em **Actions → Build APK & Release → Run workflow**). O build de **release** ativa o **reCAPTCHA App Check** em vez do provedor de debug.
2. Disponibiliza o APK em **Actions → Artifacts**.
3. Publica automaticamente o APK em **GitHub Releases** na release `latest` a cada push (sem precisar criar tag manualmente), ou em uma release versionada ao criar uma tag:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Para publicação manual, basta abrir o repositório no GitHub → **Releases** → **Draft a new release** e anexar o arquivo `app-release.apk` assinado.

## Firebase e privacidade

- O projeto usa **Firebase AI Logic** com **Firebase App Check** (`recaptcha_site_key` em release e provedor de debug em desenvolvimento) — nenhuma chave de API Gemini fica exposta no código-fonte.
- Para que os recursos de IA funcionem no APK gerado pelo **GitHub Actions**, adicione o conteúdo completo do seu arquivo `app/google-services.json` como secret chamado **`GOOGLE_SERVICES_JSON`** em **Settings → Secrets and variables → Actions → New repository secret** no GitHub (caso o arquivo não esteja no repositório).
- Opcionalmente, configure **`ANDROID_KEYSTORE_BASE64`**, **`STORE_PASSWORD`** e **`KEY_PASSWORD`** nos Secrets do GitHub para assinar sempre com a mesma chave (alias `upload`) e permitir atualizações sem desinstalar o app.
- Ao criar um fork próprio, configure seu próprio projeto Firebase em `app/google-services.json` e a sua chave de App Check correspondente.
- O histórico e as preferências do usuário ficam armazenados exclusivamente no dispositivo.
