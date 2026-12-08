# Quick JFR for Eclipse

[![GitHub Workflow Status](https://img.shields.io/github/actions/workflow/status/RoiSoleil/quick-jfr-for-eclipse/build.yml)](https://github.com/RoiSoleil/quick-jfr-for-eclipse/actions/workflows/build.yml)
[![codecov](https://codecov.io/gh/RoiSoleil/quick-jfr-for-eclipse/branch/main/graph/badge.svg)](https://codecov.io/gh/RoiSoleil/quick-jfr-for-eclipse)
[![GitHub](https://img.shields.io/github/license/RoiSoleil/quick-jfr-for-eclipse)](LICENSE)

Eclipse is slow? Record it. Quick JFR adds a button to the main toolbar that starts a
[Java Flight Recorder](https://docs.oracle.com/en/java/javase/21/jfapi/) recording of the running Eclipse,
with the `profile` settings of the JDK (method sampling every 10 ms, allocations, locks, I/O...). Click it
again to stop the recording: a dialog asks where to save the `.jfr` file, which you can then open in
[JDK Mission Control](https://jdk.java.net/jmc/) or with `jfr print`, or attach to a bug report.

- The button shows a stop icon while recording, and its tooltip tells how long the recording has run.
- The file name defaults to `eclipse-<date>-<time>.jfr`, in the last folder used.
- Cancelling the save dialog asks whether to discard the recording.
- The recording is written to the disk repository of JFR (in `java.io.tmpdir`) while it runs, and keeps at
  most the last 1 GB.
- Closing Eclipse while recording asks whether to save the recording and where; it is written once Eclipse
  really exits, and keeps running if the exit is cancelled.
- A failed save (full disk, read-only folder...) asks for another file instead of losing the recording.

## Black box

Most of the time, you think of recording a slowdown once it is over. So Quick JFR also keeps a **black box**: a
JFR recording of the last 5 minutes of Eclipse, running in the background from the start of Eclipse with the
`default` settings of the JDK, the ones made for production (about 1% overhead). Its own button, the clock, saves
those last minutes to a `.jfr` file at any time, and the black box keeps recording.

*Window > Preferences > Quick JFR* turns the black box off or changes how many minutes it keeps (1 to 60). It is
written to the disk repository of JFR (in `java.io.tmpdir`) and keeps at most 256 MB.

# Update Site

You can find the latest build of Quick JFR for Eclipse here:

https://github.com/RoiSoleil/quick-jfr-for-eclipse/raw/update-site/latest/

*Help > Install New Software...*, add the URL above and select **Quick JFR for Eclipse**. Eclipse must run on
Java 21 or later.

# Build

```
mvn clean install
```

builds the plug-in, the feature and the update site (`update-site/org.eclipse.quickjfr/target/repository`).

For a quick local build without Maven, `ECLIPSE_HOME=/path/to/eclipse ./build.sh --install` compiles the
plug-in against the plug-ins of that Eclipse and copies the jar to its `dropins` folder.

# Tests

```
ECLIPSE_HOME=/path/to/eclipse ./test.sh
```

compiles the plug-in and runs its tests with JUnit and JaCoCo; the coverage report is in
`build/coverage/index.html`.

# License

[Eclipse Public License 2.0](LICENSE)
