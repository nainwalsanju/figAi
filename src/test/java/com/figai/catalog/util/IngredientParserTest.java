package com.figai.catalog.util;

import com.figai.catalog.util.IngredientParser.PricingResult;
import com.figai.catalog.util.IngredientParser.TechnicalResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pure unit tests for {@link IngredientParser}.
 * No Spring context, no database, no network — runs in milliseconds.
 */
class IngredientParserTest {

    // ======================================================================
    // parsePricing
    // ======================================================================

    @Nested
    @DisplayName("parsePricing()")
    class ParsePricingTests {

        @Test
        @DisplayName("Should parse full pricing string with $ and MOQ")
        void shouldParseFullPricingString() {
            PricingResult result = IngredientParser.parsePricing("$42.50/kg, MOQ 25 kg");

            assertThat(result.pricePerKg()).isNotNull();
            assertThat(result.pricePerKg().doubleValue()).isEqualTo(42.50);
            assertThat(result.moqKg()).isEqualTo(25);
        }

        @Test
        @DisplayName("Should handle MOQ with colon separator")
        void shouldHandleMoqWithColon() {
            PricingResult result = IngredientParser.parsePricing("$55.00/kg, MOQ: 10 kg");

            assertThat(result.pricePerKg().doubleValue()).isEqualTo(55.0);
            assertThat(result.moqKg()).isEqualTo(10);
        }

        @Test
        @DisplayName("Should return empty result for null input")
        void shouldReturnEmptyForNull() {
            PricingResult result = IngredientParser.parsePricing(null);

            assertThat(result.pricePerKg()).isNull();
            assertThat(result.moqKg()).isNull();
        }

        @Test
        @DisplayName("Should return empty result for blank input")
        void shouldReturnEmptyForBlank() {
            PricingResult result = IngredientParser.parsePricing("   ");

            assertThat(result.pricePerKg()).isNull();
            assertThat(result.moqKg()).isNull();
        }

        @Test
        @DisplayName("Should gracefully return nulls for unparseable string")
        void shouldReturnNullsForUnparseableString() {
            PricingResult result = IngredientParser.parsePricing("price on request");

            assertThat(result.pricePerKg()).isNull();
            assertThat(result.moqKg()).isNull();
        }

        @Test
        @DisplayName("Should parse price-only string without MOQ")
        void shouldParsePriceOnlyString() {
            PricingResult result = IngredientParser.parsePricing("$18.00/kg");

            assertThat(result.pricePerKg().doubleValue()).isEqualTo(18.0);
            assertThat(result.moqKg()).isNull();
        }
    }

    // ======================================================================
    // parseTechnical
    // ======================================================================

    @Nested
    @DisplayName("parseTechnical()")
    class ParseTechnicalTests {

        @Test
        @DisplayName("Should parse full technical string")
        void shouldParseFullTechnicalString() {
            TechnicalResult result = IngredientParser.parseTechnical("Aw 0.22, Moisture 3.5%, Shelf life 24 mo");

            assertThat(result.waterActivity()).isNotNull();
            assertThat(result.waterActivity().doubleValue()).isEqualTo(0.22);
            assertThat(result.moisturePct()).isNotNull();
            assertThat(result.moisturePct().doubleValue()).isEqualTo(3.5);
            assertThat(result.shelfLifeMonths()).isEqualTo(24);
        }

        @Test
        @DisplayName("Should handle pipe and semicolon delimiters")
        void shouldHandleAlternativeDelimiters() {
            TechnicalResult result = IngredientParser.parseTechnical("Aw 0.30 | Moisture 5% ; Shelf life 12 mo");

            assertThat(result.waterActivity().doubleValue()).isEqualTo(0.30);
            assertThat(result.moisturePct().doubleValue()).isEqualTo(5.0);
            assertThat(result.shelfLifeMonths()).isEqualTo(12);
        }

        @Test
        @DisplayName("Should return empty result for null input")
        void shouldReturnEmptyForNull() {
            TechnicalResult result = IngredientParser.parseTechnical(null);

            assertThat(result.waterActivity()).isNull();
            assertThat(result.moisturePct()).isNull();
            assertThat(result.shelfLifeMonths()).isNull();
        }

        @Test
        @DisplayName("Should return empty result for blank input")
        void shouldReturnEmptyForBlank() {
            TechnicalResult result = IngredientParser.parseTechnical("  ");

            assertThat(result.waterActivity()).isNull();
            assertThat(result.moisturePct()).isNull();
            assertThat(result.shelfLifeMonths()).isNull();
        }

        @Test
        @DisplayName("Should parse partial technical string — only Aw present")
        void shouldParsePartialTechnicalString() {
            TechnicalResult result = IngredientParser.parseTechnical("Aw 0.18");

            assertThat(result.waterActivity().doubleValue()).isEqualTo(0.18);
            assertThat(result.moisturePct()).isNull();
            assertThat(result.shelfLifeMonths()).isNull();
        }
    }

    // ======================================================================
    // parseCertifications
    // ======================================================================

    @Nested
    @DisplayName("parseCertifications()")
    class ParseCertificationsTests {

        @Test
        @DisplayName("Should normalize pipe-delimited certifications")
        void shouldNormalizePipeDelimited() {
            String result = IngredientParser.parseCertifications("Organic | Non-GMO | Kosher");

            assertThat(result).isEqualTo("Organic,Non-GMO,Kosher");
        }

        @Test
        @DisplayName("Should normalize mixed delimiters")
        void shouldNormalizeMixedDelimiters() {
            String result = IngredientParser.parseCertifications("Organic, Non-GMO; Halal | Kosher");

            assertThat(result).isEqualTo("Organic,Non-GMO,Halal,Kosher");
        }

        @Test
        @DisplayName("Should return null for null input")
        void shouldReturnNullForNull() {
            assertThat(IngredientParser.parseCertifications(null)).isNull();
        }

        @Test
        @DisplayName("Should return null for blank input")
        void shouldReturnNullForBlank() {
            assertThat(IngredientParser.parseCertifications("   ")).isNull();
        }

        @Test
        @DisplayName("Should handle single certification with no delimiter")
        void shouldHandleSingleCertification() {
            String result = IngredientParser.parseCertifications("Organic");

            assertThat(result).isEqualTo("Organic");
        }
    }
}
