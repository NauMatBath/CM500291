package newbank.server;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class NewBankClientHandler extends Thread{
	// Add logout() to end the session.

	// Add showHelp() to list available commands.
	
	// Add fields: int loginAttempts, boolean loggedIn.
	// we can then implement a functionality to lock login attempts for 5mins if credentials are entered incorrect
	// for 3 times in a row
	private NewBank bank;
	private BufferedReader in;
	private PrintWriter out;

	public NewBankClientHandler(Socket s) throws IOException {
		bank = NewBank.getBank();
		in = new BufferedReader(new InputStreamReader(s.getInputStream()));
		out = new PrintWriter(s.getOutputStream(), true);
	}
	
	private void logIn(){ // Log in method, called at runtime
		try {
			// ask for user name
			out.println("Enter Username");
			// Stop if the customer disconnects during login. NEEDS IMPLEMENTING
			String userName = in.readLine();

			// ask for password
			out.println("Enter Password");
			String password = in.readLine();
			out.println("Checking Details...");

			CustomerID customer = bank.checkLogInDetails(userName, password);
			// Let the customer retry a wrong password, up to three attempts. NEEDS IMPLEMENTING
			if(customer != null) {
				out.println("Log In Successful. What do you want to do?");
				while(true) {
					// Stop reading when the customer disconnects or logs out. NEEDS IMPLEMENTING
					String request = in.readLine();
					System.out.println("Request from " + customer.getKey());
					String responce = bank.processRequest(customer, request);
					out.println(responce);
				}
			}
			else {
				out.println("Log In Failed");
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}

	// For Register, ask for a username, password (and password confirmation ?)
	// Call Customer() method in Customer.java to register (note - this method needs creating still)
	// NEEDS IMPLEMENTING
	private void register(){
	}

	private void handleWelcomeMenu(){
		boolean menuShown = true;
		try{
			while(menuShown){ // Shows a persistent menu, allowing for invalid entries
			out.println("Welcome to NewBank\nPlease enter the number and press enter\n1 - to Log in\n2 - to Register\n3 - to exit\nEnter number:");
			String x = in.readLine();
			switch(x){
				case "1":
					logIn();
					menuShown = false;
					break;
				case "2":
					register();
					menuShown = true; // Let's keep the menu open when someone selects Register until ticket 4 is ready.
					break;
				case "3":
					menuShown = false;
					break;
				default:
			        out.println("Error, invalid input, please try again");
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
