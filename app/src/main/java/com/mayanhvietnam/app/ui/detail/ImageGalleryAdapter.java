package com.mayanhvietnam.app.ui.detail;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.databinding.ItemGalleryImageBinding;
import java.util.ArrayList;
import java.util.List;

public class ImageGalleryAdapter extends RecyclerView.Adapter<ImageGalleryAdapter.ViewHolder> {

    public interface OnImageClickListener {
        void onImageClick(int position);
    }

    private final List<String> imageUrls = new ArrayList<>();
    private final boolean fitCenter;
    private final OnImageClickListener listener;

    public ImageGalleryAdapter(List<String> urls, boolean fitCenter, OnImageClickListener listener) {
        if (urls != null) {
            this.imageUrls.addAll(urls);
        }
        if (this.imageUrls.isEmpty()) {
            this.imageUrls.add("");
        }
        this.fitCenter = fitCenter;
        this.listener = listener;
    }

    public void updateImages(List<String> urls) {
        imageUrls.clear();
        if (urls != null && !urls.isEmpty()) {
            imageUrls.addAll(urls);
        } else {
            imageUrls.add("");
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemGalleryImageBinding binding = ItemGalleryImageBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        String url = imageUrls.get(position);
        holder.binding.ivGalleryImage.setScaleType(
                fitCenter ? ImageView.ScaleType.FIT_CENTER : ImageView.ScaleType.CENTER_CROP);

        if (url == null || url.trim().isEmpty()) {
            holder.binding.ivGalleryImage.setImageResource(R.drawable.ic_image_placeholder);
        } else {
            Glide.with(holder.itemView.getContext())
                    .load(url)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.binding.ivGalleryImage);
        }

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                int pos = holder.getBindingAdapterPosition();
                if (pos != RecyclerView.NO_POSITION) {
                    listener.onImageClick(pos);
                }
            }
        });
    }

    @Override
    public int getItemCount() {
        return imageUrls.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final ItemGalleryImageBinding binding;

        ViewHolder(ItemGalleryImageBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
