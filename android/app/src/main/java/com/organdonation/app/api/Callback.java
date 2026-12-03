package com.organdonation.app.api;

/** Receives the result of a background operation. Both methods are called on the main thread. */
public interface Callback<T> {
    void onSuccess(T value);

    void onError(ApiException error);
}
