package com.mayanhvietnam.app.data.remote;

public interface ResultCallback<T> {
    void onSuccess(T data);
    void onError(String errorMessage);
}
