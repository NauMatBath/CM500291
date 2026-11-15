package newbank.server;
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
	private double balance;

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
		this.balance = balance;
		this.accountType = accountType;
	}

	public String getAccountId() {
		return accountId;
	}

	public AccountType geAccountType() {
		return accountType;
	}
	
	public String toString() {
		// Display the balance with two decimal places.
		return (accountName + ": " + balance);
	}

	//check the current balance.
	public double getBalance(){
		return balance;
	}

	public boolean deposit(double amount){
		if(amount <= 0 || !Double.isFinite(amount)){
			return false;
		}
		balance += amount;
		return true;
	}

	public boolean withdraw(double amount){
		if (amount <= 0 || balance < amount || !Double.isFinite(amount)){
			return false;
		}
		balance -= amount;
		return true;
	}

	// Add renameAccount(newName).

	// Add getTransactionHistory() to show payments and transfers we need a datafile which gets updated after each pay,move,deposit etc...


}
