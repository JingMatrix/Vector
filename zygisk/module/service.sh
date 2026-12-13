# Extract the directory path and change directory 
MODDIR="${0%/*}"
cd "$MODDIR" || exit 1

# BusyBox and util-linux `unshare -m` default to `--propagation private`, detaching mounts from
# their peer groups before the child runs so a subsequent `mount -o rslave none /` is a no-op
# and later global mounts (such as IncrementalFS /data/app/~~... mounts) never propagate into
# the daemon's namespace. Pass `--propagation slave` when supported; fall back to toybox's
# `unshare -m` (which leaves mounts shared) followed by `mount -o rslave none /`.
if unshare --propagation slave -m true 2>/dev/null; then
    unshare --propagation slave -m "$MODDIR/daemon" "$@" &
else
    unshare -m /system/bin/sh -c '
        mount -o rslave none / || echo "vector: this mount namespace stays shared" >&2
        exec "$0" "$@"
    ' "$MODDIR/daemon" "$@" &
fi
