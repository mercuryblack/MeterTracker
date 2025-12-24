package com.metertracker.ui.bills;

import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.metertracker.R;
import com.metertracker.data.entity.PowerBillClaim;
import com.metertracker.databinding.ItemBillBinding;
import com.metertracker.util.DateUtils;

import java.util.Locale;

public class BillsAdapter extends ListAdapter<PowerBillClaim, BillsAdapter.BillViewHolder> {

    private final OnBillClickListener clickListener;

    public interface OnBillClickListener {
        void onBillClick(PowerBillClaim bill);
    }

    public BillsAdapter(OnBillClickListener clickListener) {
        super(DIFF_CALLBACK);
        this.clickListener = clickListener;
    }

    private static final DiffUtil.ItemCallback<PowerBillClaim> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<PowerBillClaim>() {
                @Override
                public boolean areItemsTheSame(@NonNull PowerBillClaim oldItem, @NonNull PowerBillClaim newItem) {
                    return oldItem.getId() == newItem.getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull PowerBillClaim oldItem, @NonNull PowerBillClaim newItem) {
                    return oldItem.getClaimedKwh() == newItem.getClaimedKwh() &&
                            oldItem.getAmountCharged() == newItem.getAmountCharged() &&
                            (oldItem.getDiscrepancy() == null ? newItem.getDiscrepancy() == null :
                                    oldItem.getDiscrepancy().equals(newItem.getDiscrepancy()));
                }
            };

    @NonNull
    @Override
    public BillViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemBillBinding binding = ItemBillBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new BillViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull BillViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class BillViewHolder extends RecyclerView.ViewHolder {

        private final ItemBillBinding binding;

        BillViewHolder(ItemBillBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(PowerBillClaim bill) {
            // Period
            String startDate = DateUtils.formatShortDate(bill.getStartDate());
            String endDate = DateUtils.formatDate(bill.getEndDate());
            binding.textPeriod.setText(String.format("%s - %s", startDate, endDate));

            // Claimed
            binding.textClaimed.setText(String.format(Locale.getDefault(), "%.0f kWh", bill.getClaimedKwh()));

            // Actual
            if (bill.getActualKwh() != null) {
                binding.textActual.setText(String.format(Locale.getDefault(), "%.0f kWh", bill.getActualKwh()));
            } else {
                binding.textActual.setText("No data");
            }

            // Discrepancy
            if (bill.getDiscrepancy() != null) {
                double discrepancy = bill.getDiscrepancy();
                if (discrepancy > 0) {
                    binding.textDiscrepancy.setText(String.format(Locale.getDefault(), "+%.0f kWh", discrepancy));
                    binding.textDiscrepancy.setTextColor(
                            ContextCompat.getColor(binding.getRoot().getContext(), R.color.overcharge));
                } else if (discrepancy < 0) {
                    binding.textDiscrepancy.setText(String.format(Locale.getDefault(), "%.0f kWh", discrepancy));
                    binding.textDiscrepancy.setTextColor(
                            ContextCompat.getColor(binding.getRoot().getContext(), R.color.undercharge));
                } else {
                    binding.textDiscrepancy.setText("0 kWh");
                    binding.textDiscrepancy.setTextColor(
                            ContextCompat.getColor(binding.getRoot().getContext(), R.color.text_secondary));
                }
            } else {
                binding.textDiscrepancy.setText("--");
                binding.textDiscrepancy.setTextColor(
                        ContextCompat.getColor(binding.getRoot().getContext(), R.color.text_hint));
            }

            // Amount
            binding.textAmount.setText(String.format(Locale.getDefault(), "Amount: $%.2f", bill.getAmountCharged()));

            // Rate
            if (bill.getRatePerKwh() != null) {
                binding.textRate.setText(String.format(Locale.getDefault(), "Rate: $%.4f/kWh", bill.getRatePerKwh()));
            } else {
                binding.textRate.setText("");
            }

            // Click listener
            binding.getRoot().setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onBillClick(bill);
                }
            });
        }
    }
}
