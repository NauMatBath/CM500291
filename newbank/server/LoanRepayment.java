package newbank.server;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides the business logic for managing loan repayments
 * within the NewBank banking system.
 *
 * Responsibilities include:
 * - Calculating total loan repayments, including interest.
 * - Registering loans and tracking outstanding balances.
 * - Validating partial and full loan repayments.
 * - Calculating revised borrower and lender account balances.
 * - Safely updating outstanding loan balances.
 * - Generating repayment notification messages.
 */
public class LoanRepayment {

    // Stores each loan ID against its outstanding balance.
    // ConcurrentHashMap supports safe access by multiple threads.
    // Static storage allows the balances to be shared across
    // all instances of this class.
    private static final Map<String, BigDecimal>
            outstandingBalances = new ConcurrentHashMap<>();

    /**
     * Calculates the total amount repayable on a loan,
     * including a one-off percentage interest charge.
     *
     * @param loanAmount the original amount borrowed
     * @param interestRate the interest rate as a percentage
     * @return the total amount repayable to two decimal places
     */
    public static BigDecimal calculateTotalRepayable(
            BigDecimal loanAmount,
            BigDecimal interestRate) {

        // Validate that the loan amount is positive and
        // does not contain fractional pennies.
        // The interest rate must be non-negative.
        if (loanAmount == null
                || loanAmount.signum() <= 0
                || loanAmount.stripTrailingZeros().scale() > 2
                || interestRate == null
                || interestRate.signum() < 0) {

            throw new IllegalArgumentException(
                    "Invalid loan amount or interest rate.");
        }

        // Calculate interest by multiplying the loan amount
        // by the interest rate and dividing by 100.
        BigDecimal interest =
                loanAmount.multiply(interestRate)
                          .movePointLeft(2);

        // Add interest to the original loan amount and
        // round the result to two decimal places.
        return loanAmount.add(interest)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Registers a new loan and stores its initial
     * outstanding balance.
     *
     * @param loanId the unique identifier of the loan
     * @param totalRepayable the total amount owed
     */
    public static void registerLoan(
            String loanId,
            BigDecimal totalRepayable) {

        // Validate the loan ID and total repayable amount.
        if (loanId == null
                || loanId.isBlank()
                || totalRepayable == null
                || totalRepayable.signum() <= 0
                || totalRepayable.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid loan registration data.");
        }

        // Register the loan only if the loan ID does not
        // already exist in the map.
        // putIfAbsent performs this operation atomically.
        BigDecimal existingBalance =
                outstandingBalances.putIfAbsent(
                        loanId,
                        totalRepayable.setScale(2));

        // Prevent an existing loan from being overwritten.
        if (existingBalance != null) {

            throw new IllegalStateException(
                    "Loan has already been registered.");
        }
    }

    /**
     * Checks whether a loan has already been registered.
     *
     * @param loanId the unique identifier of the loan
     * @return true if the loan exists, otherwise false
     */
    public static boolean isRegistered(String loanId) {

        // Ensure that a valid loan ID has been supplied.
        if (loanId == null || loanId.isBlank()) {

            throw new IllegalArgumentException(
                    "Invalid loan ID.");
        }

        // Check whether the map contains the loan ID.
        return outstandingBalances.containsKey(loanId);
    }

    /**
     * Retrieves the current outstanding balance of a loan.
     *
     * @param loanId the unique identifier of the loan
     * @return the current outstanding loan balance
     */
    public static BigDecimal getOutstandingBalance(
            String loanId) {

        // Validate the supplied loan ID.
        if (loanId == null || loanId.isBlank()) {

            throw new IllegalArgumentException(
                    "Invalid loan ID.");
        }

        // Retrieve the outstanding balance from the map.
        BigDecimal outstandingBalance =
                outstandingBalances.get(loanId);

        // Reject requests for loans that do not exist.
        if (outstandingBalance == null) {

            throw new IllegalStateException(
                    "Loan has not been registered.");
        }

        return outstandingBalance;
    }

    /**
     * Validates a proposed repayment and calculates the
     * remaining outstanding loan balance.
     *
     * Supports both partial and full loan repayments.
     * This method performs calculations only and does not
     * modify any stored loan or account balances.
     *
     * @param outstandingBalance the current amount owed
     * @param repaymentAmount the amount being repaid
     * @param availableFunds the borrower's available funds
     * @return the remaining outstanding loan balance
     */
    public static BigDecimal repayLoan(
            BigDecimal outstandingBalance,
            BigDecimal repaymentAmount,
            BigDecimal availableFunds) {

        // Ensure the outstanding balance is valid,
        // non-negative and representable in pounds and pennies.
        if (outstandingBalance == null
                || outstandingBalance.signum() < 0
                || outstandingBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid outstanding balance.");
        }

        // Prevent further repayments on a settled loan.
        if (outstandingBalance.signum() == 0) {

            throw new IllegalArgumentException(
                    "Loan has already been fully repaid.");
        }

        // Ensure the repayment amount is positive and
        // does not contain fractional pennies.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Validate the borrower's available funds.
        if (availableFunds == null
                || availableFunds.signum() < 0
                || availableFunds.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid available funds.");
        }

        // Prevent the borrower from repaying more than
        // the outstanding loan balance.
        if (repaymentAmount.compareTo(outstandingBalance) > 0) {

            throw new IllegalArgumentException(
                    "Repayment exceeds outstanding balance.");
        }

        // Ensure the borrower has sufficient funds
        // to complete the repayment.
        if (repaymentAmount.compareTo(availableFunds) > 0) {

            throw new IllegalArgumentException(
                    "Insufficient funds to make repayment.");
        }

        // Calculate the remaining loan balance by
        // subtracting the repayment from the amount owed.
        BigDecimal remainingBalance =
                outstandingBalance.subtract(repaymentAmount);

        // Return the remaining balance to two decimal places.
        return remainingBalance.setScale(2);
    }

    /**
     * Calculates the remaining balance of a registered loan
     * following a proposed repayment.
     *
     * The stored balance is not updated by this method.
     * updateOutstandingBalance() must be called separately
     * to commit the revised loan balance.
     *
     * @param loanId the unique identifier of the loan
     * @param repaymentAmount the amount being repaid
     * @param availableFunds the borrower's available funds
     * @return the calculated remaining loan balance
     */
    public static BigDecimal repayRegisteredLoan(
            String loanId,
            BigDecimal repaymentAmount,
            BigDecimal availableFunds) {

        // Retrieve the current outstanding loan balance.
        BigDecimal outstandingBalance =
                getOutstandingBalance(loanId);

        // Reuse the existing repayment validation
        // and calculation logic.
        return repayLoan(
                outstandingBalance,
                repaymentAmount,
                availableFunds);
    }

    /**
     * Calculates the borrower's revised account balance
     * after making a loan repayment.
     *
     * This method does not directly modify the bank account.
     *
     * @param borrowerBalance the current borrower balance
     * @param repaymentAmount the amount being repaid
     * @return the revised borrower account balance
     */
    public static BigDecimal calculateBorrowerBalance(
            BigDecimal borrowerBalance,
            BigDecimal repaymentAmount) {

        // Validate the borrower's current account balance.
        if (borrowerBalance == null
                || borrowerBalance.signum() < 0
                || borrowerBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid borrower account balance.");
        }

        // Validate the proposed repayment amount.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Prevent the repayment from exceeding the
        // borrower's available account balance.
        if (repaymentAmount.compareTo(borrowerBalance) > 0) {

            throw new IllegalArgumentException(
                    "Insufficient funds to make repayment.");
        }

        // Deduct the repayment amount from the
        // borrower's current account balance.
        BigDecimal revisedBorrowerBalance =
                borrowerBalance.subtract(repaymentAmount);

        return revisedBorrowerBalance.setScale(2);
    }

    /**
     * Calculates the lender's revised account balance
     * after receiving a loan repayment.
     *
     * This method does not directly modify the bank account.
     *
     * @param lenderBalance the current lender balance
     * @param repaymentAmount the amount being received
     * @return the revised lender account balance
     */
    public static BigDecimal calculateLenderBalance(
            BigDecimal lenderBalance,
            BigDecimal repaymentAmount) {

        // Validate the lender's current account balance.
        // Negative lender balances are permitted.
        if (lenderBalance == null
                || lenderBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid lender account balance.");
        }

        // Ensure the repayment amount is valid and positive.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Credit the repayment amount to the
        // lender's current account balance.
        BigDecimal revisedLenderBalance =
                lenderBalance.add(repaymentAmount);

        return revisedLenderBalance.setScale(2);
    }

    /**
     * Updates the stored outstanding balance of a loan.
     *
     * Uses optimistic concurrency control to prevent
     * concurrent repayments from overwriting one another.
     *
     * The update succeeds only if the currently stored
     * balance matches the expected balance.
     *
     * @param loanId the unique identifier of the loan
     * @param expectedBalance the balance before repayment
     * @param repaymentAmount the amount being repaid
     * @param remainingBalance the balance after repayment
     */
    public static void updateOutstandingBalance(
            String loanId,
            BigDecimal expectedBalance,
            BigDecimal repaymentAmount,
            BigDecimal remainingBalance) {

        // Confirm that the loan exists before proceeding.
        getOutstandingBalance(loanId);

        // Validate the expected outstanding balance.
        if (expectedBalance == null
                || expectedBalance.signum() <= 0
                || expectedBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid expected outstanding balance.");
        }

        // Validate the repayment amount.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Ensure the remaining balance is valid
        // and is not negative.
        if (remainingBalance == null
                || remainingBalance.signum() < 0
                || remainingBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid remaining loan balance.");
        }

        // Independently calculate the expected remaining
        // balance to verify the supplied repayment details.
        BigDecimal calculatedBalance =
                expectedBalance.subtract(repaymentAmount);

        // Reject inconsistent repayment calculations.
        if (calculatedBalance.compareTo(remainingBalance) != 0) {

            throw new IllegalArgumentException(
                    "Remaining balance does not match repayment.");
        }

        // Atomically replace the outstanding balance only
        // if it still matches the expected balance.
        //
        // This prevents another thread's repayment from
        // being accidentally overwritten.
        boolean updated = outstandingBalances.replace(
                loanId,
                expectedBalance.setScale(2),
                remainingBalance.setScale(2));

        // If another thread has changed the balance,
        // reject the update and require recalculation.
        if (!updated) {

            throw new IllegalStateException(
                    "Outstanding balance has changed. "
                    + "Repayment must be recalculated.");
        }
    }

    /**
     * Determines whether a registered loan has been
     * fully repaid.
     *
     * @param loanId the unique identifier of the loan
     * @return true if the outstanding balance is zero
     */
    public static boolean isFullyRepaid(String loanId) {

        // A zero outstanding balance indicates that
        // the borrower has repaid the entire loan.
        return getOutstandingBalance(loanId)
                .signum() == 0;
    }

    /**
     * Generates a notification message confirming
     * that a loan repayment has been made.
     *
     * If the remaining balance is zero, the message
     * also confirms that the loan has been fully repaid.
     *
     * This method generates the message only.
     * Notification delivery is handled elsewhere.
     *
     * @param loanId the unique identifier of the loan
     * @param repaymentAmount the amount repaid
     * @param remainingBalance the outstanding loan balance
     * @return the formatted repayment notification
     */
    public static String generateRepaymentMessage(
            String loanId,
            BigDecimal repaymentAmount,
            BigDecimal remainingBalance) {

        // Validate all information required to generate
        // an accurate repayment notification.
        if (loanId == null
                || loanId.isBlank()
                || repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2
                || remainingBalance == null
                || remainingBalance.signum() < 0
                || remainingBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment notification data.");
        }

        // Construct the repayment confirmation message.
        // Format the amount to two decimal places and
        // avoid scientific notation using toPlainString().
        String message = "A payment of £"
                + repaymentAmount.setScale(2).toPlainString()
                + " has been made on loan "
                + loanId + ".";

        // Include an additional confirmation if the
        // loan has been fully repaid.
        if (remainingBalance.signum() == 0) {

            message += " The loan is fully repaid.";
        }

        // Return the completed notification message.
        return message;
    }

    /**
     * Builds a summary of a borrower's active loan, shown
     * before they choose how much to repay.
     *
     * @param loan the borrower's active loan
     * @return the loan amount, total repayable, amount repaid
     *         so far and amount still owed
     */
    static String describeLoan(Loan loan) {

        // Ensure an accepted loan has been supplied.
        if (loan == null || !loan.isAccepted()) {
            throw new IllegalArgumentException(
                    "You have no active loan to repay.");
        }

        return "Loan amount: " + loan.getPrincipal().toPlainString()
                + "\nTotal repayable: " + loan.getTotalRepay().toPlainString()
                + "\nRepaid so far: " + loan.getAmountRepaid().toPlainString()
                + "\nStill owed: " + loan.getOutstandingAmount().toPlainString();
    }

    /**
     * Makes a repayment on the borrower's active loan.
     *
     * Validates the repayment with repayLoan(), moves the money
     * from the borrower's account to the lender, updates the
     * amount repaid on the loan and records a transaction for
     * both customers. Once the loan is fully repaid, the
     * borrower's active loan is cleared so they can take out
     * a new one.
     *
     * The caller must hold the bank's lock and save the bank
     * data afterwards.
     *
     * @param borrower the customer repaying the loan
     * @param lender the customer who lent the money
     * @param from the borrower's account the repayment comes from
     * @param repaymentAmount the amount being repaid
     * @return a confirmation message for the borrower
     * @throws IllegalArgumentException if the repayment is not
     *         allowed; the message explains why
     */
    static String applyRepayment(
            Customer borrower,
            Customer lender,
            Account from,
            BigDecimal repaymentAmount) {

        // Ensure the borrower still has an active loan.
        Loan loan = borrower == null ? null : borrower.getActiveLoan();
        if (loan == null) {
            throw new IllegalArgumentException(
                    "This loan is no longer active.");
        }

        // Ensure the repayment comes from one of the
        // borrower's own accounts.
        if (from == null || !borrower.getAccounts().contains(from)) {
            throw new IllegalArgumentException(
                    "That account is no longer available.");
        }

        // Reuse the existing validation: the amount must be
        // valid, no more than is owed and no more than the
        // account holds. Returns what will be left to pay.
        BigDecimal remainingBalance = repayLoan(
                loan.getOutstandingAmount(),
                repaymentAmount,
                from.getBalance());

        // Find the lender's account to receive the repayment.
        Account to = findLenderAccount(lender, loan);
        if (to == null) {
            throw new IllegalArgumentException(
                    "The lender has no account to receive the repayment.");
        }

        // Move the money from the borrower to the lender.
        // If the deposit fails, put the money back.
        if (!from.withdraw(repaymentAmount)) {
            throw new IllegalArgumentException(
                    "Insufficient funds to make repayment.");
        }
        if (!to.deposit(repaymentAmount)) {
            from.deposit(repaymentAmount);
            throw new IllegalArgumentException(
                    "The repayment could not be transferred.");
        }

        // Record the repayment on the loan.
        loan.recordRepayment(repaymentAmount);

        // Switch off the active loan once it is fully repaid,
        // so the borrower can take out a new loan.
        boolean fullyRepaid = remainingBalance.signum() == 0;
        if (fullyRepaid) {
            borrower.clearActiveLoan(loan.getLoanId());
        }

        // Record the repayment in both customers' history.
        String amount = repaymentAmount.setScale(2).toPlainString();
        borrower.addTransaction(new Transaction(
                "LOAN REPAYMENT to " + lender.getUsername()
                        + " from " + from.getAccountName() + " " + amount,
                LocalDate.now()));
        lender.addTransaction(new Transaction(
                "LOAN REPAYMENT from " + borrower.getUsername()
                        + " into " + to.getAccountName() + " " + amount,
                LocalDate.now()));

        // Build the confirmation message for the borrower.
        String message = "Repayment complete. Paid " + amount
                + " to " + lender.getUsername() + "."
                + "\nNew balance for " + from.getAccountName() + ": "
                + from.getBalance().toPlainString();

        if (fullyRepaid) {
            return message
                    + "\nYour loan is now fully repaid. You can take out a new loan.";
        }
        return message + "\nStill owed on your loan: "
                + remainingBalance.toPlainString();
    }

    /**
     * Finds the lender's account that should receive a repayment:
     * the account that originally funded the loan. If that account
     * has since been closed, falls back to the lender's default
     * receiving account.
     *
     * @param lender the customer who lent the money
     * @param loan the loan being repaid
     * @return the account to pay into, or null if there is none
     */
    static Account findLenderAccount(Customer lender, Loan loan) {
        if (lender == null || loan == null) {
            return null;
        }

        // Prefer the account the loan was funded from.
        for (Account account : lender.getAccounts()) {
            if (account.getAccountId().equals(loan.getIncomingAccountId())) {
                return account;
            }
        }

        // Otherwise use the lender's default receiving account.
        return lender.getDefaultReceivingAccount();
    }
}