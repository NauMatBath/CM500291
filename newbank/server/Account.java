package newbank.server;

//Represents ONE bank account
public class Account {
	
	// Add fields: final String accountId, String accountType e.g we can have a type savings account (possibly have these as an enum?).
	// Rename openingBalance to balance.
	private String accountName;
	private double openingBalance;

	public Account(String accountName, double openingBalance) { // In the future we should update this so new accounts start with balance 0.
		// Check the account name is not empty and the starting balance is zero or more.
		this.accountName = accountName;
		this.openingBalance = openingBalance;
	}
	
	public String toString() {
		// Display the balance with two decimal places.
		return (accountName + ": " + openingBalance);
	}

	// Add getBalance() to check the current balance.

	// Add deposit(amount) to add money.

	// Add withdraw(amount), checking there is enough money.


	// Add renameAccount(newName).

	// Add getTransactionHistory() to show payments and transfers we need a datafile which gets updated after each pay,move,deposit etc...


}
