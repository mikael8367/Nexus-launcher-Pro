# Nexus Launcher

> **Status: nova interface Nexus implementada sobre o motor do MojoLauncher.**

A interface antiga do MojoLauncher foi removida e substituída pela interface Nexus
(`app_mojo/src/main/java/git/artdeell/mojo/ui/nexus/`), com as telas Início, Versões,
Mods, Configurações, Desempenho e Sobre, navegação lateral, seletor de conta/versão e
barra de status.

## Interface Nexus

- `NexusActivity` é o shell principal: barra lateral, cabeçalho, fragments e barra inferior.
- Início: atalhos para jogar, selecionar versão e recursos.
- Versões: lista remota (Mojang) + instâncias locais, busca, filtros (Todas/Vanilla/Forge/NeoForge/Fabric),
  ordenação, instalar e jogar.
- Mods: mods instalados na instância atual, ativar/desativar, excluir, instalar `.jar` manual,
  abrir pasta de mods.
- Configurações: idioma, tela cheia, resolução, diretório, RAM, runtime Java, argumentos da JVM,
  e aparência dos controles.
- Desempenho: uso de CPU/RAM, FPS da interface, GPU, modos de desempenho, otimizações e benchmark.
- Sobre: informações de versão, motor e licença.

O tema visual usa a paleta roxa escura da Nexus (`res/values/nexus_colors.xml`,
`res/values/nexus_styles.xml`) e recursos `nx_*`.

## Motor preservado

- Java runtime discovery, extraction and JVM startup helpers.
- Minecraft version metadata, asset and library download/verification tasks.
- Native runtime loading and JNI integration.
- GLFW, SDL, AWT bridge and native launcher components.
- Rendering backends and renderer selection infrastructure.
- Game process/service lifecycle and the in-game rendering/input path.
- Touch, keyboard, mouse and gamepad input infrastructure.
- Authentication providers and account data models.
- Instance/version data and mod-loader installation backends.
- Bundled engine components, security patches, certificates and required assets.

## Removido do launcher antigo

- Activity principal, tela inicial e fragments antigos (conta, login, configurações, versões/mods, instaladores).
- Telas de preferências antigas e seus layouts XML.

## Pastas de jogo

- Instâncias Vanilla usam a pasta de dados compartilhada.
- Instâncias com modloader (Fabric, Quilt, Forge, NeoForge, OptiFine) recebem pasta própria, para que
  mods de loaders diferentes não se misturem. Instâncias criadas antes dessa mudança continuam na pasta compartilhada.

## Build

- Requisitos: JDK 17, Android SDK 36, NDK `29.0.14206865`, CMake `3.22.1` e os submódulos (`git submodule update --init --recursive`).
- APK de debug: `./gradlew :app_mojo:assembleFullDebug`.
- O CI (`.github/workflows/build-apk.yml`) compila o APK de debug a cada push em `v3_openjdk` e em pull requests.
- O `applicationId` (`git.artdeell.mjlaunch`) e o namespace continuam os do MojoLauncher; os dois apps não coexistem no mesmo aparelho.
- Não há testes automatizados; valide mudanças em um aparelho ARM64 real.

## License

See [LICENSE](LICENSE) and the licenses under app_mojo/src/main/assets/licenses/.
