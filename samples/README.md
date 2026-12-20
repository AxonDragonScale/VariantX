# VariantX Sample Projects

These Android Studio projects are intentionally kept in the repository so plugin behavior can be exercised without hand-crafting Gradle configurations. They use AGP 8.11.0 and Gradle 8.13 so they can be opened in the supported Android Studio range (2025.1 through 2026.2).

Each sample includes `gradle/gradle-daemon-jvm.properties` pinning the Gradle daemon to Java 21, so Android Studio can resolve the project Gradle JDK without a local `.idea` configuration.

## Projects and coverage

### `samples/single-app`

- One app module (`:app`) and one ignored library module (`:core`).
- Validates that the module picker stays hidden and library modules are not offered.
- Flavor dimension `environment` with `staging` and `production`.
- Build types `debug`, `release`, and custom `qa`.
- Good for testing single-module layout, flavor rows, custom build types, and the no-module-picker path.

### `samples/multi-app`

- `:app` (application): dimensions `environment` (`staging`, `production`) and `tier` (`free`, `premium`); build types `debug`, `release`.
- `:admin` (application): dimensions `environment` (`staging`, `production`) and `deployment` (single flavor `selfHosted`); build types `debug`, `release`, custom `qa`.
- `:wear` (application): no flavor dimensions; build types `debug`, `release`.
- `:core` (library): no flavors; verifies libraries are excluded from the module picker.
- Exercises multi-module switching, rows rebuilding with different dimension sets, single-flavor dimensions, hidden flavor sections, custom build types, and favorites across modules.

## Running in Android Studio

From the plugin repository root:

```bash
# Launch Android Studio with the single-app sample
./gradlew runSampleSingleApp

# Launch Android Studio with the multi-app sample
./gradlew runSampleMultiApp
```

For UI-test robot runs, pass the sample path to `runIdeForUiTests`:

```bash
./gradlew runIdeForUiTests --args="$PWD/samples/multi-app"
```

The samples also work standalone from their own directory with their bundled Gradle wrapper:

```bash
cd samples/multi-app
./gradlew :app:tasks --all
```

Generated `.gradle/`, `build/`, `.idea/`, and `local.properties` files are ignored by Git.
