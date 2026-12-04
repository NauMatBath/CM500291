package newbank.server;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.UUID;

//Represents ONE bank account
public class Account {
	
	public enum AccountType{
		CURRENT,
		SAVINGS,
		RESERVED_FOR_LOAN
	}

	private final String accountId;
	private final AccountType accountType;
	
	private String accountName;
	private BigDecimal balance;

	public String getAccountName() {
		return accountName;
	}

	
    // Creates an account with CURRENT as the default type.
    public Account(String accountName, double balance) {
        this(accountName, balance, AccountType.CURRENT);
    }

    // Creates an account with a specified account type.
    public Account(String accountName, double balance, AccountType accountType) {
        this(UUID.randomUUID().toString(), accountName, BigDecimal.valueOf(balance), accountType);
    }

    // Restores an existing account using its saved ID, name, balance and type.
    Account(String accountId, String accountName, BigDecimal balance, AccountType accountType) {
        if (accountId == null || accountId.isBlank()
        || accountName == null || accountName.isBlank()
        || balance == null || balance.signum() < 0
        || accountType == null) {
            throw new IllegalArgumentException("Invalid data");
        }

        this.accountId = accountId;
        this.accountName = accountName;
        this.balance = balance.setScale(2, RoundingMode.UNNECESSARY);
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

	// Restore the original balance if a payment cannot finish.
	void restoreBalance(BigDecimal previousBalance) {
		balance = previousBalance;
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

	public boolean renameAccount(String newName) {
		if (newName == null || newName.isBlank()) {
			return false;
		}
		accountName = newName;
		return true;
	}

	private static boolean isPositiveMoney(BigDecimal amount) {
		return amount != null && amount.signum() > 0 && amount.stripTrailingZeros().scale() <= 2;
	}
}
