package dev.neolao.omniretro.update

private val VERSION_PATTERN = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

// The suffix app/build.gradle.kts gives a trial build, and the tag of its pre-release.
private const val TRIAL_SEPARATOR = "-essai-"
private val TRIAL_NUMBER = Regex("""[1-9]\d*""")

/** A release number: major.minor.patch, and the number of the [trial] built from it, 0 for a final release. */
data class Version(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val trial: Int = 0,
) : Comparable<Version> {
    override fun compareTo(other: Version): Int =
        compareValuesBy(this, other, Version::major, Version::minor, Version::patch, Version::trial)

    override fun toString(): String {
        val number = "$major.$minor.$patch"
        if (trial == 0) {
            return number
        }
        return "$number$TRIAL_SEPARATOR$trial"
    }

    companion object {
        /** The version of `vX.Y.Z` or `X.Y.Z`; null for anything else, a pre-release suffix included. */
        fun parse(text: String): Version? {
            val match = VERSION_PATTERN.matchEntire(text)
            if (match == null) {
                return null
            }
            val parts = match.groupValues.drop(1).map { it.toIntOrNull() }
            if (parts.any { it == null }) {
                return null
            }
            return Version(parts[0]!!, parts[1]!!, parts[2]!!)
        }

        /** The version of a trial build, `X.Y.Z-essai-N`; null for anything else, a final release included. */
        fun parseTrial(text: String): Version? {
            val base = parse(text.substringBefore(TRIAL_SEPARATOR))
            val number = text.substringAfter(TRIAL_SEPARATOR, "")
            if (base == null || !TRIAL_NUMBER.matches(number)) {
                return null
            }
            return number.toIntOrNull()?.let { base.copy(trial = it) }
        }
    }
}

/** The version an app named [versionName] is, final or trial. */
fun versionOf(versionName: String): Version? = Version.parse(versionName) ?: Version.parseTrial(versionName)
