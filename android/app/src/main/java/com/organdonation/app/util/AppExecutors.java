package com.organdonation.app.util;

import android.os.Handler;
import android.os.Looper;

import com.organdonation.app.api.ApiException;
import com.organdonation.app.api.Callback;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Runs network work off the main thread and delivers results back on it. */
public final class AppExecutors {

    /** A unit of blocking work that may fail with an {@link ApiException}. */
    public interface Work<T> {
        T run() throws ApiException;
    }

    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppExecutors() {
    }

    public static <T> void async(final Work<T> work, final Callback<T> callback) {
        IO.execute(() -> {
            try {
                final T value = work.run();
                MAIN.post(() -> callback.onSuccess(value));
            } catch (ApiException e) {
                MAIN.post(() -> callback.onError(e));
            } catch (RuntimeException e) {
                // Unexpected failure: report it as a generic error rather than crashing the worker thread.
                MAIN.post(() -> callback.onError(new ApiException(0, "UNEXPECTED",
                        "Something went wrong. Please try again.")));
            }
        });
    }
}
