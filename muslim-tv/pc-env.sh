# Sets JAVA_HOME and ANDROID_HOME for this Git Bash window. Run it with "source", not on its own:
#
#   source muslim-tv/pc-env.sh
#
# It looks for a JDK 17 (Temurin under AppData\Local\Programs, Eclipse Adoptium, or Android Studio's own)
# and the Android SDK under AppData\Local\Android\Sdk. A JAVA_HOME or ANDROID_HOME already set is kept.
_la="${LOCALAPPDATA:-$USERPROFILE/AppData/Local}"
_la="${_la//\\//}"
if [ ! -x "${JAVA_HOME:-/none}/bin/java" ] && [ ! -x "${JAVA_HOME:-/none}/bin/java.exe" ]; then
  JAVA_HOME=""
  for _j in "$_la"/Programs/Temurin17/jdk-17* "/c/Program Files/Eclipse Adoptium"/jdk-17* \
            "/c/Program Files/Android/Android Studio/jbr"; do
    if [ -x "$_j/bin/java.exe" ] || [ -x "$_j/bin/java" ]; then JAVA_HOME="$_j"; break; fi
  done
fi
if [ -z "${ANDROID_HOME:-}" ] || [ ! -d "$ANDROID_HOME/platforms" ]; then
  ANDROID_HOME="$_la/Android/Sdk"
fi
export JAVA_HOME ANDROID_HOME
unset _la _j
if [ -n "$JAVA_HOME" ] && [ -d "$ANDROID_HOME/platforms/android-34" ]; then
  echo "OK  JAVA_HOME=$JAVA_HOME"
  echo "OK  ANDROID_HOME=$ANDROID_HOME"
else
  echo "Not found: JAVA_HOME='$JAVA_HOME' ANDROID_HOME='$ANDROID_HOME'. Set them by hand (muslim-tv/SETUP.md step 1)."
fi
