package org.eclipse.quickjfr;

import java.time.Duration;

import org.eclipse.core.runtime.Platform;
import org.eclipse.core.runtime.preferences.AbstractPreferenceInitializer;
import org.eclipse.core.runtime.preferences.DefaultScope;
import org.eclipse.core.runtime.preferences.IEclipsePreferences;

public class Preferences extends AbstractPreferenceInitializer {

	public static final String NODE = "org.eclipse.quickjfr";

	public static final String BLACK_BOX = "blackBox";

	public static final String BLACK_BOX_MINUTES = "blackBoxMinutes";

	public static final boolean DEFAULT_BLACK_BOX = true;

	public static final int DEFAULT_BLACK_BOX_MINUTES = 5;

	public static final int MAX_BLACK_BOX_MINUTES = 60;

	@Override
	public void initializeDefaultPreferences() {
		IEclipsePreferences defaults = DefaultScope.INSTANCE.getNode(NODE);
		defaults.putBoolean(BLACK_BOX, DEFAULT_BLACK_BOX);
		defaults.putInt(BLACK_BOX_MINUTES, DEFAULT_BLACK_BOX_MINUTES);
	}

	static boolean blackBoxEnabled() {
		return Platform.getPreferencesService().getBoolean(NODE, BLACK_BOX, DEFAULT_BLACK_BOX, null);
	}

	static Duration blackBoxDuration() {
		int minutes = Platform.getPreferencesService().getInt(NODE, BLACK_BOX_MINUTES, DEFAULT_BLACK_BOX_MINUTES, null);
		return Duration.ofMinutes(Math.max(1, Math.min(MAX_BLACK_BOX_MINUTES, minutes)));
	}
}
