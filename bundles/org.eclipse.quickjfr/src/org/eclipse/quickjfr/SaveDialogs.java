package org.eclipse.quickjfr;

import java.io.File;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.dialogs.ErrorDialog;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.osgi.framework.FrameworkUtil;

final class SaveDialogs {

	static final String TITLE = "Quick JFR";

	private static final String LAST_DIRECTORY = "lastDirectory";

	private SaveDialogs() {
	}

	static Path chooseFile(Shell shell, String title, String prefix) {
		IDialogSettings settings = settings();
		while (true) {
			FileDialog dialog = new FileDialog(shell, SWT.SAVE);
			dialog.setText(title);
			dialog.setFilterExtensions(new String[] { "*.jfr", "*" });
			dialog.setFilterNames(new String[] { "JFR recordings (*.jfr)", "All files" });
			dialog.setFilterPath(lastDirectory());
			dialog.setFileName(defaultFileName(prefix, LocalDateTime.now()));
			dialog.setOverwrite(true);
			String chosen = dialog.open();
			if (chosen == null) {
				return null;
			}
			String name = withExtension(chosen, dialog.getFilterIndex());
			Path file;
			try {
				file = Path.of(name).toAbsolutePath();
			} catch (InvalidPathException e) {
				showError(shell, "Invalid file name: " + name, e);
				continue;
			}
			if (!name.equals(chosen) && Files.exists(file) && !MessageDialog.openQuestion(shell, TITLE,
					file + " already exists. Do you want to replace it?")) {
				continue;
			}
			if (file.getParent() != null) {
				settings.put(LAST_DIRECTORY, file.getParent().toString());
			}
			return file;
		}
	}

	static boolean askAndSave(Shell shell, String title, String prefix, JfrFiles.Saver saver) {
		while (true) {
			Path file = chooseFile(shell, title, prefix);
			if (file == null) {
				return false;
			}
			IStatus status = save(shell, saver, file);
			if (status.isOK()) {
				return true;
			}
			ErrorDialog.openError(shell, TITLE, "Choose another file to save the JFR recording.", status);
		}
	}

	static IStatus save(Shell shell, JfrFiles.Saver saver, Path file) {
		IStatus[] status = { Status.OK_STATUS };
		try {
			new ProgressMonitorDialog(shell).run(true, false, monitor -> {
				monitor.beginTask("Saving the JFR recording to " + file, IProgressMonitor.UNKNOWN);
				try {
					saver.save(file);
				} catch (Exception e) {
					status[0] = Status.error("The JFR recording could not be saved to " + file + ": " + e, e);
				}
				monitor.done();
			});
		} catch (InvocationTargetException e) {
			status[0] = Status.error(e.getCause().toString(), e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			status[0] = Status.error("Interrupted", e);
		}
		return status[0];
	}

	private static IDialogSettings settings() {
		return PlatformUI.getDialogSettingsProvider(FrameworkUtil.getBundle(SaveDialogs.class)).getDialogSettings();
	}

	static String lastDirectory() {
		String directory = settings().get(LAST_DIRECTORY);
		return directory != null && new File(directory).isDirectory() ? directory : System.getProperty("user.home");
	}

	static String defaultFileName(String prefix, LocalDateTime time) {
		return prefix + "-" + time.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".jfr";
	}

	static String withExtension(String file, int filterIndex) {
		if (filterIndex <= 0 && !file.toLowerCase(Locale.ROOT).endsWith(".jfr")) {
			return (file.endsWith(".") ? file.substring(0, file.length() - 1) : file) + ".jfr";
		}
		return file;
	}

	static String durationText(Duration duration) {
		long seconds = duration.toSeconds();
		if (seconds < 60) {
			return seconds + " s";
		}
		if (seconds < 3600) {
			return seconds % 60 == 0 ? seconds / 60 + " min" : seconds / 60 + " min " + seconds % 60 + " s";
		}
		return seconds / 60 % 60 == 0 ? seconds / 3600 + " h" : seconds / 3600 + " h " + seconds / 60 % 60 + " min";
	}

	static void showError(Shell shell, String message, Throwable e) {
		ErrorDialog.openError(shell, TITLE, message, Status.error(e.toString(), e));
	}

	static Display display() {
		return PlatformUI.getWorkbench().getDisplay();
	}

	static Shell activeShell() {
		IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		if (window == null && PlatformUI.getWorkbench().getWorkbenchWindowCount() > 0) {
			window = PlatformUI.getWorkbench().getWorkbenchWindows()[0];
		}
		return window != null ? window.getShell() : display().getActiveShell();
	}

	static void withShell(Shell shell, Consumer<Shell> action) {
		Shell parent = shell != null && !shell.isDisposed() ? shell : activeShell();
		if (parent != null) {
			action.accept(parent);
			return;
		}
		Shell hidden = new Shell(display());
		try {
			action.accept(hidden);
		} finally {
			hidden.dispose();
		}
	}

	static ImageDescriptor icon(String path) {
		return ImageDescriptor.createFromURL(SaveDialogs.class.getResource("/" + path));
	}
}
