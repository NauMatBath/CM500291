package newbank.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class NewBankClientHandler extends Thread{

	// Add showHelp() to list available commands.
	
	private NewBank bank;
	private BufferedReader in;
	private PrintWriter out;
	boolean menuShown = true;

	public NewBankClientHandler(Socket s) throws IOException {
		bank = NewBank.getBank();
		in = new BufferedReader(new InputStreamReader(s.getInputStream()));
		out = new PrintWriter(s.getOutputStream(), true);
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
					return;
				}

				while (customer == null) {
					out.println("Enter Password");
					String password = in.readLine();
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
							return;
						}
					}
				}
			}

			out.println("Log In Successful. What do you want to do?");
			while (true) {
				out.println();
				out.println("1 - Show my accounts\n2 - Deposit\n3 - Withdraw\n4 - Pay another customer\n5 - MOVE between my accounts\n6 - Create new account\n7 - Log out\n8 - Exit");
				out.println();
				out.println("Enter number:");
				String request = in.readLine();
				if (request.trim().equals("6")) {
					out.println("You have been logged out\n");
					return;
				}
				if (request.trim().equals("7")) {
					out.println("You have been logged out\n");
					return;
				}
				if (request == null || request.trim().equals("8")) {
					out.println("You have exited the application\n");	
					menuShown = false;
					return; // Connection closing is handled later
				}

				System.out.println("Request from " + customer.getKey());
				String response = bank.processRequest(customer, request.trim(), in, out);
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
            String inputPassword1 = in.readLine(); 
			if(inputPassword1 == null){
				throw new IOException("Error: Disconnected");
			}
            if (inputPassword1.length() < 4){
                out.println("Error: Password is too short, please try again");
				continue;
            }
			
			out.println("Please re-enter to confirm the password");       
            String inputPassword2 = in.readLine(); 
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
			switch(x){
				case "1":
					logIn();
					break;
				case "2":
					registerCustomer();
					menuShown = true; // Let's keep the menu open when someone selects Register until ticket 4 is ready.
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
