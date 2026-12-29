# Local Build Dependencies / 本地编译依赖

Place compile-only dependency JARs in this directory before building **OmniSequence: Transfinite** (`26.1.0.0`) for **Minecraft 26.1.2 / NeoForge (Java 25)** from source. Players installing a released mod JAR do not need this directory; see [README.md](../README.md#installation--compatibility) or [README.zh-CN.md](../README.zh-CN.md#安装与兼容环境).

从源码构建 **OmniSequence: Transfinite**（`26.1.0.0`，Minecraft **26.1.2 / NeoForge，Java 25**）前，请将所需的仅编译期依赖 JAR 放入本目录。普通玩家直接安装发布版 JAR 时无需操作本目录，请见[中文安装说明](../README.zh-CN.md#安装与兼容环境)。

---

## 1. Required Local Prerequisite: `appliedenhancements-1.2.3-mc26.1.2.jar`

`build.gradle` validates `libs/appliedenhancements-1.2.3-mc26.1.2.jar` before `compileJava` via the `verifyAppliedEnhancementsApi` task (`applied_enhancements_api_build=1.2.3-mc26.1.2` in `gradle.properties`).

Place a matching `appliedenhancements-1.2.3-mc26.1.2.jar` here before running Gradle. The build verifies:
- `META-INF/neoforge.mods.toml` declares `modId = "appliedenhancements"` and `version = "1.2.3-mc26.1.2"`.
- The JAR exports the required 1.2.3-mc26.1.2 integration APIs under `com.appliedenhancements.api.*`:
  - `AelisBatchExecutionContext`
  - `AelisExactCraftingPlanApi`
  - `AelisCpuExecutionOwner`
  - `AelisCpuExecutionApi` (including `needsNativeCompletion`)
  - `AelisCycleRuntimeAccess`
  - `AelisCalculationAdmission`
  - `AelisSmartDoublingApi$Scale`
  - `AelisPlannerControlApi` (with `registerGridProvider`)

`appliedenhancements-1.2.3-mc26.1.2.jar` is used as `compileOnly` and `localRuntime` (for dev runs/tests) and is never bundled into the output JAR. Install the same build separately on client and server at runtime. Git ignores `*.jar` inside `libs/`.

In CI (`.github/workflows/build.yml`), you can supply an artifact URL via `applied_enhancements_jar_url` or the `APPLIED_ENHANCEMENTS_JAR_URL` repository variable; otherwise CI falls back to building `AyaYumi/AppliedEnhancements` from branch `26.1.2` and checking its version against `applied_enhancements_api_build`.

编译前须在 `libs/` 放入 `appliedenhancements-1.2.3-mc26.1.2.jar`（`verifyAppliedEnhancementsApi` 任务会在 `compileJava` 前校验版本号与上述 `com.appliedenhancements.api.*` 类）。该 JAR 不会打入模组发布包，运行时客户端与服务端须单独安装同一构建。CI 可通过 `applied_enhancements_jar_url` 或仓库变量 `APPLIED_ENHANCEMENTS_JAR_URL` 指定下载地址，否则自动从 `AyaYumi/AppliedEnhancements` 的 `26.1.2` 分支源码构建。

---

## 2. Optional Compile-Only CPU Integration JARs

These JARs are declared as `compileOnly` in `build.gradle` so optional integrations compile cleanly without bundling third-party mods. At runtime, install the corresponding mod separately only if you use its integration.

| File in `libs/` | Verified Class / Target | SHA-256 (Default Release) |
| --- | --- | --- |
| `neoecoae-26.3.3.jar` | `cn.dancingsnow.neoecoae.crafting.ECOProcessingComponentMatching$Scope` (`modId="neoecoae"`, `version="26.3.3"`) | `1bb337bc58c6645fa4cf64eb01d40e562352e50e2b308403bcc0473ab930d652` |
| `thunderbolt-2.1.0-alpha+26.1.2.jar` | `com.moakiee.thunderbolt.api.crafting.batch.IBatchCraftingProvider` (Thunderbolt `2.1.0-alpha+26.1.2`) | `790905acce9c08affbc316ae6e17dd6781c3bec612ab364d8535647ce2dfebac` |

Run the helper script from the repository root to fetch and verify both pinned releases automatically:

```sh
python .github/scripts/prepare_cpu_apis.py
```

- Override default download URLs with environment variables `NEOECO_API_JAR_URL` and `THUNDERBOLT_API_JAR_URL` if needed.
- `gradle.properties` controls the NeoECOAE filename and minimum optional runtime version via `neoeco_api_build=26.3.3` (`ordering="NONE"` in `neoforge.mods.toml`).
- The Gradle `extractEcoEmbeddedLibs` task extracts the embedded `computatio-*.jar` from `libs/neoecoae-26.3.3.jar` onto `compileOnly` and `testRuntimeOnly` for compilation and JUnit tests.

可在仓库根目录运行 `python .github/scripts/prepare_cpu_apis.py` 自动下载并校验上述两个可选仅编译期依赖，或手动放入同名 JAR。可通过环境变量 `NEOECO_API_JAR_URL` 和 `THUNDERBOLT_API_JAR_URL` 覆盖默认下载地址。`extractEcoEmbeddedLibs` 任务会从中提取内置的 `computatio` 库供编译与 JUnit 测试使用。

---

## 3. Build & Verification Commands / 构建与校验命令

```sh
python .github/scripts/check_repository.py
./gradlew build apiJavadoc
```

On Windows, use `gradlew.bat build apiJavadoc`. For runtime compatibility versions and public Java contracts, see [docs/README.md](../docs/README.md).

Windows 下运行 `gradlew.bat build apiJavadoc`。运行时联动版本与公开 Java 契约见[作者参考与配置说明](../docs/README.zh-CN.md)。
