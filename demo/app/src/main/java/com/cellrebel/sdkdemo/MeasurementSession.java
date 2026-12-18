package com.cellrebel.sdkdemo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.Nullable;

import com.cellrebel.sdk.CellRebelSDK;
import com.cellrebel.sdk.workers.MeasurementError;
import com.cellrebel.sdk.workers.OnEventListener;

/**
 * Process-wide holder of the demo's SDK state, so it survives activity recreation (e.g. rotation)
 * and the SDK's event listener never holds a reference to an activity.
 */
final class MeasurementSession {
	private static final String TAG = "CellRebelSDKDemo";
	/** How long Start stays disabled after a run ends, finished or failed. */
	private static final long COOLDOWN_MS = 60_000;

	/** PREPARING: Start was pressed, waiting for the SDK to start the sequence. RUNNING: the SDK reported onStart. */
	enum Status { NOT_INITIALIZED, INITIALIZED, PREPARING, RUNNING, FINISHED, FAILED }

	interface Observer {
		void onSessionChanged();
	}

	private static final MeasurementSession INSTANCE = new MeasurementSession();

	static MeasurementSession get() {
		return INSTANCE;
	}

	private final Handler mainHandler = new Handler(Looper.getMainLooper());
	private Status status = Status.NOT_INITIALIZED;
	private String clientKey;
	private String message;
	/** {@link SystemClock#elapsedRealtime()} at which the cooldown ends; 0 when there is none. */
	private long cooldownEndsAt;
	@Nullable private Observer observer;
	private final Runnable cooldownTick = this::onCooldownTick;

	private MeasurementSession() {
	}

	Status getStatus() {
		return status;
	}

	String getClientKey() {
		return clientKey;
	}

	@Nullable
	String getMessage() {
		return message;
	}

	boolean isInitialized() {
		return status != Status.NOT_INITIALIZED;
	}

	boolean isRunning() {
		return status == Status.PREPARING || status == Status.RUNNING;
	}

	boolean isCoolingDown() {
		return cooldownEndsAt != 0;
	}

	/** Whole seconds left before the next run may start, rounded up. */
	int secondsUntilNextRun() {
		long remaining = cooldownEndsAt - SystemClock.elapsedRealtime();
		return remaining <= 0 ? 0 : (int) ((remaining + 999) / 1000);
	}

	void setObserver(@Nullable Observer observer) {
		this.observer = observer;
	}

	void initialize(Context context, String clientKey) {
		CellRebelSDK.init(context.getApplicationContext(), clientKey);
		this.clientKey = clientKey;
		update(Status.INITIALIZED, null);
		Log.d(TAG, "SDK initialized with client key " + clientKey);
	}

	void startMeasurements(Context context) {
		update(Status.PREPARING, null);
		CellRebelSDK.startMeasuring(context.getApplicationContext(), new OnEventListener() {
			@Override
			public void onStart(String measurementSequenceId) {
				Log.d(TAG, "Measurements started, sequence id: " + measurementSequenceId);
				mainHandler.post(() -> update(Status.RUNNING, null));
			}

			@Override
			public void onSuccess() {
				Log.d(TAG, "Measurements finished");
				mainHandler.post(() -> end(Status.FINISHED, null));
			}

			@Override
			public void onError(MeasurementError error) {
				Log.w(TAG, "Measurements failed: " + error + " (" + error.getMessage() + ")");
				mainHandler.post(() -> end(Status.FAILED, error.name() + ": " + error.getMessage()));
			}
		});
	}

	private void end(Status status, @Nullable String message) {
		cooldownEndsAt = SystemClock.elapsedRealtime() + COOLDOWN_MS;
		update(status, message);
		scheduleCooldownTick();
	}

	private void onCooldownTick() {
		if (secondsUntilNextRun() == 0) {
			cooldownEndsAt = 0;
		} else {
			scheduleCooldownTick();
		}
		notifyObserver();
	}

	/** Ticks on each whole-second boundary of the remaining time, so the countdown never skips a value. */
	private void scheduleCooldownTick() {
		long remaining = cooldownEndsAt - SystemClock.elapsedRealtime();
		long delay = remaining % 1000;
		mainHandler.postDelayed(cooldownTick, delay > 0 ? delay : 1000);
	}

	private void update(Status status, @Nullable String message) {
		this.status = status;
		this.message = message;
		notifyObserver();
	}

	private void notifyObserver() {
		if (observer != null) {
			observer.onSessionChanged();
		}
	}
}
