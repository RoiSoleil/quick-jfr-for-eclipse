package org.eclipse.quickjfr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class RecordingHandlerTest {

	@Test
	void defaultFileNameHoldsTheDateAndTime() {
		assertEquals("eclipse-20261208-140305.jfr",
				RecordingHandler.defaultFileName(LocalDateTime.of(2026, 12, 8, 14, 3, 5)));
	}

	@Test
	void elapsedTextIsShort() {
		assertEquals("0 s", RecordingHandler.elapsedText(Duration.ZERO));
		assertEquals("59 s", RecordingHandler.elapsedText(Duration.ofSeconds(59)));
		assertEquals("2 min 13 s", RecordingHandler.elapsedText(Duration.ofSeconds(133)));
		assertEquals("1 h 5 min", RecordingHandler.elapsedText(Duration.ofSeconds(3_930)));
	}

	@Test
	void jfrExtensionIsAddedToANameWithoutExtension() {
		assertEquals("/tmp/slow.jfr", RecordingHandler.withExtension("/tmp/slow", 0));
		assertEquals("/tmp/slow.jfr", RecordingHandler.withExtension("/tmp/slow", -1));
		assertEquals("/tmp/build-4.38.jfr", RecordingHandler.withExtension("/tmp/build-4.38", 0));
		assertEquals("/tmp/run.jfr", RecordingHandler.withExtension("/tmp/run.", 0));
		assertEquals("/tmp/slow.JFR", RecordingHandler.withExtension("/tmp/slow.JFR", 0));
		assertEquals("/tmp/slow.jfr", RecordingHandler.withExtension("/tmp/slow.jfr", 0));
		assertEquals("/tmp/slow", RecordingHandler.withExtension("/tmp/slow", 1));
		assertEquals("/tmp/a.b/slow.jfr", RecordingHandler.withExtension("/tmp/a.b/slow", 0));
	}
}
