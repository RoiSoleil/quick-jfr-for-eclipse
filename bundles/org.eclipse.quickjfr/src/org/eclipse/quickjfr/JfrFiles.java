package org.eclipse.quickjfr;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFileAttributeView;
import java.util.UUID;

import jdk.jfr.Recording;

final class JfrFiles {

	@FunctionalInterface
	interface Saver {
		void save(Path file) throws IOException;
	}

	private JfrFiles() {
	}

	static void dump(Recording recording, Path file) throws IOException {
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
}
