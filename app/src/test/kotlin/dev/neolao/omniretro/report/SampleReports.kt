package dev.neolao.omniretro.report

internal val sampleCrashReport: CrashReport
    get() = buildSampleCrashReport()

private fun buildSampleCrashReport(): CrashReport {
    val device = DeviceInfo("0.27.0 (270)", "Google Pixel 9a", "Tensor G4", "16 (API 36)", "64-bit")
    val deviceState =
        DeviceState(
            securityPatch = "2026-12-05",
            buildFingerprint = "google/tegu/tegu:16/BP1A/123:user/release-keys",
            abis = listOf("arm64-v8a", "armeabi-v7a"),
            totalMemoryMb = 7600,
            freeMemoryMb = 2100,
            lowMemory = false,
            freeStorageMb = 40_000,
            batteryCelsius = 36.5f,
            thermalStatus = "light",
            locale = "fr-FR",
        )
    val facts =
        GameFacts(
            launchId = "L1",
            launchedAtMillis = 1000,
            engineName = "Dolphin",
            engineVersion = "5.0",
            libraryFile = "libdolphin_libretro_android.so",
            graphicsApiUsed = "Vulkan",
            graphicsApiChosen = "Vulkan",
            picture = "Filter: smooth",
            rewindOn = false,
            refreshRateHz = 120f,
            options = listOf(ChangedOption("Resolution", "res", "2x")),
        )
    val tombstone =
        Tombstone(
            architecture = Architecture.ARM64,
            signalNumber = 11,
            signalName = "SIGSEGV",
            signalCode = 1,
            signalCodeName = "SEGV_MAPERR",
            faultAddress = 0x20,
            abortMessage = "Abort at /storage/emulated/0/Roms/secret.gba",
            causes = listOf("null pointer dereference"),
            crashDetails = listOf("state" to "loading"),
            crashedThread =
                TombstoneThread(
                    4400,
                    "GLThread",
                    listOf("note one"),
                    listOf(
                        TombstoneFrame(
                            0x9c0a4,
                            "std::operator/(int)",
                            28,
                            "/apex/com.android.runtime/lib64/bionic/libc.so",
                            "abc123",
                        ),
                        TombstoneFrame(0x1f00, "", 0, "", ""),
                    ),
                    listOf("x0" to 0x1234L, "pc" to 0xabcdL),
                ),
            otherThreads =
                (1..70).map {
                    TombstoneThread(
                        it,
                        "t$it",
                        emptyList(),
                        (1..20).map { n ->
                            TombstoneFrame(n.toLong(), "f$n", 1, "/a/lib$it.so", "id$it")
                        },
                        emptyList(),
                    )
                },
            logs = emptyList(),
            complete = true,
        )
    val recording =
        RecordingTrace(
            startedAt = "2026-12-29 10:00:00 +0100",
            fileName = "performance-20261229-100000.txt",
            batteryStart = 30f,
            batteryLast = 35f,
            highestThermalStatus = "moderate",
            samples = (0 until 30).map { SpeedSample(it, if (it == 20) 20 else 60, false) },
            changes = listOf(SettingChange(5, "Picture", "a", "b")),
            stopped = false,
        )
    return CrashReport(
        stoppedAt = "2026-12-29 10:05:00 +0100",
        writtenAt = "2026-12-29 10:06:00 +0100",
        title = "Captain Toad",
        console = "Nintendo Wii U",
        kind = StopKind.NATIVE,
        exit = ExitDetails("native crash", "signal 11 (SIGSEGV), code 1", "foreground", 500_000, 800_000),
        played = PlayedTime(125_000, atLeast = false),
        tombstone = tombstone,
        frozenThreads = emptyList(),
        exceptionTrace = null,
        gaps = emptyList(),
        facts = facts,
        device = device,
        deviceState = deviceState,
        journal = listOf(JournalEvent(0, "Game loaded"), JournalEvent(3000, "First image")),
        recording = recording,
        recordingReportWritten = true,
        engineMessages = listOf("I Libretro Core: loaded", "F libc: Fatal signal 11"),
    )
}

internal val samplePerformanceReport: PerformanceReport
    get() =
        PerformanceReport(
            "2026-12-28 10:15:30",
            DeviceInfo("0.24.0", "Pixel 9a", "Tensor G4", "16 (API 36)", "64-bit"),
            GameInfo("Zelda", "Nintendo 64", "Mupen64Plus-Next", "2.6", "OpenGL ES 3", 60.0),
            Conditions(120f, "Sharp", true, false, 30.5f, 36f, "Light"),
            (0 until 12).map { SpeedSample(it, 60, false) },
            listOf(ChangedOption("Resolution", "mupen_res", "640x480")),
            listOf(SettingChange(8, "Resolution (mupen_res)", "320x240", "640x480")),
            listOf("E Cannot open game"),
        )
