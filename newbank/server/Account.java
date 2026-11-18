package newbank.server;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

//Represents ONE bank account
public class Account {
	
	// Add fields: final String accountId, String accountType e.g we can have a type savings account (possibly have these as an enum?).
	public enum AccountType{
		CURRENT,
		SAVINGS
	}

	private final String accountId;
	private final AccountType accountType;
	
	private String accountName;
	private BigDecimal balance;

	public String getAccountName() {
		return accountName;
	}

	public Account(String accountName, double balance) { // In the future we should update this so new accounts start with balance 0.
		// Check the account name is not empty and the starting balance is zero or more.
		this(accountName, balance, AccountType.CURRENT);
	}

	public Account(String accountName, double balance, AccountType accountType) {
		if (accountType == null) {
			throw new IllegalArgumentException("Account type cannot be null");
		}

		this.accountId = UUID.randomUUID().toString();
		this.accountName = accountName;
		this.balance = BigDecimal.valueOf(balance).setScale(2, RoundingMode.UNNECESSARY);
		this.accountType = accountType;
	}

	public String getAccountId() {
		return accountId;
	}

	public AccountType getAccountType() {
		return accountType;
	}
	
	@Override
	public String toString() {
		return accountName + ": " + getBalance().toPlainString();
	}

	public BigDecimal getBalance() {
		return balance;
	}

	public boolean deposit(BigDecimal amount) {
		if (!isPositiveMoney(amount)) {
			return false;
		}
		balance = getBalance().add(amount).setScale(2);
		return true;
	}

	public boolean withdraw(BigDecimal amount) {
		if (!canWithdraw(amount)) {
			return false;
		}
		balance = getBalance().subtract(amount).setScale(2);
		return true;
	}

	boolean canWithdraw(BigDecimal amount) {
		return isPositiveMoney(amount) && getBalance().compareTo(amount) >= 0;
	}

	boolean canPay(BigDecimal amount) {
		return isPositiveMoney(amount) && getBalance().compareTo(amount) >= 0;
	}

	public boolean makePayment(BigDecimal amount) {
		if (!canPay(amount)) {
			return false;
		}
		balance = getBalance().subtract(amount).setScale(2);
		return true;
	}

	public boolean receivePayment(BigDecimal amount) {
		if (!isPositiveMoney(amount)) {
			return false;
		}
		balance = getBalance().add(amount).setScale(2);
		return true;
	}

	private static boolean isPositiveMoney(BigDecimal amount) {
		return amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 2;
	}

	// Add renameAccount(newName).

	// Add getTransactionHistory() to show payments and transfers we need a datafile which gets updated after each pay,move,deposit etc...


}
