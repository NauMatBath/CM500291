package newbank.server;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.StringJoiner;
import java.util.UUID;
import java.math.BigDecimal;

// Holds all accounts belonging to one customer
public class Customer {
	private ArrayList<Account> accounts;
	private String defaultReceivingAccountId;
	private String activeLoanId;
	private final List<Transaction> transactions = new ArrayList<>();
	private String username;
	private String password;
	private final String customerID;
	private static final int MAX_LOGIN_ATTEMPTS = 3;
	private int failedLoginAttempts;
	private String reservedAccountID;
	private final List<Loan> loanOffers = new ArrayList<>();
	
	public Customer(String username, String password) 
	{
		this(UUID.randomUUID().toString(), username, hash(password));
	}

	// Used when restoring an existing customer from JSON.
	Customer(String customerId, String username, String passwordHash) {
		this(customerId, username, passwordHash, null);
	}

	Customer(String customerId, String username, String passwordHash, String activeLoanId) {
    	if (customerId == null || customerId.isBlank()
        || username == null || username.isBlank()
        || passwordHash == null || passwordHash.isBlank()
        || (activeLoanId != null && activeLoanId.isBlank())) {
        	throw new IllegalArgumentException("Invalid customer data");
    	}

    	this.customerID = customerId;
    	this.username = username;
    	this.password = passwordHash;
		this.activeLoanId = activeLoanId;
    	this.accounts = new ArrayList<>();
	}

	String getPasswordHash() {
    	return password;
	}

	private static String hash(String password) 
	{
		try {
			MessageDigest md = MessageDigest.getInstance("SHA-256");
			byte[] digest = md.digest(password.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new RuntimeException(e); // shouldnt be a problem as ever java should have sha256
		}
	}

	public String getCustomerId() 
	{
		return customerID;
	}

	public String getUsername() 
	{
		return username;
	}

    boolean changeUsername(String newUsername) {
        if (newUsername == null || newUsername.isBlank() || newUsername.length() < 4) {
            return false;
        }
        username = newUsername;
        return true;
    }

    boolean changePassword(String currentPassword, String newPassword) {
        if (currentPassword == null || newPassword == null || newPassword.isBlank() || newPassword.length() < 4 || !checkPassword(currentPassword)) {
            return false;
        }
        password = hash(newPassword);
        return true;
    }


	public boolean checkPassword(String input) 
	{
		return password.equals(hash(input));
	}

	int getLoginAttemptsRemaining() {
		return MAX_LOGIN_ATTEMPTS - failedLoginAttempts;
	}

	void recordFailedLogin() {
		if (failedLoginAttempts < MAX_LOGIN_ATTEMPTS) {
			failedLoginAttempts++;
		}
	}

	void resetLoginAttempts() {
		failedLoginAttempts = 0;
	}
	
	public String accountsToString() {
		StringJoiner accountList = new StringJoiner("\n");
		for (Account account : accounts) {
			String description = account.toString();
			if (account.getAccountId().equals(defaultReceivingAccountId)) {
				description += " (default receiving account)";
			}
			accountList.add(description);
		}
		return accountList.toString();
	}

	public void addAccount(Account account) {
		// Check that the account name is not already used by this customer.
		accounts.add(account);		
		if (defaultReceivingAccountId == null) {
			defaultReceivingAccountId = account.getAccountId();
		}
	}

	public boolean removeAccount(Account account) {
		if (account == null || account.getBalance().signum() != 0) {
			return false;
		}
		if (!accounts.remove(account)) {
			return false;
		}
		if (account.getAccountId().equals(defaultReceivingAccountId)) {
			defaultReceivingAccountId = accounts.isEmpty() ? null : accounts.get(0).getAccountId();
		}
		return true;
	}

	String getDefaultReceivingAccountId() {
		return defaultReceivingAccountId;
	}

	Account getDefaultReceivingAccount() {
		for (Account account : accounts) {
			if (account.getAccountId().equals(defaultReceivingAccountId)) {
				return account;
			}
		}
		return null;
	}

	boolean setDefaultReceivingAccount(Account account) {
		if (account == null || !accounts.contains(account)) {
			return false;
		}
		defaultReceivingAccountId = account.getAccountId();
		return true;
	}

	List<Account> getAccounts() {
		return new ArrayList<>(accounts);
	}

	void addTransaction(Transaction transaction) {
		transactions.add(transaction);
	}

	void restoreTransactionCount(int previousCount) {
		transactions.subList(previousCount, transactions.size()).clear();
	}

	List<Transaction> getTransactions() {
		return new ArrayList<>(transactions);
	}

	public Account findAccount(String accountName) {
		for (Account account : accounts) {
			if (account.getAccountName().equals(accountName)) {
				return account;
			}
		}
		return null;
	}

	public String getActiveLoanId() {
		return activeLoanId;
	}

	public boolean hasActiveLoan() {
		return activeLoanId != null;
	}

	public boolean setActiveLoan(Loan loan) {
		if (loan == null || hasActiveLoan() || !customerID.equals(loan.getBorrowerId())) {
			return false;
		}
		activeLoanId = loan.getLoanId();
		return true;
	}

	// Clear the marker only after this loan has been fully repaid.
	public boolean clearActiveLoan(String loanId) {
		if (activeLoanId == null || !activeLoanId.equals(loanId)) {
			return false;
		}
		activeLoanId = null;
		return true;
	}

	public BigDecimal getTotalBalance() {
		BigDecimal total = BigDecimal.ZERO.setScale(2);

		for (Account account : accounts) {
			if (account == reserved) {
				continue;
			}
			total = total.add(account.getBalance());
		}
		return total;
	}
}
