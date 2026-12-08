package org.eclipse.quickjfr;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.runtime.ILog;
import org.eclipse.jface.dialogs.IDialogConstants;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.jface.resource.ImageDescriptor;
import org.eclipse.swt.widgets.Display;
import org.eclipse.swt.widgets.Shell;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchListener;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.commands.IElementUpdater;
import org.eclipse.ui.handlers.HandlerUtil;
import org.eclipse.ui.menus.UIElement;

public class RecordingHandler extends AbstractHandler implements IElementUpdater {

	static final String COMMAND_ID = "org.eclipse.quickjfr.toggle";

	private static final String TITLE = SaveDialogs.TITLE;

	private static final String FILE_PREFIX = "eclipse";

	private static final int REFRESH_MILLIS = 1000;

	private final JfrRecorder recorder = new JfrRecorder();

	private final ImageDescriptor recordIcon = SaveDialogs.icon("icons/record.png");

	private final ImageDescriptor stopIcon = SaveDialogs.icon("icons/stop.png");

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
				fileAtExit = Path.of(SaveDialogs.lastDirectory(), SaveDialogs.defaultFileName(FILE_PREFIX, LocalDateTime.now()));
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
			SaveDialogs.withShell(shell, parent -> SaveDialogs.showError(parent, "The JFR recording could not be started.", e));
			return;
		}
		SaveDialogs.display().timerExec(REFRESH_MILLIS, refresher);
	}

	private void stopAndSave(Shell shell) {
		JfrRecorder.StoppedRecording recording = stop(shell);
		if (recording != null) {
			SaveDialogs.withShell(shell, parent -> {
				try {
					while (!SaveDialogs.askAndSave(parent, "Save the JFR Recording", FILE_PREFIX, recording::save)) {
						if (MessageDialog.openQuestion(parent, TITLE,
								"The JFR recording is not saved. Do you want to discard it?")) {
							return;
						}
					}
				} finally {
					recording.discard();
				}
			});
		}
	}

	private boolean askFileAtExit() {
		boolean[] exit = { true };
		SaveDialogs.withShell(SaveDialogs.activeShell(), parent -> {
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
				fileAtExit = SaveDialogs.chooseFile(parent, "Save the JFR Recording Before Exiting", FILE_PREFIX);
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
		SaveDialogs.display().timerExec(-1, refresher);
		try {
			return recorder.stop();
		} catch (RuntimeException | Error e) {
			SaveDialogs.withShell(shell, parent -> SaveDialogs.showError(parent, "The JFR recording could not be stopped.", e));
			return null;
		} finally {
			refresh();
		}
	}

	private void refreshPeriodically() {
		if (!PlatformUI.isWorkbenchRunning()) {
			return;
		}
		refresh();
		if (recorder.isRecording()) {
			SaveDialogs.display().timerExec(REFRESH_MILLIS, refresher);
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
			element.setTooltip("The JFR recording was stopped after " + SaveDialogs.durationText(recorder.elapsed())
					+ ": save it");
		} else if (recorder.isRecording()) {
			element.setIcon(stopIcon);
			element.setTooltip("Stop the JFR recording (running for " + SaveDialogs.durationText(recorder.elapsed())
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
			Display display = SaveDialogs.display();
			if (!display.isDisposed()) {
				display.timerExec(-1, refresher);
			}
		}
		recorder.close();
		super.dispose();
	}
}
