#!/bin/sh
# Starts Castle Mock in the container as the user "castlemock" and not as root.
#
# The container itself still starts as root, for one reason: the data folder
# /root/.castlemock of an installation that ran as root belongs to root, and only root can
# hand it over. This script does that once, and then gives up root for good before Tomcat
# starts: Tomcat, and so Castle Mock, never runs as root.
#
#   CASTLEMOCK_RUN_AS_ROOT=true   runs as root, as the images up to 2.7 did. The way back
#                                 when something that is mounted cannot be read otherwise.
#
# When the data folder cannot be handed over (a read-only volume, a network share that
# does not let root change owners), Castle Mock is started as root as before, and the log
# says so in a line that starts with WARNING. An update never stops Castle Mock for this.
#
# A container that is started as another user already (docker run --user, runAsUser in
# Kubernetes) is left alone: there is nothing to give up and nothing that can be changed.
set -u

DATA=/root/.castlemock
RUN_AS=castlemock

say() {
    echo "castlemock-entrypoint: $*"
}

# The data folder stays where it always was. Java takes the home folder from the account of
# the user; naming it keeps the folder the same for every user the container runs as.
CATALINA_OPTS="${CATALINA_OPTS:-} -Duser.home=/root"

# How many days the access log of Tomcat is kept (CASTLEMOCK-0075); server.xml reads the value
ACCESS_LOG_DAYS="${CASTLEMOCK_ACCESS_LOG_DAYS:-14}"
case "$ACCESS_LOG_DAYS" in
    ''|*[!0-9]*)
        say "WARNING: CASTLEMOCK_ACCESS_LOG_DAYS is not a number of days: '$ACCESS_LOG_DAYS'. The access log is kept 14 days."
        ACCESS_LOG_DAYS=14
        ;;
esac
CATALINA_OPTS="$CATALINA_OPTS -Dcastlemock.accessLogDays=$ACCESS_LOG_DAYS"
export CATALINA_OPTS

if [ "$(id -u)" != "0" ]; then
    say "started as the user $(id -u), not as root: nothing is changed. The data folder $DATA has to be writable for this user."
    exec "$@"
fi

case "${CASTLEMOCK_RUN_AS_ROOT:-}" in
    true|TRUE|True|1|yes|YES)
        say "WARNING: Castle Mock runs as root, because CASTLEMOCK_RUN_AS_ROOT is set."
        exec "$@"
        ;;
esac

as_root() {
    say "WARNING: $1"
    say "WARNING: Castle Mock runs as root, as it did up to version 2.7. Nothing is lost; put the cause right and start the container again, or set CASTLEMOCK_RUN_AS_ROOT=true to say that this is wanted."
    shift
    exec "$@"
}

mkdir -p "$DATA" 2>/dev/null

# Only when something in the folder is not the user's yet: the first start after the update,
# or files that were copied in by hand. A folder that is fine is not walked through again.
if [ -n "$(find "$DATA" ! -user "$RUN_AS" -print -quit 2>/dev/null)" ]; then
    say "the data folder $DATA is handed over to the user $RUN_AS (uid $(id -u "$RUN_AS")). This is done once and can take a while for a large folder."
    # -h: a link is changed itself, never what it points to
    if ! problem=$(chown -R -h "$RUN_AS:$RUN_AS" "$DATA" 2>&1); then
        as_root "the owner of $DATA could not be changed: $(echo "$problem" | head -n 1)" "$@"
    fi
    say "done."
fi

# Can the user really write there? A volume can refuse it although the owner looks right.
if ! setpriv --reuid="$RUN_AS" --regid="$RUN_AS" --init-groups \
        sh -c 'f="$1/.write-test-$$" && : > "$f" && rm -f "$f"' sh "$DATA" 2>/dev/null; then
    as_root "the user $RUN_AS cannot write to $DATA." "$@"
fi

say "Castle Mock runs as the user $RUN_AS (uid $(id -u "$RUN_AS")), not as root."
exec setpriv --reuid="$RUN_AS" --regid="$RUN_AS" --init-groups --no-new-privs "$@"
