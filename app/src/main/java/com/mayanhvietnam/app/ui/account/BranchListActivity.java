package com.mayanhvietnam.app.ui.account;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.mayanhvietnam.app.R;
import com.mayanhvietnam.app.data.model.Branch;
import com.mayanhvietnam.app.data.remote.ResultCallback;
import com.mayanhvietnam.app.data.repository.ProductRepository;
import com.mayanhvietnam.app.databinding.ActivityBranchListBinding;
import com.mayanhvietnam.app.ui.animation.MotionKit;
import com.mayanhvietnam.app.ui.common.EdgeToEdgeHelper;
import java.util.List;

public class BranchListActivity extends AppCompatActivity {

    private ActivityBranchListBinding binding;
    private ProductRepository productRepository;
    private BranchAdapter branchAdapter;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MotionKit.applyActivitySlideEnter(this);
        EdgeToEdgeHelper.enable(this, false, true);
        binding = ActivityBranchListBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        EdgeToEdgeHelper.applyHeaderInsets(binding.layoutToolbar);
        EdgeToEdgeHelper.applyScrollableInsets(binding.rvBranches);

        productRepository = new ProductRepository(this);

        binding.btnBack.setOnClickListener(v -> MotionKit.finishWithSlide(this));

        branchAdapter = new BranchAdapter(new BranchAdapter.BranchActionListener() {
            @Override
            public void onCallBranch(Branch branch) {
                String cleanPhone = branch.getPhone().replaceAll("[^0-9+]", "");
                if (cleanPhone.isEmpty() || BranchAdapter.isPlaceholderPhone(cleanPhone)) {
                    cleanPhone = getString(R.string.hotline_phone);
                }
                Intent dialIntent = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + cleanPhone));
                try {
                    startActivity(dialIntent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(BranchListActivity.this,
                            "Không tìm thấy ứng dụng gọi điện", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onZaloBranch(Branch branch) {
                String digits = branch.getZaloPhone().replaceAll("[^0-9]", "");
                if (digits.startsWith("84") && digits.length() >= 10) {
                    digits = "0" + digits.substring(2);
                }
                if (digits.isEmpty() || BranchAdapter.isPlaceholderPhone(digits)) {
                    digits = getString(R.string.hotline_phone);
                }
                Intent zaloIntent = new Intent(
                        Intent.ACTION_VIEW, Uri.parse("https://zalo.me/" + digits));
                try {
                    startActivity(zaloIntent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(BranchListActivity.this,
                            "Không thể mở Zalo trên thiết bị này", Toast.LENGTH_SHORT).show();
                }
            }

            @Override
            public void onOpenMaps(Branch branch) {
                String url = !branch.getMapsUrl().trim().isEmpty()
                        ? branch.getMapsUrl().trim()
                        : "https://maps.google.com/?q=" + Uri.encode(branch.getAddress());
                Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
                try {
                    startActivity(mapIntent);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(BranchListActivity.this,
                            "Không tìm thấy ứng dụng bản đồ", Toast.LENGTH_SHORT).show();
                }
            }
        });

        binding.rvBranches.setLayoutManager(new LinearLayoutManager(this));
        binding.rvBranches.setAdapter(branchAdapter);

        binding.swipeRefresh.setColorSchemeResources(R.color.brand_orange);
        binding.swipeRefresh.setOnRefreshListener(this::loadBranches);

        loadBranches();
    }

    private void loadBranches() {
        if (!binding.swipeRefresh.isRefreshing()) {
            binding.shimmerBranches.setVisibility(View.VISIBLE);
            binding.rvBranches.setVisibility(View.GONE);
        }
        binding.progressLoading.setVisibility(View.GONE);
        binding.layoutEmpty.setVisibility(View.GONE);

        productRepository.getBranches(new ResultCallback<List<Branch>>() {
            @Override
            public void onSuccess(List<Branch> data) {
                if (isFinishing() || isDestroyed()) return;
                binding.progressLoading.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);

                boolean empty = data == null || data.isEmpty();
                branchAdapter.submitList(data);
                if (empty) {
                    binding.shimmerBranches.setVisibility(View.GONE);
                    binding.rvBranches.setVisibility(View.GONE);
                    MotionKit.crossFade(null, binding.layoutEmpty, 200L);
                } else {
                    binding.layoutEmpty.setVisibility(View.GONE);
                    MotionKit.crossFade(binding.shimmerBranches, binding.rvBranches, 220L);
                    MotionKit.runStaggeredEntrance(binding.rvBranches);
                }
            }

            @Override
            public void onError(String errorMessage) {
                if (isFinishing() || isDestroyed()) return;
                binding.shimmerBranches.setVisibility(View.GONE);
                binding.progressLoading.setVisibility(View.GONE);
                binding.swipeRefresh.setRefreshing(false);
                binding.rvBranches.setVisibility(View.VISIBLE);
                Toast.makeText(BranchListActivity.this, errorMessage, Toast.LENGTH_SHORT).show();
            }
        });
    }
}
