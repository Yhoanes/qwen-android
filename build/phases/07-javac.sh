#!/usr/bin/env bash
#
# 07-javac.sh - compile Qwen Code Android Java host sources + generated R/BuildConfig (UTF-8).
#

log "[8/12] javac (UTF-8)"
mapfile -d '' JAVA_SOURCES < <(find "$JAVA_DIR" -name '*.java' -print0 | sort -z)
[ "${#JAVA_SOURCES[@]}" -gt 0 ] || die "no java sources under $JAVA_DIR"
mapfile -d '' GEN_SOURCES < <(find "$GEN_DIR" -name '*.java' -print0 | sort -z)
[ "${#GEN_SOURCES[@]}" -gt 0 ] || die "no generated sources under $GEN_DIR"

log "  compiling ${#JAVA_SOURCES[@]} app sources + ${#GEN_SOURCES[@]} generated sources"
JAVAC_ARGS_FILE="$BUILD_DIR/javac-sources.txt"
: > "$JAVAC_ARGS_FILE"
for f in "${GEN_SOURCES[@]}" "${JAVA_SOURCES[@]}"; do
    printf '%s\n' "$f" >> "$JAVAC_ARGS_FILE"
done

javac --release 17 -encoding UTF-8 -J-Dfile.encoding=UTF-8 -J-Dsun.jnu.encoding=UTF-8 \
    -d "$OBJ_DIR" \
    -cp "$ANDROID_JAR" \
    "@$JAVAC_ARGS_FILE"
rm -f "$JAVAC_ARGS_FILE"
