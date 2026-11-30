package com.payroll.reconciliation.service;

import com.payroll.reconciliation.entity.MonthlyEntry;
import com.payroll.reconciliation.entity.YearlyBalance;
import com.payroll.reconciliation.repository.DirectPaymentRepository;
import com.payroll.reconciliation.repository.MonthlyEntryRepository;
import com.payroll.reconciliation.repository.YearlyBalanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Service responsible for calculating and persisting yearly balance summaries.
 *
 * <p>Implements the carry-forward rule (Rule 9): the ending balance of the previous
 * year becomes the opening balance of the next year. This ensures cumulative tracking
 * of payroll balances across years.</p>
 *
 * <p>The yearly balance is recalculated whenever a monthly entry is created, updated,
 * or deleted, ensuring the {@code yearly_balances} table is always in sync.</p>
 *
 * <p>Calculation logic:
 * <ul>
 *   <li>Earned Balance = Sum of all monthly balances for that year</li>
 *   <li>Payments Deducted = Sum of DIRECT_PAYMENT (gross) and FEE_DEDUCTION amounts for that year</li>
 *   <li>Opening Balance = Previous year's ending balance (0 for the first year)</li>
 *   <li>Ending Balance = Opening Balance + Earned Balance − Payments Deducted</li>
 * </ul>
 * </p>
 *
 * @author PayrollReconciliation
 */
@Service
public class YearlyBalanceService {

    private final MonthlyEntryRepository entries;
    private final YearlyBalanceRepository yearlyBalances;
    private final DirectPaymentRepository directPayments;

    /**
     * Constructs a new YearlyBalanceService with required repositories.
     *
     * @param entries        repository for querying monthly entries
     * @param yearlyBalances repository for yearly balance persistence
     * @param directPayments repository for querying per-year payment deductions
     */
    public YearlyBalanceService(MonthlyEntryRepository entries, YearlyBalanceRepository yearlyBalances,
                                DirectPaymentRepository directPayments) {
        this.entries = entries;
        this.yearlyBalances = yearlyBalances;
        this.directPayments = directPayments;
    }

    /**
     * Recalculates all yearly balances based on current monthly entry data.
     *
     * <p>This method:
     * <ol>
     *   <li>Groups all monthly entries by year</li>
     *   <li>Sums the monthly balances for each year to get the earned balance</li>
     *   <li>Applies carry-forward: each year's opening balance is the previous year's ending balance</li>
     *   <li>Persists the calculated yearly balance records (creates or updates)</li>
     * </ol>
     * </p>
     *
     * <p>Uses a {@link TreeMap} to ensure years are processed in ascending order,
     * which is required for the carry-forward calculation to work correctly.</p>
     *
     * @return list of all yearly balance records sorted by year ascending
     */
    @Transactional
    public List<YearlyBalance> recalculate() {
        // Build earned-per-year from monthly entries
        Map<Integer, BigDecimal> earnedByYear = entries.findAllWithProject().stream()
                .collect(Collectors.groupingBy(
                        e -> e.getMonth().getYear(),
                        TreeMap::new,
                        Collectors.reducing(BigDecimal.ZERO, MonthlyEntry::getMonthlyBalance, BigDecimal::add)
                ));

        // Union in any years that only have payments (no monthly entries).
        // Without this, a payment-only year would be silently skipped and its
        // deductions would never reduce the carry-forward.
        directPayments.findDistinctPaymentYears().forEach(yr -> earnedByYear.putIfAbsent(yr, BigDecimal.ZERO));

        // Keep previously materialized years in the calculation as well. If the last
        // payment for a payment-only year is deleted, that year must be reset to zero
        // so its former deduction does not remain in later years' carry-forward.
        yearlyBalances.findAllBalanceYears().forEach(yr -> earnedByYear.putIfAbsent(yr, BigDecimal.ZERO));

        // Walk years in ascending order (TreeMap guarantees this).
        // Each year's ending balance = opening + earned − payments_that_year.
        BigDecimal opening = BigDecimal.ZERO;
        for (Map.Entry<Integer, BigDecimal> item : earnedByYear.entrySet()) {
            int year = item.getKey();
            BigDecimal earned   = item.getValue();
            BigDecimal payments = directPayments.sumGrossAmountByYear(year);
            BigDecimal ending   = opening.add(earned).subtract(payments);
            yearlyBalances.upsertByYear(year, opening, earned, ending);

            opening = ending;
        }

        return yearlyBalances.findAll().stream()
                .sorted((a, b) -> a.getBalanceYear().compareTo(b.getBalanceYear()))
                .toList();
    }
}
