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
import jdk.jfr.consumer.RecordedEvent;
import jdk.jfr.consumer.RecordingFile;

class JfrRecorderTest {

	private final JfrRecorder recorder = new JfrRecorder();

	@TempDir
	Path directory;

	@AfterEach
	void closeRecorder() {
		recorder.close();
	}

	@Test
	void recordsWithTheProfileSettingsAndSavesTheRecording() throws Exception {
		assertFalse(recorder.isRecording());
		recorder.start();
		assertTrue(recorder.isRecording());
		Recording running = quickJfrRecordings().get(0);
		assertEquals(Configuration.getConfiguration("profile").getSettings(), running.getSettings());
		long sum = 0;
		for (int i = 0; i < 20_000_000; i++) {
			sum += Integer.toString(i).hashCode();
		}
		assertTrue(sum != 1);
		JfrRecorder.StoppedRecording stopped = recorder.stop();
		assertFalse(recorder.isRecording());
		Path file = directory.resolve("eclipse.jfr");
		stopped.save(file);
		stopped.discard();
		assertTrue(Files.size(file) > 0);
		List<RecordedEvent> events = RecordingFile.readAllEvents(file);
		assertTrue(events.stream().anyMatch(event -> event.getEventType().getName().equals("jdk.ExecutionSample")));
		assertTrue(quickJfrRecordings().isEmpty());
	}

	@Test
	void startingTwiceOrStoppingWithoutRecordingFails() throws Exception {
		assertThrows(IllegalStateException.class, recorder::stop);
		recorder.start();
		assertThrows(IllegalStateException.class, recorder::start);
	}

	@Test
	void aDiscardedRecordingIsClosed() throws Exception {
		recorder.start();
		recorder.stop().discard();
		assertTrue(quickJfrRecordings().isEmpty());
	}

	@Test
	void closingTheRecorderClosesTheRunningRecording() throws Exception {
		recorder.start();
		recorder.close();
		assertFalse(recorder.isRecording());
		assertTrue(quickJfrRecordings().isEmpty());
		assertEquals(Duration.ZERO, recorder.elapsed());
	}

	@Test
	void aRecordingStoppedOutsideIsStillSaved() throws Exception {
		recorder.start();
		Recording running = quickJfrRecordings().get(0);
		assertEquals(JfrRecorder.MAX_SIZE, running.getMaxSize());
		running.stop();
		assertTrue(recorder.isRecording());
		assertTrue(recorder.isStoppedOutside());
		Duration elapsed = recorder.elapsed();
		Thread.sleep(50);
		assertEquals(elapsed, recorder.elapsed());
		JfrRecorder.StoppedRecording stopped = recorder.stop();
		Path file = directory.resolve("stopped.jfr");
		stopped.save(file);
		stopped.discard();
		assertTrue(Files.size(file) > 0);
	}

	@Test
	void aFailedSaveLeavesNoPartialFileAndKeepsTheRecording() throws Exception {
		recorder.start();
		JfrRecorder.StoppedRecording stopped = recorder.stop();
		Path existing = directory.resolve("existing.jfr");
		Files.writeString(existing, "previous");
		Path partOfTheUser = directory.resolve("existing.jfr.part");
		Files.writeString(partOfTheUser, "kept");
		Path nonEmptyDirectory = directory.resolve("taken.jfr");
		Files.createDirectories(nonEmptyDirectory.resolve("inside"));
		assertThrows(java.io.IOException.class, () -> stopped.save(nonEmptyDirectory));
		assertThrows(java.io.IOException.class, () -> stopped.save(directory.resolve("missing").resolve("eclipse.jfr")));
		boolean posix = Files.getFileStore(existing).supportsFileAttributeView(java.nio.file.attribute.PosixFileAttributeView.class);
		var shared = java.nio.file.attribute.PosixFilePermissions.fromString("rw-r--r--");
		if (posix) {
			Files.setPosixFilePermissions(existing, shared);
		}
		stopped.save(existing);
		Path created = directory.resolve("created.jfr");
		stopped.save(created);
		stopped.discard();
		assertTrue(Files.size(existing) > "previous".length());
		if (posix) {
			assertEquals(shared, Files.getPosixFilePermissions(existing));
			assertTrue(Files.getPosixFilePermissions(created).contains(java.nio.file.attribute.PosixFilePermission.OWNER_READ));
			Files.delete(created);
		}
		assertEquals("kept", Files.readString(partOfTheUser));
		try (var files = Files.list(directory)) {
			assertEquals(List.of(existing, partOfTheUser).stream().sorted().toList(),
					files.filter(Files::isRegularFile).sorted().toList());
		}
	}

	@Test
	void aRecordingClosedOutsideIsNoLongerRunning() throws Exception {
		recorder.start();
		quickJfrRecordings().get(0).close();
		assertFalse(recorder.isRecording());
		assertThrows(IllegalStateException.class, recorder::stop);
		recorder.start();
		assertTrue(recorder.isRecording());
	}

	@Test
	void elapsedTimeGrowsWhileRecording() throws Exception {
		recorder.start();
		assertFalse(recorder.isStoppedOutside());
		Thread.sleep(50);
		assertTrue(recorder.elapsed().toMillis() >= 40);
	}

	private static List<Recording> quickJfrRecordings() {
		return FlightRecorder.getFlightRecorder().getRecordings().stream()
				.filter(recording -> recording.getName().equals(JfrRecorder.RECORDING_NAME)).toList();
	}
}
