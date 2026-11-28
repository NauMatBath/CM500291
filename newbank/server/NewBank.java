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

//contains the banking data and business logic.
public class NewBank {
	
	private static final Path DATA_FILE =Path.of("NewBank_data.json");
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
			if (!storageHealthy && !request.trim().equals("10") && !request.trim().equals("11")) {
				return "FAIL";
			}
		}

		String command = request.trim();
		String[] parts = command.split("\\s+");

		//Allow direct commands such as MOVE 100 MAIN SAVINGS - Amount, From which account to where
		if (parts[0].equalsIgnoreCase("MOVE") && parts.length > 1) {
			if (parts.length != 4 || !isValidAmount(parts[1])) {
				return "Usage: MOVE <amount> <from account> <to account> "
						+ "(a positive whole amount or exactly two decimal places).";
			}

			return moveMoney(
				customer,
				new BigDecimal(parts[1]).setScale(2),
				parts[2],
				parts[3]
			);
		}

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
				return "LOGOUT";
			case "11":
				return "EXIT";

			default:
				return "FAIL";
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
				case "0":
					return "Account creation cancelled.";
				case "1":
					accountType = Account.AccountType.SAVINGS;
					break;
				case "2":
					accountType = Account.AccountType.CURRENT;
					break;
				default:
					out.println("Invalid account type. Please select 1 for Savings, 2 for Current, or 0 to cancel.");
					continue;
			}

			String accountName = readAccountName(in, out);
			if (accountName == null) {
				return null;
			}

			// Checks to prevent duplicate account names for the same customer.
			synchronized (this) {
				Customer accountHolder = customers.get(customer.getKey());

				if (accountHolder.findAccount(accountName) != null) {
					out.println("You already have an account with that name. Choose a different name.");
					continue;
				}
				accountHolder.addAccount(new Account(accountName, 0.00, accountType));
				if (!saveAfterChange()) {
					return "Creation declined: unable to save bank data.";
				}
			}
			return "Account successfully created: " + accountName + ". Opening balance: 0.00";
		}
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
			owner.removeAccount(account);
			if (!saveAfterChange()) {
				return "Account closure declined. Unable to save bank data.";
			}
			if (destination != null) {
				return "Account closed: " + account.getAccountName() + ". Moved "
						+ balance.toPlainString() + " to " + destination.getAccountName()
						+ ". New balance: " + destination.getBalance().toPlainString();
			}
			return "Account closed: " + account.getAccountName() + ".";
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

	private String payCustomer(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException{
		if (getAccounts(customer).isEmpty()) {
			return "You have no accounts to pay from. Please create an account first.";
		}

		out.println();
		out.println("Pay another customer");
		out.println("Enter the recipient's username:");
		String receiverUserName = in.readLine();
		if(receiverUserName == null){
			return null;
		}
		else{
			receiverUserName = receiverUserName.trim();
		}
		Customer receiver = findCustomerByUsername(receiverUserName);
		if (receiver == null) {
			return "Customer not found. Please check the username and try again.";
		}

		CustomerID receiverID = new CustomerID(receiver.getCustomerId());
		out.println();
		out.println("Choose which of " + receiver.getUsername() + "'s accounts to pay into:");
		Account payIntoAccount = selectAccountToReceiveMoney(receiverID, in, out);
		if (payIntoAccount == null){
			return null;
		}
		
		out.println();
		out.println("Choose which of your accounts to pay from:");
		Account payFromAccount = selectAccount(customer, in, out);
		if (payFromAccount == null){
			return null;
		}

		out.println();
		out.println("How much would you like to pay?");
		BigDecimal amount = readAmount(in, out);
		if(amount == null){
			return null;
		}

		String insufficientFunds = "Payment declined. Your " + payFromAccount.getAccountName()
				+ " account has insufficient funds.";
		synchronized (this) {
			if (!payFromAccount.canPay(amount)) {
				return insufficientFunds;
			}
		}

		out.println();
		out.println("Payment details");
		out.println("From your account: " + payFromAccount.getAccountName());
		out.println("To customer: " + receiver.getUsername());
		out.println("To account: " + payIntoAccount.getAccountName());
		out.println("Amount: " + amount.toPlainString());
		if(!confirm("Send this payment", in, out)){
			return null;
		}

		synchronized (this){
			if((!getAccounts(customer).contains(payFromAccount)) || (!getAccounts(receiverID).contains(payIntoAccount))){
				return "That account is no longer available";
			}
			if((customer.getKey()).equals(receiverID.getKey())){
				return "Please choose another customer to pay.";
			}
			if(!payFromAccount.canPay(amount)){
				return insufficientFunds;
			}
			else{
				payFromAccount.makePayment(amount);
				payIntoAccount.receivePayment(amount);

				LocalDate date = LocalDate.now();
				Customer sender = customers.get(customer.getKey());
				sender.addTransaction(new Transaction("PAY " + receiver.getUsername()
						+ " " + payIntoAccount.getAccountName() + " from "
						+ payFromAccount.getAccountName() + " " + amount.toPlainString(), date));
				receiver.addTransaction(new Transaction("RECEIVE " + sender.getUsername()
						+ " " + payFromAccount.getAccountName() + " into "
						+ payIntoAccount.getAccountName() + " " + amount.toPlainString(), date));

				if (!saveAfterChange()) {
					return "Payment declined: unable to save bank data.";
				}

				return "Payment sent. You paid " + amount.toPlainString() + " to "
						+ receiver.getUsername() + "'s " + payIntoAccount.getAccountName() + " account.\n"
						+ "New balance for " + payFromAccount.getAccountName() + ": "
						+ payFromAccount.getBalance().toPlainString();
			}
		}
	}

	// New account selection method, that hides the balance of the customer account to receive the payment
	private Account selectAccountToReceiveMoney(CustomerID customer, BufferedReader in, PrintWriter out) throws IOException {
		List<Account> accounts = getAccounts(customer);
		out.println();
		if (accounts.isEmpty()) {
			out.println("This customer has no accounts available to receive a payment.");
			return null;
		}

		out.println("Recipient's accounts");
		for (int i = 0; i < accounts.size(); i++) {
			out.println((i + 1) + " - " + accounts.get(i).getAccountName());
		}
		out.println();
		out.println("Enter the number beside the receiving account, or 0 to cancel:");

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
			out.println("Invalid choice. Enter the number beside the receiving account, or 0 to cancel:");
		}
		return null;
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
