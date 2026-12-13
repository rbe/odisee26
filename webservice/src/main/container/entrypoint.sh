#!/usr/bin/env bash

#set -o nounset
#set -o errexit

# ODISEE_HOME and the Keycloak variables come from the container environment.
# odictl is on PATH. This process does not source a profile.
: "${ODISEE_HOME:=/home/odisee}"
export ODISEE_HOME

# The image serves HTTPS only. The certificate is the PEM file tls/cert.pem and
# its key is tls/key.pem. On its own, Odisee listens on PORT (default 8443) and
# keeps tls/ in var. Under OrgMe (ORGME_SUBSYSTEM_DIR), tls/ is in that folder,
# and the application listens on 127.0.0.1:8080 (rule 12 of rbe/orgme-contract).
# A missing or expired certificate is replaced by a new self-signed one.
# SERVER_SSL_CERTIFICATE or SERVER_SSL_KEY_STORE of the caller wins on its own.
odisee_tls_files() {
    local tls="$1"
    mkdir -p -m 700 "${tls}"
    if [ -s "${tls}/cert.pem" ] && [ -s "${tls}/key.pem" ] \
        && openssl x509 -checkend 0 -noout -in "${tls}/cert.pem" >/dev/null 2>&1; then
        return 0
    fi
    (umask 077 && openssl req -x509 -newkey ec -pkeyopt ec_paramgen_curve:prime256v1 -nodes -days 825 \
        -subj "/CN=localhost" -addext "subjectAltName=IP:127.0.0.1,DNS:localhost" \
        -keyout "${tls}/key.pem" -out "${tls}/cert.pem" 2>/dev/null) || return 1
    chmod 644 "${tls}/cert.pem"
    echo "Self-signed certificate ${tls}/cert.pem"
}

odisee_https() {
    local tls="${ODISEE_HOME}/var/tls"
    if [ -n "${ORGME_SUBSYSTEM_DIR:-}" ]; then
        tls="${ORGME_SUBSYSTEM_DIR}/tls"
    elif [ -n "${SERVER_SSL_CERTIFICATE:-}${SERVER_SSL_KEY_STORE:-}" ]; then
        export SERVER_PORT="${PORT:-8443}" SERVER_SSL_ENABLED=true
        return 0
    else
        export SERVER_PORT="${PORT:-8443}"
    fi
    odisee_tls_files "${tls}" || { echo "Odisee cannot write the certificate in ${tls}" >&2; exit 1; }
    export SERVER_SSL_ENABLED=true
    export SERVER_SSL_CERTIFICATE="file:${tls}/cert.pem"
    export SERVER_SSL_CERTIFICATE_PRIVATE_KEY="file:${tls}/key.pem"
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
