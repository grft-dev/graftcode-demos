package expense;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 suite for {@link ExpensePolicyEngine}. Every decision branch and boundary is pinned with
 * exact-value or exact-string assertions so the exposed MCP tool behaviour cannot drift silently.
 */
class ExpensePolicyEngineTest {

    @Nested
    @DisplayName("getPolicyLimit")
    class GetPolicyLimit {

        @Test
        void returnsBaseLimitForUsMeals() {
            assertEquals(75.00, ExpensePolicyEngine.getPolicyLimit("US", "MEALS"));
        }

        @Test
        void appliesCountryMultiplierForIndia() {
            assertEquals(30.00, ExpensePolicyEngine.getPolicyLimit("IN", "MEALS"));
        }

        @Test
        void appliesMultiplierForUkSoftware() {
            assertEquals(550.00, ExpensePolicyEngine.getPolicyLimit("UK", "SOFTWARE"));
        }

        @Test
        void appliesDecimalMultiplierForGermany() {
            assertEquals(78.75, ExpensePolicyEngine.getPolicyLimit("DE", "MEALS"));
        }

        @Test
        void appliesDecimalMultiplierForSingapore() {
            assertEquals(172.50, ExpensePolicyEngine.getPolicyLimit("SG", "ENTERTAINMENT"));
        }

        @Test
        void appliesMultiplierForAustraliaTravel() {
            assertEquals(1320.00, ExpensePolicyEngine.getPolicyLimit("AU", "TRAVEL"));
        }

        @Test
        void appliesMultiplierForIndiaLodging() {
            assertEquals(120.00, ExpensePolicyEngine.getPolicyLimit("IN", "LODGING"));
        }

        @Test
        void isCaseInsensitiveAndTrimsWhitespace() {
            assertEquals(75.00, ExpensePolicyEngine.getPolicyLimit("  us ", " meals "));
        }

        @Test
        void acceptsGbAsAnAliasForUk() {
            assertEquals(82.50, ExpensePolicyEngine.getPolicyLimit("GB", "MEALS"));
        }

        @Test
        void rejectsUnknownCountry() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.getPolicyLimit("FR", "MEALS"));
        }

        @Test
        void rejectsUnknownCategory() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.getPolicyLimit("US", "GROCERY"));
        }

        @Test
        void rejectsNullInputs() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.getPolicyLimit(null, "MEALS"));
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.getPolicyLimit("US", null));
        }
    }

    @Nested
    @DisplayName("evaluateExpense")
    class EvaluateExpense {

        @Test
        void approvesExpenseWithinLimit() {
            assertEquals(
                    "APPROVED - 60.00 within MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 60.0, false));
        }

        @Test
        void approvesExpenseExactlyAtLimit() {
            assertEquals(
                    "APPROVED - 75.00 within MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 75.0, false));
        }

        @Test
        void declinesExpenseJustAboveLimitWhenNotPreApproved() {
            assertEquals(
                    "DECLINED - 75.01 exceeds MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 75.01, false));
        }

        @Test
        void roundsSubCentAmountDownBeforeComparing() {
            assertEquals(
                    "APPROVED - 75.00 within MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 75.004, false));
        }

        @Test
        void roundsSubCentAmountUpBeforeComparing() {
            assertEquals(
                    "DECLINED - 75.01 exceeds MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 75.006, false));
        }

        @Test
        void approvesPreApprovedExpenseExactlyAtDoubleLimit() {
            assertEquals(
                    "APPROVED - 150.00 pre-approved above MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 150.0, true));
        }

        @Test
        void declinesPreApprovedExpenseJustAboveDoubleLimit() {
            assertEquals(
                    "DECLINED - 150.01 exceeds MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 150.01, true));
        }

        @Test
        void ignoresPreApprovalWhenBeyondDoubleLimit() {
            assertEquals(
                    "DECLINED - 200.00 exceeds MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 200.0, true));
        }

        @Test
        void isCaseInsensitive() {
            assertEquals(
                    "APPROVED - 60.00 within MEALS limit of 75.00 for US",
                    ExpensePolicyEngine.evaluateExpense("jane", "us", "meals", 60.0, false));
        }

        @Test
        void declinesUnknownCountry() {
            assertEquals(
                    "DECLINED - unsupported country: FR",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "FR", "MEALS", 50.0, false));
        }

        @Test
        void declinesUnknownCategory() {
            assertEquals(
                    "DECLINED - unsupported category: GROCERY",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "GROCERY", 50.0, false));
        }

        @Test
        void declinesZeroAmount() {
            assertEquals(
                    "DECLINED - invalid amount: 0.00",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", 0.0, false));
        }

        @Test
        void declinesNegativeAmount() {
            assertEquals(
                    "DECLINED - invalid amount: -5.00",
                    ExpensePolicyEngine.evaluateExpense("Jane Smith", "US", "MEALS", -5.0, false));
        }

        @Test
        void declinesBlankEmployeeName() {
            assertEquals(
                    "DECLINED - invalid employee name",
                    ExpensePolicyEngine.evaluateExpense("   ", "US", "MEALS", 50.0, false));
        }

        @Test
        void declinesNullEmployeeName() {
            assertEquals(
                    "DECLINED - invalid employee name",
                    ExpensePolicyEngine.evaluateExpense(null, "US", "MEALS", 50.0, false));
        }
    }

    @Nested
    @DisplayName("requiresReceipt")
    class RequiresReceipt {

        @Test
        void requiresReceiptExactlyAtThreshold() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("US", "MEALS", 25.0));
        }

        @Test
        void doesNotRequireReceiptJustBelowThreshold() {
            assertFalse(ExpensePolicyEngine.requiresReceipt("US", "MEALS", 24.99));
        }

        @Test
        void requiresReceiptAboveThreshold() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("US", "SOFTWARE", 30.0));
        }

        @Test
        void alwaysRequiresReceiptForLodging() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("US", "LODGING", 5.0));
        }

        @Test
        void alwaysRequiresReceiptForTravel() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("US", "TRAVEL", 5.0));
        }

        @Test
        void doesNotRequireReceiptForSmallNonLodgingExpense() {
            assertFalse(ExpensePolicyEngine.requiresReceipt("US", "SOFTWARE", 10.0));
        }

        @Test
        void isCaseInsensitive() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("us", "lodging", 5.0));
        }

        @Test
        void acceptsGbAsAnAliasForUk() {
            assertTrue(ExpensePolicyEngine.requiresReceipt("GB", "LODGING", 5.0));
        }

        @Test
        void rejectsUnknownCountry() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.requiresReceipt("FR", "LODGING", 5000.0));
        }

        @Test
        void rejectsUnknownCategory() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.requiresReceipt("US", "GROCERY", 100.0));
        }

        @Test
        void rejectsNonPositiveAmount() {
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.requiresReceipt("US", "MEALS", 0.0));
            assertThrows(IllegalArgumentException.class,
                    () -> ExpensePolicyEngine.requiresReceipt("US", "MEALS", -10.0));
        }
    }
}
