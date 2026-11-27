package com.homemate.app;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import com.homemate.app.auth.AuthApi;
import com.homemate.app.auth.AuthSession;
public final class ProfileActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state); EdgeToEdge.enable(this); setContentView(R.layout.activity_profile);
        SystemBarInsets.apply(findViewById(R.id.profile_root));
        findViewById(R.id.page_back).setOnClickListener(v -> finish());
        new AuthSession(this).restore(new AuthSession.Result() {
            @Override public void success(AuthApi.Me account) {
                if (isFinishing() || isDestroyed()) return;
                findViewById(R.id.profile_status).setVisibility(View.GONE);
                put(R.id.profile_name, account.hoTen); put(R.id.profile_phone, account.soDienThoai);
                put(R.id.profile_role, "KHACH".equals(account.vaiTro) ? "Khách hàng" :
                        "THO".equals(account.vaiTro) ? "Thợ" : account.vaiTro);
            }
            @Override public void failure(String message) {
                if (!isFinishing() && !isDestroyed()) put(R.id.profile_status, message);
            }
        });
    }
    private void put(int id, String value) {
        ((TextView)findViewById(id)).setText(value == null || value.isBlank()
                ? getString(R.string.order_value_missing) : value);
    }
}
