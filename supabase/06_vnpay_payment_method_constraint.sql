-- ============================================================================
-- MÁY ẢNH VIỆT NAM - STANDALONE FOLLOW-UP MIGRATION (06_vnpay_payment_method_constraint.sql)
-- Standalone Supabase SQL Editor / interactive-session follow-up for environments
-- where headless MCP confirmation prompts auto-cancel DROP statements.
-- Idempotent: safe to re-run multiple times.
-- ============================================================================

-- 1. Allow 'VNPAY' in public.orders.payment_method CHECK constraint
alter table public.orders drop constraint if exists orders_payment_method_check;
alter table public.orders add constraint orders_payment_method_check
    check (payment_method in ('COD', 'BANK_TRANSFER', 'INSTALLMENT', 'MOMO_PAYLATER', 'VNPAY'));

-- 2. Drop redundant index covered by wishlists(user_id, product_id) unique constraint
drop index if exists public.wishlists_user_id_idx;
