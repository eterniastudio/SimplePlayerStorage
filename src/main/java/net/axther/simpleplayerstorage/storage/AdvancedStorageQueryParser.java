package net.axther.simpleplayerstorage.storage;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Bounded parser shared by server search and client syntax feedback. */
public final class AdvancedStorageQueryParser {
    private static final Pattern COUNT = Pattern.compile("(>=|<=|>|<|=)?([0-9]+)");

    private AdvancedStorageQueryParser() {}

    public static AdvancedStorageQuery parse(String raw, int maximumComplexity) {
        String query = raw == null ? "" : raw.strip().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return new AdvancedStorageQuery(List.of(List.of()), null, null, true, "");
        }
        int limit = Math.clamp(maximumComplexity, 1, 128);
        List<List<SearchTerm>> branches = new ArrayList<>();
        StorageSortMode sort = null;
        Boolean ascending = null;
        int complexity = 0;
        for (String rawBranch : query.split("\\|", -1)) {
            if (rawBranch.isBlank()) {
                return AdvancedStorageQuery.invalid("empty OR branch");
            }
            List<SearchTerm> terms = new ArrayList<>();
            for (String token : rawBranch.strip().split("\\s+")) {
                if (token.startsWith("sort:")) {
                    sort = parseSort(token.substring(5));
                    if (sort == null) {
                        return AdvancedStorageQuery.invalid("invalid sort mode");
                    }
                    continue;
                }
                if (token.startsWith("order:")) {
                    String value = token.substring(6);
                    if (!value.equals("asc") && !value.equals("desc")) {
                        return AdvancedStorageQuery.invalid("invalid order");
                    }
                    ascending = value.equals("asc");
                    continue;
                }
                SearchTerm term = parseTerm(token);
                if (term == null) {
                    return AdvancedStorageQuery.invalid("invalid search term: " + token);
                }
                terms.add(term);
                if (++complexity > limit) {
                    return AdvancedStorageQuery.invalid("query complexity exceeds " + limit);
                }
            }
            branches.add(List.copyOf(terms));
        }
        return new AdvancedStorageQuery(branches, sort, ascending, true, "");
    }

    private static SearchTerm parseTerm(String token) {
        if (token.startsWith("@")) {
            return nonEmpty(SearchField.NAMESPACE, token.substring(1));
        }
        if (token.startsWith("#")) {
            return nonEmpty(SearchField.TOOLTIP, token.substring(1));
        }
        if (token.startsWith("$")) {
            return nonEmpty(SearchField.TAG, token.substring(1));
        }
        if (token.startsWith("id:")) {
            return nonEmpty(SearchField.IDENTIFIER, token.substring(3));
        }
        if (token.startsWith("mod:")) {
            return nonEmpty(SearchField.NAMESPACE, token.substring(4));
        }
        if (token.startsWith("tag:")) {
            return nonEmpty(SearchField.TAG, token.substring(4));
        }
        if (token.startsWith("count:")) {
            Matcher matcher = COUNT.matcher(token.substring(6));
            if (!matcher.matches()) {
                return null;
            }
            try {
                CountComparison comparison = switch (matcher.group(1) == null ? "=" : matcher.group(1)) {
                    case ">" -> CountComparison.GREATER;
                    case ">=" -> CountComparison.GREATER_OR_EQUAL;
                    case "<" -> CountComparison.LESS;
                    case "<=" -> CountComparison.LESS_OR_EQUAL;
                    default -> CountComparison.EQUAL;
                };
                return SearchTerm.count(comparison, Long.parseLong(matcher.group(2)));
            } catch (NumberFormatException exception) {
                return null;
            }
        }
        if (token.startsWith("is:")) {
            SearchField field = switch (token.substring(3)) {
                case "favorite" -> SearchField.FAVORITE;
                case "damageable" -> SearchField.DAMAGEABLE;
                case "enchanted" -> SearchField.ENCHANTED;
                case "food" -> SearchField.FOOD;
                case "block" -> SearchField.BLOCK;
                case "container" -> SearchField.CONTAINER;
                case "recent" -> SearchField.RECENT;
                default -> null;
            };
            return field == null ? null : SearchTerm.text(field, "true");
        }
        if (token.startsWith("has:")) {
            SearchField field = switch (token.substring(4)) {
                case "custom_name" -> SearchField.CUSTOM_NAME;
                case "custom_data" -> SearchField.CUSTOM_DATA;
                default -> null;
            };
            return field == null ? null : SearchTerm.text(field, "true");
        }
        return token.contains(":") ? null : nonEmpty(SearchField.GENERAL, token);
    }

    private static SearchTerm nonEmpty(SearchField field, String value) {
        return value.isEmpty() ? null : SearchTerm.text(field, value);
    }

    private static StorageSortMode parseSort(String value) {
        return switch (value) {
            case "name" -> StorageSortMode.NAME;
            case "count" -> StorageSortMode.QUANTITY;
            case "mod" -> StorageSortMode.NAMESPACE;
            case "recent" -> StorageSortMode.RECENT;
            default -> null;
        };
    }
}
