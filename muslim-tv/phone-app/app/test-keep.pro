# Only with -PtestRelease: the test runner needs the Kotlin library, which the app itself never uses.
-keep class kotlin.** { *; }
