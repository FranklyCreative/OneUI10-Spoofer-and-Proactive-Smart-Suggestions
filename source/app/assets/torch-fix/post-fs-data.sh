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

need_patch=0
if [ ! -f "$SRC" ]; then
  need_patch=1
elif ! grep -F "name=\"$FLAG\"" "$SRC" >/dev/null 2>&1; then
  need_patch=1
fi

if [ "$need_patch" -eq 1 ]; then
  TMP="$MODDIR/camera-feature.xml.tmp"
  cat "$DST" > "$TMP" || { log "copy failed"; exit 1; }
  if grep -F "name=\"$FLAG\"" "$TMP" >/dev/null 2>&1; then
    mv "$TMP" "$SRC"
    log "live file already has $FLAG"
  else
    : > "$SRC"
    inserted=0
    while IFS= read -r line || [ -n "$line" ]; do
      case "$line" in
        *"</resources>"*)
          printf '    <local name="%s" value="true"/>\n' "$FLAG" >> "$SRC"
          printf '%s\n' "$line" >> "$SRC"
          inserted=1
          ;;
        *)
          printf '%s\n' "$line" >> "$SRC"
          ;;
      esac
    done < "$TMP"
    rm -f "$TMP"
    if [ "$inserted" -ne 1 ]; then
      log "patch failed: no </resources> in $DST"
      rm -f "$SRC"
      exit 1
    fi
    log "patched $FLAG into $SRC"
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
