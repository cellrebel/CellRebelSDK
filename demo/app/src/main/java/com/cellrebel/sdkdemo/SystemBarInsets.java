package com.cellrebel.sdkdemo;

import android.app.Activity;
import android.os.Build;
import android.view.View;
import android.view.ViewGroup;

import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/**
 * From API 35, apps targeting SDK 35+ are always edge-to-edge, and the AppCompat action bar this
 * demo uses no longer offsets the content by the status bar height, so the top of each screen
 * ends up under the action bar. This adds the status and navigation bar heights back as padding.
 */
final class SystemBarInsets {
	private SystemBarInsets() {
	}

	/** Call after {@code setContentView}. */
	static void apply(Activity activity) {
		if (Build.VERSION.SDK_INT < 35) {
			return;
		}
		ViewGroup content = activity.findViewById(android.R.id.content);
		View root = content.getChildAt(0);
		int left = root.getPaddingLeft();
		int top = root.getPaddingTop();
		int right = root.getPaddingRight();
		int bottom = root.getPaddingBottom();
		root.post(() -> {
			WindowInsetsCompat insets = ViewCompat.getRootWindowInsets(activity.getWindow().getDecorView());
			if (insets != null) {
				int statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
				int navigationBar = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
				root.setPadding(left, top + statusBar, right, bottom + navigationBar);
			}
		});
	}
}
