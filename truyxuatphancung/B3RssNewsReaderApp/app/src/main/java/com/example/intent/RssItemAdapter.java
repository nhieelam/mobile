package com.example.intent;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

public class RssItemAdapter extends ArrayAdapter<RssItem> {

    public RssItemAdapter(@NonNull Context context, @NonNull List<RssItem> items) {
        super(context, 0, items);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView, @NonNull ViewGroup parent) {
        View row = convertView;
        if (row == null) {
            row = LayoutInflater.from(getContext()).inflate(R.layout.item_rss, parent, false);
        }
        RssItem item = getItem(position);
        TextView textTitle = row.findViewById(R.id.text_title);
        TextView textDate = row.findViewById(R.id.text_date);
        if (item != null) {
            textTitle.setText(item.getTitle().isEmpty() ? item.getLink() : item.getTitle());
            if (item.getPubDate() != null && !item.getPubDate().isEmpty()) {
                textDate.setVisibility(View.VISIBLE);
                textDate.setText(item.getPubDate());
            } else {
                textDate.setVisibility(View.GONE);
            }
        }
        return row;
    }
}
