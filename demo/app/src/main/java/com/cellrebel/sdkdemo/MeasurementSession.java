package com.cellrebel.sdkdemo;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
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
	@Nullable private Observer observer;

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
				mainHandler.post(() -> update(Status.FINISHED, null));
			}

			@Override
			public void onError(MeasurementError error) {
				Log.w(TAG, "Measurements failed: " + error + " (" + error.getMessage() + ")");
				mainHandler.post(() -> update(Status.FAILED, error.name() + ": " + error.getMessage()));
			}
		});
	}

	private void update(Status status, @Nullable String message) {
		this.status = status;
		this.message = message;
		if (observer != null) {
			observer.onSessionChanged();
		}
	}
}
