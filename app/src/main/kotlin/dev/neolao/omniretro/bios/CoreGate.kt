package dev.neolao.omniretro.bios

import dev.neolao.omniretro.rom.AssetsFailure
import dev.neolao.omniretro.rom.Core

/** What a core needs on the phone before it can start a game. */
sealed interface CoreRequirement {
    /** The phone does OpenGL ES 3. */
    data object Gles3 : CoreRequirement

    /** The app runs as a 64-bit process: the core has no 32-bit library. */
    data object Process64Bit : CoreRequirement

    /** The APK holds the core's library, which the core has for 64-bit ARM only. */
    data object Arm64Only : CoreRequirement

    /** The device does Vulkan 1.1 on Android 8 or later: the core has no other renderer. */
    data object Vulkan : CoreRequirement

    /** The device does Vulkan 1.1 on Android 8 or later, or else OpenGL ES 3.2, which the core asks for. */
    data object VulkanOrGles32 : CoreRequirement

    /**
     * Files the core reads from its system directory, shipped as the asset [archive]: it holds the folder [folder] and is
     * unpacked into `<system directory>/<folder>`. [version] names the archive content (its SHA-256 prefix) and
     * [unpackedBytes] is the size of everything it holds once unpacked.
     */
    data class BundledAssets(
        val archive: String,
        val folder: String,
        val version: String,
        val unpackedBytes: Long,
    ) : CoreRequirement
}

/** The cores that need more than a phone with the cores' usual libraries; every other core has no row. */
val CORE_REQUIREMENTS: Map<Core, List<CoreRequirement>> =
    mapOf(
        Core.MUPEN64PLUS_NEXT to listOf(CoreRequirement.Gles3),
        Core.DOLPHIN to
            listOf(
                CoreRequirement.Process64Bit,
                CoreRequirement.Gles3,
                CoreRequirement.BundledAssets("dolphin.zip", "dolphin-emu", "2612", 3_401_072L),
            ),
        Core.FLYCAST to listOf(CoreRequirement.Process64Bit),
        Core.AZAHAR to listOf(CoreRequirement.Arm64Only, CoreRequirement.VulkanOrGles32),
        Core.ARMSX2 to
            listOf(
                CoreRequirement.Process64Bit,
                CoreRequirement.Vulkan,
                CoreRequirement.BundledAssets("armsx2.zip", "pcsx2/resources", "89b0989e", 9_117_454L),
            ),
        Core.PCEE2 to
            listOf(
                CoreRequirement.Process64Bit,
                CoreRequirement.Vulkan,
                CoreRequirement.BundledAssets("pcee2.zip", "pcsx2/resources", "f70ca4fa", 8_340_359L),
            ),
        Core.PPSSPP to
            listOf(
                CoreRequirement.Gles3,
                CoreRequirement.BundledAssets("ppsspp.zip", "PPSSPP", "4c4c4fad", 17_125_388L),
            ),
    )

/** What a launch with a core may do: start, or stop because a requirement is not met. */
sealed interface CoreGate {
    data object Go : CoreGate

    /** The core has no 32-bit library and the app runs as a 32-bit process. */
    data object Needs64Bit : CoreGate

    /** The core exists for 64-bit ARM only and the app is not that. */
    data object NeedsArm64 : CoreGate

    /** The core needs OpenGL ES 3 and the phone does not do it. */
    data object NeedsGles3 : CoreGate

    data object NeedsVulkan : CoreGate

    /** The core needs Vulkan 1.1 or OpenGL ES 3.2 and the phone does neither. */
    data object NeedsVulkanOrGles32 : CoreGate

    /** The core's bundled files could not be put in place. */
    data class AssetsFailed(
        val reason: AssetsFailure,
    ) : CoreGate
}

/**
 * Whether a game of [core] may start. [is64Bit] tells if the app runs as a 64-bit process, [packaged] if the APK holds the
 * library of [core] (a core for 64-bit ARM only is in no other APK; it is asked only for such a core), [gles3] and [gles32] if
 * the phone does OpenGL ES 3 and 3.2, [vulkan] if it does Vulkan 1.1 (see [doesVulkan11]); [prepareAssets] puts a core's bundled
 * files in place and returns why it could not. It is not called when the phone cannot run the core.
 */
fun checkCore(
    core: Core,
    is64Bit: Boolean,
    packaged: () -> Boolean,
    gles3: Boolean,
    gles32: Boolean,
    vulkan: Boolean,
    prepareAssets: (CoreRequirement.BundledAssets) -> AssetsFailure?,
): CoreGate {
    val requirements = CORE_REQUIREMENTS[core].orEmpty()
    if (CoreRequirement.Process64Bit in requirements && !is64Bit) {
        return CoreGate.Needs64Bit
    }
    if (CoreRequirement.Arm64Only in requirements && !packaged()) {
        return CoreGate.NeedsArm64
    }
    if (CoreRequirement.Gles3 in requirements && !gles3) {
        return CoreGate.NeedsGles3
    }
    if (CoreRequirement.Vulkan in requirements && !vulkan) {
        return CoreGate.NeedsVulkan
    }
    if (CoreRequirement.VulkanOrGles32 in requirements && !vulkan && !gles32) {
        return CoreGate.NeedsVulkanOrGles32
    }
    for (assets in requirements.filterIsInstance<CoreRequirement.BundledAssets>()) {
        val failure = prepareAssets(assets)
        if (failure != null) {
            return CoreGate.AssetsFailed(failure)
        }
    }
    return CoreGate.Go
}

private const val VULKAN_1_1 = 0x401000
private const val VULKAN_MIN_SDK = 26

/** Whether the device does Vulkan 1.1 on Android 8 or later; [hasVulkanVersion] asks the system whether it has the feature at that version. */
fun doesVulkan11(
    sdkInt: Int,
    hasVulkanVersion: (Int) -> Boolean,
): Boolean = sdkInt >= VULKAN_MIN_SDK && hasVulkanVersion(VULKAN_1_1)
