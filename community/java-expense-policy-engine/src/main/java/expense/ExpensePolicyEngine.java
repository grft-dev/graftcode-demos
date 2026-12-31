package expense;

import java.util.Locale;

/**
 * Expense Policy Engine.
 *
 * <p>A plain Java class - no annotations, no frameworks, no MCP interfaces. Once hosted through
 * Graftcode Gateway, every {@code public static} method below becomes a callable MCP tool, and
 * every {@code private static} helper stays hidden from the tool surface. As a result this class
 * exposes exactly three tools: {@code getPolicyLimit}, {@code evaluateExpense} and
 * {@code requiresReceipt}.</p>
 *
 * <p>Policy model (all monetary values are USD):</p>
 * <ul>
 *   <li>Each category has a base per-expense limit.</li>
 *   <li>Each country applies a multiplier to that base limit.</li>
 *   <li>A pre-approved expense may exceed the standard limit by up to 2x.</li>
 *   <li>Receipts are mandatory above a fixed threshold, and always for LODGING and TRAVEL.</li>
 * </ul>
 */
public final class ExpensePolicyEngine {

    private ExpensePolicyEngine() {
    }

    /** Fixed receipt threshold in USD; expenses at or above it require a receipt. */
    private static final double RECEIPT_THRESHOLD = 25.0;

    /** A pre-approved expense may go up to this multiple of the standard limit. */
    private static final double PRE_APPROVED_MULTIPLIER = 2.0;

    // ------------------------------------------------------------------
    // Public API - exactly three MCP tools
    // ------------------------------------------------------------------

    /**
     * Returns the per-expense limit (USD) for a country/category pair.
     *
     * @param country  one of US, UK/GB, DE, IN, SG, AU (case-insensitive)
     * @param category one of MEALS, LODGING, TRAVEL, SOFTWARE, ENTERTAINMENT, OFFICE (case-insensitive)
     * @return the rounded limit in USD
     * @throws IllegalArgumentException when the country or category is not recognised, so an
     *         unknown input is never mistaken for a real limit
     */
    public static double getPolicyLimit(String country, String category) {
        String ctry = normalize(country);
        String cat = normalize(category);
        if (!isKnownCountry(ctry)) {
            throw new IllegalArgumentException("unknown country: " + country);
        }
        if (!isKnownCategory(cat)) {
            throw new IllegalArgumentException("unknown category: " + category);
        }
        return round(baseLimit(cat) * countryMultiplier(ctry));
    }

    /**
     * Evaluates an expense against policy and returns an approve/decline decision.
     *
     * @param employeeName the employee the expense belongs to
     * @param country      one of US, UK/GB, DE, IN, SG, AU (case-insensitive)
     * @param category     one of MEALS, LODGING, TRAVEL, SOFTWARE, ENTERTAINMENT, OFFICE (case-insensitive)
     * @param amount       the expense amount in USD; rounded to cents before it is compared
     * @param preApproved  whether the expense was pre-approved by a manager
     * @return a decision string starting with {@code APPROVED - } or {@code DECLINED - }
     */
    public static String evaluateExpense(String employeeName, String country, String category,
                                         double amount, boolean preApproved) {
        String name = normalize(employeeName);
        String ctry = normalize(country);
        String cat = normalize(category);

        if (name.isEmpty()) {
            return "DECLINED - invalid employee name";
        }
        if (!isKnownCountry(ctry)) {
            return "DECLINED - unsupported country: " + country;
        }
        if (!isKnownCategory(cat)) {
            return "DECLINED - unsupported category: " + category;
        }
        double amt = round(amount);
        if (amt <= 0.0) {
            return "DECLINED - invalid amount: " + money(amt);
        }

        double limit = getPolicyLimit(ctry, cat);
        if (amt <= limit) {
            return "APPROVED - " + money(amt) + " within " + cat
                    + " limit of " + money(limit) + " for " + ctry;
        }
        if (preApproved && amt <= limit * PRE_APPROVED_MULTIPLIER) {
            return "APPROVED - " + money(amt) + " pre-approved above " + cat
                    + " limit of " + money(limit) + " for " + ctry;
        }
        return "DECLINED - " + money(amt) + " exceeds " + cat
                + " limit of " + money(limit) + " for " + ctry;
    }

    /**
     * Reports whether a receipt is mandatory for an expense.
     *
     * @param country  one of US, UK/GB, DE, IN, SG, AU (case-insensitive)
     * @param category one of MEALS, LODGING, TRAVEL, SOFTWARE, ENTERTAINMENT, OFFICE (case-insensitive)
     * @param amount   the expense amount in USD
     * @return {@code true} when a receipt is required, otherwise {@code false}
     * @throws IllegalArgumentException when the country or category is not recognised, or the amount
     *         is not positive, so an unsupported query is never read as "no receipt needed"
     */
    public static boolean requiresReceipt(String country, String category, double amount) {
        String ctry = normalize(country);
        String cat = normalize(category);
        if (!isKnownCountry(ctry)) {
            throw new IllegalArgumentException("unknown country: " + country);
        }
        if (!isKnownCategory(cat)) {
            throw new IllegalArgumentException("unknown category: " + category);
        }
        if (amount <= 0.0) {
            throw new IllegalArgumentException("invalid amount: " + money(amount));
        }
        if (cat.equals("LODGING") || cat.equals("TRAVEL")) {
            return true;
        }
        return amount >= RECEIPT_THRESHOLD;
    }

    // ------------------------------------------------------------------
    // Private helpers - hidden from the RPC/MCP surface
    // ------------------------------------------------------------------

    private static double baseLimit(String category) {
        return switch (category) {
            case "MEALS" -> 75.0;
            case "LODGING" -> 300.0;
            case "TRAVEL" -> 1200.0;
            case "SOFTWARE" -> 500.0;
            case "ENTERTAINMENT" -> 150.0;
            case "OFFICE" -> 250.0;
            default -> 0.0;
        };
    }

    private static double countryMultiplier(String country) {
        return switch (country) {
            case "US" -> 1.00;
            case "UK", "GB" -> 1.10;
            case "DE" -> 1.05;
            case "IN" -> 0.40;
            case "SG" -> 1.15;
            case "AU" -> 1.10;
            default -> 0.0;
        };
    }

    private static boolean isKnownCountry(String country) {
        return countryMultiplier(normalize(country)) > 0.0;
    }

    private static boolean isKnownCategory(String category) {
        return baseLimit(normalize(category)) > 0.0;
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String money(double amount) {
        return String.format(Locale.US, "%.2f", amount);
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
