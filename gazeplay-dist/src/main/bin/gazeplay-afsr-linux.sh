#!/bin/sh
# GazePlay launcher - Linux x64 (AFSR profile).
# Layout: <install>/bin/<this script>, <install>/lib/*.jar, <install>/lib/jre (bundled Java runtime).
# Paths are resolved from the location of this script, never from the current directory.

set -e

SCRIPT_DIR=$(cd "$(dirname "$0")" && pwd)
INSTALL_DIR=$(dirname "${SCRIPT_DIR}")
LIB_DIR="${INSTALL_DIR}/lib"
JAVA_HOME="${LIB_DIR}/jre"
export JAVA_HOME

# Launchers before 1.12 ran `chmod -R 777` on lib/ at every start. Remove the group/other write
# access they left behind (possible only when the current user owns the installation).
if [ -O "${LIB_DIR}" ]; then
  chmod -R go-w "${LIB_DIR}" 2>/dev/null || echo "Warning: cannot restrict the permissions of ${LIB_DIR}"
fi

# Make sure the bundled Java runtime is executable (archives can lose permission bits).
# Only the owner's execute bit is added, and only where it is missing.
for runtime_file in "${JAVA_HOME}"/bin/* "${JAVA_HOME}"/lib/jspawnhelper; do
  if [ -f "${runtime_file}" ] && [ ! -x "${runtime_file}" ]; then
    chmod u+x "${runtime_file}" 2>/dev/null || echo "Warning: cannot make ${runtime_file} executable"
  fi
done

# Tobii eye trackers need the Tobii drivers (Debian/Ubuntu packages). Only offered interactively.
if command -v dpkg >/dev/null 2>&1; then
  USB_PKG_OK=$(dpkg -s tobiiusbservice 2>/dev/null | grep "install ok installed" || true)
  ENGINE_PKG_OK=$(dpkg -s tobii-engine-linux-ben 2>/dev/null | grep "install ok installed" || true)
  if [ -z "${USB_PKG_OK}" ] || [ -z "${ENGINE_PKG_OK}" ]; then
    echo "Tobii drivers are not installed (only needed for Tobii eye trackers)."
    if [ -t 0 ]; then
      printf "Do you wish to install the Tobii drivers now? [y/N] "
      read -r answer || answer=""
      case "${answer}" in
        [Yy]*) (cd "${INSTALL_DIR}/tobiiDrivers/drivers" && sh ./install_drivers.sh) ;;
        *) echo "Skipping the Tobii drivers installation." ;;
      esac
    fi
  else
    echo "Tobii drivers are installed."
  fi
fi

CLASSPATH=$(find "${LIB_DIR}" -maxdepth 1 -name "*.jar" | sort | tr '\n' ':')

exec "${JAVA_HOME}/bin/java" -cp "${CLASSPATH}" \
  -Xms256m -Xmx1g \
  --add-exports=javafx.base/com.sun.javafx.collections=ALL-UNNAMED \
  -Dlogging.appender.console.level=OFF \
  net.gazeplay.GazePlayLauncher --afsrgazeplay "$@"
