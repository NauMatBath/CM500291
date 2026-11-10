package newbank.server;

import java.util.ArrayList;
import java.util.UUID;

// Holds all accounts belonging to one customer
public class Customer {
	
	// Add fields: final String customerId, String username, String passwordHash.
	// Add profile fields: String fullName, String email, String phoneNumber.
	// passwordHash stores a protected version of the password.
	private ArrayList<Account> accounts;
	private String username;
	private final String customerID = UUID.randomUUID().toString();
	
	public Customer(String username) 
	{
		// Add constructor inputs for customerId, username and passwordHash when registering.
		// A new customer starts with no bank accounts; they can create one after login.
		this.accounts = new ArrayList<>();
		this.username = username;
	}

	public String getCustomerId() 
	{
		return customerID;
	}

	public String getUsername() 
	{
		return username;
	}
	
	public String accountsToString() {
		// Display each account on a separate line.
		String s = "";
		for(Account a : accounts) {
			s += a.toString();
		}
		return s;
	}

	public void addAccount(Account account) {
		// Check that the account name is not already used by this customer.
		accounts.add(account);		
	}
	
	// Add deleteAccount(accountName), if balance in the account is 0 delete automatically, 
	// else if balance > 0 && the user has more than one account ask to transfer remaining balance to another account.

	// Add updateUsername(newUsername); check name availability in NewBank do not allow duplicates.

	// Add updateEmail(newEmail) and updatePhoneNumber(newNumber).

	// Add changePassword(newPassword).
	
	// Add getTotalBalance() to add up the balances of all accounts.
	
	// Add getTotalBalance() to add up the balances of one account.


}
