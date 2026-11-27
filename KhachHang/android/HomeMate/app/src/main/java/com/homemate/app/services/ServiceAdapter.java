package com.homemate.app.services;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homemate.app.R;
import com.homemate.app.home.CategoryIcons;

import java.util.ArrayList;
import java.util.List;

public final class ServiceAdapter extends RecyclerView.Adapter<ServiceAdapter.ServiceViewHolder> {
    public interface OnServiceClickListener {
        void onServiceClick(ServiceInfo service);
    }

    private final List<ServiceInfo> services = new ArrayList<>();
    private final OnServiceClickListener listener;

    public ServiceAdapter(OnServiceClickListener listener) {
        this.listener = listener;
    }

    public void submitServices(List<ServiceInfo> newServices) {
        services.clear();
        services.addAll(newServices);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ServiceViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View item = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_service, parent, false);
        return new ServiceViewHolder(item);
    }

    @Override
    public void onBindViewHolder(@NonNull ServiceViewHolder holder, int position) {
        ServiceInfo service = services.get(position);
        holder.icon.setImageResource(CategoryIcons.forCode(service.getCategoryCode()));
        holder.name.setText(service.getName());
        String description = service.getDescription();
        holder.description.setText(description == null || description.trim().isEmpty()
                ? holder.itemView.getContext().getString(R.string.service_description_unavailable)
                : description);
        holder.price.setText(ServiceText.priceRange(holder.itemView.getContext(),
                service.getMinPrice(), service.getMaxPrice()));
        holder.itemView.setContentDescription(holder.itemView.getContext().getString(
                R.string.service_open_detail, service.getName()));
        holder.itemView.setOnClickListener(view -> listener.onServiceClick(service));
    }

    @Override
    public int getItemCount() {
        return services.size();
    }

    static final class ServiceViewHolder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final TextView name;
        final TextView description;
        final TextView price;

        ServiceViewHolder(@NonNull View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.service_icon);
            name = itemView.findViewById(R.id.service_name);
            description = itemView.findViewById(R.id.service_description);
            price = itemView.findViewById(R.id.service_price);
        }
    }
}
