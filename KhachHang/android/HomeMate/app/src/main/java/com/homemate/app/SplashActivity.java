package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;

import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthSession;
import com.homemate.app.auth.SecureSessionStore;

public class SplashActivity extends AppCompatActivity {
    private static final long SPLASH_DURATION_MS = 900L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable openWelcome = this::openNext;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_splash);
        SystemBarInsets.apply(findViewById(R.id.splash_root));
        handler.postDelayed(openWelcome, SPLASH_DURATION_MS);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(openWelcome);
        super.onDestroy();
    }

    private void openNext() {
        if (new SecureSessionStore(this).read() == null) {
            open(WelcomeActivity.class);
            return;
        }
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override
            public void success(AuthApi.Me account) {
                if (!isFinishing()) open(MainActivity.class);
            }

            @Override
            public void failure(String message) {
                if (!isFinishing()) open(WelcomeActivity.class);
            }
        });
    }

    private void open(Class<?> destination) {
        startActivity(new Intent(this, destination));
        finish();
    }
}
