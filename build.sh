#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
BUNDLE=bundles/org.eclipse.quickjfr
: "${ECLIPSE_HOME:?Set ECLIPSE_HOME to your Eclipse installation directory}"
INSTALL=
for option in ${@+"$@"}; do
	case "$option" in
	--install) INSTALL=yes ;;
	*)
		echo "Unknown option $option"
		exit 2
		;;
	esac
done
case "$(uname -s)" in
MINGW* | MSYS* | CYGWIN*)
	ECLIPSE_HOME=$(cygpath -m "$ECLIPSE_HOME")
	;;
esac
QUALIFIER=$(date +%Y%m%d%H%M%S)
VERSION=$(sed -n 's/^Bundle-Version: //p' $BUNDLE/META-INF/MANIFEST.MF | sed "s/qualifier/$QUALIFIER/")
rm -rf bin dist && mkdir -p bin/classes dist
JAR="dist/org.eclipse.quickjfr_${VERSION}.jar"
javac --release 21 -nowarn -encoding UTF-8 -cp "$ECLIPSE_HOME/plugins/*" -d bin/classes $(find $BUNDLE/src -name '*.java')
sed "s/^Bundle-Version: .*/Bundle-Version: ${VERSION}/" $BUNDLE/META-INF/MANIFEST.MF > bin/MANIFEST.MF
jar --create --file "$JAR" --manifest bin/MANIFEST.MF -C bin/classes org -C "$BUNDLE" plugin.xml -C "$BUNDLE" icons
echo "Built $JAR"
if [ -n "$INSTALL" ]; then
	rm -f "$ECLIPSE_HOME"/dropins/org.eclipse.quickjfr_*.jar
	mkdir -p "$ECLIPSE_HOME/dropins"
	cp "$JAR" "$ECLIPSE_HOME/dropins/"
	echo "Installed in $ECLIPSE_HOME/dropins: restart Eclipse"
fi
