# Minecraft Horizon embutido — aviso de licença

O Nexus Launcher inclui o motor **Minecraft Horizon for Android** **dentro do
próprio APK do Nexus** — nenhum APK separado do Horizon é instalado.

## O que é incluído

Na compilação, a tarefa `embedHorizonEngine` (`app_mojo/build.gradle`) baixa o
APK oficial pinado, verifica o SHA-256 e extrai para dentro do APK do Nexus:

| Componente no APK final | Origem no APK oficial |
|---|---|
| `lib/arm64-v8a/libhorizon.so`, `libhorizonjava.so`, `libhorizonjavac.so`, `libc++_shared.so` | `lib/arm64-v8a/*.so` |
| `assets/horizon.zip`, `assets/jre-25.zip` | `assets/*` |
| `com.lukagejak.horizon.HorizonActivity` | código-fonte vendored em `app_mojo/src/main/java/com/lukagejak/horizon/` |
| Tema `@style/NxHorizon` | adaptado do `@style/Horizon` upstream |

APK oficial pinado:

- URL: `https://github.com/MocLG/horizon-android/releases/download/android-179638696/horizon-0.2.0-android-arm64.apk`
- Tamanho: 113.049.831 bytes
- Version code do Horizon: 179638696 (a tag `android-<versionCode>`)
- SHA-256: `6542f20a9896fdd19caa3604a1fcef1bba93bd27e0f039386e5942259e3d7847`
  (digest publicado na API de releases do GitHub)

## Licença e código-fonte correspondente

O Horizon Android é distribuído sob a **GNU LGPL-3.0**. O texto completo da
licença vai junto no APK em `assets/licenses/LICENSE-LGPL-3.0.txt`.
Em atendimento à LGPL, o código-fonte correspondente está disponível em:

- https://github.com/MocLG/horizon-android

Este repositório (Nexus Launcher) também é público; ao distribuir um build do
Nexus com o Horizon embutido, mantenha este aviso e aponte para o código-fonte
acima.

## Modificações feitas no código vendored

1. `HorizonActivity.installUpdate()` não instala mais um APK separado do
   Horizon (o caminho de autoatualização upstream). No Nexus, o motor
   embutido é atualizado junto com as atualizações do próprio Nexus. O
   `ApkProvider` upstream não é incluído.
2. A operação `version_code` responde o versionCode do Horizon embutido
   (179638696), e não o do pacote hospedeiro (Nexus). Sem isso, o updater
   nativo compararia as tags `android-<versionCode>` dos releases com o
   versionCode do Nexus, concluiria que há update para sempre e baixaria
   o APK de update a cada abertura. Ao atualizar o motor embutido,
   ajuste esse valor junto com URL/hash do build.
3. Diagnóstico só do Nexus (sem mudar comportamento): toast/aviso ao abrir
   e `Log` (tag `HorizonNexus`) no onCreate, na criação da janela nativa e
   nas operações `platform()` chamadas pelo motor — para distinguir
   "activity nem abriu" de "motor preparando arquivos/renderizando".

## Limitações conhecidas

- Requer Android 10+ (API 29+) e dispositivo ARM64 — o motor é só `arm64-v8a`.
- O motor usa Vulkan 1.1 diretamente; a compatibilidade é a do próprio Horizon,
  independente dos renderizadores/JVM do Nexus (que não são substituídos).
- O Horizon exige uma cópia do Minecraft: Java Edition do próprio usuário;
  nenhum arquivo do jogo é distribuído pelo Nexus.
- O tamanho do APK do Nexus aumenta em ~190 MB (libs + assets do motor).

Atualização do motor embutido: troque URL e SHA-256 na tarefa
`embedHorizonEngine` em `app_mojo/build.gradle` e a versão exibida na aba
Versões (`nx_horizon_subtitle`).
