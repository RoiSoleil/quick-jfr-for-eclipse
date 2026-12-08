package org.eclipse.quickjfr;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.UUID;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;

import jdk.jfr.Configuration;
import jdk.jfr.Recording;
import jdk.jfr.RecordingState;

public final class JfrRecorder {

	public static final String SETTINGS = "profile";

	public static final String RECORDING_NAME = "Quick JFR";

	public static final long MAX_SIZE = 1024L * 1024 * 1024;

	private Recording recording;

	public synchronized boolean isRecording() {
		if (recording != null && recording.getState() == RecordingState.CLOSED) {
			recording = null;
		}
		return recording != null;
	}

	public synchronized void start() throws IOException, ParseException {
		if (isRecording()) {
			throw new IllegalStateException("A recording is already running");
		}
		Recording started = new Recording(Configuration.getConfiguration(SETTINGS));
		try {
			started.setName(RECORDING_NAME);
			started.setToDisk(true);
			started.setMaxSize(MAX_SIZE);
			started.start();
		} catch (RuntimeException | Error e) {
			started.close();
			throw e;
		}
		recording = started;
	}

	public synchronized boolean isStoppedOutside() {
		return isRecording() && recording.getState() == RecordingState.STOPPED;
	}

	public synchronized Duration elapsed() {
		if (!isRecording() || recording.getStartTime() == null) {
			return Duration.ZERO;
		}
		Instant end = recording.getStopTime() != null ? recording.getStopTime() : Instant.now();
		return Duration.between(recording.getStartTime(), end);
	}

	public synchronized StoppedRecording stop() {
		if (!isRecording()) {
			throw new IllegalStateException("No recording is running");
		}
		Recording stopped = recording;
		recording = null;
		if (stopped.getState() != RecordingState.STOPPED) {
			try {
				stopped.stop();
			} catch (RuntimeException | Error e) {
				if (stopped.getState() != RecordingState.STOPPED) {
					stopped.close();
					throw e;
				}
			}
		}
		return new StoppedRecording(stopped);
	}

	public synchronized void close() {
		if (recording != null) {
			recording.close();
			recording = null;
		}
	}

	public static final class StoppedRecording {

		private final Recording recording;

		StoppedRecording(Recording recording) {
			this.recording = recording;
		}

		public void save(Path file) throws IOException {
			Path directory = file.toAbsolutePath().getParent();
			Path part = directory.resolve("." + file.getFileName() + "." + UUID.randomUUID() + ".part");
			try {
				recording.dump(part);
				if (Files.exists(file) && Files.getFileStore(part).supportsFileAttributeView(PosixFileAttributeView.class)) {
					Files.setPosixFilePermissions(part, Files.getPosixFilePermissions(file));
				}
				Files.move(part, file, StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException | RuntimeException e) {
				try {
					Files.deleteIfExists(part);
				} catch (IOException deleteFailure) {
					e.addSuppressed(deleteFailure);
				}
				throw e;
			}
		}

		public void discard() {
			recording.close();
		}
	}
}
