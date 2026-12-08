package org.eclipse.quickjfr;

import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.jface.preference.BooleanFieldEditor;
import org.eclipse.jface.preference.FieldEditorPreferencePage;
import org.eclipse.jface.preference.IntegerFieldEditor;
import org.eclipse.ui.IWorkbench;
import org.eclipse.ui.IWorkbenchPreferencePage;
import org.eclipse.ui.preferences.ScopedPreferenceStore;

public class PreferencePage extends FieldEditorPreferencePage implements IWorkbenchPreferencePage {

	public PreferencePage() {
		super(GRID);
		setDescription("The black box keeps a JFR recording of the last minutes of Eclipse (JDK default settings, "
				+ "about 1% overhead), so that a slowdown can be saved after it happened.");
	}

	@Override
	public void init(IWorkbench workbench) {
		setPreferenceStore(new ScopedPreferenceStore(InstanceScope.INSTANCE, Preferences.NODE));
	}

	@Override
	public boolean performOk() {
		boolean ok = super.performOk();
		BlackBoxStartup.reapply();
		return ok;
	}

	@Override
	protected void createFieldEditors() {
		addField(new BooleanFieldEditor(Preferences.BLACK_BOX, "&Record the last minutes of Eclipse (black box)",
				getFieldEditorParent()));
		IntegerFieldEditor minutes = new IntegerFieldEditor(Preferences.BLACK_BOX_MINUTES, "&Minutes kept:",
				getFieldEditorParent(), 2);
		minutes.setValidRange(1, Preferences.MAX_BLACK_BOX_MINUTES);
		addField(minutes);
	}
}
