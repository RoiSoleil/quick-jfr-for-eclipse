package org.eclipse.quickjfr;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

class SaveDialogsTest {

	@Test
	void defaultFileNameHoldsTheDateAndTime() {
		assertEquals("eclipse-20261208-140305.jfr",
				SaveDialogs.defaultFileName("eclipse", LocalDateTime.of(2026, 12, 8, 14, 3, 5)));
	}

	@Test
	void durationTextIsShort() {
		assertEquals("0 s", SaveDialogs.durationText(Duration.ZERO));
		assertEquals("59 s", SaveDialogs.durationText(Duration.ofSeconds(59)));
		assertEquals("2 min 13 s", SaveDialogs.durationText(Duration.ofSeconds(133)));
		assertEquals("5 min", SaveDialogs.durationText(Duration.ofMinutes(5)));
		assertEquals("1 h", SaveDialogs.durationText(Duration.ofMinutes(60)));
		assertEquals("1 h 5 min", SaveDialogs.durationText(Duration.ofSeconds(3_930)));
	}

	@Test
	void jfrExtensionIsAddedToANameWithoutExtension() {
		assertEquals("/tmp/slow.jfr", SaveDialogs.withExtension("/tmp/slow", 0));
		assertEquals("/tmp/slow.jfr", SaveDialogs.withExtension("/tmp/slow", -1));
		assertEquals("/tmp/build-4.38.jfr", SaveDialogs.withExtension("/tmp/build-4.38", 0));
		assertEquals("/tmp/run.jfr", SaveDialogs.withExtension("/tmp/run.", 0));
		assertEquals("/tmp/slow.JFR", SaveDialogs.withExtension("/tmp/slow.JFR", 0));
		assertEquals("/tmp/slow.jfr", SaveDialogs.withExtension("/tmp/slow.jfr", 0));
		assertEquals("/tmp/slow", SaveDialogs.withExtension("/tmp/slow", 1));
		assertEquals("/tmp/a.b/slow.jfr", SaveDialogs.withExtension("/tmp/a.b/slow", 0));
	}
}
