#!/system/bin/sh
# Add SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT=true to the device's own
# /system/cameradata/camera-feature.xml and bind-mount the result.
# Does not rely on KernelSU magic-mount or a metamodule.
MODDIR="${0%/*}"
LOG="$MODDIR/mount.log"
SRC="$MODDIR/camera-feature.xml"
DST="/system/cameradata/camera-feature.xml"
FLAG='SUPPORT_CAMERA_ASSISTANT_FLASHLIGHT'

log() {
  ts=$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null || cat /proc/uptime)
  echo "$ts $*" >> "$LOG"
}

: > "$LOG"
log "post-fs-data start"

if [ -f "$MODDIR/disable" ] || [ -f "$MODDIR/remove" ]; then
  log "skip: disable or remove present"
  exit 0
fi

if [ ! -e "$DST" ]; then
  log "skip: dest missing: $DST"
  exit 0
fi

has_enabled_flag() {
  grep -E "name=\"$FLAG\"[^>]*value=\"true\"|value=\"true\"[^>]*name=\"$FLAG\"" "$1" >/dev/null 2>&1
}

need_patch=0
if [ ! -f "$SRC" ]; then
  need_patch=1
elif ! has_enabled_flag "$SRC"; then
  need_patch=1
fi

if [ "$need_patch" -eq 1 ]; then
  TMP="$MODDIR/camera-feature.xml.tmp"
  OUT="$MODDIR/camera-feature.xml.out"
  cat "$DST" > "$TMP" || { log "copy failed"; exit 1; }
  if has_enabled_flag "$TMP"; then
    mv -f "$TMP" "$SRC"
    log "live file already has $FLAG=true"
  else
    : > "$OUT"
    inserted=0
    while IFS= read -r line || [ -n "$line" ]; do
      case "$line" in
        *"name=\"$FLAG\""*)
          if [ "$inserted" -eq 0 ]; then
            printf '    <local name="%s" value="true"/>\n' "$FLAG" >> "$OUT"
            inserted=1
          fi
          ;;
        *"</resources>"*)
          if [ "$inserted" -eq 0 ]; then
            printf '    <local name="%s" value="true"/>\n' "$FLAG" >> "$OUT"
            inserted=1
          fi
          printf '%s\n' "$line" >> "$OUT"
          ;;
        *)
          printf '%s\n' "$line" >> "$OUT"
          ;;
      esac
    done < "$TMP"
    rm -f "$TMP"
    if [ "$inserted" -ne 1 ]; then
      log "patch failed: no </resources> in $DST"
      rm -f "$OUT"
      exit 1
    fi
    mv -f "$OUT" "$SRC" || { rm -f "$OUT"; log "atomic move failed"; exit 1; }
    log "patched $FLAG=true into $SRC"
  fi
fi

if grep -F " $DST " /proc/mounts >/dev/null 2>&1; then
  log "skip: already mounted: $DST"
  exit 0
fi

chown 0:0 "$SRC" >>"$LOG" 2>&1
chmod 0644 "$SRC" >>"$LOG" 2>&1
chcon u:object_r:system_file:s0 "$SRC" >>"$LOG" 2>&1

if mount --bind "$SRC" "$DST" >>"$LOG" 2>&1; then
  log "bind mount ok: $SRC -> $DST"
else
  log "bind mount failed: $SRC -> $DST"
  exit 1
fi

exit 0
