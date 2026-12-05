# Local Forge dependencies

Minecraft 1.20.1 / Java 17, OmniSequence 2.1.0-forge requires AppliedEnhancements
1.2.x with per-network AELIS support on the client and server. The default build uses the independently
installed `appliedenhancements-1.2.0-forge.jar`; place it in this directory before building.
To compile against another compatible API build, set `-Papplied_enhancements_api_build=<version>`
and supply that matching local JAR. The runtime minimum is a separate metadata property,
`applied_enhancements_version`.

Both sides require `AelisPlannerControlApi.registerGridProvider` as well as the cycle transaction, exact-plan and smart-doubling APIs.
AE2 15.4.10 is resolved from Modrinth Maven. ExtendedAE 1.20-1.4.20-forge is
resolved from CurseMaven (`curse.maven:extendedae-892005:8843577`), because that
release is absent from Modrinth Maven. The artifact is byte-identical to the
[upstream GitHub release](https://github.com/GlodBlock/ExtendedAE/releases/tag/1.20-1.4.20-forge)
and the reference pack's JAR, with SHA-256
`83bcdee0fc7120bb04e020f3ad28bf486ba9124491a717eb8d2d592d946c100f`.
No local ExtendedAE JAR is required. Optional ECO integration compiles against
the actual NeoECOAE Forge artifact (`neoeco_api_build`, 20.5.11), not a local stub.
If installed, the runtime must be Forge 20.5.11 or later. For an unpublished
development build, pass `-Pneoeco_api_repository=<local Maven repository>` with
the same artifact coordinates.

Thunderbolt adapters compile against Java 17 ABI declarations
under `src/optionalCpuApi/java`. Those declarations are excluded from runtime classpaths
and release JARs. Install a compatible Forge build of Thunderbolt separately. Thunderbolt
native dispatch requires the batch executor ABI exposed by Thunderbolt 2.0.5 for
Forge; builds missing that ABI stay on the existing dispatch path. Lightning Tech
batch probe acceleration targets the Forge 2.1.4 build.
Never install NeoForge JARs on Forge.

The existing addon integration tests use Forge ExtendedAE Plus 1.6.2.
Forge EAEP 1.6.4 also supports automatic well assembly selection, including renamed assemblies.

现有联动测试使用 Forge EAEP 1.6.2。Forge EAEP 1.6.4 还支持自动选择构筑井总成，包括已改名的总成。

可选 CPU 接口声明仅用于编译，不包含在发布 JAR 中；实际模组需单独安装匹配的 Forge 版本。
FTB Teams 可选，未安装时使用玩家 UUID 绑定；旧版无绑定黑白洞需要重新放置。
