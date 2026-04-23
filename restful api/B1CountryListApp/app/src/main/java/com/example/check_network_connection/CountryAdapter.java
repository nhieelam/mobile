package com.example.check_network_connection;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class CountryAdapter extends RecyclerView.Adapter<CountryAdapter.CountryViewHolder> {

    private final List<Country> items = new ArrayList<>();
    private final NumberFormat populationFormat = NumberFormat.getNumberInstance(new Locale("vi", "VN"));

    public void setItems(List<Country> countries) {
        items.clear();
        if (countries != null) {
            items.addAll(countries);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public CountryViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_country, parent, false);
        return new CountryViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CountryViewHolder holder, int position) {
        Country c = items.get(position);
        holder.nameText.setText(c.getName());
        String capital = c.getCapital().isEmpty() ? holder.itemView.getContext().getString(R.string.no_capital) : c.getCapital();
        holder.detailText.setText(holder.itemView.getContext().getString(R.string.country_detail_line, capital, c.getRegion()));
        holder.populationText.setText(holder.itemView.getContext().getString(R.string.population_label, populationFormat.format(c.getPopulation())));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class CountryViewHolder extends RecyclerView.ViewHolder {
        final TextView nameText;
        final TextView detailText;
        final TextView populationText;

        CountryViewHolder(@NonNull View itemView) {
            super(itemView);
            nameText = itemView.findViewById(R.id.countryName);
            detailText = itemView.findViewById(R.id.countryDetail);
            populationText = itemView.findViewById(R.id.countryPopulation);
        }
    }
}
