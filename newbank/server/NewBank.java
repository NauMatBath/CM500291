package newbank.server;

import java.util.HashMap;

//contains the banking data and business logic.
public class NewBank {
	
	private static final NewBank bank = new NewBank();
	// Use the fixed customer ID as the map key; keep username in Customer.
	private HashMap<String,Customer> customers;
	
	private NewBank() {
		customers = new HashMap<>();
		addTestData();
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

	// Add registerCustomer(username, password) for new users.
	// Check that the username and password are not empty and the username is not taken.
	// Give the new customer a unique customerId and add them to customers.
	// Store a passwordHash instead of the original password.


	// Check both username and password when logging in.

	public synchronized CustomerID checkLogInDetails(String userName, String password) 
	{
		Customer customer = findCustomerByUsername(userName);
		if(null != customer && customer.checkPassword(password)) 
			{
				// password check here
				return new CustomerID(customer.getCustomerId());
			}
		return null;
	}


	public static boolean isValidAmount(String amount)
	{
		/*
		  decimal validator that accepts a digit followed by
		  either nothing or 1-2 decimal points.
		 */
		if(amount == null) return false;

		return amount.matches("\\d+(\\.\\d{1,2})?");
	}

	// commands from the NewBank customer are processed in this method
	// Check for missing details and invalid amounts.
	public synchronized String processRequest(CustomerID customer, String request) {
		if(customers.containsKey(customer.getKey())) {
			//splits the string into parts with no spaces
            String[] stringparts = request.trim().split("\\s+");

			//checks first string and runs accordingly
			if(stringparts[0].equals("DEPOSIT")){
				return depositAmount(customer, stringparts);
			}else if(stringparts[0].equals("WITHDRAW")){
				return withdrawAmount(customer, stringparts);
			}

			switch(request) {
			case "SHOWMYACCOUNTS" : return showMyAccounts(customer);
			// Add createAccount(customer, accountName) for NEWACCOUNT.
			// Add moveMoney(customer, amount, from, to) for MOVE.
			// Add payCustomer(customer, recipient, amount) for PAY.
			// Only move or pay positive amounts when enough money is available.
			// Return a helpful message when a command is not recognised.

			// Consider also changing this to a numeric selection rather than inputting whole strings. Makes it 
			// easier for validation on our end.
			default : return "FAIL";
			}
		}
		return "FAIL";
	}
	
	private String showMyAccounts(CustomerID customer) {
		return (customers.get(customer.getKey())).accountsToString();
	}

	//deposits a 0-2 decimal amount into a specific account
	private String depositAmount(CustomerID customer, String[] stringparts){
		if (stringparts.length != 3){
			return "Please Input DEPOSIT <account> <amount>";
		}
		if(!isValidAmount(stringparts[2])){
			return "Please Input a valid positive amount (e.g. 50 or 50.1 or 50.12)";
		}
		return "findaccount needs to be implemented";
	}

	//withdraws a 0-2 decimal amount into a specific account
	private String withdrawAmount(CustomerID customer, String[] stringparts){
		if (stringparts.length != 3){
			return "Please Input WITHDRAW <account> <amount>";
		}
		if(!isValidAmount(stringparts[2])){
			return "Please Input a valid positive amount (e.g. 50 or 50.1 or 50.12)";
		}
		return "findaccount needs to be implemented";
	}

// Add saveData() to save customers, accounts and balances to a file.
// Add loadData() to restore them from the file. 
// After each successful change we need to update this saved datafile.

// Load saved data when the server starts.
// Only add demo data if no saved file exists.

// Later: add offerLoan(), listLoans(), acceptLoan() and repayLoan().
// Update protocol.txt when adding or changing commands.

}
