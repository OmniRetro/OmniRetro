---
date: 2027-01-01
status: accepted
---
# Trial builds update themselves
**Context:** The Product Owner tries each change on real devices with a debug APK published as a GitHub pre-release, downloaded by hand each time. The update check (ADR 018) was off in debug builds.
**Decision:** A trial has a number: branch, tag and version name are all `X.Y.Z-essai-N`, and its APK is `OmniRetro-X.Y.Z-essai-N.apk`. The Build APK workflow gives the name of the branch to Gradle, `-Pomniretro.trial=X.Y.Z-essai-N`, which refuses it unless X.Y.Z is the version of the app and N a number: a trial named otherwise would be offered, downloaded, then refused. Such a build looks among the pre-releases at every launch, and offers the highest number above its own through the same dialog, download, checks and installer as a release. N keeps growing when X.Y.Z changes.
**Reason:** One flow to maintain, and the signature and version of the APK are checked as for a release. A released app only asks for the latest final release, so it never sees a trial; a debug build without a number still checks nothing.
**Rejected alternatives:** Comparing publication dates (a build does not know its own). A check once a day, as for releases: several trials may come out the same day.
