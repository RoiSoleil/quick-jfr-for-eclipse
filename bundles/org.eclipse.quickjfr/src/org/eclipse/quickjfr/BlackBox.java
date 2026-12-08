package org.eclipse.quickjfr;

import java.io.IOException;
import java.nio.file.Path;
import java.text.ParseException;
import java.time.Duration;

import jdk.jfr.Configuration;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Recording;
import jdk.jfr.RecordingState;

public final class BlackBox {

	public static final String SETTINGS = "default";

	public static final String RECORDING_NAME = "Quick JFR black box";

	public static final long MAX_SIZE = 256L * 1024 * 1024;

	private static final BlackBox INSTANCE = new BlackBox();

	private volatile Recording recording;

	public static BlackBox get() {
		return INSTANCE;
	}

	public static boolean isAvailable() {
		return FlightRecorder.isAvailable();
	}

	public boolean isRunning() {
		Recording current = recording;
		return current != null && current.getState() == RecordingState.RUNNING;
	}

	public Duration maxAge() {
		Recording current = recording;
		return current != null ? current.getMaxAge() : Duration.ZERO;
	}

	public synchronized void start(Duration maxAge) throws IOException, ParseException {
		if (isRunning()) {
			recording.setMaxAge(maxAge);
			return;
		}
		stop();
		Recording started = new Recording(Configuration.getConfiguration(SETTINGS));
		try {
			started.setName(RECORDING_NAME);
			started.setToDisk(true);
			started.setMaxAge(maxAge);
			started.setMaxSize(MAX_SIZE);
			started.start();
		} catch (RuntimeException | Error e) {
			started.close();
			throw e;
		}
		recording = started;
	}

	public synchronized void stop() {
		if (recording != null) {
			recording.close();
			recording = null;
		}
	}

	public synchronized void save(Path file) throws IOException {
		if (!isRunning()) {
			throw new IllegalStateException("The black box is not running");
		}
		JfrFiles.dump(recording, file);
	}
}
