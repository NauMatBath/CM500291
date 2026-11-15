package newbank.server;

//Represents ONE bank account
public class Account {
	
	// Add fields: final String accountId, String accountType e.g we can have a type savings account (possibly have these as an enum?).
	private String accountName;
	private double balance;

	public String getAccountName() {
		return accountName;
	}

	public Account(String accountName, double balance) { // In the future we should update this so new accounts start with balance 0.
		// Check the account name is not empty and the starting balance is zero or more.
		this.accountName = accountName;
		this.balance = balance;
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
