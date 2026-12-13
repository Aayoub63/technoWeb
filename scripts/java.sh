#!/usr/bin/env bash
# Vérifie qu'un JDK 21 ou plus récent est disponible, et le trouve s'il n'est pas dans le PATH.
# Script destiné à être chargé par « source » depuis lancer.sh et tester.sh.

version_java() {
  "$1" -version 2>&1 | awk -F'"' '/version/ {split($2, v, "."); print v[1]; exit}'
}

if [[ -z "${JAVA_HOME:-}" ]]; then
  if command -v /usr/libexec/java_home >/dev/null 2>&1 && /usr/libexec/java_home -v 21+ >/dev/null 2>&1; then
    JAVA_HOME="$(/usr/libexec/java_home -v 21+)"
  else
    for candidat in /opt/homebrew/opt/openjdk@25 /opt/homebrew/opt/openjdk@21 /opt/homebrew/opt/openjdk /usr/lib/jvm/default-java; do
      if [[ -x "$candidat/bin/java" ]]; then JAVA_HOME="$candidat"; break; fi
    done
  fi
fi

if [[ -n "${JAVA_HOME:-}" ]]; then
  export JAVA_HOME
  JAVA="$JAVA_HOME/bin/java"
else
  JAVA="$(command -v java || true)"
fi

if [[ -z "$JAVA" || ! -x "$JAVA" ]]; then
  echo "Aucun JDK trouvé : installez Java 21 ou plus récent, ou définissez JAVA_HOME." >&2
  exit 1
fi
if (( $(version_java "$JAVA") < 21 )); then
  echo "Java $(version_java "$JAVA") détecté : Java 21 ou plus récent est requis." >&2
  exit 1
fi
