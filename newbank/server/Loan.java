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
	// How much of totalRepay the borrower has paid back so far.
	private BigDecimal amountRepaid = BigDecimal.ZERO.setScale(2);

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

	// Creates an accepted loan from an open offer and borrower ID.
	// Loan starts on the day the borrower accepts the offer.
	private Loan(Loan offer, String borrowerID) {
		if (offer == null || offer.isAccepted()
				|| borrowerID == null || borrowerID.isBlank()
				|| offer.getLenderId().equals(borrowerID)) {
			throw new IllegalArgumentException("Invalid loan offer: Open loan offer and valid borrower ID required");
		}

		this.loanId = offer.getLoanId();
		this.borrowerId = borrowerID;
		this.lenderId = offer.getLenderId();
		this.incomingAccountId = offer.getIncomingAccountId();
		this.principal = offer.getPrincipal();
		this.percentage = offer.getPercentage();
		this.totalRepay = offer.getTotalRepay();
		this.startDate = LocalDate.now();
	}

	// Restores an accepted loan with all its data and start date.
	Loan(String loanId, String lenderID, String borrowerId, String incomingAccountId,
			BigDecimal principal, BigDecimal percentage, BigDecimal totalRepay, LocalDate startDate) {
		this.loanId = loanId;
		this.lenderId = lenderID;
		this.borrowerId = borrowerId;
		this.incomingAccountId = incomingAccountId;
		this.principal = principal;
		this.percentage = percentage;
		this.totalRepay = totalRepay;
		this.startDate = startDate;
	}

	public Loan accept(String borrowerID) {
		return new Loan(this, borrowerID);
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

	public BigDecimal getAmountRepaid() { return amountRepaid; }

	// How much the borrower still owes (total repayable minus what has been repaid).
	public BigDecimal getOutstandingAmount() {
		if (totalRepay == null) {
			return BigDecimal.ZERO.setScale(2);
		}
		return totalRepay.subtract(amountRepaid).setScale(2);
	}

	// Adds a repayment to the amount repaid. Checked first by LoanRepayment.
	void recordRepayment(BigDecimal amount) {
		if (amount == null || amount.signum() <= 0 || amount.compareTo(getOutstandingAmount()) > 0) {
			throw new IllegalArgumentException("Invalid repayment amount");
		}
		amountRepaid = amountRepaid.add(amount).setScale(2);
	}

	// Restores the amount repaid when loading a saved loan.
	void restoreAmountRepaid(BigDecimal repaid) {
		if (repaid == null || repaid.signum() < 0 || totalRepay == null || repaid.compareTo(totalRepay) > 0) {
			throw new IllegalArgumentException("Invalid amount repaid");
		}
		amountRepaid = repaid.setScale(2);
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
