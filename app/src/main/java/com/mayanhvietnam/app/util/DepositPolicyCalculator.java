package com.mayanhvietnam.app.util;

import java.math.BigInteger;
import java.util.Locale;

/**
 * Tính toán chính sách đặt cọc 2 chiều minh bạch (Two-Way Trust Deposit Policy).
 * Công thức số nguyên VND khớp 1:1 với RPC {@code public.place_order} trên Supabase.
 */
public final class DepositPolicyCalculator {

    public static final class DepositConfig {
        public final long roundingUnit;
        public final long fullDepositThreshold;
        public final long tier2Threshold;
        public final long tier3Threshold;
        public final int tier1RatePercent;
        public final long tier1MinDeposit;
        public final long tier1MaxDeposit;
        public final int tier2RatePercent;
        public final long tier2MinDeposit;
        public final long tier2MaxDeposit;
        public final int tier3RatePercent;
        public final long tier3MinDeposit;
        public final long tier3MaxDeposit;

        private DepositConfig(Builder b) {
            this.roundingUnit = b.roundingUnit;
            this.fullDepositThreshold = b.fullDepositThreshold;
            this.tier2Threshold = b.tier2Threshold;
            this.tier3Threshold = b.tier3Threshold;
            this.tier1RatePercent = b.tier1RatePercent;
            this.tier1MinDeposit = b.tier1MinDeposit;
            this.tier1MaxDeposit = b.tier1MaxDeposit;
            this.tier2RatePercent = b.tier2RatePercent;
            this.tier2MinDeposit = b.tier2MinDeposit;
            this.tier2MaxDeposit = b.tier2MaxDeposit;
            this.tier3RatePercent = b.tier3RatePercent;
            this.tier3MinDeposit = b.tier3MinDeposit;
            this.tier3MaxDeposit = b.tier3MaxDeposit;
        }

        public static DepositConfig defaultPolicy() {
            return new Builder().build();
        }

        public static final class Builder {
            private long roundingUnit = 1_000L;
            private long fullDepositThreshold = 100_000L;
            private long tier2Threshold = 5_000_000L;
            private long tier3Threshold = 30_000_000L;

            private int tier1RatePercent = 10;
            private long tier1MinDeposit = 100_000L;
            private long tier1MaxDeposit = 0L; // 0 = no upper cap other than totalAmount

            private int tier2RatePercent = 15;
            private long tier2MinDeposit = 500_000L;
            private long tier2MaxDeposit = 3_000_000L;

            private int tier3RatePercent = 20;
            private long tier3MinDeposit = 3_000_000L;
            private long tier3MaxDeposit = 5_000_000L;

            public Builder roundingUnit(long roundingUnit) {
                this.roundingUnit = roundingUnit;
                return this;
            }

            public Builder fullDepositThreshold(long fullDepositThreshold) {
                this.fullDepositThreshold = fullDepositThreshold;
                return this;
            }

            public Builder tier2Threshold(long tier2Threshold) {
                this.tier2Threshold = tier2Threshold;
                return this;
            }

            public Builder tier3Threshold(long tier3Threshold) {
                this.tier3Threshold = tier3Threshold;
                return this;
            }

            public Builder tier1RatePercent(int tier1RatePercent) {
                this.tier1RatePercent = tier1RatePercent;
                return this;
            }

            public Builder tier1MinDeposit(long tier1MinDeposit) {
                this.tier1MinDeposit = tier1MinDeposit;
                return this;
            }

            public Builder tier1MaxDeposit(long tier1MaxDeposit) {
                this.tier1MaxDeposit = tier1MaxDeposit;
                return this;
            }

            public Builder tier2RatePercent(int tier2RatePercent) {
                this.tier2RatePercent = tier2RatePercent;
                return this;
            }

            public Builder tier2MinDeposit(long tier2MinDeposit) {
                this.tier2MinDeposit = tier2MinDeposit;
                return this;
            }

            public Builder tier2MaxDeposit(long tier2MaxDeposit) {
                this.tier2MaxDeposit = tier2MaxDeposit;
                return this;
            }

            public Builder tier3RatePercent(int tier3RatePercent) {
                this.tier3RatePercent = tier3RatePercent;
                return this;
            }

            public Builder tier3MinDeposit(long tier3MinDeposit) {
                this.tier3MinDeposit = tier3MinDeposit;
                return this;
            }

            public Builder tier3MaxDeposit(long tier3MaxDeposit) {
                this.tier3MaxDeposit = tier3MaxDeposit;
                return this;
            }

            public DepositConfig build() {
                if (roundingUnit < 1L) {
                    throw new IllegalArgumentException("roundingUnit must be >= 1");
                }
                if (fullDepositThreshold < 0L
                        || tier2Threshold < fullDepositThreshold
                        || tier3Threshold < tier2Threshold) {
                    throw new IllegalArgumentException("Invalid deposit tier thresholds");
                }
                validateTier(tier1RatePercent, tier1MinDeposit, tier1MaxDeposit, "tier1");
                validateTier(tier2RatePercent, tier2MinDeposit, tier2MaxDeposit, "tier2");
                validateTier(tier3RatePercent, tier3MinDeposit, tier3MaxDeposit, "tier3");
                return new DepositConfig(this);
            }

            private static void validateTier(int rate, long min, long max, String name) {
                if (rate < 0 || rate > 100) {
                    throw new IllegalArgumentException(name + " rate must be in [0, 100]");
                }
                if (min < 0L || max < 0L) {
                    throw new IllegalArgumentException(name + " min/max deposit must be >= 0");
                }
                if (max > 0L && min > max) {
                    throw new IllegalArgumentException(name + " minDeposit > maxDeposit");
                }
            }
        }
    }

    public static final class DepositBreakdown {
        public final long totalAmount;
        public final long depositAmount;
        public final long remainingAmount;
        public final int ratePercent;
        public final String policySummary;

        public DepositBreakdown(long totalAmount, long depositAmount, long remainingAmount,
                                int ratePercent, String policySummary) {
            this.totalAmount = totalAmount;
            this.depositAmount = depositAmount;
            this.remainingAmount = remainingAmount;
            this.ratePercent = ratePercent;
            this.policySummary = policySummary != null ? policySummary : "";
        }

        public long getTotalAmount() {
            return totalAmount;
        }

        public long getDepositAmount() {
            return depositAmount;
        }

        public long getRemainingAmount() {
            return remainingAmount;
        }

        public int getRatePercent() {
            return ratePercent;
        }

        public String getPolicySummary() {
            return policySummary;
        }

        public boolean isFullPrepayment() {
            return totalAmount > 0L && depositAmount >= totalAmount;
        }
    }

    private DepositPolicyCalculator() {}

    public static DepositBreakdown calculate(CartCalculator.CartSummary summary) {
        long total = summary != null ? summary.finalPayable : 0L;
        return calculate(total, DepositConfig.defaultPolicy());
    }

    public static DepositBreakdown calculate(long totalAmount) {
        return calculate(totalAmount, DepositConfig.defaultPolicy());
    }

    public static DepositBreakdown calculate(long totalAmount, DepositConfig config) {
        DepositConfig cfg = config != null ? config : DepositConfig.defaultPolicy();

        if (totalAmount <= 0L) {
            return new DepositBreakdown(0L, 0L, 0L, 0, "Chưa có giá trị đơn hàng");
        }

        if (totalAmount < cfg.fullDepositThreshold) {
            String summary = String.format(
                    Locale.US,
                    "Đơn dưới %s thanh toán trước 100%%",
                    CurrencyFormatter.formatVndAllowZero(cfg.fullDepositThreshold)
            );
            return new DepositBreakdown(totalAmount, totalAmount, 0L, 100, summary);
        }

        final int rate;
        final long minCap;
        final long maxCap;
        if (totalAmount < cfg.tier2Threshold) {
            rate = cfg.tier1RatePercent;
            minCap = cfg.tier1MinDeposit;
            maxCap = cfg.tier1MaxDeposit;
        } else if (totalAmount < cfg.tier3Threshold) {
            rate = cfg.tier2RatePercent;
            minCap = cfg.tier2MinDeposit;
            maxCap = cfg.tier2MaxDeposit;
        } else {
            rate = cfg.tier3RatePercent;
            minCap = cfg.tier3MinDeposit;
            maxCap = cfg.tier3MaxDeposit;
        }

        BigInteger totalBi = BigInteger.valueOf(totalAmount);
        BigInteger unitBi = BigInteger.valueOf(cfg.roundingUnit);
        BigInteger denominator = BigInteger.valueOf(100L).multiply(unitBi);
        BigInteger halfDenominator = denominator.divide(BigInteger.valueOf(2L));

        BigInteger raw = totalBi
                .multiply(BigInteger.valueOf(rate))
                .add(halfDenominator)
                .divide(denominator)
                .multiply(unitBi);

        if (minCap > 0L) {
            raw = raw.max(BigInteger.valueOf(minCap));
        }
        if (maxCap > 0L) {
            raw = raw.min(BigInteger.valueOf(maxCap));
        }

        long depositAmount = raw.min(totalBi).longValue();
        long remainingAmount = totalAmount - depositAmount;

        String summary;
        if (depositAmount >= totalAmount) {
            summary = "Thanh toán trước 100% (áp dụng mức cọc tối thiểu)";
        } else if (maxCap > 0L && depositAmount >= maxCap) {
            summary = String.format(
                    Locale.US,
                    "Đặt cọc %d%% (trần tối đa %s)",
                    rate,
                    CurrencyFormatter.formatVndAllowZero(maxCap)
            );
        } else if (minCap > 0L && depositAmount <= minCap) {
            summary = String.format(
                    Locale.US,
                    "Đặt cọc %d%% (tối thiểu %s)",
                    rate,
                    CurrencyFormatter.formatVndAllowZero(minCap)
            );
        } else {
            summary = String.format(Locale.US, "Đặt cọc %d%% giá trị đơn hàng", rate);
        }

        return new DepositBreakdown(totalAmount, depositAmount, remainingAmount, rate, summary);
    }
}
