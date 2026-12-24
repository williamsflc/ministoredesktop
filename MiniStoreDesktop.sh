#!/bin/sh
# Inicia MiniStore Desktop. Sirve en la carpeta del zip y en la del proyecto.
# Usa el primer Java 17 o superior que encuentre: carpeta jre, JAVA_HOME o PATH.

error() {
    printf '\n%s\n\n' "$1" >&2
    # Abierto con doble clic no hay terminal donde leer el mensaje
    if [ ! -t 2 ] && [ -n "${DISPLAY:-}${WAYLAND_DISPLAY:-}" ]; then
        if command -v zenity >/dev/null 2>&1; then
            zenity --error --no-markup --title="MiniStore Desktop" --text="$1"
        elif command -v kdialog >/dev/null 2>&1; then
            kdialog --title "MiniStore Desktop" --error "$1"
        elif command -v xmessage >/dev/null 2>&1; then
            xmessage "$1"
        fi
    fi
    exit 1
}

# Carpeta real del script, aunque se abra por un enlace simbólico
script=$0
while [ -L "$script" ]; do
    destino=$(readlink "$script")
    case $destino in
        /*) script=$destino ;;
        *) script=$(dirname -- "$script")/$destino ;;
    esac
done
# La aplicación busca res y data en la carpeta actual
cd -- "$(dirname -- "$script")" || error "No se pudo abrir la carpeta de la aplicación."

jar=MinistoreDesktop.jar
[ -f "$jar" ] || jar=target/MinistoreDesktop.jar
if [ ! -f "$jar" ] || [ ! -f res/app.properties ]; then
    error "Faltan archivos de la aplicación. Descomprima el zip completo y ejecute este archivo desde esa carpeta.
En el proyecto, compile primero con: mvn package"
fi
if [ ! -w . ] || [ ! -w res ]; then
    error "No se puede escribir en $(pwd). Mueva la aplicación a su carpeta personal."
fi

java=
visto=
sin_ventanas=
probar() {
    [ -z "$java" ] && [ -n "$1" ] && [ -x "$1" ] || return 0
    datos=$("$1" -XshowSettings:properties -version 2>&1)
    version=$(printf '%s\n' "$datos" | sed -n 's/^ *java\.specification\.version = \([0-9]*\).*/\1/p')
    [ -n "$version" ] || return 0
    if [ "$version" -lt 17 ]; then
        visto=1
        return 0
    fi
    # Las variantes "headless" de Linux no pueden mostrar ventanas
    hogar=$(printf '%s\n' "$datos" | sed -n 's/^ *java\.home = //p')
    if [ "$(uname -s)" = Linux ] && [ -d "$hogar/lib" ] && [ ! -f "$hogar/lib/libawt_xawt.so" ]; then
        sin_ventanas=1
        return 0
    fi
    java=$1
}
probar "$(pwd)/jre/bin/java"
probar "${JAVA_HOME:+$JAVA_HOME/bin/java}"
probar "$(command -v java 2>/dev/null)"

if [ -z "$java" ]; then
    if [ -n "$sin_ventanas" ]; then
        motivo="El Java instalado es la variante \"headless\", que no puede mostrar ventanas."
    elif [ -n "$visto" ]; then
        motivo="El Java instalado es anterior a la versión 17."
    else
        motivo="No se encontró Java."
    fi
    error "$motivo MiniStore necesita Java 17 o superior.
  Debian / Ubuntu:  sudo apt install openjdk-17-jre
  Otros:            https://adoptium.net"
fi

if [ "$(uname -s)" = Linux ] && [ -z "${DISPLAY:-}${WAYLAND_DISPLAY:-}" ]; then
    error "No hay un entorno gráfico disponible. Ejecute la aplicación desde el escritorio."
fi

exec "$java" -splash:res/splash.gif -jar "$jar"
