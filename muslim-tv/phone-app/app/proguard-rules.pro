# libadb-android, Conscrypt and Bouncy Castle use reflection for their providers.
-keep class io.github.muntashirakon.adb.** { *; }
-keep class org.conscrypt.** { *; }
-keep class org.bouncycastle.** { *; }
-keep class com.android.org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn com.android.org.conscrypt.**
-dontwarn javax.naming.**
# The app's own classes keep their names, so a crash report names the real class.
-keep class com.majnioui.tv.setup.** { *; }
