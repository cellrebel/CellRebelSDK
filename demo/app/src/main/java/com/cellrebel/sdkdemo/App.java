package com.cellrebel.sdkdemo;

import androidx.lifecycle.LifecycleObserver;
import androidx.multidex.MultiDexApplication;

/**
 * The SDK is no longer initialized here: the demo initializes it from {@link MainActivity}
 * with the client key entered by the user.
 */
public class App extends MultiDexApplication implements LifecycleObserver {
}
