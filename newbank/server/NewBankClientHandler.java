package newbank.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class NewBankClientHandler extends Thread{
	
	private NewBank bank;
	private BufferedReader in;
	private PrintWriter out;
	boolean menuShown = true;

	public NewBankClientHandler(Socket s) throws IOException {
		bank = NewBank.getBank();	
		out = new PrintWriter(s.getOutputStream(), true);
		in = new PasswordAwareReader(
    		new InputStreamReader(s.getInputStream()), out
		);

	}

	private static class PasswordAwareReader extends BufferedReader {

		private final PrintWriter output;

		PasswordAwareReader(InputStreamReader input, PrintWriter output) {
			super(input);
			this.output = output;
		}

		@Override
		public String readLine() throws IOException {
			output.println("__NEWBANK_READ_TEXT__");
			return super.readLine();
		}

		String readHiddenPassword() throws IOException {
			output.println("__NEWBANK_READ_PASSWORD__");
			return super.readLine();
		}
	}

	// Used whenever the server requests a password.
	static String readPassword(BufferedReader input) throws IOException {

		if (input instanceof PasswordAwareReader) {
			return ((PasswordAwareReader) input).readHiddenPassword();
		}

		return input.readLine();
	}

	
	private void logIn(){ // Log in method, called at runtime
		try {
			CustomerID customer = null;
			while (customer == null) {
				out.println("Enter Username");
				String userName = in.readLine();
				if (userName == null) {
					return;
				}
				if (!bank.usernameExists(userName)) {
					out.println("Username not found. Please try again.");
					out.println();
					continue;
				}
				if (bank.getLoginAttemptsRemaining(userName) == 0) {
					out.println("Your account is locked. Closing connection.");
					menuShown = false;
					return;
				}

				while (customer == null) {
					out.println("Enter Password");
					String password = readPassword(in);
					if (password == null) {
						return;
					}
					out.println("Checking Details...");

					customer = bank.checkLogInDetails(userName, password);
					if (customer == null) {
						int attemptsRemaining = bank.getLoginAttemptsRemaining(userName);
						out.println("Log In Failed");
						out.println(attemptsRemaining + " attempts remaining");
						out.println();
						if (attemptsRemaining == 0) {
							out.println("Your account is locked. Closing connection.");
							menuShown = false;
							return;
						}
					}
				}
			}

			out.println("Log In Successful. What do you want to do?");
			while (true) {
				out.println();
				out.println("1 - Show my accounts\n2 - Deposit\n3 - Withdraw\n4 - Pay another customer\n5 - Move money between my accounts\n6 - Create new account\n7 - Transaction history (HISTORY)\n8 - Rename account\n9 - Close account\n10 - Loans\n11 - Edit User Details\n12 - Log out\n13 - Exit");
				out.println();
				out.println("Enter number:");
				String request = in.readLine();
				if (request == null) {
					menuShown = false;
					return;
				}

				System.out.println("Request from " + customer.getKey());
				String response = bank.processRequest(customer, request.trim(), in, out);
				if ("LOGOUT".equals(response)) {
					out.println("You have been logged out\n");
					return;
				}
				if ("EXIT".equals(response)) {
					out.println("You have exited the application\n");
					menuShown = false;
					return;
				}
				if (response != null) {
					out.println();
					out.println(response);
				}
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	private void registerCustomer() throws IOException {
		String username = registerUsername();
		String password = registerPassword();
		if (bank.registerCustomer(username, password)) {
			out.println("Congratulations, you have successfully registered!\n");
		} 
		else {
			out.println("Registration failed: username taken or data could not be saved.\n");
		}
	}

	private String registerUsername() throws IOException{
        while (true){ // loops infinitely until something exits 
            out.println("Please create a username of at least 4 characters");       
            String inputUsername = in.readLine(); 
			if(inputUsername == null){
				throw new IOException("Disconnected");
			}
            if (inputUsername.length() < 4) {
				out.println("Error: Username is too short, please try again");
			} 
			else if (bank.usernameExists(inputUsername)) {
				out.println("Error: Username is already taken");
			} 
			else {
				return inputUsername;
			}
		}
	}

	private String registerPassword() throws IOException{
        while (true){ // loops infinitely until something exits 
            out.println("Please create a password of at least 4 characters");       
            String inputPassword1 = readPassword(in);
			if(inputPassword1 == null){
				throw new IOException("Error: Disconnected");
			}
            if (inputPassword1.length() < 4){
                out.println("Error: Password is too short, please try again");
				continue;
            }
			
			out.println("Please re-enter to confirm the password");       
            String inputPassword2 = readPassword(in); 
			if(inputPassword2 == null){
				throw new IOException("Error: Disconnected");
			}
            if (inputPassword1.equals(inputPassword2)){
                return inputPassword1;
            }
			else{
			out.println("Error: Passwords don't match, please try again");  				
			}
		}
	}

	private void handleWelcomeMenu(){
		try{
			while(menuShown){ // Shows a persistent menu, allowing for invalid entries
			out.println("Welcome to NewBank\nPlease enter the number and press enter\n1 - to Log in\n2 - to Register\n3 - to exit\nEnter number:");
			String x = in.readLine();
			if (x == null) {
				menuShown = false;
				return;
			}
			switch(x){
				case "1":
					logIn();
					break;
				case "2":
					registerCustomer();
					menuShown = true; 
					break;
				case "3":
					menuShown = false;
					break;
				default:
			        out.println("Error: Invalid input, please try again");
			}
			}
		}
		catch(IOException e){
			e.printStackTrace();	

		}
	}

	public void run() {
		try{
			handleWelcomeMenu();
		}
		finally {
		// Close the connection when the session ends.
			try {
				in.close();
				out.close();
			} 
			catch (IOException e) {
				e.printStackTrace();
			}
		}	
		
	}
}
