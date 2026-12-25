package io.github.zxcv10336.zhipeiku.ui;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** 极简适配器：直接承载已构建好的行视图。 */
final class RowsAdapter extends RecyclerView.Adapter<RowsAdapter.Holder> {
    private final List<View> views;
    RowsAdapter(List<View> views) { this.views = views; }

    static class Holder extends RecyclerView.ViewHolder {
        Holder(View v) { super(v); }
    }

    @NonNull @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(views.get(type));
    }

    @Override public void onBindViewHolder(@NonNull Holder h, int pos) { }

    @Override public int getItemViewType(int pos) { return pos; }
    @Override public int getItemCount() { return views.size(); }
}
