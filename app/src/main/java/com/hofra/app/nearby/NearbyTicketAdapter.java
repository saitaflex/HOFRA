package com.hofra.app.nearby;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.hofra.app.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays nearby pothole tickets (id, status, formatted distance), ordered nearest first.
 */
public class NearbyTicketAdapter extends RecyclerView.Adapter<NearbyTicketAdapter.ViewHolder> {

    private final List<NearbyTicketsUiState.Item> items = new ArrayList<>();

    public void submitList(List<NearbyTicketsUiState.Item> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_nearby_ticket, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        NearbyTicketsUiState.Item item = items.get(position);
        holder.idText.setText(holder.itemView.getContext()
                .getString(R.string.nearby_ticket_id_format, item.id));
        holder.statusText.setText(item.status);
        holder.distanceText.setText(item.formattedDistance);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final TextView idText;
        final TextView statusText;
        final TextView distanceText;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            idText = itemView.findViewById(R.id.ticket_id);
            statusText = itemView.findViewById(R.id.ticket_status);
            distanceText = itemView.findViewById(R.id.ticket_distance);
        }
    }
}
