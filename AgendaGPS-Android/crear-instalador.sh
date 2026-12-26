#!/bin/bash
# Genera el instalador definitivo de Android, firmado con la firma propia de la app.
# La primera vez crea la firma. La contraseña no se escribe en ningún archivo: si quieres,
# se guarda cifrada en el Llavero de tu Mac.
set -euo pipefail
cd "$(dirname "$0")"

FIRMA_DIR="${FIRMA_DIR:-$HOME/AgendaGPS-firma}"
FIRMA="$FIRMA_DIR/agendagps.jks"
LLAVERO="${LLAVERO:-AgendaGPS firma Android}"
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk/libexec/openjdk.jdk/Contents/Home}"
export PATH="$JAVA_HOME/bin:$PATH"
SDK="$(sed -n 's/^sdk.dir=//p' local.properties)"
HERRAMIENTAS="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
VERSION="$(sed -n 's/.*versionName = "\(.*\)".*/\1/p' app/build.gradle.kts)"
INSTALADOR="AgendaGPS-$VERSION.apk"
export CLAVE=""

leer_clave() { # leer_clave "Pregunta": la deja en CLAVE
    IFS= read -rsp "$1 " CLAVE
    echo
}

clave_correcta() {
    keytool -list -keystore "$FIRMA" -storepass:env CLAVE > /dev/null 2>&1
}

guardar_en_llavero() {
    # En hexadecimal y por la entrada estándar, para que no aparezca en la lista de procesos
    local hex
    hex="$(printf '%s' "$CLAVE" | xxd -p | tr -d '\n')"
    printf 'add-generic-password -U -a agendagps -s "%s" -X %s\n' "$LLAVERO" "$hex" | security -i > /dev/null
    [ "$(security find-generic-password -a agendagps -s "$LLAVERO" -w 2> /dev/null)" = "$CLAVE" ]
}

ofrecer_llavero() {
    local respuesta
    read -rp "¿Guardarla en el Llavero de este Mac para no tener que recordarla? (s/n) " respuesta
    case "$respuesta" in
        [sSyY]*)
            if guardar_en_llavero; then
                echo "Guardada. La encuentras en la app Acceso a Llaveros como \"$LLAVERO\"."
            else
                echo "No se pudo guardar en el Llavero. Apúntala en un lugar seguro."
            fi ;;
        *) echo "De acuerdo. Apúntala en un lugar seguro." ;;
    esac
}

if [ ! -f app/google-services.json ]; then
    echo "Falta app/google-services.json (ver README.md)."
    exit 1
fi

if [ ! -f "$FIRMA" ]; then
    echo "Vamos a crear la firma de la app. Sin su contraseña no podrás publicar actualizaciones."
    echo "Usa al menos 6 caracteres, sin acentos ni ñ. Al escribirla no se ve nada; es normal."
    echo
    while true; do
        leer_clave "Contraseña nueva:"
        PRIMERA="$CLAVE"
        if [ "${#CLAVE}" -lt 6 ]; then
            echo "Es muy corta: necesita al menos 6 caracteres."; continue
        fi
        if printf '%s' "$CLAVE" | LC_ALL=C grep -q '[^ -~]'; then
            echo "Usa solo letras sin acento, números y símbolos."; continue
        fi
        leer_clave "Escríbela otra vez:"
        [ "$CLAVE" = "$PRIMERA" ] && break
        echo "No coinciden. Vamos de nuevo."
    done
    mkdir -p "$FIRMA_DIR"
    chmod 700 "$FIRMA_DIR"
    keytool -genkeypair -keystore "$FIRMA" -alias agendagps -keyalg RSA -keysize 4096 \
        -validity 10000 -dname "CN=Global Pink Studio, C=MX" -storepass:env CLAVE > /dev/null 2>&1
    chmod 600 "$FIRMA"
    echo "Firma creada."
    ofrecer_llavero
    echo
else
    CLAVE="$(security find-generic-password -a agendagps -s "$LLAVERO" -w 2> /dev/null || true)"
    if [ -n "$CLAVE" ] && clave_correcta; then
        echo "Contraseña leída del Llavero."
    else
        INTENTOS=0
        leer_clave "Contraseña de la firma:"
        until clave_correcta; do
            INTENTOS=$((INTENTOS + 1))
            if [ "$INTENTOS" -ge 5 ]; then
                echo "Sigue sin coincidir. Puedes volver a intentarlo cuando quieras: no se bloquea."
                exit 1
            fi
            leer_clave "No es correcta. Inténtalo otra vez:"
        done
        ofrecer_llavero
    fi
fi

echo "Compilando la versión $VERSION (tarda uno o dos minutos)..."
# La compilación no necesita la contraseña
env -u CLAVE ./gradlew assembleRelease --console=plain --quiet
env -u CLAVE ./gradlew --stop > /dev/null

"$HERRAMIENTAS/apksigner" -J-enable-native-access=ALL-UNNAMED sign --ks "$FIRMA" --ks-pass env:CLAVE \
    --v4-signing-enabled false --out "$INSTALADOR" app/build/outputs/apk/release/app-release-unsigned.apk
"$HERRAMIENTAS/apksigner" -J-enable-native-access=ALL-UNNAMED verify "$INSTALADOR"

echo
echo "Listo: $PWD/$INSTALADOR"
echo "Guarda una copia de $FIRMA y su contraseña fuera de este Mac."
