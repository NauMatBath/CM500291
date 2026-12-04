package newbank.server;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.UUID;
public class Loan {

	private final String loanId;
	private final String lenderId;
	private final String borrowerId;
	private final String incomingAccountId;
	private final LocalDate startDate;
	private final BigDecimal principal;
	private final BigDecimal percentage;
	private final BigDecimal totalRepay;

	public Loan(String lenderId, String borrowerId) {
		this(UUID.randomUUID().toString(), lenderId, borrowerId, LocalDate.now());
	}



	//constructor for a loan with a borrower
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
		this.incomingAccountId = null;
		this.principal = null;
		this.percentage = null;
		this.totalRepay = null;
	}

	//constructor for an open offer
	Loan(String loanId, String lenderId, String incomingAccountId,
		 BigDecimal principal, BigDecimal percentage, BigDecimal totalRepay, LocalDate startDate) {
		if (loanId == null || loanId.isBlank()
				|| lenderId == null || lenderId.isBlank()
				|| incomingAccountId == null || incomingAccountId.isBlank()
				|| principal == null || principal.signum() <= 0
				|| percentage == null || percentage.signum() < 0
				|| totalRepay == null || totalRepay.compareTo(principal) < 0
				|| startDate == null) {
			throw new IllegalArgumentException("Invalid loan offer data");
		}

		this.loanId = loanId;
		this.lenderId = lenderId;
		this.borrowerId = null;
		this.incomingAccountId = incomingAccountId;
		this.startDate = startDate;
		this.principal = principal.setScale(2, RoundingMode.UP);
		this.percentage = percentage;
		this.totalRepay = totalRepay.setScale(2, RoundingMode.UP);
	}

	static Loan create(String lenderId, String outboundAccountId, BigDecimal principal, BigDecimal percentage) {
		BigDecimal total = principal.add(charge(principal, percentage));
		return new Loan(UUID.randomUUID().toString(), lenderId, outboundAccountId, principal,
				percentage, total, LocalDate.now());
	}

	static BigDecimal charge(BigDecimal principal, BigDecimal percentage) {
		return principal.multiply(percentage).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
	}

	@Override
	public String toString() {
		if (principal == null) {
			return "Loan " + loanId;
		}
		return principal.toPlainString() + ", Borrower repays " + totalRepay.toPlainString();
	}

	public boolean isAccepted() {
		return borrowerId != null;
	}

	public String getIncomingAccountId() { return incomingAccountId; }

	public BigDecimal getPrincipal() { return principal; }

	public BigDecimal getPercentage() { return percentage; }

	public BigDecimal getTotalRepay() { return totalRepay; }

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
