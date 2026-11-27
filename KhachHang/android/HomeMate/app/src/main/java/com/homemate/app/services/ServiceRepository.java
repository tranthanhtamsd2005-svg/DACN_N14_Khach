package com.homemate.app.services;

import java.util.List;

public interface ServiceRepository {
    enum ErrorKind {NETWORK, NOT_FOUND, INVALID_REQUEST, SERVER, INVALID_RESPONSE, NOT_CONFIGURED}

    interface Callback<T> {
        void onSuccess(T data);

        void onError(ErrorKind kind);
    }

    void loadByCategory(String categoryCode, Callback<List<ServiceInfo>> callback);

    void loadDetail(String serviceCode, Callback<ServiceInfo> callback);

    void search(String query, Callback<List<ServiceInfo>> callback);

    void cancel();
}
