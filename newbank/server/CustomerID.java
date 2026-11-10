package newbank.server;

// Identifies the customer making the request.
public class CustomerID {
	// Make key final and store the fixed customerId here, rather than the username.
	private final String key;
	
	public CustomerID(String key) {
		this.key = key;
	}
	
	public String getKey() {
		// Keep username separately in Customer so it can change without changing this ID.
		return key;
	}
}
