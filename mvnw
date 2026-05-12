#!/usr/bin/env sh
set -eu

MAVEN_VERSION="${MVNW_MAVEN_VERSION:-3.9.9}"
BASE_DIR="$(CDPATH= cd -- "$(dirname -- "$0")" && pwd)"
MAVEN_DIR="$BASE_DIR/.mvn/apache-maven-$MAVEN_VERSION"
ARCHIVE="$BASE_DIR/.mvn/apache-maven-$MAVEN_VERSION-bin.tar.gz"
MAVEN_URL="https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/$MAVEN_VERSION/apache-maven-$MAVEN_VERSION-bin.tar.gz"

if [ ! -x "$MAVEN_DIR/bin/mvn" ]; then
  mkdir -p "$BASE_DIR/.mvn"
  if [ ! -f "$ARCHIVE" ]; then
    tmp_archive="$ARCHIVE.tmp"
    if command -v curl >/dev/null 2>&1; then
      curl --connect-timeout 20 --retry 3 -fsSL "$MAVEN_URL" -o "$tmp_archive"
    elif command -v wget >/dev/null 2>&1; then
      wget -q "$MAVEN_URL" -O "$tmp_archive"
    else
      echo "curl or wget is required to download Maven $MAVEN_VERSION" >&2
      exit 1
    fi
    mv "$tmp_archive" "$ARCHIVE"
  fi
  tar -xzf "$ARCHIVE" -C "$BASE_DIR/.mvn"
fi

MAVEN_PROXY_OPTS="-Djava.net.useSystemProxies=false -DproxySet=false -Dhttp.proxyHost= -Dhttps.proxyHost= -DsocksProxyHost= -Dhttp.nonProxyHosts=* -Dhttps.nonProxyHosts=*"
MAVEN_OPTS="${MAVEN_OPTS:-} $MAVEN_PROXY_OPTS"
export MAVEN_OPTS

if [ -z "${DOCKER_HOST:-}" ] && [ -S "$HOME/.docker/run/docker.sock" ]; then
  DOCKER_HOST="unix://$HOME/.docker/run/docker.sock"
  export DOCKER_HOST
fi

if [ -f "$BASE_DIR/.mvn/settings.xml" ]; then
  exec "$MAVEN_DIR/bin/mvn" -s "$BASE_DIR/.mvn/settings.xml" "$@"
fi

exec "$MAVEN_DIR/bin/mvn" "$@"
