package com.metertracker.ocr;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;

import androidx.annotation.NonNull;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MeterOcrProcessor {

    private final TextRecognizer recognizer;

    // Pattern to match meter readings (numbers with optional decimal point)
    // Matches: 12345, 12345.6, 12,345.67, etc.
    private static final Pattern NUMBER_PATTERN = Pattern.compile(
            "\\b\\d{1,3}(?:[,.]?\\d{3})*(?:[.,]\\d{1,2})?\\b"
    );

    // Pattern for smart meter displays - often show more decimal places
    // Matches: 12345.678, 00012.34, readings with kWh suffix
    private static final Pattern SMART_METER_PATTERN = Pattern.compile(
            "\\b(\\d{1,6}(?:[.,]\\d{1,3})?)\\s*(?:kWh|kwh|KWH)?\\b"
    );

    // Pattern for 7-segment display misreads (common OCR errors on digital displays)
    private static final Pattern SEVEN_SEGMENT_PATTERN = Pattern.compile(
            "\\b[0-9OoBbDdIilL]{3,8}(?:[.,][0-9OoBbIilL]{1,3})?\\b"
    );

    // Minimum value to consider as a meter reading (filter out small numbers)
    private static final double MIN_METER_READING = 100;

    // 7-segment display character corrections
    private static final Map<Character, Character> SEVEN_SEGMENT_CORRECTIONS = new HashMap<>();
    static {
        SEVEN_SEGMENT_CORRECTIONS.put('O', '0');
        SEVEN_SEGMENT_CORRECTIONS.put('o', '0');
        SEVEN_SEGMENT_CORRECTIONS.put('B', '8');
        SEVEN_SEGMENT_CORRECTIONS.put('b', '6');
        SEVEN_SEGMENT_CORRECTIONS.put('D', '0');
        SEVEN_SEGMENT_CORRECTIONS.put('d', '0');
        SEVEN_SEGMENT_CORRECTIONS.put('I', '1');
        SEVEN_SEGMENT_CORRECTIONS.put('i', '1');
        SEVEN_SEGMENT_CORRECTIONS.put('l', '1');
        SEVEN_SEGMENT_CORRECTIONS.put('L', '1');
        SEVEN_SEGMENT_CORRECTIONS.put('S', '5');
        SEVEN_SEGMENT_CORRECTIONS.put('s', '5');
        SEVEN_SEGMENT_CORRECTIONS.put('Z', '2');
        SEVEN_SEGMENT_CORRECTIONS.put('z', '2');
        SEVEN_SEGMENT_CORRECTIONS.put('G', '6');
        SEVEN_SEGMENT_CORRECTIONS.put('g', '9');
        SEVEN_SEGMENT_CORRECTIONS.put('q', '9');
        SEVEN_SEGMENT_CORRECTIONS.put('T', '7');
    }

    public interface OcrCallback {
        void onSuccess(List<String> detectedValues);
        void onFailure(Exception e);
    }

    public MeterOcrProcessor() {
        recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    }

    /**
     * Process an image for meter reading detection.
     * Automatically detects if image appears to be from a smart meter (LCD/LED display)
     * and applies appropriate preprocessing.
     */
    public void processImage(@NonNull Bitmap bitmap, @NonNull OcrCallback callback) {
        // First, try with original image
        InputImage image = InputImage.fromBitmap(bitmap, 0);

        recognizer.process(image)
                .addOnSuccessListener(text -> {
                    List<String> values = extractMeterReadings(text, false);

                    // If no readings found or appears to be digital display, try with preprocessing
                    if (values.isEmpty() || isLikelyDigitalDisplay(text)) {
                        processWithSmartMeterPreprocessing(bitmap, values, callback);
                    } else {
                        callback.onSuccess(values);
                    }
                })
                .addOnFailureListener(callback::onFailure);
    }

    /**
     * Process image specifically for smart meter LCD/LED displays.
     * Call this directly if you know the meter is a smart meter.
     */
    public void processSmartMeterImage(@NonNull Bitmap bitmap, @NonNull OcrCallback callback) {
        processWithSmartMeterPreprocessing(bitmap, new ArrayList<>(), callback);
    }

    private void processWithSmartMeterPreprocessing(Bitmap original, List<String> existingValues, OcrCallback callback) {
        Set<String> allValues = new HashSet<>(existingValues);

        // Try high contrast version for LCD displays
        Bitmap highContrast = enhanceContrast(original, 1.5f);
        InputImage contrastImage = InputImage.fromBitmap(highContrast, 0);

        recognizer.process(contrastImage)
                .addOnSuccessListener(text -> {
                    List<String> contrastValues = extractMeterReadings(text, true);
                    allValues.addAll(contrastValues);

                    // Also try inverted image (for dark LCD displays with light text)
                    Bitmap inverted = invertColors(original);
                    InputImage invertedImage = InputImage.fromBitmap(inverted, 0);

                    recognizer.process(invertedImage)
                            .addOnSuccessListener(invertedText -> {
                                List<String> invertedValues = extractMeterReadings(invertedText, true);
                                allValues.addAll(invertedValues);

                                // Clean up bitmaps
                                highContrast.recycle();
                                inverted.recycle();

                                // Return combined results
                                List<String> result = new ArrayList<>(allValues);
                                sortByValue(result);
                                callback.onSuccess(result);
                            })
                            .addOnFailureListener(e -> {
                                highContrast.recycle();
                                inverted.recycle();
                                // Return what we have so far
                                List<String> result = new ArrayList<>(allValues);
                                sortByValue(result);
                                callback.onSuccess(result);
                            });
                })
                .addOnFailureListener(e -> {
                    highContrast.recycle();
                    callback.onSuccess(new ArrayList<>(allValues));
                });
    }

    /**
     * Detect if the OCR results suggest this is a digital/smart meter display
     */
    private boolean isLikelyDigitalDisplay(Text text) {
        String fullText = text.getText().toLowerCase();

        // Look for indicators of smart meter displays
        if (fullText.contains("kwh") || fullText.contains("kw h") ||
            fullText.contains("imp") || fullText.contains("exp") ||
            fullText.contains("total") || fullText.contains("rate")) {
            return true;
        }

        // Check for 7-segment display artifacts (common misreads)
        for (Text.TextBlock block : text.getTextBlocks()) {
            String blockText = block.getText();
            // If we see letters commonly confused with 7-segment digits
            if (blockText.matches(".*[OoBbDdIilLSsZzGgqT].*\\d.*") ||
                blockText.matches(".*\\d.*[OoBbDdIilLSsZzGgqT].*")) {
                return true;
            }
        }

        return false;
    }

    /**
     * Enhance image contrast for better LCD display reading
     */
    private Bitmap enhanceContrast(Bitmap original, float contrastFactor) {
        Bitmap result = Bitmap.createBitmap(original.getWidth(), original.getHeight(), original.getConfig());
        Canvas canvas = new Canvas(result);

        Paint paint = new Paint();
        ColorMatrix colorMatrix = new ColorMatrix();

        // Increase contrast
        float scale = contrastFactor;
        float translate = (-.5f * scale + .5f) * 255f;
        colorMatrix.set(new float[] {
                scale, 0, 0, 0, translate,
                0, scale, 0, 0, translate,
                0, 0, scale, 0, translate,
                0, 0, 0, 1, 0
        });

        paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
        canvas.drawBitmap(original, 0, 0, paint);

        return result;
    }

    /**
     * Invert image colors for dark displays with light text
     */
    private Bitmap invertColors(Bitmap original) {
        Bitmap result = Bitmap.createBitmap(original.getWidth(), original.getHeight(), original.getConfig());
        Canvas canvas = new Canvas(result);

        Paint paint = new Paint();
        ColorMatrix colorMatrix = new ColorMatrix(new float[] {
                -1, 0, 0, 0, 255,
                0, -1, 0, 0, 255,
                0, 0, -1, 0, 255,
                0, 0, 0, 1, 0
        });

        paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
        canvas.drawBitmap(original, 0, 0, paint);

        return result;
    }

    private List<String> extractMeterReadings(Text text, boolean isSmartMeter) {
        Set<String> uniqueValues = new HashSet<>();

        // Process each text block
        for (Text.TextBlock block : text.getTextBlocks()) {
            String blockText = block.getText();

            // For smart meters, try 7-segment correction first
            if (isSmartMeter) {
                String correctedText = correct7SegmentText(blockText);
                extractNumbersFromText(correctedText, uniqueValues, true);

                // Also try smart meter specific pattern
                Matcher smartMatcher = SMART_METER_PATTERN.matcher(correctedText);
                while (smartMatcher.find()) {
                    String match = smartMatcher.group(1);
                    if (match != null) {
                        addValidReading(match, uniqueValues, true);
                    }
                }
            }

            // Standard extraction
            extractNumbersFromText(blockText, uniqueValues, isSmartMeter);
        }

        // Sort by value (larger numbers first)
        List<String> result = new ArrayList<>(uniqueValues);
        sortByValue(result);

        // Limit to top 10 results
        if (result.size() > 10) {
            result = result.subList(0, 10);
        }

        return result;
    }

    private void extractNumbersFromText(String text, Set<String> uniqueValues, boolean allowDecimals) {
        Matcher matcher = NUMBER_PATTERN.matcher(text);
        while (matcher.find()) {
            String match = matcher.group();
            addValidReading(match, uniqueValues, allowDecimals);
        }
    }

    private void addValidReading(String match, Set<String> uniqueValues, boolean allowDecimals) {
        try {
            // Normalize the number (remove commas, handle European decimals)
            String normalized = normalizeNumber(match);
            double value = Double.parseDouble(normalized);

            // Filter out small numbers that are unlikely to be meter readings
            if (value >= MIN_METER_READING) {
                if (allowDecimals && normalized.contains(".")) {
                    // Keep decimal precision for smart meters
                    uniqueValues.add(String.format("%.2f", value));
                } else {
                    uniqueValues.add(String.format("%.0f", value));
                }
            }
        } catch (NumberFormatException e) {
            // Skip invalid numbers
        }
    }

    /**
     * Correct common 7-segment display OCR misreads
     */
    private String correct7SegmentText(String text) {
        StringBuilder corrected = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (SEVEN_SEGMENT_CORRECTIONS.containsKey(c)) {
                corrected.append(SEVEN_SEGMENT_CORRECTIONS.get(c));
            } else {
                corrected.append(c);
            }
        }
        return corrected.toString();
    }

    private void sortByValue(List<String> values) {
        Collections.sort(values, (a, b) -> {
            try {
                double valA = Double.parseDouble(a);
                double valB = Double.parseDouble(b);
                return Double.compare(valB, valA);
            } catch (NumberFormatException e) {
                return 0;
            }
        });
    }

    private String normalizeNumber(String number) {
        // Remove spaces
        String normalized = number.replaceAll("\\s", "");

        // Handle European format (1.234,56) vs US format (1,234.56)
        // Count occurrences of . and ,
        int dotCount = normalized.length() - normalized.replace(".", "").length();
        int commaCount = normalized.length() - normalized.replace(",", "").length();

        if (dotCount == 1 && commaCount == 0) {
            // Already in correct format or single decimal
            // Check if dot is used as thousands separator (e.g., 1.234)
            int dotIndex = normalized.indexOf('.');
            if (normalized.length() - dotIndex - 1 == 3) {
                // Likely thousands separator, remove it
                normalized = normalized.replace(".", "");
            }
        } else if (commaCount == 1 && dotCount == 0) {
            // Comma as decimal separator (European format)
            normalized = normalized.replace(",", ".");
        } else if (commaCount > 0 && dotCount == 0) {
            // Multiple commas = thousands separators
            normalized = normalized.replace(",", "");
        } else if (dotCount > 0 && commaCount == 0) {
            // Multiple dots = thousands separators
            normalized = normalized.replace(".", "");
        } else if (dotCount == 1 && commaCount >= 1) {
            // US format: 1,234.56
            normalized = normalized.replace(",", "");
        } else if (commaCount == 1 && dotCount >= 1) {
            // European format: 1.234,56
            normalized = normalized.replace(".", "").replace(",", ".");
        }

        return normalized;
    }

    public void close() {
        recognizer.close();
    }
}
