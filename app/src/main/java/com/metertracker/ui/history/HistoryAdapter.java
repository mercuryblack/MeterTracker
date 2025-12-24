package com.metertracker.ui.history;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.metertracker.data.entity.MeterReading;
import com.metertracker.databinding.ItemReadingBinding;
import com.metertracker.util.DateUtils;

import java.io.File;
import java.util.Locale;

public class HistoryAdapter extends ListAdapter<MeterReading, HistoryAdapter.ReadingViewHolder> {

    private final OnReadingClickListener clickListener;

    public interface OnReadingClickListener {
        void onReadingClick(MeterReading reading);
    }

    public HistoryAdapter(OnReadingClickListener clickListener) {
        super(DIFF_CALLBACK);
        this.clickListener = clickListener;
    }

    private static final DiffUtil.ItemCallback<MeterReading> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<MeterReading>() {
                @Override
                public boolean areItemsTheSame(@NonNull MeterReading oldItem, @NonNull MeterReading newItem) {
                    return oldItem.getId() == newItem.getId();
                }

                @Override
                public boolean areContentsTheSame(@NonNull MeterReading oldItem, @NonNull MeterReading newItem) {
                    return oldItem.getDate() == newItem.getDate() &&
                            oldItem.getCircuit1Reading() == newItem.getCircuit1Reading() &&
                            (oldItem.getCircuit2Reading() == null ? newItem.getCircuit2Reading() == null :
                                    oldItem.getCircuit2Reading().equals(newItem.getCircuit2Reading())) &&
                            (oldItem.getTotalUsage() == null ? newItem.getTotalUsage() == null :
                                    oldItem.getTotalUsage().equals(newItem.getTotalUsage()));
                }
            };

    @NonNull
    @Override
    public ReadingViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemReadingBinding binding = ItemReadingBinding.inflate(
                LayoutInflater.from(parent.getContext()), parent, false);
        return new ReadingViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ReadingViewHolder holder, int position) {
        holder.bind(getItem(position));
    }

    class ReadingViewHolder extends RecyclerView.ViewHolder {

        private final ItemReadingBinding binding;

        ReadingViewHolder(ItemReadingBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(MeterReading reading) {
            // Date
            binding.textDate.setText(DateUtils.getFriendlyDate(reading.getDate()));

            // Circuit 1
            binding.textCircuit1.setText(String.format(Locale.getDefault(),
                    "C1: %.0f", reading.getCircuit1Reading()));

            // Circuit 2
            if (reading.getCircuit2Reading() != null) {
                binding.textCircuit2.setVisibility(View.VISIBLE);
                binding.textCircuit2.setText(String.format(Locale.getDefault(),
                        "C2: %.0f", reading.getCircuit2Reading()));
            } else {
                binding.textCircuit2.setVisibility(View.GONE);
            }

            // Usage
            if (reading.getTotalUsage() != null) {
                binding.textUsage.setText(String.format(Locale.getDefault(),
                        "%.1f kWh", reading.getTotalUsage()));
                binding.textUsage.setVisibility(View.VISIBLE);
                binding.textUsageLabel.setVisibility(View.VISIBLE);
            } else {
                binding.textUsage.setText("--");
                binding.textUsageLabel.setVisibility(View.GONE);
            }

            // Thumbnail (prefer circuit 1 photo)
            String photoPath = reading.getCircuit1PhotoPath() != null ?
                    reading.getCircuit1PhotoPath() : reading.getCircuit2PhotoPath();
            if (photoPath != null) {
                File photoFile = new File(photoPath);
                if (photoFile.exists()) {
                    // Load a smaller thumbnail
                    BitmapFactory.Options options = new BitmapFactory.Options();
                    options.inSampleSize = 8;
                    Bitmap bitmap = BitmapFactory.decodeFile(photoFile.getAbsolutePath(), options);
                    if (bitmap != null) {
                        binding.imageThumbnail.setVisibility(View.VISIBLE);
                        binding.imageThumbnail.setImageBitmap(bitmap);
                    } else {
                        binding.imageThumbnail.setVisibility(View.GONE);
                    }
                } else {
                    binding.imageThumbnail.setVisibility(View.GONE);
                }
            } else {
                binding.imageThumbnail.setVisibility(View.GONE);
            }

            // Click listener
            binding.getRoot().setOnClickListener(v -> {
                if (clickListener != null) {
                    clickListener.onReadingClick(reading);
                }
            });
        }
    }
}
