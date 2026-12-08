package org.eclipse.quickjfr;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import jdk.jfr.Configuration;
import jdk.jfr.FlightRecorder;
import jdk.jfr.Recording;
import jdk.jfr.consumer.RecordingFile;

class BlackBoxTest {

	private final BlackBox blackBox = BlackBox.get();

	@TempDir
	Path directory;

	@AfterEach
	void stopBlackBox() {
		blackBox.stop();
	}

	@Test
	void keepsTheLastMinutesWithTheDefaultSettingsAndKeepsRunningAfterASave() throws Exception {
		assertTrue(BlackBox.isAvailable());
		assertFalse(blackBox.isRunning());
		blackBox.start(Duration.ofMinutes(5));
		assertTrue(blackBox.isRunning());
		Recording recording = blackBoxRecordings().get(0);
		assertEquals(Configuration.getConfiguration("default").getSettings(), recording.getSettings());
		assertEquals(Duration.ofMinutes(5), recording.getMaxAge());
		assertEquals(BlackBox.MAX_SIZE, recording.getMaxSize());
		assertTrue(recording.isToDisk());
		long sum = 0;
		for (int i = 0; i < 20_000_000; i++) {
			sum += Integer.toString(i).hashCode();
		}
		assertTrue(sum != 1);
		Path file = directory.resolve("last.jfr");
		blackBox.save(file);
		assertTrue(blackBox.isRunning());
		assertFalse(RecordingFile.readAllEvents(file).isEmpty());
		blackBox.save(file);
		assertTrue(Files.size(file) > 0);
	}

	@Test
	void startingAgainWithAnotherDurationKeepsTheRecording() throws Exception {
		blackBox.start(Duration.ofMinutes(5));
		Recording first = blackBoxRecordings().get(0);
		blackBox.start(Duration.ofMinutes(5));
		assertEquals(List.of(first), blackBoxRecordings());
		blackBox.start(Duration.ofMinutes(2));
		assertEquals(List.of(first), blackBoxRecordings());
		assertEquals(Duration.ofMinutes(2), blackBox.maxAge());
		assertEquals(Duration.ofMinutes(2), blackBoxRecordings().get(0).getMaxAge());
	}

	@Test
	void savingAStoppedBlackBoxFails() throws Exception {
		assertThrows(IllegalStateException.class, () -> blackBox.save(directory.resolve("none.jfr")));
		blackBox.start(Duration.ofMinutes(1));
		blackBox.stop();
		assertFalse(blackBox.isRunning());
		assertEquals(Duration.ZERO, blackBox.maxAge());
		assertTrue(blackBoxRecordings().isEmpty());
		assertThrows(IllegalStateException.class, () -> blackBox.save(directory.resolve("none.jfr")));
	}

	@Test
	void aBlackBoxClosedOutsideIsNoLongerRunning() throws Exception {
		blackBox.start(Duration.ofMinutes(1));
		blackBoxRecordings().get(0).close();
		assertFalse(blackBox.isRunning());
		blackBox.start(Duration.ofMinutes(1));
		assertTrue(blackBox.isRunning());
	}

	private static List<Recording> blackBoxRecordings() {
		return FlightRecorder.getFlightRecorder().getRecordings().stream()
				.filter(recording -> recording.getName().equals(BlackBox.RECORDING_NAME)).toList();
	}
}
