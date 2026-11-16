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
	// Keep balances within the range supported by the existing double getter.
	private static final BigDecimal MAX_BALANCE = BigDecimal.valueOf(Double.MAX_VALUE);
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

	public AccountType geAccountType() {
		return accountType;
	}
	
	@Override
	public String toString() {
		return accountName + ": " + balance.toPlainString();
	}

	//check the current balance.
	public double getBalance(){
		return balance.doubleValue();
	}

	public boolean deposit(BigDecimal amount) {
		if (!isPositiveMoney(amount)) {
			return false;
		}
		BigDecimal newBalance = balance.add(amount);
		if (newBalance.compareTo(MAX_BALANCE) > 0) {
			return false;
		}
		balance = newBalance.setScale(2);
		return true;
	}

	public boolean withdraw(BigDecimal amount) {
		if (!canWithdraw(amount)) {
			return false;
		}
		balance = balance.subtract(amount).setScale(2);
		return true;
	}

	boolean canWithdraw(BigDecimal amount) {
		return isPositiveMoney(amount) && balance.compareTo(amount) >= 0;
	}

	private static boolean isPositiveMoney(BigDecimal amount) {
		return amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 2;
	}

	// Add renameAccount(newName).

	// Add getTransactionHistory() to show payments and transfers we need a datafile which gets updated after each pay,move,deposit etc...


}
