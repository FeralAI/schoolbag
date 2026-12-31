#!/bin/bash
# Steam launch option for The Binding of Isaac: /path/to/isaac.sh %command%
# Shows Schoolbag on the second screen while the game runs: the X display in SCHOOLBAG_DISPLAY, or ArmadaOS's bottom screen.
here=$(cd "$(dirname "$0")" && pwd)
display=${SCHOOLBAG_DISPLAY:-$(sed -n 's/^DISPLAY=//p' "${XDG_RUNTIME_DIR:-/run/user/$UID}/armada-bottom-env" 2>/dev/null | tail -1)}
if [ -n "$display" ]; then
    java=$here/java/bin/java; [ -x "$java" ] || java=java
    # without Steam's overlay and libraries, and gone when this script is
    (unset LD_PRELOAD LD_LIBRARY_PATH; DISPLAY=$display exec setpriv --pdeathsig TERM \
        "$java" -Dsun.java2d.uiScale=1 -Xmx256m -XX:+UseSerialGC -XX:ActiveProcessorCount=2 -jar "$here/schoolbag.jar" "$here") > "$here/schoolbag.log" 2>&1 &
    trap "kill $! 2>/dev/null" EXIT
    trap 'exit 143' TERM INT HUP
fi
"$@" --luadebug
