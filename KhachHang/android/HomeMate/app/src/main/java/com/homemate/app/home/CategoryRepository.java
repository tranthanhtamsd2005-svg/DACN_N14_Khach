package com.homemate.app.home;

import java.util.List;

public interface CategoryRepository {
    void loadMainCategories(Callback callback);

    void cancel();

    enum ErrorKind {
        NETWORK, SERVER, INVALID_RESPONSE, NOT_CONFIGURED
    }

    interface Callback {
        void onSuccess(List<ServiceCategory> categories);

        void onError(ErrorKind kind);
    }
}
