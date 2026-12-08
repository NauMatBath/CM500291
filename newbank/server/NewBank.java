package newbank.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.StringJoiner;
import java.util.ArrayList;

//contains the banking data and business logic.
public class NewBank {

	private static final Path DATA_FILE =Path.of("NewBank_data.json");
	private static final BigDecimal loan_percent = BigDecimal.TEN;
	private static final NewBank bank = new NewBank();
	private boolean storageHealthy = true;
	private HashMap<String, Customer> customers;

	private NewBank() {
		customers = new HashMap<>();
		try {
			if (Files.exists(DATA_FILE)) {
				// Load existing customer information.
				loadData();
				System.out.println("Bank data loaded successfully.");
			} else {
				// No saved file exists, so initialise test data.
				addTestData();
				// Save the initial customers.
				saveData();
				System.out.println("New bank data created.");
			}
		}
		catch (IOException e) {
			throw new UncheckedIOException("Unable to initialise NewBank data", e);
		}
	}

	private synchronized void saveData() throws IOException {
    	BankStorage.save(DATA_FILE, customers);
	}

	private synchronized void loadData() throws IOException {
    	customers = new HashMap<>(BankStorage.load(DATA_FILE));
	}

	private synchronized boolean saveAfterChange() {
		if (!storageHealthy) {
			return false;
		}
		try {
			saveData();
			return true;
		}
		catch (IOException e) {
			System.err.println("Bank save failed: " + e.getMessage());
			try {
				// Restore the previously saved information.
				loadData();
			}
			catch (IOException recoveryError) {
				// Disable further banking transactions.
				storageHealthy = false;
				System.err.println("Recovery failed; transactions disabled: " + recoveryError.getMessage());
			}
			return false;
		}
	}

	private Customer findCustomerByUsername(String username)
	{
		for(Customer c : customers.values()) {
			if(c.getUsername().equals(username)) {
				return c;
			}
		}
		return null;
	}

	private void addTestData() {
		Customer bhagy = new Customer("Bhagy", "password");
		bhagy.addAccount(new Account("Main", 1000.0));
		customers.put(bhagy.getCustomerId(), bhagy);

		Customer christina = new Customer("Christy", "Password67");
		christina.addAccount(new Account("Savings", 1500.0));
		customers.put(christina.getCustomerId(), christina);

		Customer john = new Customer("BigJohn", "Password123");
		john.addAccount(new Account("Checking", 250.0));
		customers.put(john.getCustomerId(), john);
	}

	public static NewBank getBank() {
		return bank;
	}

	// Check both username and password when logging in.
	public synchronized boolean registerCustomer(String username, String password) {
		if (!storageHealthy || username == null || username.isBlank() || password == null || password.isBlank() || findCustomerByUsername(username) != null) {
			return false;
		}

		Customer customer = new Customer(username, password);
		customers.put(customer.getCustomerId(), customer);
		return saveAfterChange();
	}

	public synchronized boolean usernameExists(String userName) {
		return findCustomerByUsername(userName) != null;
	}

	public synchronized int getLoginAttemptsRemaining(String userName) {
		Customer customer = findCustomerByUsername(userName);
		return customer == null ? 0 : customer.getLoginAttemptsRemaining();
	}

	public synchronized CustomerID checkLogInDetails(String userName, String password) {
		Customer customer = findCustomerByUsername(userName);
		if (customer == null || password == null || customer.getLoginAttemptsRemaining() == 0) {
			return null;
		}
		if (!customer.checkPassword(password)) {
			customer.recordFailedLogin();
			return null;
		}
		customer.resetLoginAttempts();
		return new CustomerID(customer.getCustomerId());
	}

	public synchronized boolean isEligibleForLoan(CustomerID customerId, BigDecimal loanAmount) {
		if (!storageHealthy || customerId == null || loanAmount == null
				|| loanAmount.signum() <= 0 || loanAmount.stripTrailingZeros().scale() > 0) {
			return false;
		}
		Customer customer = customers.get(customerId.getKey());
		if (customer == null || customer.hasActiveLoan()) {
			return false;
		}
		BigDecimal borrowingLimit = customer.getTotalBalance().multiply(BigDecimal.valueOf(2));
		// compareTo() returns -1 if the loan is smaller, 0 if equal, and 1 if greater.
		// <= 0 allows borrowing up to and including twice the customer's total balance.
		return loanAmount.compareTo(borrowingLimit) <= 0;
	}

	// Checks whether the lender can fund a loan and keep 10% of its value in the selected account.
	// This check does not reserve or transfer any money.
	public synchronized boolean canOfferLoan(CustomerID customerId, Account account, BigDecimal loanAmount) {
		if (!storageHealthy || customerId == null || account == null || loanAmount == null
				|| loanAmount.signum() <= 0 || loanAmount.stripTrailingZeros().scale() > 0) {
			return false;
		}
		Customer customer = customers.get(customerId.getKey());
		if (customer == null || !customer.getAccounts().contains(account)) {
			return false;
		}
		BigDecimal remainingBalance = account.getBalance().subtract(loanAmount);
		BigDecimal minimumRemainingBalance = loanAmount.multiply(new BigDecimal("0.10"));
		return remainingBalance.compareTo(minimumRemainingBalance) >= 0;
	}


	public static boolean isValidAmount(String amount) {
		return amount != null
				&& amount.matches("[0-9]+(\\.[0-9]{2})?")
				&& new BigDecimal(amount).signum() > 0;
	}

	// commands from the NewBank customer are processed in this method
	// Check for missing details and invalid amounts.
	String processRequest(CustomerID customer, String request, BufferedReader in, PrintWriter out) throws IOException {
		synchronized (this) {
			if (request == null || customer == null || !customers.containsKey(customer.getKey())) {
				return "FAIL";
			}
			if (!storageHealthy && !request.trim().equals("12") && !request.trim().equals("13")) {
    			return "FAIL";
			}
		}

		String command = request.trim();

		switch (command.toUpperCase(Locale.ROOT)) {
			case "1":
			case "SHOWMYACCOUNTS":
				return showMyAccounts(customer);
			case "2":
			case "DEPOSIT":
				return depositAmount(customer, in, out);
			case "3":
			case "WITHDRAW":
				return withdrawAmount(customer, in, out);
			case "4":
			case "PAY":
				return payCustomer(customer, in, out);
			case "5":
			case "MOVE":
				return moveMoney(customer, in, out);
			case "6":
			case "NEWACCOUNT":
				return createAccount(customer, in, out);
			case "7":
			case "HISTORY":
				return showHistory(customer);
			case "8":
			case "RENAMEACCOUNT":
				return renameAccount(customer, in, out);
			case "9":
			case "CLOSEACCOUNT":
				return closeAccount(customer, in, out);
            case "10":
            case "LOANS":
                return loanMenu(customer, in, out);
            case "11":
            case "EDITDETAILS":
                return editUserDetails(customer, in, out);
            case "12":
			case "LOGOUT":
                return "LOGOUT";
			case "13":
			case "EXIT":
                return "EXIT";
			default:
				return "FAIL";
		}
	}

    private String editUserDetails(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
        while (true) {
            out.println();
            out.println("Edit User Details");
            out.println("1 - Change Username\n2 - Change Password\n0 - Back to main menu");
            out.println("Enter number:");

            String choice = in.readLine();
            if (choice == null || choice.trim().equals("0")) {
                return null;
            }

            String result;
            switch (choice.trim().toUpperCase(Locale.ROOT)) {
                case "1":
                case "CHANGEUSERNAME":
                    result = changeUsername(customer, in, out);
                    break;
                case "2":
                case "CHANGEPASSWORD":
                    result = changePassword(customer, in, out);
                    break;
                default:
                    result = "Invalid choice. Choose 1, 2 or 0.";
            }

            if (result != null) {
                out.println();
                out.println(result);
            }
        }
    }


    // Feature 020: Confirm a new username and check that it is unique.
    private String changeUsername(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
        out.println("Enter a new username (at least 4 characters, or 0 to cancel):");
        String newUsername = in.readLine();

        if (newUsername == null) {
            return null;
        }
        if (newUsername.equals("0")) {
            return "Username change cancelled.";
        }
        if (newUsername.isBlank() || newUsername.length() < 4) {
            return "Username must contain at least 4 characters.";
        }

        out.println("Re-enter the new username to confirm:");
        String confirmation = in.readLine();

        if (confirmation == null) {
            return null;
        }
        if (!newUsername.equals(confirmation)) {
            return "Usernames do not match. No changes made.";
        }

        synchronized (this) {
            if (!storageHealthy) {
                return "Username change failed: storage unavailable.";
            }

            Customer owner = customers.get(customer.getKey());
            if (owner == null) {
                return "Username change failed: customer not found.";
            }
            if (newUsername.equals(owner.getUsername())) {
                return "That is already your username.";
            }
            if (findCustomerByUsername(newUsername) != null) {
                return "Username already taken. No changes made.";
            }
            if (!owner.changeUsername(newUsername)) {
                return "Invalid username. No changes made.";
            }
            if (!saveAfterChange()) {
                return "Username change failed: unable to save bank data.";
            }

            return "Username changed successfully.";
        }
    }

    // Feature 019: Verify the current password and confirm the replacement.
    private String changePassword(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
        out.println("Enter your current password (or 0 to cancel):");
        String currentPassword = NewBankClientHandler.readPassword(in);

        if (currentPassword == null) {
            return null;
        }
        if (currentPassword.equals("0")) {
            return "Password change cancelled.";
        }

        out.println("Enter a new password (at least 4 characters):");
        String newPassword = NewBankClientHandler.readPassword(in);

        if (newPassword == null) {
            return null;
        }
        if (newPassword.isBlank() || newPassword.length() < 4) {
            return "New password must contain at least 4 characters.";
        }

        out.println("Re-enter the new password to confirm:");
        String confirmation = NewBankClientHandler.readPassword(in);

        if (confirmation == null) {
            return null;
        }
        if (!newPassword.equals(confirmation)) {
            return "Passwords do not match. No changes made.";
        }
        if (newPassword.equals(currentPassword)) {
            return "New password must be different from the current password.";
        }

        synchronized (this) {
            if (!storageHealthy) {
                return "Password change failed: storage unavailable.";
            }

            Customer owner = customers.get(customer.getKey());
            if (owner == null) {
                return "Password change failed: customer not found.";
            }
            if (!owner.changePassword(currentPassword, newPassword)) {
                return "Current password incorrect. No changes made.";
            }
            if (!saveAfterChange()) {
                return "Password change failed: unable to save bank data.";
            }

            return "Password changed successfully.";
        }
    }

	// Loans submenu. Shows the loan options and keeps asking until the customer chooses 0 to go back.
	private String loanMenu(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		while (true) {
			out.println();
			out.println("Loans");
			out.println("1 - Browse the loan marketplace\n2 - Take a loan\n3 - Offer a loan\n4 - Withdraw my loan offer\n5 - My loans\n6 - Repay a loan\n0 - Back to main menu");
			out.println();
			out.println("Enter number:");

			String choice = in.readLine();
			if (choice == null || choice.trim().equals("0")) {
				return null;
			}

			String result;
			switch (choice.trim().toUpperCase(Locale.ROOT)) {
				case "1":
				case "SHOWLOANS":
					result = showLoanMarketplace(customer);
					break;
				case "2":
				case "TAKELOAN":
					result = takeLoan(customer, in, out);
					break;
				case "3":
				case "OFFERLOAN":
					result = offerLoan(customer, in, out);
					break;
				case "4":
				case "WITHDRAWLOAN":					
					result = withdrawLoanOffer(customer, in, out);
					break;
				case "5":
				case "MYLOANS":
					result = showMyLoans(customer);
					break;
				case "6":
				case "REPAYLOAN":
					result = repayLoan(customer, in, out);
					break;
				default:
					result = "Invalid choice. Enter a number from the list, or 0 to go back.";
			}

			if (result != null) {
				out.println();
				out.println(result);
			}
		}
	}

	// Placeholders for the loan features. Each loan ticket replaces its own method below.

	private String showLoanMarketplace(CustomerID customer) {
		return "Browsing the loan marketplace is not available yet.";
	}

	private String takeLoan(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		out.println("Enter the amount you would like to borrow in whole pounds, or press 0 to cancel:");

		String input = in.readLine();
		if (input == null || input.trim().equals("") || input.trim().equals("0")) {
			return "Loan request cancelled.";
		}

		BigDecimal amount;
		try {
			amount = new BigDecimal(input.trim());
		} catch (NumberFormatException e) {
			return "Invalid amount. Please enter a positive whole number.";
		}
		if (amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 0) {	// Accepts whole pound values and rejects non-whole values.
			return "Invalid amount. Please enter a positive whole number.";
		}

		if (!isEligibleForLoan(customer, amount)) {
			return "You are not eligible to borrow that amount. You can borrow up to twice your total balance, and you cannot have any active loans.";
		}
		// Find matching loan offers from other customers.
		List<Loan> matchingOffers = findMatchingLoanOffers(customer, amount);
		if (matchingOffers.isEmpty()) {
			return "No open loan offers match your request of " + amount.toPlainString() + ". Please try a different amount or check back later.";
		}

		Loan selectedOffer = selectLoanOffer(matchingOffers, in, out);
		if (selectedOffer == null) {
			return null;
		}
		out.println("Choose an account to recieve the loan:");
		Account receivingAccount = selectAccount(customer, in, out);
		if (receivingAccount == null) {
			return null;
		}

		BigDecimal principal = selectedOffer.getPrincipal();
		BigDecimal totalRepay = selectedOffer.getTotalRepay();
		BigDecimal interest = totalRepay.subtract(principal);

		out.println("Loan amount: £" + principal.toPlainString());
		out.println("Interest: " + selectedOffer.getPercentage().toPlainString() + "% (£" + interest.toPlainString() + ")");
		out.println("Total to repay: £" + totalRepay.toPlainString());
		out.println("Recieving account: " + receivingAccount.getAccountName());

		if (!confirm("Accept this loan", in, out)) {
			return null;
		}

		return acceptLoan(customer, selectedOffer, receivingAccount.getAccountId());
		// Final repayment calculation not yet implemented - waiting on F026
		// BigDecimal unroundedInterest = amount.multiply(interestRate).movePointLeft(2);
		// BigDecimal finalRepayable = amount.add(unroundedInterest).setScale(2, RoundingMode.HALF_UP);
		// BigDecimal interestCharged = finalRepayable.subtract(amount);
	}

	private synchronized String acceptLoan(CustomerID borrowerId, Loan selectedOffer, String receivingAccountId) {
		Account receivingAccount = null;

		// Checks that the lender and offer still exist and that the offer is still open.
		Customer lender = customers.get(selectedOffer.getLenderId());
		Loan offer = lender == null ? null : lender.findLoanOffer(selectedOffer.getLoanId());
		if (offer == null || offer.isAccepted()) {
			return "This loan offer is no longer available.";
		}

		BigDecimal principal = offer.getPrincipal();
		if (!isEligibleForLoan(borrowerId, principal)) {
			return "You are no longer eligible to take out this loan.";
		}

		Customer borrower = customers.get(borrowerId.getKey());

		for (Account account : borrower.getAccounts()) {
			if (receivingAccountId.equals(account.getAccountId())
				&& account != borrower.getReservedAccount()) {
					receivingAccount = account;
					break;
				}
		}

		if (receivingAccount == null) {
			return "The account you have selected is no longer available. The loan has been cancelled.";
		}

		Account reservedAccount = lender.getReservedAccount();
		if (reservedAccount == null) {
			return "Funding account missing: The loan has been cancelled."; // guards against a missing lender account.
		}

		Loan acceptedLoan = offer.accept(borrowerId.getKey());
		if (!borrower.setActiveLoan(acceptedLoan)) {
			return "The loan could not be recorded.";
		}

		if (!transfer(reservedAccount, receivingAccount, principal)) {
			borrower.clearActiveLoan(acceptedLoan.getLoanId());	// Clears the loan so the borrower owes nothing if transfer fails.
			return "The loan funds could not be transferred. The loan has been cancelled.";
		}

		lender.removeLoanOffer(offer.getLoanId());

		borrower.addTransaction(new Transaction(
			"Loan received " + receivingAccount.getAccountName() + " " + principal.toPlainString(),
			LocalDate.now()));


		if (!saveAfterChange()) {
			return "The loan could not be saved. Please check your balance before trying again";
		}

		return "Loan accepted. £" + principal.toPlainString()
				+ " transferred to " + receivingAccount.getAccountName() + ".";
	}

	private synchronized List<Loan> findMatchingLoanOffers(CustomerID borrower, BigDecimal amount) {
		List<Loan> matchingOffers = new java.util.ArrayList<>();
		for (Customer lender : customers.values()) {
			if (lender.getCustomerId().equals(borrower.getKey())) {
				continue; // Skips the borrower's own listed offers.
			}

			for (Loan offer : lender.getLoanOffers()) {
				if (!offer.isAccepted() && offer.getPrincipal().compareTo(amount) == 0) {
					matchingOffers.add(offer);
				}
			}
		}
		return matchingOffers;
	}

	//asks the user what account they want to loan from and sets aside a reserved account
	// to hold the money until it is accepted
	private String offerLoan(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		if (getAccounts(customer).isEmpty()) {
			return "You have no accounts to fund a loan from. Please create an account first.";
		}

		out.println();
		out.println("Offer a loan");
		out.println("Choose an account to fund the loan:");

		Account account = selectAccount(customer, in, out);

		if (account == null) {
			return null;
		}

		out.println();
		out.println("How much would you like to lend?");

		BigDecimal principal = readAmount(in, out);

		if (principal == null) {
			return null;
		}

		BigDecimal charge = Loan.charge(principal, loan_percent);
		BigDecimal total = principal.add(charge);

		displayLoanOffer(account, principal, charge, total, out);

		if (!confirm("Offer this loan", in, out)) {
			return null;
		}

		synchronized (this) {

			Customer owner = customers.get(customer.getKey());

			if (!storageHealthy || owner == null) {
				return "Loan offer declined: unable to save bank data.";
			}

			if (!owner.getAccounts().contains(account)) {
				return "That account is no longer available.";
			}

			//checks for problems with offering the loan again.
			String problem = loanOfferProblem(customer, account, principal);

			if (problem != null) {
				return problem;
			}

			Loan offer;
			Transaction transaction;

			try {
				offer = Loan.create(customer.getKey(), account.getAccountId(), principal, loan_percent);
				transaction = new Transaction(
						"LOAN OFFER " + account.getAccountName() + " " + principal.toPlainString(),
						LocalDate.now());
			} catch (IllegalArgumentException e) {
				return "Loan offer could not be completed.";
			}

			// Create the reserved account only when the offer is ready to proceed.
			Account reserved = owner.createReservedAccount();

			// Transfer the loan amount into the reserved account.
			if (!transfer(account, reserved, principal)) {
				return "Loan offer could not be completed.";
			}

			owner.addLoanOffer(offer);
			owner.addTransaction(transaction);

			// Save changes. Failed saves reload the previous data.
			if (!saveAfterChange()) {
				return "Loan offer declined: unable to save bank data.";
			}

			return "Loan offer created. " + principal.toPlainString()
					+ " has been set aside from your "
					+ account.getAccountName()
					+ " account.\n"
					+ "A borrower will repay: " + total.toPlainString() + ".\n"
					+ "New balance for " + account.getAccountName()
					+ ": " + account.getBalance().toPlainString();
		}
	}

	//any problems that may arise when offering a loan
	private String loanOfferProblem(CustomerID customer, Account account, BigDecimal principal) {

		Customer owner = customers.get(customer.getKey());

		if (owner == null) {
			return "Customer account could not be found.";
		}

		if (principal.stripTrailingZeros().scale() > 0) {
			return "Loans must be a whole number, for example 100.";
		}

		if (!isEligibleForLoan(customer, principal)) {

			if (owner.hasActiveLoan()) {
				return "You are not eligible to offer a loan while you have an active loan.";
			}

			BigDecimal limit = owner.getTotalBalance().multiply(BigDecimal.valueOf(2));

			return "You are not eligible to offer a loan of "
					+ principal.toPlainString()
					+ ". The most you can offer is "
					+ limit.toPlainString();
		}

		if (!canOfferLoan(customer, account, principal)) {

			return "Your " + account.getAccountName()
					+ " account cannot fund a loan of "
					+ principal.toPlainString()
					+ ". It must keep at least 10% of the loan after funding it";
		}
		return null;
	}

	// Display details before asking for confirmation.
	private void displayLoanOffer(
			Account account,
			BigDecimal principal,
			BigDecimal charge,
			BigDecimal total,
			PrintWriter out) {

		out.println();
		out.println("Loan offer details");
		out.println("Funded from: " + account.getAccountName());
		out.println("Loan amount: " + principal.toPlainString());

		out.println("Charge: "
				+ loan_percent.toPlainString()
				+ "% ("
				+ charge.toPlainString()
				+ ")");

		out.println("Total the borrower repays: " + total.toPlainString());

		out.println("The loan amount will be set aside and cannot be spent until the offer is accepted or withdrawn.");
	}

	// Transfers money between accounts.
	private boolean transfer(Account from, Account to, BigDecimal amount) {

		if (!from.withdraw(amount)) {
			return false;
		}

		if (!to.deposit(amount)) {
			if (!from.deposit(amount)) {
				throw new IllegalStateException("Unable to restore account balance after failed transfer.");
			}
			return false;
		}
		return true;
	}

	//asks the user to withdraw an offer and withdraws it to the account they used to fund it.
	private String withdrawLoanOffer(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		List<Loan> offers;
		synchronized (this) {
			Customer owner = customers.get(customer.getKey());
			offers = owner == null ? Collections.emptyList() : owner.getLoanOffers();
		}

		if (offers.isEmpty()) {
			return "You have no loan offers to withdraw.";
		}
		Loan offer = selectLoanOffer(offers, in, out);
		if (offer == null) {
			return null;
		}

		if (!confirm("Withdraw the loan offer of " + offer.getPrincipal().toPlainString(), in, out)) {
			return null;
		}

		synchronized (this) {
			Customer owner = customers.get(customer.getKey());
			if (!storageHealthy || owner == null) {
				return "Withdraw declined: unable to save bank data.";
			}

			if (owner.findLoanOffer(offer.getLoanId()) == null) {
				return "This offer is no longer available.";
			}

			Account fundedAccount = null;
			for (Account account : owner.getAccounts()) {
				if (account.getAccountId().equals(offer.getIncomingAccountId())) {
					fundedAccount = account;
				}
			}
			if (fundedAccount == null) {
				fundedAccount = owner.getDefaultReceivingAccount();
			}
			if (fundedAccount == null) {
				return "Withdraw declined: You have no account to receive the money.";
			}

			Account reserved = owner.getReservedAccount();
			if (reserved == null || !transfer(reserved, fundedAccount, offer.getPrincipal())) {
				return "Withdrawal could not be completed.";
			}
			owner.removeLoanOffer(offer.getLoanId());

			owner.addTransaction(new Transaction("LOAN OFFER WITHDRAWN " + fundedAccount.getAccountName()
					+ " " + offer.getPrincipal().toPlainString(), LocalDate.now()));

			if (!saveAfterChange()) {
				return "Withdraw declined. unable to save to bank data.";
			}
			return "Loan offer withdrawn.\n" + fundedAccount.getAccountName()
					+ " new balance: " + fundedAccount.getBalance().toPlainString();
		}
	}

	private Loan selectLoanOffer(List<Loan> offers, BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println("Open Loan Offers");
		for (int i = 0; i < offers.size(); i++) {
			out.println((i + 1) + " - " + offers.get(i));
		}
		out.println();
		out.println("Enter an offer number, or 0 to cancel:");

		String input;
		while ((input = in.readLine()) != null) {
			try {
				int choice = Integer.parseInt(input.trim());
				if (choice == 0) {
					out.println();
					out.println("Transaction cancelled.");
					return null;
				}
				if (choice > 0 && choice <= offers.size()) {
					return offers.get(choice - 1);
				}
			} catch (NumberFormatException e) {
			}
			out.println();
			out.println("Invalid offer number. Enter a listed number, or 0 to cancel:");
		}
		return null;
	}

	private synchronized String showMyLoans(CustomerID customer) {
		Customer owner = customers.get(customer.getKey());
		List<Loan> offers = owner.getLoanOffers();

		if (offers.isEmpty()) {
			return "You have no open loan offers.";
		}

		StringBuilder result = new StringBuilder("Your open loan offers\n");
		for (Loan offer : offers) {
			result.append(offer).append("\n");
		}
		return result.toString();
	}

	// Asks the borrower for the repayment details. The repayment itself is done by LoanRepayment.
	private String repayLoan(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		Loan loan;
		synchronized (this) {
			Customer borrower = customers.get(customer.getKey());
			loan = borrower == null ? null : borrower.getActiveLoan();
		}
		if (loan == null) {
			return "You have no active loan to repay.";
		}

		out.println();
		out.println("Repay a loan");
		out.println(LoanRepayment.describeLoan(loan));

		out.println();
		out.println("Choose the account to repay from:");
		Account from = selectAccount(customer, in, out);
		if (from == null) {
			return null;
		}

		out.println();
		out.println("How much would you like to repay?");
		BigDecimal amount = readAmount(in, out);
		if (amount == null) {
			return null;
		}

		out.println();
		out.println("Repayment details");
		out.println("From your account: " + from.getAccountName());
		out.println("Amount: " + amount.toPlainString());
		if (!confirm("Make this repayment", in, out)) {
			return null;
		}

		synchronized (this) {
			Customer borrower = customers.get(customer.getKey());
			if (!storageHealthy || borrower == null) {
				return "Repayment declined: unable to save bank data.";
			}
			Loan activeLoan = borrower.getActiveLoan();
			if (activeLoan == null || !activeLoan.getLoanId().equals(loan.getLoanId())) {
				return "Repayment declined. This loan is no longer active.";
			}

			String result;
			try {
				result = LoanRepayment.applyRepayment(borrower, customers.get(activeLoan.getLenderId()), from, amount);
			} catch (IllegalArgumentException e) {
				return "Repayment declined. " + e.getMessage();
			}

			// Failed saves reload the previous data, which undoes the repayment.
			if (!saveAfterChange()) {
				return "Repayment declined. Unable to save bank data.";
			}
			return result;
		}
	}

	private synchronized String showMyAccounts(CustomerID customer) {
		String accounts = customers.get(customer.getKey()).accountsToString();
		return accounts.isEmpty() ? "You have no accounts." : accounts;
	}

	private synchronized String showHistory(CustomerID customer) {
		List<Transaction> transactions = customers.get(customer.getKey()).getTransactions();
		if (transactions.isEmpty()) {
			return "No transaction history found.";
		}

		StringJoiner history = new StringJoiner("\n");
		int first = Math.max(0, transactions.size() - 50);
		for (int i = transactions.size() - 1; i >= first; i--) {
			history.add(transactions.get(i).toString());
		}
		return history.toString();
	}

	private synchronized List<Account> getAccounts(CustomerID customerId) {
		Customer customer = customers.get(customerId.getKey());
		return customer == null ? Collections.emptyList() : customer.getAccounts();
	}

	// Prompts user for account type and name, then creates an account with a balance of 0.00.
	private String createAccount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		while (true) {
			out.println("What type of account would you like to open?");
			out.println("1 - Savings Account\n2 - Current Account\n0 - Cancel");
			String choice = in.readLine();
			if (choice == null) {
				return null;
			}

			Account.AccountType accountType;
			switch (choice.trim()) {
				case "0": return "Account creation cancelled.";
				case "1": accountType = Account.AccountType.SAVINGS; break;
				case "2": accountType = Account.AccountType.CURRENT; break;
				default:
					out.println("Invalid account type. Please select 1 for Savings, 2 for Current, or 0 to cancel.");
					continue;
			}

			String accountName = readAccountName(in, out);
			if (accountName == null) {
				return null;
			}

			boolean hadAccounts;
			synchronized (this) {
				Customer owner = customers.get(customer.getKey());
				if (!storageHealthy || owner == null) {
					return "Creation declined: unable to save bank data.";
				}
				if (owner.findAccount(accountName) != null) {
					out.println("You already have an account with that name. Choose a different name.");
					continue;
				}
				hadAccounts = !owner.getAccounts().isEmpty();
			}

			boolean makeDefault = !hadAccounts;
			if (hadAccounts) {
				Boolean answer = readDefaultReceivingChoice(in, out);
				if (answer == null) {
					return "Account creation cancelled.";
				}
				makeDefault = answer;
			}

			synchronized (this) {
				Customer owner = customers.get(customer.getKey());
				if (!storageHealthy || owner == null) {
					return "Creation declined: unable to save bank data.";
				}
				if (owner.findAccount(accountName) != null) {
					out.println("You already have an account with that name. Choose a different name.");
					continue;
				}
				if (!hadAccounts && !owner.getAccounts().isEmpty()) {
					return "Your accounts changed. Please try creating the account again.";
				}

				Account account = new Account(accountName, 0.00, accountType);
				owner.addAccount(account);
				if (makeDefault) {
					owner.setDefaultReceivingAccount(account);
				}
				if (!saveAfterChange()) {
					return "Creation declined: unable to save bank data.";
				}
				return "Account successfully created: " + accountName + ". Opening balance: 0.00\n"
						+ "Your default receiving account is " + owner.getDefaultReceivingAccount().getAccountName() + ".";
			}
		}
	}

	private Boolean readDefaultReceivingChoice(BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println("Make this new account your default receiving account? (yes/no, or 0 to cancel)");
		String answer;
		while ((answer = in.readLine()) != null) {
			switch (answer.trim().toLowerCase(Locale.ROOT)) {
				case "yes":
				case "y": return true;
				case "no":
				case "n": return false;
				case "0": return null;
				default: out.println("Please enter yes, no, or 0 to cancel.");
			}
		}
		return null;
	}

	//prompts user for specific account and what they want to rename it to.
	private String renameAccount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println("Rename an account");
		out.println("Choose the account you would like to rename:");
		Account account = selectAccount(customer, in, out);
		if (account == null) {
			return null;
		}

		while (true) {

			String newAccountName = readAccountName(in, out);
			if (newAccountName == null) {
				return null;
			}

			// Checks to prevent duplicate account names for the same customer.
			synchronized (this) {
				Customer accountHolder = customers.get(customer.getKey());

				if (!accountHolder.getAccounts().contains(account)) {
					return "That account is no longer available";
				}
				if (accountHolder.findAccount(newAccountName) != null) {
					out.println("You already have an account with that name. Choose a different name.");
					continue;
				}
				if (!account.renameAccount(newAccountName)) {
					return "Unable to rename account";
				}
				if (!saveAfterChange()) {
					return "Rename declined: unable to save bank data.";
				}
			}
			return "Account successfully renamed to: " + newAccountName;
		}
	}

private String readAccountName(BufferedReader in, PrintWriter out) throws IOException {
		while (true) {
			out.println("Enter an account name, or 0 to cancel:");
			String accountName = in.readLine();

			if (accountName == null) {
				return null;
			}

			accountName = accountName.trim();

			if (accountName.isEmpty()) {
				out.println("Account name cannot be empty.");
				continue;
			}

			if (accountName.equals("0")) {
				out.println("Transaction cancelled.");
				return null;
			}

			if (accountName.length() > 30) {
				out.println("Account name cannot exceed 30 characters.");
				continue;
            }
			return accountName;
		}
}


	private String closeAccount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println("Close an account");
		out.println("Choose the account you would like to close:");
		Account account = selectAccount(customer, in, out);
		if (account == null) {
			return null;
		}

		BigDecimal balance;
		List<Account> destinations;
		synchronized (this) {
			if (!getAccounts(customer).contains(account)) {
				return "Account closure declined. That account is no longer available.";
			}
			balance = account.getBalance();
			destinations = getAccounts(customer);
			destinations.remove(account);
		}

		Account destination = null;
		if (balance.signum() > 0) {
			if (destinations.isEmpty()) {
				return "Account closure declined. " + account.getAccountName() + " contains "
						+ balance.toPlainString() + " and you have no other account to receive it.";
			}
			out.println();
			out.println("This account contains " + balance.toPlainString() + ".");
			out.println("Choose another of your accounts to receive the remaining balance:");
			destination = selectAccount(destinations, in, out);
			if (destination == null) {
				return null;
			}
		}

		out.println();
		out.println("Account closure details");
		out.println("Account to close: " + account.getAccountName());
		out.println("Remaining balance: " + balance.toPlainString());
		if (destination != null) {
			out.println("Move remaining balance to: " + destination.getAccountName());
		}
		if (!confirm("Close this account", in, out)) {
			return null;
		}

		synchronized (this) {
			if (!storageHealthy) {
				return "Account closure declined. Bank data could not be saved.";
			}
			Customer owner = customers.get(customer.getKey());
			if (owner == null || !owner.getAccounts().contains(account)) {
				return "Account closure declined. That account is no longer available.";
			}
			if (account.getBalance().compareTo(balance) != 0) {
				return "Account closure declined. The balance changed. Please try again.";
			}
			if (destination != null) {
				String transferError = transferBetweenAccounts(owner, balance, account, destination);
				if (transferError != null) {
					return "Account closure declined. " + transferError;
				}
			}
			boolean wasDefault = account.getAccountId().equals(owner.getDefaultReceivingAccountId());
			owner.removeAccount(account);
			if (wasDefault && destination != null) {
				owner.setDefaultReceivingAccount(destination);
			}
			if (!saveAfterChange()) {
				return "Account closure declined. Unable to save bank data.";
			}
			String defaultMessage = "";
			if (wasDefault && owner.getDefaultReceivingAccount() != null) {
				defaultMessage = "\nYour default receiving account is now "
						+ owner.getDefaultReceivingAccount().getAccountName() + ".";
			}
			if (destination != null) {
				return "Account closed: " + account.getAccountName() + ". Moved "
						+ balance.toPlainString() + " to " + destination.getAccountName()
						+ ". New balance: " + destination.getBalance().toPlainString() + defaultMessage;
			}
			return "Account closed: " + account.getAccountName() + "." + defaultMessage;
		}
	}

	private String depositAmount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		if (getAccounts(customer).isEmpty()) {
			return "You have no accounts to deposit into. Please create an account first.";
		}

		out.println();
		out.println("Deposit money");
		out.println("Choose which of your accounts to deposit into:");
		Account account = selectAccount(customer, in, out);
		if (account == null) {
			return null;
		}

		out.println();
		out.println("How much would you like to deposit?");
		BigDecimal amount = readAmount(in, out);
		if (amount == null) {
			return null;
		}

		out.println();
		out.println("Deposit details");
		out.println("To your account: " + account.getAccountName());
		out.println("Amount: " + amount.toPlainString());
		if (!confirm("Make this deposit", in, out)) {
			return null;
		}

		synchronized (this) {
			if (!getAccounts(customer).contains(account)) {
				return "That account is no longer available.";
			}
			if (!account.deposit(amount)) {
				return "Deposit could not be completed.";
			}
			customers.get(customer.getKey()).addTransaction(new Transaction(
					"DEPOSIT " + account.getAccountName() + " " + amount.toPlainString(), LocalDate.now()));
			if (!saveAfterChange()) {
				return "Deposit declined: unable to save bank data.";
			}
			return "Deposit complete. Added " + amount.toPlainString() + " to your "
					+ account.getAccountName() + " account.\n"
					+ "New balance for " + account.getAccountName() + ": "
					+ account.getBalance().toPlainString();
		}
	}

	private String withdrawAmount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		if (getAccounts(customer).isEmpty()) {
			return "You have no accounts to withdraw from. Please create an account first.";
		}

		out.println();
		out.println("Withdraw money");
		out.println("Choose which of your accounts to withdraw from:");
		Account account = selectAccount(customer, in, out);
		if (account == null) {
			return null;
		}

		out.println();
		out.println("How much would you like to withdraw?");
		BigDecimal amount = readAmount(in, out);
		if (amount == null) {
			return null;
		}

		String insufficientFunds = "Withdrawal declined. Your " + account.getAccountName()
				+ " account has insufficient funds.";
		synchronized (this) {
			if (!account.canWithdraw(amount)) {
				return insufficientFunds;
			}
		}

		out.println();
		out.println("Withdrawal details");
		out.println("From your account: " + account.getAccountName());
		out.println("Amount: " + amount.toPlainString());
		if (!confirm("Withdraw this amount", in, out)) {
			return null;
		}

		synchronized (this) {
			if (!getAccounts(customer).contains(account)) {
				return "That account is no longer available.";
			}
			if (!account.withdraw(amount)) {
				return insufficientFunds;
			}
			customers.get(customer.getKey()).addTransaction(new Transaction(
					"WITHDRAW " + account.getAccountName() + " " + amount.toPlainString(), LocalDate.now()));
			if (!saveAfterChange()) {
				return "Withdrawal declined: unable to save bank data.";
			}
			return "Withdrawal complete. Withdrew " + amount.toPlainString() + " from your "
					+ account.getAccountName() + " account.\n"
					+ "New balance for " + account.getAccountName() + ": "
					+ account.getBalance().toPlainString();
		}
	}

	private String moveMoney(CustomerID	customer, BufferedReader in, PrintWriter out) throws IOException {
		if (getAccounts(customer).size() < 2) {
			return "You need at least two accounts to move money between them.";
		}

		out.println();
		out.println("Move money between your accounts");

		out.println();
		out.println("Choose the account the money will come from:");
		Account from = selectAccount(customer, in, out);
		if (from == null) {
			return null;
		}
		synchronized (this) {
			if (from.getBalance().signum() == 0) {
				return "Move declined. Your " + from.getAccountName() + " account is empty.";
			}
		}

		out.println();
		out.println("How much would you like to move from your " + from.getAccountName() + " account?");
		BigDecimal amount = readAmount(in, out);
		if (amount == null) {
			return null;
		}
		synchronized (this) {
			if (!from.canWithdraw(amount)) {
				return "Move declined. Your " + from.getAccountName() + " account has insufficient funds.";
			}
		}

		out.println();
		out.println("Choose the account that will receive the money from " + from.getAccountName() + ":");
		List<Account> destinations = getAccounts(customer);
		destinations.remove(from);
		Account to = selectAccount(destinations, in, out);
		if (to == null) {
			return null;
		}

		if (from == to) {
			return "Move declined. Please choose two different accounts.";
		}

		out.println();
		out.println("Move details");
		out.println("From your account: " + from.getAccountName());
		out.println("To your account: " + to.getAccountName());
		out.println("Amount: " + amount.toPlainString());
		if (!confirm("Move this money", in, out)) {
			return null;
		}
		return moveMoney(customer, amount, from.getAccountName(), to.getAccountName());
	}

	private synchronized String moveMoney(CustomerID customer, BigDecimal amount, String fromName, String toName) {
		Customer owner = customers.get(customer.getKey());

		if (owner == null) {
			return "Move declined. Customer not found.";
		}

		Account from = owner.findAccount(fromName);
		Account to = owner.findAccount(toName);
		String transferError = transferBetweenAccounts(owner, amount, from, to);
		if (transferError != null) {
			return transferError;
		}

		if (!saveAfterChange()) {
			return "Move declined. Unable to save bank data.";
		}

		return "Move complete. Moved " + amount.toPlainString()
				+ " from your " + from.getAccountName() + " account to your "
				+ to.getAccountName() + " account.\n"
				+ "New balance for " + from.getAccountName() + ": " + from.getBalance().toPlainString()
				+ "\nNew balance for " + to.getAccountName() + ": " + to.getBalance().toPlainString();
	}

	private String transferBetweenAccounts(Customer owner, BigDecimal amount, Account from, Account to) {
		if (!storageHealthy) {
			return "Transfer declined. Bank data could not be saved.";
		}
		if (amount == null || amount.signum() <= 0 || amount.stripTrailingZeros().scale() > 2) {
			return "Transfer declined. Invalid amount";
		}
		List<Account> accounts = owner.getAccounts();
		if (from == null || to == null || !accounts.contains(from) || !accounts.contains(to)) {
			return "Transfer declined. One or both accounts were not found.";
		}
		if (from == to) {
			return "Transfer declined. Choose two different accounts.";
		}
		if (!from.canWithdraw(amount)) {
			return "Transfer declined. Insufficient funds.";
		}
		if (!from.withdraw(amount)) {
			return "Transfer declined. Source account could not be debited.";
		}

		if (!to.deposit(amount)) {
			from.deposit(amount);
			return "Transfer declined. Destination account could not be credited.";
		}
		owner.addTransaction(new Transaction("MOVE from " + from.getAccountName()
				+ " to " + to.getAccountName() + " " + amount.toPlainString(), LocalDate.now()));
		return null;
	}

	private boolean confirm(String prompt, BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println(prompt + "? (yes/no)");
		String confirmation;
		while ((confirmation = in.readLine()) != null) {
			confirmation = confirmation.trim();
			if (confirmation.equalsIgnoreCase("yes") || confirmation.equalsIgnoreCase("y")) {
				return true;
			}
			if (confirmation.equalsIgnoreCase("no") || confirmation.equalsIgnoreCase("n")) {
				out.println();
				out.println("Transaction cancelled.");
				return false;
			}
			out.println();
			out.println("Please enter yes or no.");
		}
		return false;
	}

	private Account selectAccount(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		return selectAccount(getAccounts(customer), in, out);
	}

	private Account selectAccount(List<Account> accounts, BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		if (accounts.isEmpty()) {
			return null;
		}

		out.println("Your accounts");
		for (int i = 0; i < accounts.size(); i++) {
			out.println((i + 1) + " - " + accounts.get(i));
		}
		out.println();
		out.println("Enter the number beside the account, or 0 to cancel:");

		String input;
		while ((input = in.readLine()) != null) {
			try {
				int choice = Integer.parseInt(input.trim());
				if (choice == 0) {
					out.println();
					out.println("Transaction cancelled.");
					return null;
				}
				if (choice > 0 && choice <= accounts.size()) {
					return accounts.get(choice - 1);
				}
			} catch (NumberFormatException e) {
			}
			out.println();
			out.println("Invalid choice. Enter a listed number, or 0 to cancel:");
		}
		return null;
	}

	private String payCustomer(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		String failure = "Payment could not be completed.";
		if (getAccounts(customer).isEmpty()) {
			return "You have no accounts to pay from. Please create an account first.";
		}

		out.println();
		out.println("Pay another customer");
		out.println("Enter the recipient's username:");
		String recipientUsername = in.readLine();
		if (recipientUsername == null) {
			return null;
		}
		recipientUsername = recipientUsername.trim();
		synchronized (this) {
			Customer sender = customers.get(customer.getKey());
			if (sender == null) {
				return failure;
			}
			if (sender.getUsername().equals(recipientUsername)) {
				return "You cannot pay yourself. Use MOVE to move money between your own accounts.";
			}
		}

		out.println();
		out.println("Choose which of your accounts to pay from:");
		Account from = selectAccount(customer, in, out);
		if (from == null) {
			return null;
		}

		out.println();
		out.println("How much would you like to pay?");
		BigDecimal amount = readAmount(in, out);
		if (amount == null) {
			return null;
		}

		String insufficientFunds = "Payment declined. Your " + from.getAccountName()
				+ " account has insufficient funds.";
		synchronized (this) {
			Customer sender = customers.get(customer.getKey());
			Customer recipient = findCustomerByUsername(recipientUsername);
			if (!storageHealthy || sender == null || !sender.getAccounts().contains(from)
					|| recipient == null || recipient == sender || recipient.getDefaultReceivingAccount() == null) {
				return failure;
			}
			if (!from.canPay(amount)) {
				return insufficientFunds;
			}
		}

		out.println();
		out.println("Payment details");
		out.println("From your account: " + from.getAccountName());
		out.println("To customer: " + recipientUsername);
		out.println("Amount: " + amount.toPlainString());
		if (!confirm("Send this payment", in, out)) {
			return null;
		}

		synchronized (this) {
			Customer sender = customers.get(customer.getKey());
			Customer recipient = findCustomerByUsername(recipientUsername);
			if (!storageHealthy || sender == null || !sender.getAccounts().contains(from)
					|| recipient == null || recipient == sender) {
				return failure;
			}
			Account to = recipient.getDefaultReceivingAccount();
			if (to == null) {
				return failure;
			}
			if (!from.canPay(amount)) {
				return insufficientFunds;
			}

			BigDecimal originalFromBalance = from.getBalance();
			BigDecimal originalToBalance = to.getBalance();
			int senderHistorySize = sender.getTransactions().size();
			int recipientHistorySize = recipient.getTransactions().size();
			boolean completed = false;
			try {
				if (!from.makePayment(amount) || !to.receivePayment(amount)) {
					return failure;
				}

				LocalDate date = LocalDate.now();
				sender.addTransaction(new Transaction("PAY: to " + recipient.getUsername()
						+ " from " + from.getAccountName() + " " + amount.toPlainString(), date));
				recipient.addTransaction(new Transaction("RECEIVE: from " + sender.getUsername()
						+ " into " + to.getAccountName() + " " + amount.toPlainString(), date));
				if (!saveAfterChange()) {
					return failure;
				}
				completed = true;
				return "Payment sent. You paid " + amount.toPlainString() + " to "
						+ recipient.getUsername() + ".\nNew balance for " + from.getAccountName()
						+ ": " + from.getBalance().toPlainString();
			} catch (RuntimeException e) {
				System.err.println("Payment failed: " + e.getMessage());
				return failure;
			} finally {
				if (!completed) {
					from.restoreBalance(originalFromBalance);
					to.restoreBalance(originalToBalance);
					sender.restoreTransactionCount(senderHistorySize);
					recipient.restoreTransactionCount(recipientHistorySize);
				}
			}
		}
	}

	private BigDecimal readAmount(BufferedReader in, PrintWriter out) throws IOException {
		out.println();
		out.println("Enter a positive amount, such as 100 or 100.50:");
		String input;
		while ((input = in.readLine()) != null) {
			input = input.trim();
			if (isValidAmount(input)) {
				return new BigDecimal(input).setScale(2);
			}
			out.println();
			out.println("Enter a positive whole amount or use exactly two decimal places:");
		}
		return null;
	}

// Add saveData() to save customers, accounts and balances to a file.
// Add loadData() to restore them from the file.
// After each successful change we need to update this saved datafile.

// Load saved data when the server starts.
// Only add demo data if no saved file exists.

}
