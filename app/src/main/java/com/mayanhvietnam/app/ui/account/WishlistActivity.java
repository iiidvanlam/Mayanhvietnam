package com.mayanhvietnam.app.ui.account;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import com.mayanhvietnam.app.data.local.SessionManager;
import com.mayanhvietnam.app.data.model.Product;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityWishlistBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import com.mayanhvietnam.app.ui.common.NavConstants;
import com.mayanhvietnam.app.ui.common.ProductCardAdapter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

public class WishlistActivity extends AppCompatActivity {

    private ActivityWishlistBinding binding;
    private SessionManager sessionManager;
    private ProductRepository productRepository;
    private ProductCardAdapter wishlistAdapter;
    private final List<Product> displayedProducts = new ArrayList<>();

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityWishlistBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.rvWishlist);

        sessionManager = SessionManager.getInstance(this);
        productRepository = new ProductRepository(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));
        MotionKit.attachSpringPress(binding.btnExploreCatalog);

        wishlistAdapter = new ProductCardAdapter(false, false, (productId, isWishlisted) -> {
            if (!isWishlisted) {
                Iterator<Product> it = displayedProducts.iterator();
                while (it.hasNext()) {
                    if (it.next().getId() == productId) {
                        it.remove();
                    }
                }
                renderProducts();
            }
        });
        binding.rvWishlist.setLayoutManager(new GridLayoutManager(this, 2));
        binding.rvWishlist.setAdapter(wishlistAdapter);

        binding.btnExploreCatalog.setOnClickListener(v -> {
            Intent intent = new Intent();
            intent.setClassName(this, NavConstants.CLASS_MAIN);
            intent.putExtra(NavConstants.EXTRA_OPEN_TAB, NavConstants.TAB_CATALOG);
            intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(intent);
            finish();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (sessionManager.isLoggedIn()) {
            productRepository.syncCloudWishlist(new ResultCallback<Set<Long>>() {
                @Override
                public void onSuccess(Set<Long> data) {
                    if (!isFinishing() && !isDestroyed()) {
                        loadWishlist();
                    }
                }

                @Override
                public void onError(String message) {
                    if (!isFinishing() && !isDestroyed()) {
                        loadWishlist();
                    }
                }
            });
        } else {
            loadWishlist();
        }
    }

    private void loadWishlist() {
        Set<Long> ids = sessionManager.getWishlistIds();
        if (ids == null || ids.isEmpty()) {
            displayedProducts.clear();
            binding.shimmerWishlist.setVisibility(View.GONE);
            binding.progressLoading.setVisibility(View.GONE);
            renderProducts();
            return;
        }

        binding.shimmerWishlist.setVisibility(View.VISIBLE);
        binding.rvWishlist.setVisibility(View.GONE);
        binding.progressLoading.setVisibility(View.GONE);
        binding.layoutEmpty.setVisibility(View.GONE);

        productRepository.getProductsByIds(ids, new ResultCallback<List<Product>>() {
            @Override
            public void onSuccess(List<Product> data) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressLoading.setVisibility(View.GONE);
                displayedProducts.clear();
                if (data != null) {
                    for (Product p : data) {
                        if (p != null && p.isActive()) {
                            displayedProducts.add(p);
                        }
                    }
                }
                renderProducts();
                if (!displayedProducts.isEmpty()) {
                    MotionKit.crossFade(binding.shimmerWishlist, binding.rvWishlist, 220L);
                    MotionKit.runStaggeredEntrance(binding.rvWishlist);
                } else {
                    binding.shimmerWishlist.setVisibility(View.GONE);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                binding.shimmerWishlist.setVisibility(View.GONE);
                binding.progressLoading.setVisibility(View.GONE);
                Toast.makeText(WishlistActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
                renderProducts();
            }
        });
    }

    private void renderProducts() {
        boolean empty = displayedProducts.isEmpty();
        binding.layoutEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.rvWishlist.setVisibility(empty ? View.GONE : View.VISIBLE);
        wishlistAdapter.submitList(empty ? Collections.emptyList() : new ArrayList<>(displayedProducts));
    }
}
