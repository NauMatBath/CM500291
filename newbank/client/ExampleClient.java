package newbank.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.io.Console;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.Arrays;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

public class ExampleClient extends Thread{	
	private Socket server;
	private PrintWriter bankServerOut;	
	private BufferedReader userInput;
	private Thread bankServerResponseThread;
	private final BlockingQueue<Boolean> inputSignals = new LinkedBlockingQueue<>();
	
	public ExampleClient(String ip, int port) throws UnknownHostException, IOException {
		server = new Socket(ip,port);
		userInput = new BufferedReader(new InputStreamReader(System.in)); 
		bankServerOut = new PrintWriter(server.getOutputStream(), true); 
		
		bankServerResponseThread = new Thread() {
			private BufferedReader bankServerIn = new BufferedReader(new InputStreamReader(server.getInputStream())); 
			public void run() {
				try {
					while(true) {
						String response = bankServerIn.readLine();
						if (null == response)
						{
							System.exit(0);
						}
						if ("__NEWBANK_READ_TEXT__".equals(response)) {
							inputSignals.offer(false);
							continue;
						}
						if ("__NEWBANK_READ_PASSWORD__".equals(response)) {
							inputSignals.offer(true);
							continue;
						}

						System.out.println(response);
					}
				} catch (IOException e) {
					e.printStackTrace();
					return;
				}
			}
		};
		bankServerResponseThread.start();
	}

	public void run() {
		while(true) {
			try {
				while(true) {
					boolean hidden = inputSignals.take();
					Console console = System.console();

					if (hidden) {
						if (console == null) {
							System.err.println("Password hiding requires a real terminal.");
        					server.close();
        					return;
						}

						charchar[] password = console.readPassword();

						if (password == null) {
							server.close();
        					return;
						}

						try {
							bankServerOut.println(password);
						}
						finally {
							Arrays.fill(password, '\0');
						}
					}
					else {
						String command = console != null ? console.readLine() : userInput.readLine();

						if (command == null) {
							server.close();
							return;
						}

						bankServerOut.println(command);
					}
				}				
			} catch (IOException e) {
				e.printStackTrace();
			} catch (InterruptedException e) {
    			Thread.currentThread().interrupt();
    			return;
			}

		}
	}
	
	public static void main(String[] args) throws UnknownHostException, IOException, InterruptedException {
		new ExampleClient("localhost",14002).start();
	}
}
