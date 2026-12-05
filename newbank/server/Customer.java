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
	private Loan activeLoan;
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
			if (isReserved(account)) {
				continue;
			}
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
			List<Account> visible = getAccounts();
			defaultReceivingAccountId = visible.isEmpty() ? null : visible.get(0).getAccountId();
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
		List<Account> visible = new ArrayList<>();
		for (Account account: accounts) {
			if(!isReserved(account)) {
				visible.add(account);
			}
		}
		return visible;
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
			if (isReserved(account)) {
				continue;
			}
			if (account.getAccountName().equals(accountName)) {
				return account;
			}
		}
		return null;
	}

	public String getActiveLoanId() {
		return activeLoanId;
	}

	public Loan getActiveLoan() {
		return activeLoan;
	}

	public boolean hasActiveLoan() {
		return activeLoanId != null;
	}

	public boolean setActiveLoan(Loan loan) {
		if (loan == null || hasActiveLoan() || !customerID.equals(loan.getBorrowerId())) {
			return false;
		}
		activeLoanId = loan.getLoanId();
		activeLoan = loan;
		return true;
	}

	// Attaches the loan loaded from disk to the customer record after checking it matches the active loan ID.
	void restoreActiveLoan(Loan loan) {
		if (loan == null
				|| !loan.getLoanId().equals(activeLoanId)
				|| !customerID.equals(loan.getBorrowerId())) {
			throw new IllegalArgumentException("Active loan does not match the customer record.");
			}
		this.activeLoan = loan;
	}

	// Clear the marker only after this loan has been fully repaid.
	public boolean clearActiveLoan(String loanId) {
		if (activeLoanId == null || !activeLoanId.equals(loanId)) {
			return false;
		}
		activeLoanId = null;
		activeLoan = null;
		return true;
	}

	//checks if the account is a reserved account
	boolean isReserved(Account account) {
		return account != null && account.getAccountId().equals(reservedAccountID);
	}

	//Finds the reserved account in the list of accounts
	Account getReservedAccount() {
		for (Account account : accounts) {
			if (isReserved(account)) {
				return account;
			}
		}
		return null;
	}

	//Creates a reserved account if there is not one yet
	Account createReservedAccount() {
		Account reserved = getReservedAccount();

		if (reserved == null) {
			reserved = new Account("Reserved" + customerID,
					0.00, Account.AccountType.RESERVED_FOR_LOAN);
			accounts.add(reserved);
			reservedAccountID = reserved.getAccountId();
		}
		return reserved;
	}

	//returns every account including the reserved one.
	List<Account> getAllAccounts() {
		return new ArrayList<>(accounts);
	}

	void addLoanOffer(Loan offer) {
		loanOffers.add(offer);
	}

	List<Loan> getLoanOffers() {
		return new ArrayList<>(loanOffers);
	}

	//looks up every loan offer
	Loan findLoanOffer(String loanId) {
		for (Loan offer : loanOffers) {
			if (offer.getLoanId().equals(loanId)) {
				return offer;
			}
		}
		return null;
	}

	//removes an open offer with that loanId
	boolean removeLoanOffer(String loanId) {
		return loanOffers.removeIf(offer -> offer.getLoanId().equals(loanId));
	}

	boolean restoreReservedAccountId(String accountId) {
		for (Account account : accounts) {
			if (account.getAccountId().equals(accountId)) {
				reservedAccountID = accountId;
				return true;
			}
		}
		return false;
	}

	String getReservedAccountId() {
		return reservedAccountID;
	}

	boolean reservedFundsOfferMatch() {
		BigDecimal offered = BigDecimal.ZERO.setScale(2);
		for (Loan offer : loanOffers) {
			offered = offered.add(offer.getPrincipal());
		}
		Account reserved = getReservedAccount();

		BigDecimal held = reserved == null ? BigDecimal.ZERO.setScale(2) : reserved.getBalance();
		return held.compareTo(offered) == 0;
	}

	public BigDecimal getTotalBalance() {
		BigDecimal total = BigDecimal.ZERO.setScale(2);

		for (Account account : accounts) {
			if (isReserved(account)) {
				continue;
			}
			total = total.add(account.getBalance());
		}
		return total;
	}
}
