package newbank.server;

import java.time.LocalDate;
import java.util.UUID;
public class Loan {

	private final String loanId;
	private final String lenderId;
	private final String borrowerId;
	private final LocalDate startDate;

	public Loan(String lenderId, String borrowerId) {
		this(UUID.randomUUID().toString(), lenderId, borrowerId, LocalDate.now());
	}

	Loan(String loanId, String lenderId, String borrowerId, LocalDate startDate) {
		if (loanId == null || loanId.isBlank()
		|| lenderId == null || lenderId.isBlank()
		|| borrowerId == null || borrowerId.isBlank()
		|| lenderId.equals(borrowerId)
		|| startDate == null) {
			throw new IllegalArgumentException("Invalid loan data");
		}

		this.loanId = loanId;
		this.lenderId = lenderId;
		this.borrowerId = borrowerId;
		this.startDate = startDate;
	}

	public String getLoanId() {
		return loanId;
	}

	public String getLenderId() {
		return lenderId;
	}

	public String getBorrowerId() {
		return borrowerId;
	}

	public LocalDate getStartDate() {
		return startDate;
	}
}
