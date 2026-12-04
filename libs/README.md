# Local build dependencies / 本地编译依赖

Place the JARs for a source build here. For a released mod, see the [installation guide](../README.md#install).

从源码编译时把所需 JAR 放在这里。安装发布版请看[安装步骤](../README.zh-CN.md#安装)。

## Prepare the local build inputs / 准备本地编译依赖

Use Java 21 and AE2 19.2.18 to build OmniSequence for Minecraft 1.21.1 / NeoForge.

Place `appliedenhancements-1.2.0.jar` in this directory before building. The build
must provide the 1.2.0 CPU ownership, cycle runtime, calculation admission and
Applied scaled-task APIs, together with `AelisBatchExecutionContext` and
`AelisExactCraftingPlanApi`. Install the same AppliedEnhancements build separately
on the client and server. Use the 1.2.0 build with `AelisPlannerControlApi.registerGridProvider`, the Useless batch provider
fix, native return reservation ownership, and `AelisCpuExecutionApi.needsNativeCompletion`.
Git ignores JARs in `libs/`.

编译前把 `appliedenhancements-1.2.0.jar` 放到这里，须包含 1.2.0 的 CPU 执行归属、
循环运行时、计算受理状态和历史缩放任务公共 API，以及共享投料事务与精确计划接口。
运行时客户端和服务端单独安装同一构建。选用含 `AelisPlannerControlApi.registerGridProvider` 的 1.2.0 构建，其中还包含 Useless 批量供应器修复、
原生回货预登记的归属接口及 `AelisCpuExecutionApi.needsNativeCompletion`。

For CI with unpublished AppliedEnhancements APIs, supply a matching artifact through
`applied_enhancements_jar_url` or the `APPLIED_ENHANCEMENTS_JAR_URL` repository variable.
The source-build fallback uses the `1.21.1-neoforge` branch and requires the declared
version and integration APIs to be present there.

CI 使用尚未发布的 AppliedEnhancements API 时，通过 `applied_enhancements_jar_url`
或仓库变量 `APPLIED_ENHANCEMENTS_JAR_URL` 提供匹配构建。源码构建后备路径使用
`1.21.1-neoforge` 分支，该分支须包含声明版本与所需接入 API。

Gradle uses these JARs at compile time only. Install the matching mods at runtime
for the optional CPU integrations you use.

| File | Tested API |
| --- | --- |
| `neoecoae-21.3.0.jar` | `ECOExternalCrafting`, registered providers, and the 21.3.0 external scheduler API |
| `thunderbolt-batch-api.jar` | `IBatchCraftingProvider` (2.0.0-beta.4 through 2.0.3-beta) |

Run `python .github/scripts/prepare_cpu_apis.py` from the repository root to fetch
the pinned releases, or copy matching mod JARs under the names in the table.

In `gradle.properties`, `neoeco_api_build=21.3.0` selects the ECO build JAR.
The same value sets the minimum when you install ECO. The optional
dependency uses `ordering="NONE"`.

The helper downloads the official NeoECOAE 21.3.0 release and validates its mod ID, version and provider-matching scope class. Set `NEOECO_API_JAR_URL` to use a matching artifact from another URL.
It checks the default download against SHA-256
`f453b62c3676a92682b4487f5f5a87ba738355bc0e51d16bc2ce7e69324e5fbf`. See the
[ECO 21.3.0 release](https://github.com/DancingSnow0517/NeoECOAEExtension/releases/tag/21.3.0).
JUnit loads the Computatio library embedded in the NeoECOAE JAR through the Gradle test classpath.

编译时将发布 JAR 按表中名称放到这里，也可以在仓库根目录运行 `python .github/scripts/prepare_cpu_apis.py` 下载固定版本。
运行时按需单独安装这些模组。ECO 为可选依赖，安装时最低为 21.3.0。

For runtime integration versions, see the [author reference](../docs/README.md).

可选联动的运行版本见[作者参考](../docs/README.md)。
