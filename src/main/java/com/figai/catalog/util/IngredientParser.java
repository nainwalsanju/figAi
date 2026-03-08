package com.figai.catalog.util;

import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * Stateless utility class that parses raw ingredient text strings into
 * structured domain values.
 *
 * <p>
 * All methods are pure (no side effects) and thread-safe, making them
 * trivially testable and reusable without any Spring context.
 */
@Slf4j
public final class IngredientParser {

    private IngredientParser() {
        // utility class — no instantiation
    }

    // -----------------------------------------------------------------------
    // Result records
    // -----------------------------------------------------------------------

    /**
     * Parsed result of a raw pricing string (e.g. "$42.50/kg, MOQ 25 kg").
     */
    public record PricingResult(BigDecimal pricePerKg, Integer moqKg) {
        public static PricingResult empty() {
            return new PricingResult(null, null);
        }
    }

    /**
     * Parsed result of a raw technical string
     * (e.g. "Aw 0.22, Moisture 3.5%, Shelf life 24 mo").
     */
    public record TechnicalResult(BigDecimal waterActivity, BigDecimal moisturePct, Integer shelfLifeMonths) {
        public static TechnicalResult empty() {
            return new TechnicalResult(null, null, null);
        }
    }

    // -----------------------------------------------------------------------
    // Pricing
    // -----------------------------------------------------------------------

    /**
     * Parses a raw pricing string into a {@link PricingResult}.
     *
     * <p>
     * Supported formats:
     * <ul>
     * <li>"$42.50/kg, MOQ 25 kg"</li>
     * <li>"$55/kg MOQ: 10kg"</li>
     * </ul>
     *
     * @param raw raw pricing string (may be null or blank)
     * @return parsed result; fields are {@code null} when not parseable
     */
    public static PricingResult parsePricing(String raw) {
        if (!StringUtils.hasText(raw)) {
            return PricingResult.empty();
        }
        try {
            String p = raw.toLowerCase().replace(" ", "");
            BigDecimal pricePerKg = null;
            Integer moqKg = null;

            // --- price per kg ---
            if (p.contains("$")) {
                int start = p.indexOf('$') + 1;
                int end = p.indexOf("/kg", start);
                if (end == -1)
                    end = p.indexOf(',', start);
                if (end == -1)
                    end = p.length();

                String priceStr = p.substring(start, end).replaceAll("[^0-9.]", "");
                if (!priceStr.isBlank()) {
                    pricePerKg = new BigDecimal(priceStr);
                }
            }

            // --- minimum order quantity ---
            if (p.contains("moq")) {
                int start = p.indexOf("moq") + 3;
                // skip non-digit separators like ':', whitespace
                while (start < p.length() && !Character.isDigit(p.charAt(start))) {
                    start++;
                }
                int end = start;
                while (end < p.length() && Character.isDigit(p.charAt(end))) {
                    end++;
                }
                if (start < end) {
                    moqKg = Integer.parseInt(p.substring(start, end));
                }
            }

            return new PricingResult(pricePerKg, moqKg);

        } catch (Exception e) {
            log.warn("Failed to parse pricing string '{}': {}", raw, e.getMessage());
            return PricingResult.empty();
        }
    }

    // -----------------------------------------------------------------------
    // Technical
    // -----------------------------------------------------------------------

    /**
     * Parses a raw technical specification string into a {@link TechnicalResult}.
     *
     * <p>
     * Supported formats:
     * <ul>
     * <li>"Aw 0.22, Moisture 3.5%, Shelf life 24 mo"</li>
     * <li>"Moisture 5% | Aw 0.30; Shelf life 12 mo"</li>
     * </ul>
     *
     * @param raw raw technical string (may be null or blank)
     * @return parsed result; fields are {@code null} when not parseable
     */
    public static TechnicalResult parseTechnical(String raw) {
        if (!StringUtils.hasText(raw)) {
            return TechnicalResult.empty();
        }
        try {
            String tech = raw.toLowerCase();
            String[] tokens = tech.split("[,|;]");

            BigDecimal waterActivity = null;
            BigDecimal moisturePct = null;
            Integer shelfLifeMonths = null;

            for (String token : tokens) {
                String t = token.trim();
                if (t.startsWith("aw")) {
                    String val = t.substring(2).replaceAll("[^0-9.]", "");
                    if (!val.isBlank())
                        waterActivity = new BigDecimal(val);

                } else if (t.contains("moisture")) {
                    String val = t.replaceAll("[^0-9.]", "");
                    if (!val.isBlank())
                        moisturePct = new BigDecimal(val);

                } else if (t.contains("shelf life")) {
                    String val = t.replaceAll("[^0-9]", "");
                    if (!val.isBlank())
                        shelfLifeMonths = Integer.parseInt(val);
                }
            }

            return new TechnicalResult(waterActivity, moisturePct, shelfLifeMonths);

        } catch (Exception e) {
            log.warn("Failed to parse technical string '{}': {}", raw, e.getMessage());
            return TechnicalResult.empty();
        }
    }

    // -----------------------------------------------------------------------
    // Certifications
    // -----------------------------------------------------------------------

    /**
     * Normalizes a raw certifications string into a clean comma-separated list.
     *
     * <p>
     * Supported delimiters: {@code |}, {@code ;}, {@code ,}
     *
     * @param raw raw certifications string (may be null or blank)
     * @return comma-separated certifications, or {@code null} if input is blank
     */
    public static String parseCertifications(String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        return Arrays.stream(raw.split("[|;,]"))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(","));
    }
}
