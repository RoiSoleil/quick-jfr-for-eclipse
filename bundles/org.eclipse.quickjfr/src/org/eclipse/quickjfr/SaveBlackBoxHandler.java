package org.eclipse.quickjfr;

import java.nio.file.Path;
import java.util.Map;

import org.eclipse.core.commands.AbstractHandler;
import org.eclipse.core.commands.ExecutionEvent;
import org.eclipse.core.runtime.IStatus;
import org.eclipse.jface.dialogs.ErrorDialog;
import org.eclipse.jface.dialogs.MessageDialog;
import org.eclipse.swt.widgets.Display;
import org.eclipse.ui.PlatformUI;
import org.eclipse.ui.commands.ICommandService;
import org.eclipse.ui.commands.IElementUpdater;
import org.eclipse.ui.dialogs.PreferencesUtil;
import org.eclipse.ui.handlers.HandlerUtil;
import org.eclipse.ui.menus.UIElement;

public class SaveBlackBoxHandler extends AbstractHandler implements IElementUpdater {

	static final String COMMAND_ID = "org.eclipse.quickjfr.saveBlackBox";

	static final String PREFERENCE_PAGE_ID = "org.eclipse.quickjfr.preferences";

	@Override
	public Object execute(ExecutionEvent event) {
		SaveDialogs.withShell(HandlerUtil.getActiveShell(event), shell -> {
			BlackBox blackBox = BlackBox.get();
			if (!BlackBox.isAvailable()) {
				MessageDialog.openInformation(shell, SaveDialogs.TITLE,
						"Java Flight Recorder is not available in the Java runtime of Eclipse.");
				return;
			}
			Throwable failure = BlackBoxStartup.failure();
			if (!blackBox.isRunning() && failure != null) {
				SaveDialogs.showError(shell, "The black box could not be started.", failure);
				return;
			}
			if (!blackBox.isRunning()) {
				if (MessageDialog.openQuestion(shell, SaveDialogs.TITLE,
						"The black box is turned off, so there is no recording of the last minutes of Eclipse. "
								+ "Do you want to open its preferences?")) {
					PreferencesUtil.createPreferenceDialogOn(shell, PREFERENCE_PAGE_ID, null, null).open();
				}
				return;
			}
			String title = "Save the Last " + SaveDialogs.durationText(blackBox.maxAge()) + " of Eclipse";
			while (true) {
				Path file = SaveDialogs.chooseFile(shell, title, "eclipse-last-minutes");
				if (file == null) {
					return;
				}
				IStatus status = SaveDialogs.save(shell, blackBox::save, file);
				if (status.isOK()) {
					return;
				}
				if (!blackBox.isRunning()) {
					ErrorDialog.openError(shell, SaveDialogs.TITLE, "The black box stopped recording.", status);
					return;
				}
				ErrorDialog.openError(shell, SaveDialogs.TITLE, "Choose another file to save the JFR recording.",
						status);
			}
		});
		return null;
	}

	static void refresh() {
		if (!PlatformUI.isWorkbenchRunning()) {
			return;
		}
		Display display = PlatformUI.getWorkbench().getDisplay();
		if (display.isDisposed()) {
			return;
		}
		display.asyncExec(() -> {
			if (PlatformUI.isWorkbenchRunning()) {
				ICommandService commands = PlatformUI.getWorkbench().getService(ICommandService.class);
				if (commands != null) {
					commands.refreshElements(COMMAND_ID, null);
				}
			}
		});
	}

	@Override
	public void updateElement(UIElement element, @SuppressWarnings("rawtypes") Map parameters) {
		BlackBox blackBox = BlackBox.get();
		if (!BlackBox.isAvailable()) {
			element.setTooltip("Java Flight Recorder is not available in the Java runtime of Eclipse");
			return;
		}
		if (!blackBox.isRunning() && BlackBoxStartup.failure() != null) {
			element.setTooltip("The JFR black box could not be started: " + BlackBoxStartup.failure());
			return;
		}
		element.setTooltip(blackBox.isRunning()
				? "Save the last " + SaveDialogs.durationText(blackBox.maxAge()) + " of Eclipse (JFR black box)"
				: "The JFR black box is turned off (Preferences > Quick JFR)");
	}
}
