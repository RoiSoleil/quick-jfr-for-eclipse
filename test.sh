#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
BUNDLE=bundles/org.eclipse.quickjfr
: "${ECLIPSE_HOME:?Set ECLIPSE_HOME to your Eclipse installation directory}"
MIN_COVERAGE=20
JACOCO=0.8.15
JUNIT=6.1.3
MAVEN=https://repo1.maven.org/maven2
SEP=:
case "$(uname -s)" in
MINGW* | MSYS* | CYGWIN*)
	SEP=';'
	ECLIPSE_HOME=$(cygpath -m "$ECLIPSE_HOME")
	;;
esac

mkdir -p .cache
fetch() {
	[ -f ".cache/$(basename "$1")" ] || curl -sfL -o ".cache/$(basename "$1")" "$MAVEN/$1"
}
fetch "org/jacoco/org.jacoco.agent/$JACOCO/org.jacoco.agent-$JACOCO-runtime.jar"
fetch "org/jacoco/org.jacoco.cli/$JACOCO/org.jacoco.cli-$JACOCO-nodeps.jar"
fetch "org/junit/platform/junit-platform-console-standalone/$JUNIT/junit-platform-console-standalone-$JUNIT.jar"
CONSOLE=".cache/junit-platform-console-standalone-$JUNIT.jar"

rm -rf build && mkdir -p build/classes build/test-classes
ECLIPSE_CP=$(find "$ECLIPSE_HOME/plugins" -maxdepth 1 -name '*.jar' | grep -v -E 'junit|opentest4j|apiguardian|\.source_' | tr '\n' "$SEP")
echo "-cp \"$ECLIPSE_CP\"" > build/main.args
find $BUNDLE/src -name '*.java' >> build/main.args
echo "-cp \"build/classes$SEP$CONSOLE$SEP$ECLIPSE_CP\"" > build/test.args
find $BUNDLE/test -name '*.java' >> build/test.args
echo "-cp \"build/classes${SEP}build/test-classes$SEP$BUNDLE$SEP$CONSOLE$SEP$ECLIPSE_CP\"" > build/run.args
javac --release 21 -nowarn -encoding UTF-8 -g -d build/classes @build/main.args
javac --release 21 -nowarn -encoding UTF-8 -d build/test-classes @build/test.args

STATUS=0
java -Dfile.encoding=UTF-8 \
	-javaagent:".cache/org.jacoco.agent-$JACOCO-runtime.jar=destfile=build/jacoco.exec,includes=org.eclipse.quickjfr.*" \
	@build/run.args org.junit.platform.console.ConsoleLauncher execute --scan-classpath build/test-classes \
	--details=tree --disable-banner ${@+"$@"} || STATUS=$?

java -jar ".cache/org.jacoco.cli-$JACOCO-nodeps.jar" report build/jacoco.exec --classfiles build/classes \
	--sourcefiles $BUNDLE/src --csv build/coverage.csv --xml build/coverage.xml --html build/coverage >/dev/null
awk -F, -v min="$MIN_COVERAGE" 'NR > 1 { missed += $8; covered += $9; printf "  %-28s %5.1f%%\n", $3, 100 * $9 / ($8 + $9) }
	END { total = 100 * covered / (missed + covered); printf "Line coverage: %.1f%% (minimum %d%%), report in build/coverage/index.html\n", total, min; exit total < min }' \
	build/coverage.csv || STATUS=1
exit $STATUS
