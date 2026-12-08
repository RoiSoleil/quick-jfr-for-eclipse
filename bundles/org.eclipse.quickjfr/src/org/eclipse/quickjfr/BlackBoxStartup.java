package org.eclipse.quickjfr;

import org.eclipse.core.runtime.ILog;
import org.eclipse.core.runtime.Status;
import org.eclipse.core.runtime.jobs.Job;
import org.eclipse.core.runtime.preferences.IEclipsePreferences.IPreferenceChangeListener;
import org.eclipse.core.runtime.preferences.InstanceScope;
import org.eclipse.ui.IStartup;
import org.osgi.framework.BundleActivator;
import org.osgi.framework.BundleContext;

public class BlackBoxStartup implements IStartup, BundleActivator {

	private static volatile boolean stopped;

	private static volatile Throwable failure;

	private static final Job APPLY = Job.createSystem("Applying the JFR black box preferences", monitor -> {
		if (!stopped) {
			apply();
		}
		return Status.OK_STATUS;
	});

	private static final IPreferenceChangeListener LISTENER = event -> {
		if (Preferences.BLACK_BOX.equals(event.getKey()) || Preferences.BLACK_BOX_MINUTES.equals(event.getKey())) {
			APPLY.schedule();
		}
	};

	@Override
	public void earlyStartup() {
	}

	static Throwable failure() {
		return failure;
	}

	static void reapply() {
		APPLY.schedule();
	}

	@Override
	public void start(BundleContext context) {
		stopped = false;
		InstanceScope.INSTANCE.getNode(Preferences.NODE).addPreferenceChangeListener(LISTENER);
		APPLY.schedule();
	}

	@Override
	public void stop(BundleContext context) throws InterruptedException {
		stopped = true;
		InstanceScope.INSTANCE.getNode(Preferences.NODE).removePreferenceChangeListener(LISTENER);
		try {
			APPLY.cancel();
			APPLY.join();
		} finally {
			BlackBox.get().stop();
		}
	}

	private static void apply() {
		if (!BlackBox.isAvailable()) {
			return;
		}
		boolean enabled = Preferences.blackBoxEnabled();
		try {
			if (enabled) {
				BlackBox.get().start(Preferences.blackBoxDuration());
			} else {
				BlackBox.get().stop();
			}
			failure = null;
		} catch (Exception | Error e) {
			failure = e;
			ILog.of(BlackBoxStartup.class).warn("The JFR black box could not be " + (enabled ? "started" : "stopped")
					+ ": " + e, e);
		}
		try {
			SaveBlackBoxHandler.refresh();
		} catch (RuntimeException e) {
			ILog.of(BlackBoxStartup.class).info("The toolbar could not be refreshed: " + e);
		}
	}
}
