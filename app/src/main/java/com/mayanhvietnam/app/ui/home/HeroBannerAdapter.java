package com.mayanhvietnam.app.ui.home;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.databinding.ItemHeroBannerBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.ui.detail.ProductDetailActivity;
import com.mayanhvietnam.app.util.CurrencyFormatter;
import java.util.ArrayList;
import java.util.List;

public class HeroBannerAdapter extends RecyclerView.Adapter<HeroBannerAdapter.HeroViewHolder> {

    private final List<Product> items = new ArrayList<>();

    public void submitList(List<Product> newItems) {
        items.clear();
        if (newItems != null) {
            for (Product product : newItems) {
                if (product != null) {
                    items.add(product);
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public HeroViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemHeroBannerBinding binding = ItemHeroBannerBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        MotionKit.attachSpringPress(binding.btnViewNow);
        return new HeroViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull HeroViewHolder holder, int position) {
        Product product = items.get(position);
        Context context = holder.itemView.getContext();
        ItemHeroBannerBinding b = holder.binding;

        String badge = product.getPromoBadge().trim();
        b.tvHeroBadge.setText(!badge.isEmpty() ? badge : resolveDefaultHeroBadge(product));
        b.tvHeroTitle.setText(product.getName());
        b.tvHeroPrice.setText(CurrencyFormatter.formatVnd(product.getFinalOfficialPrice()));

        Glide.with(context)
                .load(product.getThumbnailUrl())
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .transition(DrawableTransitionOptions.withCrossFade(220))
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_placeholder)
                .into(b.ivHeroProduct);

        Runnable openDetail = () -> {
            int adapterPos = holder.getBindingAdapterPosition();
            if (adapterPos == RecyclerView.NO_POSITION) return;
            Product target = items.get(adapterPos);
            Intent intent = new Intent(context, ProductDetailActivity.class);
            intent.putExtra(NavConstants.EXTRA_PRODUCT_ID, target.getId());
            if (context instanceof Activity) {
                MotionKit.startActivityWithSlide((Activity) context, intent);
            } else {
                context.startActivity(intent);
            }
        };

        holder.itemView.setOnClickListener(v -> openDetail.run());
        b.btnViewNow.setOnClickListener(v -> openDetail.run());
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    private String resolveDefaultHeroBadge(Product product) {
        if (product == null) return "CHÍNH HÃNG";
        String type = product.getProductType();
        if ("camera".equalsIgnoreCase(type) || "video_camera".equalsIgnoreCase(type)) {
            return "FLAGSHIP";
        }
        if ("lens".equalsIgnoreCase(type)) {
            return "PRO LENS";
        }
        if ("flycam".equalsIgnoreCase(type)) {
            return "AERIAL PRO";
        }
        if ("action_camera".equalsIgnoreCase(type)) {
            return "ACTION PRO";
        }
        if ("studio".equalsIgnoreCase(type)) {
            return "STUDIO GEAR";
        }
        return "CHÍNH HÃNG";
    }

    static class HeroViewHolder extends RecyclerView.ViewHolder {
        final ItemHeroBannerBinding binding;

        HeroViewHolder(ItemHeroBannerBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
