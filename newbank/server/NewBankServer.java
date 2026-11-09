package newbank.server;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

// listens for incoming connections
public class NewBankServer extends Thread{
	// Add startServer() and stopServer().
	
	// Add fields: int port, boolean running.
	private ServerSocket server;
	
	public NewBankServer(int port) throws IOException {
		server = new ServerSocket(port);
	}
	
	public void run() {
		System.out.println("New Bank Server listening on " + server.getLocalPort());
		try {
			while(true) {
				Socket s = server.accept();
				NewBankClientHandler clientHandler = new NewBankClientHandler(s);
				clientHandler.start();
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
		finally {
			try {
				server.close();
			} catch (IOException e) {
				e.printStackTrace();
				Thread.currentThread().interrupt();
			}
		}
	}
	
	public static void main(String[] args) throws IOException {
		new NewBankServer(14002).start();
	}
}
