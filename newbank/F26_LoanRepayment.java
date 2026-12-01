
package newbank.server;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Feature 026 - Loan Repayment.
 *
 * Provides methods for calculating loan repayment balances,
 * validating proposed repayments, calculating revised customer
 * account balances and generating repayment notifications.
 *
 * Designed to operate independently of other NewBank classes
 * by receiving the required information through parameters.
 *
 * User input, account updates, persistent storage and
 * notification delivery are handled by the calling programme.
 */
public class LoanRepayment {

    /**
     * Calculates the initial total repayable on a loan,
     * including a one-off fixed percentage interest charge.
     *
     * This method should only be called when establishing
     * the initial loan balance.
     *
     * @param loanAmount Original amount borrowed.
     * @param interestRate Fixed percentage interest rate
     *                     (e.g. 5 represents 5%).
     * @return Total amount repayable, including interest.
     * @throws IllegalArgumentException If the loan amount
     *         or interest rate is invalid.
     */
    public static BigDecimal calculateTotalRepayable(
            BigDecimal loanAmount,
            BigDecimal interestRate) {

        // Validate the original loan amount and interest rate.
        // Reject missing values, non-positive loan amounts,
        // fractions of a penny and negative interest rates.
        if (loanAmount == null
                || loanAmount.signum() <= 0
                || loanAmount.stripTrailingZeros().scale() > 2
                || interestRate == null
                || interestRate.signum() < 0) {

            throw new IllegalArgumentException(
                    "Invalid loan amount or interest rate.");
        }

        // Calculate interest by multiplying the loan amount
        // by the percentage rate and dividing by 100.
        BigDecimal interest =
                loanAmount.multiply(interestRate)
                          .movePointLeft(2);

        // Add interest to the original loan amount and
        // return the total rounded to the nearest penny.
        return loanAmount.add(interest)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Validates a proposed full or partial loan repayment
     * and calculates the revised outstanding balance.
     *
     * Prevents overpayment and checks whether the supplied
     * available funds are sufficient to make the repayment.
     *
     * This method calculates the revised loan balance only.
     * It does not directly transfer funds or modify accounts.
     *
     * @param outstandingBalance Current outstanding loan debt.
     * @param repaymentAmount Amount the borrower wishes to repay.
     * @param availableFunds Funds available to the borrower.
     * @return Revised outstanding balance, including zero
     *         if the loan has been fully repaid.
     * @throws IllegalArgumentException If the repayment
     *         or supplied financial information is invalid.
     */
    public static BigDecimal repayLoan(
            BigDecimal outstandingBalance,
            BigDecimal repaymentAmount,
            BigDecimal availableFunds) {

        // Ensure the outstanding balance exists, is not
        // negative and contains no fractions of a penny.
        if (outstandingBalance == null
                || outstandingBalance.signum() < 0
                || outstandingBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid outstanding balance.");
        }

        // Prevent further repayments on a completed loan.
        if (outstandingBalance.signum() == 0) {

            throw new IllegalArgumentException(
                    "Loan has already been fully repaid.");
        }

        // Ensure the proposed repayment is a valid,
        // positive monetary amount.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Validate the available funds supplied by the
        // calling programme. A zero balance is permitted.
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

        // Prevent repayments exceeding the borrower's
        // available funds.
        if (repaymentAmount.compareTo(availableFunds) > 0) {

            throw new IllegalArgumentException(
                    "Insufficient funds to make repayment.");
        }

        // All validation checks have passed.
        // Subtract the repayment from the outstanding debt.
        BigDecimal remainingBalance =
                outstandingBalance.subtract(repaymentAmount);

        // Return the revised loan balance to the calling
        // programme, expressed to two decimal places.
        return remainingBalance.setScale(2);
    }

    /**
     * Calculates the borrower's revised account balance
     * following a validated loan repayment.
     *
     * The calling programme retrieves the borrower's
     * account balance using its existing getter or
     * equivalent account access method.
     *
     * The revised balance is returned to the calling
     * programme for updating the borrower's account.
     *
     * Assumes the account balance represents spendable
     * funds, without overdrafts or reserved funds.
     *
     * @param borrowerBalance Current borrower account balance.
     * @param repaymentAmount Amount being repaid.
     * @return Revised borrower account balance.
     * @throws IllegalArgumentException If the financial
     *         information is invalid or funds are insufficient.
     */
    public static BigDecimal calculateBorrowerBalance(
            BigDecimal borrowerBalance,
            BigDecimal repaymentAmount) {

        // Validate the borrower's existing account balance.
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

        // Ensure the borrower has sufficient funds.
        if (repaymentAmount.compareTo(borrowerBalance) > 0) {

            throw new IllegalArgumentException(
                    "Insufficient funds to make repayment.");
        }

        // Deduct the repayment from the supplied
        // borrower account balance.
        BigDecimal revisedBorrowerBalance =
                borrowerBalance.subtract(repaymentAmount);

        // Return the revised balance to the calling programme
        // for updating the borrower's actual account.
        return revisedBorrowerBalance.setScale(2);
    }

    /**
     * Calculates the lender's revised account balance
     * following a validated loan repayment.
     *
     * The calling programme retrieves the lender's
     * account balance using its existing getter or
     * equivalent account access method.
     *
     * The revised balance is returned to the calling
     * programme for updating the lender's account.
     *
     * @param lenderBalance Current lender account balance.
     * @param repaymentAmount Amount being repaid.
     * @return Revised lender account balance.
     * @throws IllegalArgumentException If the supplied
     *         financial information is invalid.
     */
    public static BigDecimal calculateLenderBalance(
            BigDecimal lenderBalance,
            BigDecimal repaymentAmount) {

        // Validate the lender's existing account balance.
        // A negative balance is permitted because the lender
        // may have an overdrawn account.
        if (lenderBalance == null
                || lenderBalance.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid lender account balance.");
        }

        // Validate the repayment amount being credited.
        if (repaymentAmount == null
                || repaymentAmount.signum() <= 0
                || repaymentAmount.stripTrailingZeros().scale() > 2) {

            throw new IllegalArgumentException(
                    "Invalid repayment amount.");
        }

        // Add the repayment to the supplied
        // lender account balance.
        BigDecimal revisedLenderBalance =
                lenderBalance.add(repaymentAmount);

        // Return the revised balance to the calling programme
        // for updating the lender's actual account.
        return revisedLenderBalance.setScale(2);
    }

    /**
     * Generates a notification message following a
     * successful loan repayment.
     *
     * Adds a confirmation of full repayment if the
     * outstanding loan balance has reached zero.
     *
     * This method should only be called after the financial
     * transaction and loan balance update have succeeded
     * and been saved.
     *
     * The calling programme is responsible for distributing
     * the notification to both the borrower and lender.
     *
     * @param loanId Unique identifier of the loan.
     * @param repaymentAmount Amount successfully repaid.
     * @param remainingBalance Revised outstanding loan balance.
     * @return Notification message as a String.
     * @throws IllegalArgumentException If the supplied
     *         notification information is invalid.
     */
    public static String generateRepaymentMessage(
            String loanId,
            BigDecimal repaymentAmount,
            BigDecimal remainingBalance) {

        // Validate the information supplied for
        // notification generation.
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

        // Construct the standard repayment notification.
        // Format the repayment amount to two decimal places.
        String message = "A payment of £"
                + repaymentAmount.setScale(2).toPlainString()
                + " has been made on loan "
                + loanId + ".";

        // Append a completion message if the outstanding
        // loan balance has reached zero.
        if (remainingBalance.signum() == 0) {

            message += " The loan is fully repaid.";
        }

        // Return the notification to the calling programme
        // for distribution to both customers.
        return message;
    }
}

/*
 * ============================================================
 * FEATURE 026 - LOAN REPAYMENT: INPUT AND OUTPUT SUMMARY
 * ============================================================
 *
 * INPUTS FROM THE CALLING PROGRAMME:
 *
 * loanAmount (BigDecimal)
 *     Original amount borrowed.
 *
 * interestRate (BigDecimal)
 *     Agreed fixed percentage interest rate (e.g. 5 = 5%).
 *
 * outstandingBalance (BigDecimal)
 *     Current outstanding loan balance.
 *
 * repaymentAmount (BigDecimal)
 *     Amount the borrower wishes to repay.
 *
 * availableFunds (BigDecimal)
 *     Available funds in the borrower's selected bank account.
 *
 * borrowerBalance (BigDecimal)
 *     Current balance of the borrower's selected bank account.
 *     Retrieved by the calling programme using its existing
 *     getter or equivalent account access method.
 *
 * lenderBalance (BigDecimal)
 *     Current balance of the lender's designated bank account.
 *     Retrieved by the calling programme using its existing
 *     getter or equivalent account access method.
 *
 * loanId (String)
 *     Unique identifier of the loan being repaid.
 *
 * remainingBalance (BigDecimal)
 *     Revised outstanding balance previously calculated by
 *     repayLoan(), supplied for notification generation.
 *
 * ------------------------------------------------------------
 * OUTPUTS TO THE CALLING PROGRAMME:
 *
 * Initial total repayable (BigDecimal)
 *     Original loan amount plus agreed interest.
 *
 * Revised outstanding loan balance (BigDecimal)
 *     Outstanding loan balance minus the validated repayment.
 *     Returns 0.00 when the loan is fully repaid.
 *
 * Revised borrower account balance (BigDecimal)
 *     Original borrower account balance minus the repayment.
 *     Returned to the calling programme for updating the
 *     borrower's actual bank account.
 *
 * Revised lender account balance (BigDecimal)
 *     Original lender account balance plus the repayment.
 *     Returned to the calling programme for updating the
 *     lender's actual bank account.
 *
 * Repayment notification (String)
 *     "A payment of £200.00 has been made on loan 12345."
 *
 * Full repayment notification (String)
 *     "A payment of £850.00 has been made on loan 12345.
 *     The loan is fully repaid."
 *
 * Error information (IllegalArgumentException)
 *     An exception containing an appropriate error message
 *     if validation fails, including insufficient funds,
 *     overpayment or invalid financial information.
 *
 * ------------------------------------------------------------
 * METHOD INTERFACE SUMMARY:
 *
 * calculateTotalRepayable(loanAmount, interestRate)
 *     Returns: BigDecimal
 *
 * repayLoan(outstandingBalance, repaymentAmount, availableFunds)
 *     Returns: BigDecimal
 *
 * calculateBorrowerBalance(borrowerBalance, repaymentAmount)
 *     Returns: BigDecimal
 *
 * calculateLenderBalance(lenderBalance, repaymentAmount)
 *     Returns: BigDecimal
 *
 * generateRepaymentMessage(loanId, repaymentAmount,
 *                          remainingBalance)
 *     Returns: String
 *
 * ------------------------------------------------------------
 * PROPOSED ORDER OF OPERATIONS:
 *
 * 1. Identify the borrower and the relevant outstanding loan.
 *
 * 2. Retrieve the outstanding loan balance.
 *
 * 3. Retrieve the borrower's account balance and available
 *    funds using the existing account access methods.
 *
 * 4. Retrieve the lender's designated account balance.
 *
 * 5. Request the proposed repayment amount from the borrower.
 *
 * 6. Call repayLoan() to validate the proposed repayment
 *    and calculate the revised outstanding loan balance.
 *
 * 7. Call calculateBorrowerBalance() to calculate the
 *    borrower's revised account balance.
 *
 * 8. Call calculateLenderBalance() to calculate the
 *    lender's revised account balance.
 *
 * 9. Recheck that the account balances and outstanding debt
 *    have not changed since validation.
 *
 * 10. Update the borrower's account, lender's account and
 *     outstanding loan balance using the existing NewBank
 *     account and loan update functionality.
 *
 * 11. Ensure all three financial updates succeed together
 *     and save the completed transaction.
 *
 * 12. Call generateRepaymentMessage() to construct the
 *     appropriate notification following successful repayment.
 *
 * 13. Deliver the notification to both the borrower and lender.
 *
 * 14. If an outstanding balance remains, permit subsequent
 *     repayments until the loan is fully repaid.
 *
 * ------------------------------------------------------------
 * RESPONSIBILITIES OF THE CALLING PROGRAMME:
 *
 * - Identify and authenticate the borrower.
 * - Verify that the customer is authorised to repay the loan.
 * - Obtain the relevant loan and account information.
 * - Retrieve account balances using existing getter methods
 *   or equivalent account access functionality.
 * - Request the repayment amount from the borrower.
 * - Handle validation exceptions and request revised input.
 * - Recheck available funds, account balances and outstanding
 *   debt before executing the financial transaction.
 * - Update the borrower's account using the revised balance
 *   or the existing withdrawal functionality.
 * - Update the lender's account using the revised balance
 *   or the existing deposit functionality.
 * - Avoid applying both a balance update and a withdrawal
 *   or deposit for the same repayment.
 * - Update and persist the revised outstanding loan balance.
 * - Ensure account transfers and loan updates succeed together.
 * - Prevent simultaneous transactions from causing inconsistent
 *   balances or duplicate repayments.
 * - Deliver notifications to both the borrower and lender
 *   following successful completion and saving of the transaction.
 *
 * ------------------------------------------------------------
 * DESIGN RATIONALE:
 *
 * This class has been deliberately parameterised to minimise
 * coupling with other NewBank classes, allowing Feature 026
 * to be developed and tested independently of other features.
 *
 * The class receives financial information through parameters
 * and returns revised financial values to the calling programme.
 *
 * No permanent customer, account or loan attributes are
 * stored within this class.
 *
 * The class does not directly modify the existing Account,
 * Customer or Loan objects.
 *
 * Existing getter and setter methods, or equivalent account
 * deposit and withdrawal functionality, will be connected
 * during the integration stage.
 *
 * BigDecimal is used instead of floating-point data types
 * to maintain monetary precision.
 *
 * Validation checks prevent invalid repayments, overpayment
 * and repayments exceeding the borrower's available funds.
 *
 * Integration with existing loan, customer, account, storage
 * and notification functionality will be undertaken during
 * the review and integration stage.
 *
 * ============================================================
 */
