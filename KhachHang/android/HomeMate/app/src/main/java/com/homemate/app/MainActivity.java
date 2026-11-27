package com.homemate.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.homemate.app.home.CategoryAdapter;
import com.homemate.app.home.CategoryRepository;
import com.homemate.app.home.HomeCategoryOrder;
import com.homemate.app.home.RetrofitCategoryRepository;
import com.homemate.app.home.ServiceCategory;

import java.util.List;

public class MainActivity extends AppCompatActivity {
    private static final int MAX_MAIN_CATEGORIES = 15;
    private CategoryRepository repository;
    private CategoryAdapter adapter;
    private RecyclerView grid;
    private TextView status;
    private TextView count;
    private View loading;
    private View retry;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        View root = findViewById(R.id.main);
        SystemBarInsets.apply(root);

        grid = findViewById(R.id.category_grid);
        status = findViewById(R.id.category_status);
        count = findViewById(R.id.category_count);
        loading = findViewById(R.id.category_loading);
        retry = findViewById(R.id.category_retry);
        adapter = new CategoryAdapter(this::openCategory);
        boolean compactLargeText = getResources().getConfiguration().screenWidthDp < 360
                && getResources().getConfiguration().fontScale >= 1.3f;
        grid.setLayoutManager(new GridLayoutManager(this, compactLargeText ? 2
                : getResources().getInteger(R.integer.home_category_columns)));
        grid.setAdapter(adapter);
        repository = new RetrofitCategoryRepository();
        retry.setOnClickListener(view -> loadCategories());
        loadCategories();

        findViewById(R.id.home_search).setOnClickListener(view ->
                startActivity(new Intent(this, SearchActivity.class)));
        findViewById(R.id.home_notifications).setOnClickListener(view -> showComingSoon(root));

        BottomNavigationView navigation = findViewById(R.id.home_bottom_navigation);
        if (compactLargeText) navigation.setLabelVisibilityMode(
                com.google.android.material.navigation.NavigationBarView.LABEL_VISIBILITY_UNLABELED);
        navigation.setSelectedItemId(R.id.nav_home);
        navigation.setOnItemSelectedListener(item -> {
            if (item.getItemId() == R.id.nav_home) return true;
            if (item.getItemId() == R.id.nav_orders) {
                startActivity(new Intent(this, OrdersActivity.class));
                return false;
            }
            if (item.getItemId() == R.id.nav_account) {
                startActivity(new Intent(this, AccountActivity.class));
                return false;
            }
            showComingSoon(root);
            return false;
        });
    }

    private void openCategory(ServiceCategory category) {
        Intent intent = new Intent(this, ServiceListActivity.class);
        intent.putExtra(ServiceListActivity.EXTRA_CATEGORY_CODE, category.getCode());
        intent.putExtra(ServiceListActivity.EXTRA_CATEGORY_NAME, category.getName());
        startActivity(intent);
    }

    private void loadCategories() {
        count.setVisibility(View.GONE);
        grid.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        status.setText(R.string.state_loading);
        status.setVisibility(View.VISIBLE);
        loading.setVisibility(View.VISIBLE);

        repository.loadMainCategories(new CategoryRepository.Callback() {
            @Override
            public void onSuccess(List<ServiceCategory> categories) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                List<ServiceCategory> ordered = HomeCategoryOrder.sort(categories);
                int size = Math.min(ordered.size(), MAX_MAIN_CATEGORIES);
                adapter.submitCategories(ordered.subList(0, size));
                count.setText(getString(R.string.home_category_count, size));
                count.setVisibility(View.VISIBLE);
                status.setVisibility(size == 0 ? View.VISIBLE : View.GONE);
                if (size == 0) status.setText(R.string.state_empty);
                grid.setVisibility(size == 0 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onError(CategoryRepository.ErrorKind kind) {
                if (isFinishing() || isDestroyed()) return;
                loading.setVisibility(View.GONE);
                adapter.submitCategories(java.util.Collections.emptyList());
                grid.setVisibility(View.GONE);
                status.setText(errorMessage(kind));
                status.setVisibility(View.VISIBLE);
                retry.setVisibility(kind == CategoryRepository.ErrorKind.NOT_CONFIGURED
                        ? View.GONE : View.VISIBLE);
            }
        });
    }

    private int errorMessage(CategoryRepository.ErrorKind kind) {
        switch (kind) {
            case NETWORK:
                return R.string.state_network_error;
            case SERVER:
                return R.string.state_server_error;
            case INVALID_RESPONSE:
                return R.string.state_data_error;
            default:
                return R.string.state_config_error;
        }
    }

    @Override
    protected void onDestroy() {
        if (repository != null) repository.cancel();
        super.onDestroy();
    }

    private void showComingSoon(View root) {
        Snackbar.make(root, R.string.feature_coming_soon, Snackbar.LENGTH_SHORT).show();
    }

}
