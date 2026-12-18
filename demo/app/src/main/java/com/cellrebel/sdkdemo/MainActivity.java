package com.cellrebel.sdkdemo;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity implements MeasurementSession.Observer {
	private static final String DEFAULT_CLIENT_KEY = "8ev58f3fsx";
	private static final String STATE_START_AFTER_PERMISSIONS = "start_after_permissions";

	private final MeasurementSession session = MeasurementSession.get();

	private EditText clientKeyInput;
	private Button initButton;
	private Button startButton;
	private ProgressBar progress;
	private TextView statusText;
	private CheckBox autostartCheckBox;

	/** Set when Start was pressed before permissions were requested, so the run starts once they are. */
	private boolean startAfterPermissions;

	private final ActivityResultLauncher<Intent> consentLauncher =
			registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
				render();
				requestPermissionsIfNeeded();
			});

	/*
	 * Runtime permissions are requested right after consent is accepted. Whatever the user decides,
	 * measurements may run: the SDK reports missing permissions itself.
	 */
	private final ActivityResultLauncher<Intent> permissionsLauncher =
			registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
				if (startAfterPermissions && hasAskedPermissions()) {
					session.startMeasurements(this);
				}
				startAfterPermissions = false;
			});

	@Override
	protected void onCreate(Bundle savedInstanceState) {
		super.onCreate(savedInstanceState);
		setContentView(R.layout.activity_main);
		SystemBarInsets.apply(this);

		clientKeyInput = findViewById(R.id.client_key_input);
		initButton = findViewById(R.id.init_button);
		startButton = findViewById(R.id.start_button);
		progress = findViewById(R.id.measurement_progress);
		statusText = findViewById(R.id.status_text);
		autostartCheckBox = findViewById(R.id.autostart_checkbox);
		// A click, not a checked-state change, so that render() setting the state never feeds back.
		autostartCheckBox.setOnClickListener(v -> session.setAutostart(autostartCheckBox.isChecked()));

		if (savedInstanceState != null) {
			startAfterPermissions = savedInstanceState.getBoolean(STATE_START_AFTER_PERMISSIONS);
		}
		if (savedInstanceState == null) {
			clientKeyInput.setText(session.isInitialized() ? session.getClientKey() : DEFAULT_CLIENT_KEY);
		}
		clientKeyInput.addTextChangedListener(new TextWatcher() {
			@Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
			@Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
			@Override public void afterTextChanged(Editable s) { render(); }
		});

		initButton.setOnClickListener(v ->
				session.initialize(this, clientKeyInput.getText().toString().trim()));

		startButton.setOnClickListener(v -> {
			if (hasAskedPermissions()) {
				session.startMeasurements(this);
			} else {
				// The user backed out of the permissions screen earlier: ask again before the first run.
				startAfterPermissions = true;
				permissionsLauncher.launch(new Intent(this, PermissionsActivity.class));
			}
		});

		/*
		 * IMPORTANT:
		 * Measurements may only start after user consent is accepted and runtime permissions
		 * have been requested. This ensures compliance with privacy requirements.
		 */
		if (savedInstanceState == null) {
			if (consentStatus().equals(ConsentActivity.CONSENT_NOT_SET)) {
				consentLauncher.launch(new Intent(this, ConsentActivity.class));
			} else {
				requestPermissionsIfNeeded();
			}
		}
	}

	@Override
	protected void onSaveInstanceState(Bundle outState) {
		super.onSaveInstanceState(outState);
		outState.putBoolean(STATE_START_AFTER_PERMISSIONS, startAfterPermissions);
	}

	private void requestPermissionsIfNeeded() {
		if (consentStatus().equals(ConsentActivity.CONSENT_ACCEPTED) && !hasAskedPermissions()) {
			permissionsLauncher.launch(new Intent(this, PermissionsActivity.class));
		}
	}

	@Override
	protected void onStart() {
		super.onStart();
		session.setObserver(this);
		render();
	}

	@Override
	protected void onStop() {
		super.onStop();
		session.setObserver(null);
	}

	@Override
	public void onSessionChanged() {
		render();
	}

	private void render() {
		boolean initialized = session.isInitialized();
		boolean running = session.isRunning();
		boolean coolingDown = session.isCoolingDown();
		boolean autostart = session.isAutostart();
		boolean consentAccepted = consentStatus().equals(ConsentActivity.CONSENT_ACCEPTED);
		boolean hasKey = clientKeyInput.getText().toString().trim().length() > 0;

		clientKeyInput.setEnabled(!initialized);
		initButton.setEnabled(!initialized && hasKey);
		startButton.setEnabled(initialized && !running && !coolingDown && !autostart && consentAccepted);
		autostartCheckBox.setVisibility(session.hasAnyRunEnded() ? View.VISIBLE : View.GONE);
		autostartCheckBox.setChecked(autostart);
		progress.setVisibility(running || coolingDown ? View.VISIBLE : View.GONE);

		String message = session.getMessage();
		switch (session.getStatus()) {
			case NOT_INITIALIZED:
				statusText.setText(R.string.status_not_initialized);
				break;
			case INITIALIZED:
				statusText.setText(consentAccepted
						? getString(R.string.status_initialized)
						: getString(R.string.status_consent_required));
				break;
			case PREPARING:
				statusText.setText(R.string.status_preparing);
				break;
			case RUNNING:
				statusText.setText(R.string.status_running);
				break;
			case FINISHED:
				statusText.setText(R.string.status_finished);
				break;
			case FAILED:
				statusText.setText(getString(R.string.status_failed, message));
				break;
		}
		if (coolingDown) {
			statusText.append("\n" + getString(R.string.status_next_run_countdown, session.secondsUntilNextRun()));
		}
	}

	private boolean hasAskedPermissions() {
		return getSharedPreferences(PermissionsActivity.PERMISSIONS, MODE_PRIVATE)
				.getBoolean("asked_permissions", false);
	}

	private String consentStatus() {
		SharedPreferences prefs = getSharedPreferences(ConsentActivity.PREFS, MODE_PRIVATE);
		return prefs.getString(ConsentActivity.CONSENT, ConsentActivity.CONSENT_NOT_SET);
	}
}
