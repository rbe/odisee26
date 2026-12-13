#!/usr/bin/env bash

#set -o nounset
#set -o errexit

# ODISEE_HOME and the Keycloak variables come from the container environment.
# odictl is on PATH. This process does not source a profile.
: "${ODISEE_HOME:=/home/odisee}"
export ODISEE_HOME

# The image serves HTTPS only, on PORT (default 8443). Without a keystore in
# SERVER_SSL_KEY_STORE, it uses a self-signed certificate in var/tls. The
# certificate is created when it is missing and replaced after 800 days.
# Under OrgMe (ORGME_SUBSYSTEM_DIR), the application listens with plain HTTP
# on 127.0.0.1:8080 (rule 12 of rbe/orgme-contract), so no certificate is made.
odisee_https() {
    if [ -n "${ORGME_SUBSYSTEM_DIR:-}" ]; then
        return 0
    fi
    export SERVER_PORT="${PORT:-8443}"
    export SERVER_SSL_ENABLED=true
    if [ -n "${SERVER_SSL_KEY_STORE:-}" ]; then
        return 0
    fi
    local tls="${ODISEE_HOME}/var/tls"
    local store="${tls}/odisee.p12"
    local password="${tls}/password"
    mkdir -p -m 700 "${tls}"
    if [ ! -s "${store}" ] || [ ! -s "${password}" ] || [ -n "$(find "${store}" -mtime +800 2>/dev/null)" ]; then
        rm -f "${store}"
        (umask 077 && head -c 24 /dev/urandom | base64 | tr -d '/+=\n' > "${password}")
        keytool -genkeypair -alias odisee -keyalg EC -groupname secp256r1 -validity 825 \
            -dname "CN=localhost" -ext "SAN=dns:localhost,ip:127.0.0.1" \
            -storetype PKCS12 -keystore "${store}" -storepass "$(cat "${password}")" -noprompt >/dev/null
        echo "Self-signed certificate ${store}"
    fi
    export SERVER_SSL_KEY_STORE="file:${store}"
    export SERVER_SSL_KEY_STORE_TYPE=PKCS12
    export SERVER_SSL_KEY_ALIAS=odisee
    SERVER_SSL_KEY_STORE_PASSWORD="$(cat "${password}")"
    export SERVER_SSL_KEY_STORE_PASSWORD
}
odisee_https
# LibreOffice only. The JVM stays in the foreground below so the container
# lifecycle follows the service. `odictl -q start` is the bare-metal command
# and would launch application.jar a second time.
# ODISEE_SHELL=1 backgrounds that same JVM and execs bash for `podman run -it`.
odictl -q start-inst
sleep 5
echo
echo "Running Office instances:"
echo
ps ax | grep soffice | grep -v grep
echo

if [ "${ODISEE_SHELL:-}" = "1" ]; then
    # The interactive shell replaces this process. A background JVM in this
    # process group receives SIGHUP on macOS unless it already ignores HUP.
    # Monitor mode would stop this job when the interactive shell starts.
    set +m
    trap '' HUP
    java \
        -Xms1g -Xmx1g \
        -Djava.security.egd=file:/dev/./urandom \
        -jar ${ODISEE_HOME}/application.jar &
    ODISEE_JVM_PID=$!
    disown "${ODISEE_JVM_PID}" 2>/dev/null || disown 2>/dev/null || true
    trap - HUP
    export ODISEE_JVM_PID
    # Record the pid in this process. The JVM may still be stopped when the
    # shell exits, and then it never reaches its own pid write.
    if [ -n "${JAVA_PIDFILE:-}" ]
    then
        printf '%s\n' "${ODISEE_JVM_PID}" > "${JAVA_PIDFILE}"
    fi
    # --rcfile installs the EXIT and TERM traps in the shell that becomes PID 1.
    # A login shell is not used. podman exec is the shell when this variable is unset.
    rc=$(mktemp)
    cat > "${rc}" << 'EOF'
stop_odisee_shell() {
    trap - EXIT TERM
    if [ -n "${ODISEE_JVM_PID:-}" ]; then
        kill "${ODISEE_JVM_PID}" 2>/dev/null || true
        wait "${ODISEE_JVM_PID}" 2>/dev/null || true
    fi
    if [ -n "${ODISEE_HOME:-}" ]; then
        local pid args
        while read -r pid args; do
            case "${args}" in
                *soffice*"${ODISEE_HOME}"*|*oosplash*"${ODISEE_HOME}"*)
                    if [ "${pid}" != "$$" ]; then
                        kill "${pid}" 2>/dev/null || true
                    fi
                    ;;
            esac
        done < <(ps ax -o pid=,args= 2>/dev/null || true)
    fi
    exit 0
}
trap stop_odisee_shell EXIT TERM
EOF
    exec bash --rcfile "${rc}" -i
fi

java \
    -Xms1g -Xmx1g \
    -Djava.security.egd=file:/dev/./urandom \
    -jar ${ODISEE_HOME}/application.jar

exit 0
