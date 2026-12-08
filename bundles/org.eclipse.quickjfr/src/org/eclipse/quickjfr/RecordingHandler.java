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
import java.util.Map;
import java.util.function.Consumer;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.IProgressMonitor;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.core.runtime.Status;
import org.eclipse.jface.dialogs.ErrorDialog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.IDialogSettings;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.dialogs.ProgressMonitorDialog;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.FileDialog;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchListener;
import org.eclipse.ui.IWorkbenchWindow;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.commands.IElementUpdater;
import org.eclipse.ui.handlers.HandlerUtil;
import org.eclipse.ui.menus.UIElement;
import org.osgi.framework.FrameworkUtil;

public class RecordingHandler extends AbstractHandler implements IElementUpdater {

	static final String COMMAND_ID = "org.eclipse.quickjfr.toggle";

	private static final String TITLE = "Quick JFR";

	private static final String LAST_DIRECTORY = "lastDirectory";

	private static final int REFRESH_MILLIS = 1000;

	private final JfrRecorder recorder = new JfrRecorder();

	private final ImageDescriptor recordIcon = icon("icons/record.png");

	private final ImageDescriptor stopIcon = icon("icons/stop.png");

	private final Runnable refresher = this::refreshPeriodically;

	private Path fileAtExit;

	private final IWorkbenchListener shutdownListener = new IWorkbenchListener() {

		@Override
		public boolean preShutdown(IWorkbench workbench, boolean forced) {
			fileAtExit = null;
			if (!recorder.isRecording()) {
				return true;
			}
			if (forced) {
				fileAtExit = Path.of(lastDirectory(settings()), defaultFileName(LocalDateTime.now()));
				return true;
			}
			return askFileAtExit();
		}

		@Override
		public void postShutdown(IWorkbench workbench) {
			saveAtExit();
		}
	};

	public RecordingHandler() {
		if (PlatformUI.isWorkbenchRunning()) {
			PlatformUI.getWorkbench().addWorkbenchListener(shutdownListener);
		}
	}

	@Override
	public Object execute(ExecutionEvent event) {
		Shell shell = HandlerUtil.getActiveShell(event);
		if (recorder.isRecording()) {
			stopAndSave(shell);
		} else {
			start(shell);
		}
		refresh();
		return null;
	}

	private void start(Shell shell) {
		try {
			recorder.start();
		} catch (Exception | Error e) {
			withShell(shell, parent -> showError(parent, "The JFR recording could not be started.", e));
			return;
		}
		display().timerExec(REFRESH_MILLIS, refresher);
	}

	private void stopAndSave(Shell shell) {
		JfrRecorder.StoppedRecording recording = stop(shell);
		if (recording != null) {
			withShell(shell, parent -> askAndSave(parent, recording, "Save the JFR Recording"));
		}
	}

	private boolean askFileAtExit() {
		boolean[] exit = { true };
		withShell(activeShell(), parent -> {
			while (true) {
				int answer = new MessageDialog(parent, TITLE, null,
						recorder.isStoppedOutside()
								? "A stopped JFR recording of Eclipse is not saved. Do you want to save it before exiting?"
								: "A JFR recording of Eclipse is running. Do you want to save it before exiting?",
						MessageDialog.QUESTION, 0, IDialogConstants.YES_LABEL, IDialogConstants.NO_LABEL,
						IDialogConstants.CANCEL_LABEL).open();
				if (answer == 1) {
					return;
				}
				if (answer != 0) {
					exit[0] = false;
					return;
				}
				fileAtExit = chooseFile(parent, "Save the JFR Recording Before Exiting");
				if (fileAtExit != null) {
					return;
				}
			}
		});
		return exit[0];
	}

	private void saveAtExit() {
		Path file = fileAtExit;
		fileAtExit = null;
		if (!recorder.isRecording()) {
			return;
		}
		ILog log = ILog.of(RecordingHandler.class);
		JfrRecorder.StoppedRecording recording;
		try {
			recording = recorder.stop();
		} catch (RuntimeException | Error e) {
			log.error("The JFR recording could not be stopped when Eclipse was closed", e);
			return;
		}
		try {
			if (file != null) {
				saveAtExit(log, recording, file);
			}
		} finally {
			recording.discard();
		}
	}

	private static void saveAtExit(ILog log, JfrRecorder.StoppedRecording recording, Path file) {
		try {
			recording.save(file);
			log.info("The JFR recording was saved to " + file + " when Eclipse was closed");
		} catch (Exception | Error e) {
			Path fallback = Path.of(System.getProperty("java.io.tmpdir"), file.getFileName().toString());
			try {
				recording.save(fallback);
				log.error("The JFR recording could not be saved to " + file + " when Eclipse was closed: it was saved to "
						+ fallback, e);
			} catch (Exception | Error fallbackFailure) {
				e.addSuppressed(fallbackFailure);
				log.error("The JFR recording could not be saved to " + file + " when Eclipse was closed", e);
			}
		}
	}

	private JfrRecorder.StoppedRecording stop(Shell shell) {
		display().timerExec(-1, refresher);
		try {
			return recorder.stop();
		} catch (RuntimeException | Error e) {
			withShell(shell, parent -> showError(parent, "The JFR recording could not be stopped.", e));
			return null;
		} finally {
			refresh();
		}
	}

	private static void askAndSave(Shell shell, JfrRecorder.StoppedRecording recording, String title) {
		try {
			while (true) {
				Path file = chooseFile(shell, title);
				if (file == null) {
					if (MessageDialog.openQuestion(shell, TITLE,
							"The JFR recording is not saved. Do you want to discard it?")) {
						return;
					}
					continue;
				}
				IStatus status = save(shell, recording, file);
				if (status.isOK()) {
					return;
				}
				ErrorDialog.openError(shell, TITLE, "Choose another file to save the JFR recording.", status);
			}
		} finally {
			recording.discard();
		}
	}

	private static Path chooseFile(Shell shell, String title) {
		IDialogSettings settings = settings();
		while (true) {
			FileDialog dialog = new FileDialog(shell, SWT.SAVE);
			dialog.setText(title);
			dialog.setFilterExtensions(new String[] { "*.jfr", "*" });
			dialog.setFilterNames(new String[] { "JFR recordings (*.jfr)", "All files" });
			dialog.setFilterPath(lastDirectory(settings));
			dialog.setFileName(defaultFileName(LocalDateTime.now()));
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

	private static IStatus save(Shell shell, JfrRecorder.StoppedRecording recording, Path file) {
		IStatus[] status = { Status.OK_STATUS };
		try {
			new ProgressMonitorDialog(shell).run(true, false, monitor -> {
				monitor.beginTask("Saving the JFR recording to " + file, IProgressMonitor.UNKNOWN);
				try {
					recording.save(file);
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
		return PlatformUI.getDialogSettingsProvider(FrameworkUtil.getBundle(RecordingHandler.class))
				.getDialogSettings();
	}

	private static String lastDirectory(IDialogSettings settings) {
		String directory = settings.get(LAST_DIRECTORY);
		return directory != null && new File(directory).isDirectory() ? directory : System.getProperty("user.home");
	}

	static String defaultFileName(LocalDateTime time) {
		return "eclipse-" + time.format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".jfr";
	}

	static String withExtension(String file, int filterIndex) {
		if (filterIndex <= 0 && !file.toLowerCase(Locale.ROOT).endsWith(".jfr")) {
			return (file.endsWith(".") ? file.substring(0, file.length() - 1) : file) + ".jfr";
		}
		return file;
	}

	private static void showError(Shell shell, String message, Throwable e) {
		ErrorDialog.openError(shell, TITLE, message, Status.error(e.toString(), e));
	}

	private static Display display() {
		return PlatformUI.getWorkbench().getDisplay();
	}

	private static Shell activeShell() {
		IWorkbenchWindow window = PlatformUI.getWorkbench().getActiveWorkbenchWindow();
		if (window == null && PlatformUI.getWorkbench().getWorkbenchWindowCount() > 0) {
			window = PlatformUI.getWorkbench().getWorkbenchWindows()[0];
		}
		return window != null ? window.getShell() : display().getActiveShell();
	}

	private static void withShell(Shell shell, Consumer<Shell> action) {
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

	static String elapsedText(Duration elapsed) {
		long seconds = elapsed.toSeconds();
		if (seconds < 60) {
			return seconds + " s";
		}
		if (seconds < 3600) {
			return seconds / 60 + " min " + seconds % 60 + " s";
		}
		return seconds / 3600 + " h " + seconds / 60 % 60 + " min";
	}

	private void refreshPeriodically() {
		if (!PlatformUI.isWorkbenchRunning()) {
			return;
		}
		refresh();
		if (recorder.isRecording()) {
			display().timerExec(REFRESH_MILLIS, refresher);
		}
	}

	private static void refresh() {
		ICommandService commands = PlatformUI.getWorkbench().getService(ICommandService.class);
		if (commands != null) {
			commands.refreshElements(COMMAND_ID, null);
		}
	}

	@Override
	public void updateElement(UIElement element, @SuppressWarnings("rawtypes") Map parameters) {
		if (recorder.isStoppedOutside()) {
			element.setIcon(stopIcon);
			element.setTooltip("The JFR recording was stopped after " + elapsedText(recorder.elapsed())
					+ ": save it");
		} else if (recorder.isRecording()) {
			element.setIcon(stopIcon);
			element.setTooltip("Stop the JFR recording (running for " + elapsedText(recorder.elapsed())
					+ ") and save it");
		} else {
			element.setIcon(recordIcon);
			element.setTooltip("Start a JFR recording of Eclipse");
		}
	}

	@Override
	public void dispose() {
		if (PlatformUI.isWorkbenchRunning()) {
			PlatformUI.getWorkbench().removeWorkbenchListener(shutdownListener);
			Display display = display();
			if (!display.isDisposed()) {
				display.timerExec(-1, refresher);
			}
		}
		recorder.close();
		super.dispose();
	}

	private static ImageDescriptor icon(String path) {
		return ImageDescriptor.createFromURL(RecordingHandler.class.getResource("/" + path));
	}
}
