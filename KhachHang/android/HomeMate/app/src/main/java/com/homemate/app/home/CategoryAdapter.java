package com.homemate.app.home;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homemate.app.R;

import java.util.ArrayList;
import java.util.List;

public final class CategoryAdapter extends RecyclerView.Adapter<CategoryAdapter.CategoryViewHolder> {
    public interface OnCategoryClickListener {
        void onCategoryClick(ServiceCategory category);
    }

    private final List<ServiceCategory> categories = new ArrayList<>();
    private final OnCategoryClickListener listener;

    public CategoryAdapter(OnCategoryClickListener listener) {
        this.listener = listener;
    }

    public void submitCategories(List<ServiceCategory> newCategories) {
        categories.clear();
        categories.addAll(newCategories);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CategoryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_service_category, parent, false);
        return new CategoryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CategoryViewHolder holder, int position) {
        ServiceCategory category = categories.get(position);
        holder.name.setText(category.getName());
        holder.serviceCount.setText(holder.itemView.getContext().getString(
                R.string.category_service_count, category.getServiceCount()));
        holder.icon.setImageResource(CategoryIcons.forCode(category.getCode()));
        holder.itemView.setContentDescription(holder.itemView.getContext().getString(
                R.string.home_category_description, category.getName()));
        holder.itemView.setOnClickListener(view -> listener.onCategoryClick(category));
    }

    @Override
    public int getItemCount() {
        return categories.size();
    }

    static final class CategoryViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name;
        final TextView serviceCount;

        CategoryViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.category_icon);
            name = itemView.findViewById(R.id.category_name);
            serviceCount = itemView.findViewById(R.id.category_service_count);
        }
    }
}
