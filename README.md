# Nexus Launcher — Engine Base

> **Status: engine foundation / interface intentionally removed.** The old MojoLauncher launcher screens have been removed. The new Nexus Launcher interface has **not** been created yet.

This repository currently retains the Android Minecraft execution foundation derived from MojoLauncher. It is not yet a usable end-user launcher build.

## Preserved engine and runtime systems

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
