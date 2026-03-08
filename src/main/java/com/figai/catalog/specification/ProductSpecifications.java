package com.figai.catalog.specification;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Order;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Sort;
import org.springframework.util.StringUtils;

import com.figai.catalog.entity.Product;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ProductSpecifications {

    private static final Set<String> SEARCH_STOP_WORDS = Set.of(
            "a", "an", "and", "are", "as", "at", "be", "best", "by", "can",
            "deep", "do", "find", "for", "from", "get", "give", "good",
            "great", "has", "have", "healthy", "i", "in", "is", "it",
            "just", "like", "looking", "me", "most", "my", "natural",
            "need", "of", "on", "only", "or", "please", "pure",
            "really", "show", "some", "something", "that", "the",
            "their", "them", "to", "very", "want", "what", "which",
            "with", "would");

    private static String escapeSqlWildcards(String value) {
        if (value == null)
            return null;
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String normalize(String value) {
        if (value == null)
            return null;
        return value.trim().toLowerCase(Locale.ROOT);
    }

    private static List<String> tokenizeSearchQuery(String value) {
        if (!StringUtils.hasText(value)) {
            return List.of();
        }

        return Arrays.stream(normalize(value).split("\\s+"))
                .map(token -> token.replaceAll("^[^\\p{Alnum}]+|[^\\p{Alnum}]+$", ""))
                .filter(StringUtils::hasText)
                .filter(token -> !SEARCH_STOP_WORDS.contains(token))
                .toList();
    }

    private static Predicate matchesAnySearchField(jakarta.persistence.criteria.Root<Product> root,
            jakarta.persistence.criteria.CriteriaBuilder cb, String searchPattern) {
        return cb.or(
                cb.like(normalizedField(root, cb, "itemId"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "listing"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "category"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "form"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "process"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "certifications"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "sourcing"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "suggestedUse"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "notes"), searchPattern, '\\'),
                cb.like(normalizedField(root, cb, "details"), searchPattern, '\\'));
    }

    private static Expression<String> normalizedField(jakarta.persistence.criteria.Root<Product> root,
            jakarta.persistence.criteria.CriteriaBuilder cb, String fieldName) {
        return cb.lower(root.get(fieldName));
    }

    private static Expression<Integer> weightedPredicate(jakarta.persistence.criteria.CriteriaBuilder cb,
            Predicate predicate, int weight) {
        return cb.<Integer>selectCase()
                .when(predicate, weight)
                .otherwise(0);
    }

    public static Specification<Product> hasCategory(String category) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(category))
                return null;
            return cb.equal(cb.lower(root.get("category")), normalize(category));
        };
    }

    public static Specification<Product> hasForm(String form) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(form))
                return null;
            return cb.like(cb.lower(root.get("form")), "%" + escapeSqlWildcards(form).toLowerCase() + "%", '\\');
        };
    }

    public static Specification<Product> hasCertification(String certification) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(certification))
                return null;
            // Since certifications is a comma-separated string, we use LIKE
            return cb.like(cb.lower(root.get("certifications")),
                    "%" + escapeSqlWildcards(certification).toLowerCase() + "%", '\\');
        };
    }

    public static Specification<Product> hasProcess(String process) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(process))
                return null;
            return cb.like(cb.lower(root.get("process")), "%" + escapeSqlWildcards(process).toLowerCase() + "%", '\\');
        };
    }

    public static Specification<Product> hasSourcing(String sourcing) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(sourcing))
                return null;
            return cb.like(cb.lower(root.get("sourcing")), "%" + escapeSqlWildcards(sourcing).toLowerCase() + "%",
                    '\\');
        };
    }

    public static Specification<Product> hasMaxPrice(java.math.BigDecimal maxPrice) {
        return (root, query, cb) -> {
            if (maxPrice == null)
                return null;
            return cb.lessThanOrEqualTo(root.get("pricePerKg"), maxPrice);
        };
    }

    public static Specification<Product> hasMaxMoq(Integer maxMoq) {
        return (root, query, cb) -> {
            if (maxMoq == null)
                return null;
            return cb.lessThanOrEqualTo(root.get("moqKg"), maxMoq);
        };
    }

    public static Specification<Product> searchMatch(String q) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(q))
                return null;

            String normalizedQuery = normalize(q);
            String phraseSearch = "%" + escapeSqlWildcards(normalizedQuery) + "%";
            Predicate exactPhraseMatch = matchesAnySearchField(root, cb, phraseSearch);

            List<String> tokens = tokenizeSearchQuery(q);
            if (tokens.isEmpty()) {
                return exactPhraseMatch;
            }

            Predicate[] tokenPredicates = tokens.stream()
                    .map(token -> matchesAnySearchField(root, cb, "%" + escapeSqlWildcards(token) + "%"))
                    .toArray(Predicate[]::new);

            if (tokenPredicates.length == 1) {
                return tokenPredicates[0];
            }

            // Use AND for short queries (<=3 tokens) for precision,
            // OR for longer conversational queries to maximize recall
            Predicate tokenPredicate = tokenPredicates.length <= 3
                    ? cb.and(tokenPredicates)
                    : cb.or(tokenPredicates);

            return cb.or(exactPhraseMatch, tokenPredicate);
        };
    }

    public static Specification<Product> orderByRelevance(String q, Sort.Direction direction) {
        return (root, query, cb) -> {
            if (!StringUtils.hasText(q) || query == null) {
                return null;
            }

            Class<?> resultType = query.getResultType();
            if (Long.class.equals(resultType) || long.class.equals(resultType)) {
                return null;
            }

            String normalizedQuery = normalize(q);
            String escapedQuery = escapeSqlWildcards(normalizedQuery);
            String phrasePattern = "%" + escapedQuery + "%";
            List<String> tokens = tokenizeSearchQuery(q);

            Expression<String> itemId = normalizedField(root, cb, "itemId");
            Expression<String> listing = normalizedField(root, cb, "listing");
            Expression<String> category = normalizedField(root, cb, "category");

            Expression<Integer> relevance = cb.literal(0);
            relevance = cb.sum(relevance, weightedPredicate(cb, cb.equal(itemId, normalizedQuery), 120));
            relevance = cb.sum(relevance, weightedPredicate(cb, cb.equal(listing, normalizedQuery), 100));
            relevance = cb.sum(relevance, weightedPredicate(cb, cb.like(listing, escapedQuery + "%", '\\'), 80));
            relevance = cb.sum(relevance, weightedPredicate(cb, cb.equal(category, normalizedQuery), 60));
            relevance = cb.sum(relevance, weightedPredicate(cb, matchesAnySearchField(root, cb, phrasePattern), 45));

            if (!tokens.isEmpty()) {
                Predicate[] tokenPredicates = tokens.stream()
                        .map(token -> matchesAnySearchField(root, cb, "%" + escapeSqlWildcards(token) + "%"))
                        .toArray(Predicate[]::new);

                for (Predicate tokenPredicate : tokenPredicates) {
                    relevance = cb.sum(relevance, weightedPredicate(cb, tokenPredicate, 12));
                }

                if (tokenPredicates.length > 1) {
                    relevance = cb.sum(relevance, weightedPredicate(cb, cb.and(tokenPredicates), 25));
                }
            }

            List<Order> orders = new ArrayList<>();
            orders.add(direction == Sort.Direction.ASC ? cb.asc(relevance) : cb.desc(relevance));
            orders.add(cb.asc(listing));
            orders.add(cb.asc(itemId));
            query.orderBy(orders);
            return null;
        };
    }
}
