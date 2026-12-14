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
  notificações e aparência dos controles.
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

## Removed from the old launcher

- Main launcher Activity implementation and old home screen.
- Legacy launcher fragments for home, account selection, login, settings, version/mod browsing and installer screens.
- Old launcher preference-screen fragments and their preference XML layouts.
- Main launcher and fragment XML layouts.

LauncherActivity is now an intentionally empty Android entry point. It does not render a replacement UI and does not start Minecraft by itself. A new Nexus interface and its explicit connections to the preserved engine APIs must be implemented before normal launching is available again.

## Important build/runtime notes

- The package namespace and application ID remain unchanged to avoid breaking existing package references and user data.
- Native source directories, CMake configuration, runtime assets and game execution classes are preserved.
- Some reusable Android views, in-game controls and supporting resources remain because they are coupled to the game display/input path or other retained Android components. They are not the old launcher home screen.
- This repository state has not been validated by a full Android/NDK build or a device launch test. Do not treat the current branch as a working APK.

## Next integration work

1. Build the new Nexus UI independently.
2. Connect its account, instance, runtime, renderer and installation controls to the retained engine APIs.
3. Add a deliberate launch coordinator that prepares the selected instance and invokes the game runner.
4. Restore any Android resources required by the new screens.
5. Run Gradle/NDK builds and test on real ARM64 Android devices.

## License

See [LICENSE](LICENSE) and the licenses under app_mojo/src/main/assets/licenses/.
