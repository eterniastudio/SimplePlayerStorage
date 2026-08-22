package net.axther.simpleplayerstorage.storage;

public record SearchTerm(SearchField field, String operand, CountComparison comparison, long count) {
    public SearchTerm {
        operand = operand == null ? "" : operand;
    }

    public static SearchTerm text(SearchField field, String operand) {
        return new SearchTerm(field, operand, CountComparison.EQUAL, 0);
    }

    public static SearchTerm count(CountComparison comparison, long count) {
        return new SearchTerm(SearchField.COUNT, "", comparison, count);
    }
}
