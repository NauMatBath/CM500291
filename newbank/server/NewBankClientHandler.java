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
	
	public void run() {
		// keep getting requests from the client and processing them
		try {
			// Show a welcome menu: 1. Log in, 2. Register, 3. Exit.
			// For Register, ask for a username, password and password confirmation.
			// Call bank.registerCustomer(username, password), then return to the login menu.


			// For Log in, continue with the username and password checks below.
			// For Exit, close the connection.

			
			// ask for user name
			// test
			out.println("Enter Username");
			// Stop if the customer disconnects during login.
			String userName = in.readLine();
			// ask for password
			out.println("Enter Password");
			String password = in.readLine();
			out.println("Checking Details...");
			CustomerID customer = bank.checkLogInDetails(userName, password);
			// Let the customer retry a wrong password, up to three attempts.
			if(customer != null) {
				out.println("Log In Successful. What do you want to do?");
				while(true) {
					// Stop reading when the customer disconnects or logs out.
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
		finally {
			// Close the connection when the session ends.
			try {
				in.close();
				out.close();
			} catch (IOException e) {
				e.printStackTrace();
				Thread.currentThread().interrupt();
			}
		}
	}

}
