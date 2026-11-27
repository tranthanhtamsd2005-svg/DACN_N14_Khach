package com.homemate.app.orders;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.homemate.app.R;
import com.homemate.app.booking.OrderResult;

import java.util.ArrayList;
import java.util.List;

public final class OrderAdapter extends RecyclerView.Adapter<OrderAdapter.Holder> {
    public interface Click {
        void open(OrderResult item);
    }

    private final List<OrderItem> items = new ArrayList<>();
    private final Click click;

    public OrderAdapter(Click click) {
        this.click = click;
    }

    public void submit(List<OrderItem> values) {
        items.clear();
        if (values != null) items.addAll(values);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup p, int t) {
        return new Holder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_order, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder h, int i) {
        OrderItem o = items.get(i);
        h.service.setText(o.tenDichVu);
        h.code.setText(h.itemView.getContext().getString(R.string.order_code, o.maDon));
        h.address.setText(o.diaChiChiTiet);
        h.date.setText(OrderDisplay.date(o.ngayTao));
        OrderStatusUi.apply(h.status, o.trangThai);
        h.itemView.setOnClickListener(v -> click.open(o));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        TextView service, code, address, date, status;

        Holder(View v) {
            super(v);
            service = v.findViewById(R.id.order_item_service);
            code = v.findViewById(R.id.order_item_code);
            address = v.findViewById(R.id.order_item_address);
            date = v.findViewById(R.id.order_item_date);
            status = v.findViewById(R.id.order_item_status);
        }
    }
}
